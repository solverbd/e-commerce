import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError, api, downloadArchive, onSessionExpired } from '#shared/api/client.js';
import { saveProduct } from '../admin/src/services/products.js';
import { read, save } from '#shared/storage.js';

function reply(status, body) {
  return Response.json({ statusCode: status, ...body }, { status });
}

test('product update uses the path identity, typed editable fields and the v1 envelope', async (t) => {
  t.mock.method(globalThis, 'fetch', (url, init) => {
    assert.equal(url, '/api/v1/product/update/our-fruit');
    assert.equal(init.method, 'PUT');
    assert.equal(init.headers.Authorization, 'Bearer session');
    assert.deepEqual(JSON.parse(init.body), { name: 'Fruit', stock: 10, listed: false });
    return reply(200, { content: { id: 'our-fruit' } });
  });
  assert.deepEqual(
    await saveProduct(
      { id: 'our-fruit', name: 'Fruit', stock: '10', listed: false, createdBy: 5 },
      'session',
    ),
    { id: 'our-fruit' },
  );
});

test('a validation failure exposes fields; forbidden does not discard a valid session', async (t) => {
  let signedOut = false;
  t.after(
    onSessionExpired('staff', () => {
      signedOut = true;
    }),
  );
  const f = t.mock.method(globalThis, 'fetch', () =>
    reply(400, {
      message: 'Invalid listing.',
      errorResponseDTO: [{ field: 'price', message: 'must be positive' }],
    }),
  );
  await assert.rejects(
    api('/product/create', {}, 'staff'),
    (e) =>
      e instanceof ApiError &&
      e.status === 400 &&
      e.fields[0].field === 'price' &&
      e.message.includes('price: must be positive'),
  );
  f.mock.mockImplementation(() => reply(403, { message: 'Not allowed.' }));
  await assert.rejects(api('/desk', undefined, 'staff'), { status: 403 });
  assert.equal(signedOut, false);
});

test('only a matching live listener receives a 401, never a guest or old session', async (t) => {
  let failures = 0;
  const stop = onSessionExpired('staff', () => failures++);
  t.after(stop);
  t.mock.method(globalThis, 'fetch', () => reply(401, { message: 'Sign in again.' }));
  for (const token of ['guest', 'old', 'staff'])
    await assert.rejects(api('/desk', undefined, token), { status: 401 });
  assert.equal(failures, 1);
  stop();
  await assert.rejects(api('/desk', undefined, 'staff'), { status: 401 });
  assert.equal(failures, 1);
});

test('handles no-content and archive responses without unwrapping them as JSON', async (t) => {
  const f = t.mock.method(globalThis, 'fetch', () => new Response(null, { status: 204 }));
  assert.equal(await api('/visits', {}), undefined);
  f.mock.mockImplementation(
    () =>
      new Response('FPOP2\nfixture', { headers: { 'Content-Type': 'application/octet-stream' } }),
  );
  assert.equal(
    await (await downloadArchive('/staff/studio/backups/id', 'staff')).text(),
    'FPOP2\nfixture',
  );
  f.mock.mockImplementation(() => new Response('<html>not an API</html>'));
  await assert.rejects(api('/store'), /unexpected response/);
  await assert.rejects(
    downloadArchive('/staff/studio/backups/id', 'staff'),
    /did not return an archive/,
  );
});

// A renamed app still runs on the store's existing origin. Move only its own keys.
function browserStorage(t, name, initial = {}) {
  const previous = Object.getOwnPropertyDescriptor(globalThis, name);
  const values = new Map(Object.entries(initial));
  const storage = {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: (key) => values.delete(key),
  };
  Object.defineProperty(globalThis, name, { configurable: true, value: storage });
  t.after(() => {
    if (previous) Object.defineProperty(globalThis, name, previous);
    else delete globalThis[name];
  });
  return storage;
}

test('rebranding preserves receipts, respects the new key and keeps staff state session-only', (t) => {
  const local = browserStorage(t, 'localStorage', {
    'fruitpop:receipts': '[{"id":"FP-000000000001"}]',
    'fruitpop:cart': '{"mango":4}',
    'zcommerce:cart': '{}',
  });
  const session = browserStorage(t, 'sessionStorage', {
    'fruitpop:staff-session': '{"role":"Manager"}',
  });
  assert.deepEqual(read('receipts', []), [{ id: 'FP-000000000001' }]);
  assert.equal(local.getItem('fruitpop:receipts'), null);
  assert.deepEqual(read('receipts', []), [{ id: 'FP-000000000001' }]);
  assert.deepEqual(read('cart', {}), {});
  assert.deepEqual(read('staff-session', null, true), { role: 'Manager' });
  assert.equal(local.getItem('zcommerce:staff-session'), null);
  save('staff-session', null, true);
  assert.equal(read('staff-session', null, true), null);
  assert.equal(session.getItem('fruitpop:staff-session'), null);
});

test('a failed storage migration leaves the original receipt available', (t) => {
  const storage = browserStorage(t, 'localStorage', { 'fruitpop:receipts': '["previous"]' });
  t.mock.method(storage, 'setItem', () => {
    throw new Error('quota exceeded');
  });
  assert.deepEqual(read('receipts', []), ['previous']);
  assert.equal(storage.getItem('fruitpop:receipts'), '["previous"]');
});

test('admin and shop owner forms submit credentials to distinct portal-specific routes', async (t) => {
  const { signIn } = await import('../admin/src/services/auth.js');
  const urls = [];
  t.mock.method(globalThis, 'fetch', (url, init) => {
    urls.push(url);
    assert.equal(init.method, 'POST');
    assert.equal(init.headers.Authorization, undefined);
    assert.equal(init.credentials, 'omit');
    return reply(200, { content: { role: 'Fixture' } });
  });
  await signIn('manager', 'test-only', false);
  await signIn('shop', 'test-only', true);
  assert.deepEqual(urls, ['/api/v1/auth/staff-login', '/api/v1/auth/vendor-login']);
});

test('each marketing format uses the selected offer and language without sending it anywhere', async () => {
  const { campaignDraft } = await import('../admin/src/features/marketing/content.js');
  const outputs = new Set();
  for (const language of ['বাংলা', 'English'])
    for (const format of ['Ad headline', 'Social caption', 'Email introduction']) {
      const text = campaignDraft(format, language, 'Fixture Store', 'Notebook · ৳140 / pack');
      outputs.add(text);
      assert.ok(text.includes('Fixture Store') && text.includes('Notebook · ৳140 / pack'));
      if (language === 'বাংলা') assert.match(text, /[\u0980-\u09ff]/);
    }
  assert.equal(outputs.size, 6);
});

test('the two frontend origins proxy their own API groups, not the other login surface', async () => {
  const { webClient } = await import('../frontend/shared/vite.js');
  const market = webClient('marketplace'),
    admin = webClient('admin');
  assert.notEqual(market.server.port, admin.server.port);
  for (const mode of ['server', 'preview']) {
    const forwards = (config, url) =>
      Object.keys(config[mode].proxy).some((key) => new RegExp(key).test(url));
    for (const url of [
      '/api/store',
      '/api/v1/orders',
      '/api/v1/account/login',
      '/api/v1/products?q=tea',
    ]) {
      assert.ok(forwards(market, url), url);
      assert.ok(!forwards(admin, url), url);
    }
    for (const url of [
      '/api/v1/auth/staff-login',
      '/api/staff/login',
      '/api/v1/access/roles',
      '/api/v1/product/all-products',
      '/api/v1/desk',
    ]) {
      assert.ok(forwards(admin, url), url);
      assert.ok(!forwards(market, url), url);
    }
    assert.ok(forwards(admin, '/api/v1/vendor-directory'));
  }
});
