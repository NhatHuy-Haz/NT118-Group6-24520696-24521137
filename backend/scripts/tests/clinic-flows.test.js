const { test } = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const { once } = require('node:events');
const { Client } = require('pg');

test('pet birth date validation uses the Vietnam calendar day', t => {
  const { createPet, updatePet } = require('../../src/validators/petSchemas');
  t.mock.timers.enable({ apis: ['Date'], now: new Date('2026-12-08T16:59:59Z') });
  const check = (date, expected) => {
    const fields = { date_of_birth: date };
    assert.equal(createPet.safeParse({ name: 'Pet', species_id: 1, ...fields }).success, expected);
    assert.equal(updatePet.safeParse(fields).success, expected);
  };
  check('2026-12-08', true);
  check('2026-12-09', false);
  t.mock.timers.tick(1000);
  check('2026-12-09', true);
  check('2026-02-30', false);
  check('', true);
  assert.deepEqual(updatePet.parse({ name: 'New name' }), { name: 'New name' });
});

test('clinic, owner and OTP flows on a fresh disposable PostgreSQL database', {
  skip: process.env.CLINIC_TEST_DATABASE !== '1',
}, async t => {
  require('dotenv').config({ path: path.join(__dirname, '../../.env'), quiet: true });
  const name = 'pettie_test_' + randomUUID().replaceAll('-', '');
  const admin = new Client({ host: process.env.DB_HOST, port: process.env.DB_PORT,
    user: process.env.DB_USER, password: process.env.DB_PASSWORD, database: 'postgres' });
  await admin.connect();
  try {
    await admin.query('CREATE DATABASE ' + name);
  } catch (error) {
    await admin.end();
    throw error;
  }
  t.after(async () => {
    await require('../../src/config/db').end();
    await admin.query('DROP DATABASE ' + name);
    await admin.end();
  });
  process.env.DB_NAME = name;
  process.env.OTP_SECRET = randomUUID();
  process.env.JWT_SECRET = randomUUID();
  Object.assign(process.env, { SMTP_HOST: 'example.invalid', SMTP_USER: 'sender@example.invalid',
    SMTP_PASS: 'fixture', MAIL_FROM: 'Different <other@example.invalid>' });
  const db = require('../../src/config/db');

  await db.query(fs.readFileSync(path.join(__dirname, '../../../database/pettie_db.sql'), 'utf8'));
  if (fs.existsSync(path.join(__dirname,'../../test/otp.test.js'))) {
    const regressionEnv = { ...process.env, OTP_TEST_DATABASE:'1', CHAT_TEST_DATABASE:'1', AVATAR_TEST_DATABASE:'1' };
    delete regressionEnv.NODE_TEST_CONTEXT;
    const suite = require('node:child_process').spawnSync(process.execPath, ['--test','--test-reporter=spec','test/*.test.js'], {
      cwd: path.join(__dirname,'../..'), env: regressionEnv, encoding:'utf8',
    });
    console.log(suite.stdout.split('\n').filter(line => /(?:tests|pass|fail|skipped) [0-9]+/.test(line)).join('\n'));
    assert.equal(suite.status, 0, 'existing backend regression suite');
  }
  const messages = [];
  t.mock.method(require('nodemailer'), 'createTransport', () => ({
    sendMail: async message => { messages.push(message); return { accepted: [message.to] }; }, close() {},
  }));
  const app = require('express')();
  app.use(require('express').json());
  for (const [prefix, route] of [['/auth','auth'], ['/clinic-admin','clinicAdmin'], ['/','review'],
    ['/payments','payment'], ['/','clinic'], ['/','healthAlias'], ['/','pet'], ['/','appointment']]) {
    app.use(prefix, require('../../src/routes/' + route + 'Routes'));
  }
  app.use(require('../../src/middlewares/errorHandler').errorHandler);
  const server = app.listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => {
    server.closeAllConnections?.();
    return new Promise(done => server.close(done));
  });
  const call = async (who, method, url, body, expected = 200) => {
    const auth = who ? {Authorization: 'Bearer ' + require('jsonwebtoken').sign({sub:who}, process.env.JWT_SECRET)} : {};
    const res = await fetch('http://127.0.0.1:' + server.address().port + url, {method,
      headers:{...auth,'Content-Type':'application/json'}, body: JSON.stringify(body)});
    const result = await res.json();
    assert.ok((Array.isArray(expected) ? expected : [expected]).includes(res.status), res.status + ' ' + method + ' ' + url + ' ' + JSON.stringify(result.error));
    return result.data;
  };
  const one = async (sql, args) => (await db.query(sql,args)).rows[0];
  const service = await one("SELECT * FROM clinic_services WHERE name LIKE '%Vaccine%' LIMIT 1");
  const user = async role => (await one('INSERT INTO users(email,full_name,role,clinic_id) VALUES ($1,$2,$3,$4) RETURNING *',
    [randomUUID()+'@example.invalid','Fixture',role,role === 'clinic_admin' ? service.clinic_id : null]));
  const owner = await user('user'), other = await user('user'), clinic = await user('clinic_admin');
  await db.query("UPDATE users SET password_hash=$1 WHERE id=$2", [await require('bcryptjs').hash(randomUUID(),4),owner.id]);
  const date = offset => new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Ho_Chi_Minh'}).format(Date.now()+offset*86400000);
  const fields = {species_id:1,name:'Clinic fixture',date_of_birth:date(0)};
  const pet = await call(owner.id,'POST','/pets',fields,201);
  assert.equal(pet.date_of_birth,date(0));
  for (const invalid of [date(1),'2026-02-30']) {
    await call(owner.id,'POST','/pets',{...fields,date_of_birth:invalid},400);
    await call(owner.id,'PATCH','/pets/'+pet.id,{date_of_birth:invalid},400);
  }
  await call(owner.id,'PATCH','/pets/'+pet.id,{date_of_birth:date(-3)});
  await call(owner.id,'PATCH','/pets/'+pet.id,{name:'Renamed'});
  assert.equal((await call(owner.id,'GET','/pets/'+pet.id)).date_of_birth,date(-3));
  assert.equal((await one('SELECT date_of_birth::text AS dob FROM pets WHERE id=$1',[pet.id])).dob,date(-3));
  const request = { petId: pet.id, clinicId: service.clinic_id, serviceId: service.id,
    appointmentDate: date(3), appointmentTime: '14:00', paymentMethod: 'Pay at Clinic' };
  const payment = await call(owner.id, 'POST', '/payments/create', request);
  const cashId = payment.appointmentId;
  const card = async tab => (await call(owner.id, 'GET', '/appointments?tab=' + tab)).find(row => row.id === cashId);
  assert.equal((await card('timeline')).payment_status, 'UNPAID');
  assert.equal((await card('upcoming')).payment_method, 'Pay at Clinic');
  assert.equal((await card('upcoming')).status, 'CONFIRMED');
  assert.equal(await card('history'), undefined);

  const contacts = await one('SELECT address,phone_number FROM clinics WHERE id=$1',[service.clinic_id]);
  for (const [address, phone] of [['',contacts.phone_number], [contacts.address,null], ['  ', '\t'], [contacts.address,'  ']]) {
    await db.query('UPDATE clinics SET address=$1,phone_number=$2 WHERE id=$3',[address,phone,service.clinic_id]);
    assert.ok((await call(owner.id,'GET','/clinics')).some(row => row.id === service.clinic_id));
    for (const endpoint of ['/payments/create','/appointments']) {
      await call(owner.id,'POST',endpoint,request,409);
    }
    assert.equal((await call(owner.id,'GET','/appointments/'+cashId)).id,cashId);
    assert.equal((await card('upcoming')).id,cashId);
  }
  assert.throws(() => require('../../src/services/clinicBooking').requireBookingContact({address:null,phone_number:'123'}),
    {code:'CLINIC_NOT_READY'});
  await db.query('UPDATE clinics SET address=$1,phone_number=$2 WHERE id=$3',[contacts.address,contacts.phone_number,service.clinic_id]);
  await db.query('UPDATE appointments SET appointment_date=$1 WHERE id=$2',[date(-1),cashId]);
  assert.equal((await card('history')).status,'CONFIRMED');
  assert.equal(await card('upcoming'),undefined);
  const completeCash = () => call(clinic.id,'PATCH','/clinic-admin/appointments/'+cashId+'/status',{status:'COMPLETED'});
  for (const completed of await Promise.all([completeCash(),completeCash()])) {
    assert.equal(completed.status,'COMPLETED');
    assert.equal(completed.payment_status,'PAID');
    assert.equal(completed.transaction_id || null, null);
  }
  const repeatComplete = await completeCash();
  assert.equal(repeatComplete.status,'COMPLETED');
  assert.equal(repeatComplete.payment_status,'PAID');
  const adminPage = await call(clinic.id,'GET','/clinic-admin/appointments?search='+encodeURIComponent(payment.bookingCode));
  const adminRow = (adminPage.appointments || []).find(row => row.id === cashId);
  assert.equal(adminRow.status,'COMPLETED');
  assert.equal(adminRow.payment_status,'PAID');
  assert.equal((await card('history')).payment_status,'PAID');
  assert.equal((await card('timeline')).status,'COMPLETED');
  assert.equal((await card('timeline')).payment_status,'PAID');
  assert.deepEqual(await one('SELECT status,payment_status,transaction_id,refund_amount::float FROM appointments WHERE id=$1',[cashId]),
    {status:'COMPLETED',payment_status:'PAID',transaction_id:null,refund_amount:0});

  // Simulated transaction failure on a CONFIRMED + UNPAID Pay at Clinic appointment: neither status nor payment_status is saved.
  const txFailCash = await call(owner.id,'POST','/payments/create',{...request, appointmentDate: date(4)});
  const origConnect = db.connect.bind(db);
  let failInjected = false;
  db.connect = cb => {
    if (typeof cb === 'function') return origConnect(cb);
    return origConnect().then(client => {
      const origQuery = client.query.bind(client);
      client.query = (...qArgs) => {
        const sql = qArgs[0];
        if (!failInjected && typeof sql === 'string' && sql.trim().toUpperCase() === 'COMMIT') {
          failInjected = true;
          client.query = origQuery;
          return Promise.reject(new Error('Simulated commit failure'));
        }
        return origQuery(...qArgs);
      };
      return client;
    });
  };
  try {
    await call(clinic.id,'PATCH','/clinic-admin/appointments/'+txFailCash.appointmentId+'/status',{status:'COMPLETED'},500);
  } finally {
    db.connect = origConnect;
  }
  assert.equal(failInjected, true);
  assert.deepEqual(await one('SELECT status,payment_status,transaction_id FROM appointments WHERE id=$1',[txFailCash.appointmentId]),
    {status:'CONFIRMED',payment_status:'UNPAID',transaction_id:null});

  const secondCash = await call(owner.id,'POST','/payments/create',request);
  await call(owner.id,'PATCH','/appointments/'+secondCash.appointmentId+'/cancel',{});
  const canceledCash = await call(owner.id,'GET','/appointments/'+secondCash.appointmentId);
  assert.equal(canceledCash.payment_status,'UNPAID');
  assert.equal(canceledCash.refund_amount,0);
  assert.equal(canceledCash.refund_method,null);
  await call(clinic.id,'PATCH','/clinic-admin/appointments/'+secondCash.appointmentId+'/status',{status:'COMPLETED'},409);
  const booking = await call(owner.id,'POST','/appointments',{petId:pet.id,clinicId:service.clinic_id,
    serviceId:service.id,appointmentDate:date(1),appointmentTime:'11:00'},201);
  assert.equal(booking.service_name,service.name);
  const id = booking.id, statusPath = '/clinic-admin/appointments/'+id+'/status';
  const timeline = async () => (await call(owner.id,'GET','/appointments?tab=timeline')).find(row => row.id===id);
  await call(clinic.id,'PATCH',statusPath,{status:'CONFIRMED'});
  assert.equal(await timeline(),undefined);
  await db.query("UPDATE appointments SET payment_status='PAID',transaction_id='fixture',appointment_date=$1 WHERE id=$2",[date(-1),id]);
  assert.equal((await timeline()).status,'CONFIRMED');
  assert.equal((await one('SELECT status FROM appointments WHERE id=$1',[id])).status,'CONFIRMED');
  for (const paymentState of ['PENDING', 'FAILED']) {
    await db.query("UPDATE appointments SET payment_method='Credit Card',payment_status=$1 WHERE id=$2",[paymentState,id]);
    assert.equal(await timeline(),undefined);
  }
  await call(clinic.id,'PATCH',statusPath,{status:'COMPLETED'});
  assert.deepEqual(await one('SELECT status,payment_status FROM appointments WHERE id=$1',[id]),
    {status:'COMPLETED',payment_status:'FAILED'});
  await db.query("UPDATE appointments SET status='CONFIRMED',payment_status='PAID' WHERE id=$1",[id]);
  assert.equal((await timeline()).payment_status,'PAID');
  const review = {appointmentId:id,rating:4,comment:'Clinic fixture review'};
  await call(owner.id,'POST','/reviews',review,400);
  await call(clinic.id,'PATCH',statusPath,{status:'COMPLETED'});
  assert.equal((await one('SELECT status FROM appointments WHERE id=$1',[id])).status,'COMPLETED');
  assert.equal((await timeline()).status,'COMPLETED');
  await call(other.id,'POST','/reviews',review,404);
  for (const invalid of [{rating:0},{rating:6},{comment:'  '},{comment:null}]) {
    await call(owner.id,'POST','/reviews',{...review,...invalid},400);
  }
  await Promise.all([1,2].map(() => call(owner.id,'POST','/reviews',review,[201,409])));
  assert.equal((await one('SELECT count(*)::int AS count FROM clinic_reviews WHERE appointment_id=$1',[id])).count,1);
  await call(owner.id,'POST','/reviews',review,409);
  assert.equal((await timeline()).is_reviewed,true);
  const list = await call(owner.id,'GET','/clinics/'+service.clinic_id+'/reviews');
  assert.ok(list.some(row => row.appointment_id===id && row.clinic_id===service.clinic_id && row.comment===review.comment && row.rating===4));
  const record = await call(clinic.id,'POST','/clinic-admin/medical-records',{appointmentId:id,notes:'First note'},201);
  await call(clinic.id,'PATCH','/clinic-admin/medical-records/'+record.id,{notes:'Updated fixture'});
  for (const [who,url] of [[clinic.id,'/clinic-admin/medical-records/'],[owner.id,'/medical-records/']]) {
    const saved = await call(who,'GET',url+record.id);
    assert.equal(saved.notes,'Updated fixture');
    assert.equal(saved.pet_id,pet.id);
  }
  await call(other.id,'GET','/medical-records/'+record.id,undefined,404);
  const summary = await call(owner.id,'GET','/pets/'+pet.id+'/health-summary');
  assert.ok(summary.medical_records.some(row => row.record_id===record.id && row.notes==='Updated fixture'));
  const sibling = await call(owner.id,'POST','/pets',{ ...fields, name:'Second pet' },201);
  const siblingRecord = await call(clinic.id,'POST','/clinic-admin/medical-records',{petId:sibling.id,notes:'Second pet only'},201);
  await call(clinic.id,'PATCH','/clinic-admin/medical-records/'+siblingRecord.id,{notes:'Second updated note'});
  const secondSummary = await call(owner.id,'GET','/pets/'+sibling.id+'/health-summary');
  assert.deepEqual(secondSummary.medical_records.map(row => row.record_id),[siblingRecord.id]);
  assert.equal(secondSummary.medical_records[0].notes,'Second updated note');
  assert.equal((await call(owner.id,'GET','/medical-records/'+siblingRecord.id)).pet_id,sibling.id);

  for (let attempt=0; attempt<2; attempt++) {
    await call(null,'POST','/auth/otp/send',{email:owner.email});
    if (attempt === 0) await db.query("UPDATE otps SET created_at=now()-interval '61 seconds' WHERE email=$1",[owner.email]);
  }
  const otp = messages.filter(message => message.subject==='Reset Password OTP');
  assert.equal(otp.length,2);
  for (const message of otp) assert.deepEqual(message.from,{name:'Pettie',address:process.env.SMTP_USER});
  await call(null,'POST','/auth/otp/verify',{email:owner.email,code:otp[1].text.match(/\d{6}/)[0]});
});
