const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { once } = require('node:events');
const { lookup } = require('../../src/services/chatData');

test('Pawly retains total age months in the roster and profile for age follow-ups', {
  skip: process.env.CHAT_TEST_DATABASE !== '1',
}, async t => {
  const pool = require('../../src/config/db');
  const db = await pool.connect();
  t.after(async () => {
    try {
      await db.query('ROLLBACK');
    } finally {
      db.release();
      await pool.end();
    }
  });
  await db.query('BEGIN');
  await db.query("SET LOCAL TIME ZONE 'UTC'");
  const owner = (await db.query("INSERT INTO users(email,full_name) VALUES($1,'Age test') RETURNING id",
    [randomUUID() + '@example.invalid'])).rows[0].id;
  const pet = (await db.query(`INSERT INTO pets(user_id,name,species_id)
    SELECT $1,'Mimi',id FROM pet_species LIMIT 1 RETURNING id`, [owner])).rows[0].id;
  const today = "(now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date";
  const read = tool => lookup(tool, owner, tool === 'roster' ? {} : { pet_name: 'Mimi' }, db);

  // Check missing birthdays, newborns, the first birthday and total months for older pets.
  for (const [offset, months] of [[null,null], ['0 days',0], ['1 year -1 day',11],
    ['1 year',12], ['2 years 3 months',27], ['9 months',9]]) {
    await db.query(`UPDATE pets SET date_of_birth=(${today} - $2::interval)::date WHERE id=$1`, [pet,offset]);
    for (const tool of ['roster','get_pet_profile']) {
      const [row] = await read(tool);
      if (months === null) {
        assert.equal(row.date_of_birth,null);
        assert.equal(row.age_months,null);
      } else {
        assert.equal(Number(row.age_months),months,tool + ': ' + offset);
        assert.equal(Number(row.age_years),Math.floor(months / 12));
        assert.match(row.date_of_birth,/^\d{4}-\d{2}-\d{2}$/);
      }
    }
  }

  const express = require('express');
  const jwt = require('jsonwebtoken');
  const app = express();
  app.use(express.json(), require('../../src/routes/chatRoutes'));
  const server = app.listen(0,'127.0.0.1');
  await once(server,'listening');
  t.after(async () => {
    server.closeAllConnections?.();
    await new Promise(resolve => server.close(resolve));
  });
  t.mock.method(pool,'query',db.query.bind(db));
  const httpFetch = global.fetch;
  const originalKey = process.env.GEMINI_API_KEY;
  const originalSecret = process.env.JWT_SECRET;
  process.env.GEMINI_API_KEY = 'intercepted-test-only';
  process.env.JWT_SECRET = randomUUID();
  t.after(() => {
    for (const [key,value] of [['GEMINI_API_KEY',originalKey], ['JWT_SECRET',originalSecret]]) {
      if (value === undefined) delete process.env[key];
      else process.env[key] = value;
    }
  });
  let providerCalls = 0;
  // Script provider choices; the production router and PostgreSQL supply the actual account data.
  t.mock.method(global,'fetch',async (_url,init) => {
    providerCalls++;
    const payload = JSON.parse(init.body);
    const parts = payload.contents.at(-1).parts;
    if (parts[0].functionResponse) {
      assert.match(parts[0].functionResponse.response.records,
        /birth date \d{4}-\d{2}-\d{2} \| age 9 months total/);
      return Response.json({candidates:[{finishReason:'STOP',content:{role:'model',parts:[{text:'Mimi is 9 months old.'}]}}]});
    }
    const roster = JSON.parse(parts[0].text).pet_roster.records;
    assert.match(roster,/birth date \d{4}-\d{2}-\d{2} \| age 9 months total/);
    assert.doesNotMatch(roster,/age 0y/);
    if (parts.at(-1).text === 'How many months?') {
      assert.equal(payload.contents[0].parts[0].text,'How old is my pet?');
      return Response.json({candidates:[{finishReason:'STOP',content:{role:'model',parts:[
        {functionCall:{name:'get_pet_profile',args:{pet_name:'Mimi'}}},
      ]}}]});
    }
    return Response.json({candidates:[{finishReason:'STOP',content:{role:'model',parts:[{text:'Mimi is 9 months old.'}]}}]});
  });
  const token = jwt.sign({sub:owner},process.env.JWT_SECRET);
  const session = randomUUID();
  const send = async (message,history=[]) => {
    const response = await httpFetch('http://127.0.0.1:' + server.address().port + '/chat', {
      method:'POST', headers:{Authorization:'Bearer ' + token,'Content-Type':'application/json'},
      body:JSON.stringify({session,message,history}),
    });
    assert.equal(response.status,200);
    return (await response.json()).reply;
  };
  const first = await send('How old is my pet?');
  assert.equal(first,'Mimi is 9 months old.');
  assert.equal(await send('How many months?',[{message:'How old is my pet?',reply:first}]),first);
  assert.equal(providerCalls,3);
});
