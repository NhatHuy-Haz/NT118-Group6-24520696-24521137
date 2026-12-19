/**
 * Starts the backend on a free port, then verifies:
 *  - /health
 *  - login with pvnhathuy202@gmail.com / 123456
 *  - health summary / medical history / record detail endpoints
 *  - all 12 /uploads/health files return HTTP 200 with the right content type
 *
 * Usage: node scripts/tests/http-smoke-test.js
 */

const path = require('path');
const { spawn } = require('child_process');

const BACKEND_DIR = path.join(__dirname, '../..');
const { TEST_HOST, SMOKE_PORT: PORT } = require('../../network.json');
const BASE = `http://${TEST_HOST}:${PORT}`;

const HEALTH_FILES = [
  ['buddy-cbc-results.pdf', 'application/pdf'],
  ['buddy-skin-cytology.jpg', 'image/jpeg'],
  ['buddy-biochemistry.pdf', 'application/pdf'],
  ['buddy-radiography.jpg', 'image/jpeg'],
  ['whisker-felv-test.pdf', 'application/pdf'],
  ['whisker-urinalysis.pdf', 'application/pdf'],
  ['buddy-prescription.pdf', 'application/pdf'],
  ['buddy-followup-prescription.pdf', 'application/pdf'],
  ['buddy-pain-relief-prescription.pdf', 'application/pdf'],
  ['whisker-prescription.pdf', 'application/pdf'],
  ['whisker-dental-prescription.pdf', 'application/pdf'],
  ['buddy-diagnosis-summary.pdf', 'application/pdf'],
];

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function waitForServer(child) {
  const deadline = Date.now() + 20000;
  while (Date.now() < deadline) {
    if (child.exitCode !== null) throw new Error(`Server exited with code ${child.exitCode}`);
    try {
      const res = await fetch(`${BASE}/health`);
      if (res.ok) return;
    } catch {
      // not ready yet
    }
    await sleep(300);
  }
  throw new Error('Server did not become ready in 20s');
}

async function main() {
  const child = spawn(process.execPath, ['server.js'], {
    cwd: BACKEND_DIR,
    env: { ...process.env, PORT: String(PORT) },
    stdio: ['ignore', 'pipe', 'pipe'],
  });

  const logs = [];
  child.stdout.on('data', (d) => logs.push(d.toString()));
  child.stderr.on('data', (d) => logs.push(d.toString()));

  const results = [];
  const check = (name, ok, detail) => {
    results.push({ name, ok, detail });
    console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail ? `  -> ${detail}` : ''}`);
  };

  try {
    await waitForServer(child);

    const health = await fetch(`${BASE}/health`).then((r) => r.json());
    check('GET /health', health.success === true, JSON.stringify(health));

    const loginRes = await fetch(`${BASE}/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'pvnhathuy202@gmail.com', password: '123456' }),
    });
    const login = await loginRes.json();
    const token = login?.data?.token;
    check('POST /v1/auth/login', loginRes.status === 200 && !!token, `user=${login?.data?.user?.email}`);

    const auth = { Authorization: `Bearer ${token}` };

    const historyRes = await fetch(
      `${BASE}/v1/health/pets/d1111111-1111-4111-8111-111111111111/medical-history`,
      { headers: auth }
    );
    const history = await historyRes.json();
    check(
      'GET Buddy medical-history',
      historyRes.status === 200 && Array.isArray(history.data) && history.data.length === 3,
      `records=${history?.data?.length}`
    );

    const vaccRes = await fetch(
      `${BASE}/v1/health/pets/d1111111-1111-4111-8111-111111111111/vaccinations`,
      { headers: auth }
    );
    const vacc = await vaccRes.json();
    check(
      'GET Buddy vaccinations',
      vaccRes.status === 200 && Array.isArray(vacc.data) && vacc.data.length === 4,
      `vaccinations=${vacc?.data?.length}`
    );

    const summaryRes = await fetch(
      `${BASE}/v1/pets/d1111111-1111-4111-8111-111111111111/health-summary`,
      { headers: auth }
    );
    const summary = await summaryRes.json();
    check('GET Buddy health-summary', summaryRes.status === 200 && summary.success === true);

    const recordRes = await fetch(
      `${BASE}/v1/health/records/10000000-0000-4000-8000-000000000001`,
      { headers: auth }
    );
    const record = await recordRes.json();
    const nestedAttachments =
      (record?.data?.examinations || []).reduce((sum, e) => sum + (e.attachments?.length || 0), 0) +
      (record?.data?.final_diagnosis?.attachments?.length || 0) +
      (record?.data?.medications || []).reduce((sum, m) => sum + (m.attachments?.length || 0), 0);
    check(
      'GET record detail (record 1)',
      recordRes.status === 200 && record.success === true && nestedAttachments === 4,
      `nested attachments=${nestedAttachments}`
    );

    const whiskerRes = await fetch(
      `${BASE}/v1/health/pets/d2222222-2222-4222-8222-222222222222/medical-history`,
      { headers: auth }
    );
    const whisker = await whiskerRes.json();
    check(
      'GET Whisker medical-history',
      whiskerRes.status === 200 && whisker.data.length === 2,
      `records=${whisker?.data?.length}`
    );

    for (const [file, expectedType] of HEALTH_FILES) {
      const res = await fetch(`${BASE}/uploads/health/${file}`);
      const contentType = res.headers.get('content-type') || '';
      check(
        `GET /uploads/health/${file}`,
        res.status === 200 && contentType.includes(expectedType),
        `status=${res.status} type=${contentType} bytes=${(await res.arrayBuffer()).byteLength}`
      );
    }
  } finally {
    child.kill();
    await sleep(500);
    if (child.exitCode === null) child.kill('SIGKILL');
  }

  const failed = results.filter((r) => !r.ok);
  console.log(`\n${results.length - failed.length}/${results.length} checks passed.`);
  if (failed.length) {
    console.log('\nServer logs:\n' + logs.join(''));
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
