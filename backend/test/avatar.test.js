const { test } = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const fs = require('node:fs/promises');
const path = require('node:path');

// Run from backend with AVATAR_TEST_DATABASE=1 and a configured local database.
test('avatar replacement, failed saves and fresh profile and pet reads', {
  skip: process.env.AVATAR_TEST_DATABASE !== '1',
}, async () => {
  const express = require('express');
  const pool = require('../src/config/db');
  const { TEST_HOST } = require('../network.json');
  const app = express();
  app.use('/uploads', express.static(path.resolve('uploads')));
  app.use('/v1/users', require('../src/routes/userRoutes'));
  app.use('/v1', require('../src/routes/petRoutes'));
  app.use(require('../src/middlewares/errorHandler').errorHandler);
  const server = await new Promise(resolve => {
    const listener = app.listen(0, TEST_HOST, () => resolve(listener));
  });
  const origin = `http://${TEST_HOST}:${server.address().port}`;
  const userId = randomUUID();
  const token = require('jsonwebtoken').sign({ sub: userId }, process.env.JWT_SECRET);
  const headers = { Authorization: `Bearer ${token}` };
  const files = new Set();
  async function read(route) {
    const response = await fetch(origin + route, { headers });
    assert.equal(response.status, 200);
    return (await response.json()).data;
  }
  async function save(route, fields, image, method = 'PATCH', status = 200) {
    const form = new FormData();
    for (const [key, value] of Object.entries(fields)) form.set(key, value);
    if (image) form.set('avatar', new Blob([image], { type: 'image/png' }), 'avatar.png');
    const response = await fetch(origin + route, { method, headers, body: form });
    const body = await response.json();
    if (image && body.data?.avatar_url) files.add(body.data.avatar_url);
    assert.equal(response.status, status, body.error?.message);
    return body.data;
  }
  async function checkImage(url, expected) {
    const response = await fetch(origin + url);
    assert.equal(response.status, 200);
    assert.deepEqual(Buffer.from(await response.arrayBuffer()), expected);
  }
  try {
    await pool.query('INSERT INTO users (id, full_name, email) VALUES ($1,$2,$3)',
      [userId, 'Avatar test', `${userId}@example.invalid`]);
    const first = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC', 'base64');
    const second = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNgYPgPAAEDAQAIicLsAAAAAElFTkSuQmCC', 'base64');
    const me = '/v1/users/me';
    const original = await save(me, {}, first);
    const updated = await save(me, {}, second);
    assert.notEqual(updated.avatar_url, original.avatar_url);
    assert.equal((await save(me, { full_name: 'Renamed' })).avatar_url, updated.avatar_url);
    await save(me, {}, Buffer.alloc(2 * 1024 * 1024 + 1), 'PATCH', 400);
    await save(me, { gender: 'invalid' }, first, 'PATCH', 400);
    assert.equal((await read(me)).avatar_url, updated.avatar_url);
    await checkImage(updated.avatar_url, second);
    assert.equal((await fetch(origin + original.avatar_url)).status, 404);

    const pets = '/v1/pets';
    const pet = await save(pets, { name: 'One', species_id: '1' }, first, 'POST', 201);
    const other = await save(pets, { name: 'Two', species_id: '1' }, first, 'POST', 201);
    const route = pets + '/' + pet.id;
    await save(route, { allergies: '["Egg","egg"]' }, second, 'PATCH', 400);
    await save(route, { species_id: '32767' }, second, 'PATCH', 400);
    assert.equal((await read(route)).avatar_url, pet.avatar_url);
    await checkImage(pet.avatar_url, first);
    const replacement = await save(route, { allergies: '["Egg"]' }, second);
    assert.notEqual(replacement.avatar_url, pet.avatar_url);
    assert.deepEqual((await read(route + '/allergies')).map(row => row.allergen), ['Egg']);
    const list = await read(pets);
    assert.equal(list.find(row => row.id === pet.id).avatar_url, replacement.avatar_url);
    assert.equal(list.find(row => row.id === other.id).avatar_url, other.avatar_url);
    await checkImage(replacement.avatar_url, second);
    await checkImage(other.avatar_url, first);
    assert.equal((await fetch(origin + pet.avatar_url)).status, 404);
  } finally {
    await new Promise(resolve => server.close(resolve));
    await pool.query('DELETE FROM pets WHERE user_id = $1', [userId]);
    await pool.query('DELETE FROM users WHERE id = $1', [userId]);
    await pool.end();
    for (const url of files) await fs.rm(path.join(process.cwd(), url), { force: true });
  }
});
