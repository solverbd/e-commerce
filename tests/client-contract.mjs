import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError, api, downloadArchive, onSessionExpired } from '../frontend/src/api/client.js';
import { saveProduct } from '../frontend/src/services/products.js';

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
