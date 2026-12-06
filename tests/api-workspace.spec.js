import { test, expect } from '@playwright/test';
import { enterWorkspace } from './fixture-login.js';

const inventory = (page) => page.getByRole('button', { name: 'Inventory', exact: true }).click();
const tokenFor = (page, session) =>
  page.evaluate((key) => JSON.parse(sessionStorage.getItem('zcommerce:' + key)).token, session);

test('inventory creates and archives via v1; hidden results span real server pages', async ({
  page,
  request,
}) => {
  await page.goto('/#manage');
  await enterWorkspace(page);
  await inventory(page);
  const prefix = 'Page fixture ' + Date.now();
  await page.getByRole('button', { name: 'Add product' }).click();
  const form = page.getByRole('dialog');
  await form.getByLabel('Product name').fill(prefix + ' first');
  await form.getByLabel('Category', { exact: true }).fill('Stationery');
  await form.getByLabel('Sell by').selectOption('pack');
  await form.getByLabel('Description').fill('A pack of lined notebooks.');
  await form.getByRole('button', { name: 'Save product' }).click();
  const edit = page.getByLabel('Edit ' + prefix + ' first', { exact: true });
  await expect(edit).toBeVisible();
  await page.goto('/#shop');
  await page.getByRole('button', { name: 'Stationery', exact: true }).click();
  const card = page.locator('.product-card').filter({ hasText: prefix });
  await expect(card.locator('img')).toHaveAttribute('src', '/images/product.svg');
  await card.getByRole('button', { name: 'Add ' + prefix + ' first to cart' }).click();
  await page.locator('.cart-nav').click();
  await expect(page.getByRole('dialog')).toContainText(prefix + ' first');
  await page.getByLabel('Close dialog').click();
  await page.goto('/#manage');
  await inventory(page);
  await edit.click();
  await form.getByRole('button', { name: 'Archive listing' }).click();
  await form.getByRole('button', { name: 'Confirm archive' }).click();
  await expect(form).toHaveCount(0);

  // Seed only hidden listings through the fixture's API; none enter the public shopping catalog.
  const headers = { Authorization: 'Bearer ' + (await tokenFor(page, 'staff-session')) };
  for (let i = 0; i < 25; i++) {
    const created = await request.post('/api/v1/product/create', {
      headers,
      data: {
        name: `${prefix} ${i}`,
        vendorId: 'padma',
        category: 'Tropical',
        price: 25,
        stock: 2,
        weightGrams: 1000,
        unit: 'kg',
        photo: 'mango',
        description: 'Hidden test listing',
        listed: false,
      },
    });
    expect(created.status()).toBe(201);
  }
  await page.getByLabel('Filter records').selectOption('Hidden');
  await page.getByLabel('Search products or shops…').fill(prefix);
  await expect(page.locator('.pager')).toContainText('26 records · Page 1 of 2');
  await expect(page.locator('tbody tr')).toHaveCount(25);
  await expect(page.locator('tr').filter({ has: edit })).toContainText('Archived');
  await page.getByRole('button', { name: 'Next page' }).click();
  await expect(page.locator('.pager')).toContainText('Page 2 of 2');
  await expect(page.locator('tbody tr')).toHaveCount(1);
  await page.getByLabel('Filter records').selectOption('Listed');
  await expect(page.getByText('No matching products.')).toBeVisible();
});

test('revoking a vendor session clears only that workspace, not the manager session', async ({
  page,
  request,
}) => {
  await page.goto('/#manage');
  await enterWorkspace(page);
  await expect(page.getByRole('heading', { name: 'Market overview.' })).toBeVisible();
  await page.goto('/#vendor-portal');
  await page.getByLabel('Choose your shop').selectOption('berry');
  await enterWorkspace(page);
  await expect(page.getByRole('heading', { name: 'Market overview.' })).toBeVisible();
  const token = await tokenFor(page, 'vendor-session');
  expect(
    (
      await request.post('/api/v1/auth/logout', { headers: { Authorization: 'Bearer ' + token } })
    ).ok(),
  ).toBe(true);
  await inventory(page);
  await expect(page.getByText('Your session has ended. Please sign in again.')).toBeVisible();
  await expect(page.getByLabel('Choose your shop')).toBeVisible();
  await page.goto('/#manage');
  await expect(page.getByRole('heading', { name: 'Market overview.' })).toBeVisible();
  await page.getByRole('button', { name: 'Sign out', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'The market studio.' })).toBeVisible();
});

test('directory grants change the vendor menu and the server scope together', async ({
  page,
  request,
}) => {
  await page.goto('/#manage');
  await enterWorkspace(page);
  await page.getByRole('button', { name: 'User permissions', exact: true }).click();
  const token = await tokenFor(page, 'staff-session');
  const headers = { Authorization: 'Bearer ' + token };
  const list = await (await request.get('/api/v1/access/users?q=padma', { headers })).json();
  const url = '/api/v1/access/users/' + list.content[0].userId;
  const original = (await (await request.get(url, { headers })).json()).content;
  try {
    await page.getByRole('button', { name: 'Manage padma' }).click();
    const modal = page.getByRole('dialog');
    for (const key of original.permissions.filter((x) => x !== 'inventory'))
      await modal.getByLabel(key, { exact: true }).uncheck();
    await modal.getByRole('button', { name: 'Save permissions' }).click();
    await expect(modal).toHaveCount(0);
    await page.goto('/#vendor-portal');
    await page.getByLabel('Choose your shop').selectOption('padma');
    await enterWorkspace(page);
    await expect(page.locator('.workspace-tabs button')).toHaveCount(1);
    await expect(page.locator('.workspace-tabs')).toHaveText('Inventory');
    await expect(page.getByLabel('Edit Himsagar Mango')).toBeVisible();
    const vendor = await tokenFor(page, 'vendor-session');
    expect(
      (
        await request.get('/api/v1/staff/orders', {
          headers: { Authorization: 'Bearer ' + vendor },
        })
      ).status(),
    ).toBe(403);
  } finally {
    expect(
      (
        await request.put(url + '/permissions', {
          headers,
          data: {
            expectedRevision: (await (await request.get(url, { headers })).json()).content.revision,
            active: original.user.active,
            permissions: original.permissions,
          },
        })
      ).ok(),
    ).toBe(true);
  }
});

test('a stale permissions dialog reloads the committed policy without replaying its draft', async ({
  page,
  request,
}) => {
  await page.goto('/#manage');
  await enterWorkspace(page);
  await page.getByRole('button', { name: 'User permissions', exact: true }).click();
  const headers = { Authorization: 'Bearer ' + (await tokenFor(page, 'staff-session')) };
  const users = (await (await request.get('/api/v1/access/users?q=berry', { headers })).json())
    .content;
  const url = '/api/v1/access/users/' + users[0].userId;
  const original = (await (await request.get(url, { headers })).json()).content;
  await page.getByRole('button', { name: 'Manage berry' }).click();
  const modal = page.getByRole('dialog');
  await expect(modal.getByLabel('Account active')).toBeChecked();
  try {
    expect(
      (
        await request.put(url + '/permissions', {
          headers,
          data: {
            expectedRevision: original.revision,
            permissions: original.permissions,
            active: false,
          },
        })
      ).ok(),
    ).toBe(true);
    await modal.getByLabel('inventory', { exact: true }).uncheck();
    await modal.getByRole('button', { name: 'Save permissions' }).click();
    await expect(modal).toContainText('Permissions changed');
    await expect(modal.getByLabel('Account active')).not.toBeChecked();
    await expect(modal.getByLabel('inventory', { exact: true })).toBeChecked();
  } finally {
    const { revision } = (await (await request.get(url, { headers })).json()).content;
    expect(
      (
        await request.put(url + '/permissions', {
          headers,
          data: {
            expectedRevision: revision,
            permissions: original.permissions,
            active: original.user.active,
          },
        })
      ).ok(),
    ).toBe(true);
  }
});

test('super admin limits a job role; an existing staff session is revoked and a new login respects the limit', async ({
  page,
  request,
}) => {
  await page.goto('/#manage');
  await page.getByLabel('Username', { exact: true }).fill('superadmin');
  await page.getByLabel('Workspace password').fill(process.env.ZCOMMERCE_BROWSER_ROOT_PASSWORD);
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await page.getByRole('button', { name: 'User permissions', exact: true }).click();
  const headers = { Authorization: 'Bearer ' + (await tokenFor(page, 'staff-session')) };
  const group = page.locator('.role-policies');
  await group.locator('summary').click();
  await group.getByLabel('Staff role').selectOption('ACCOUNTANT');
  const books = group.getByRole('checkbox', { name: 'books', exact: true });
  await expect(books).toBeChecked();

  const credentials = { username: 'finance-' + Date.now(), password: crypto.randomUUID() };
  const created = await request.post('/api/v1/access/users', {
    headers,
    data: {
      ...credentials,
      email: credentials.username + '@example.test',
      role: 'ACCOUNTANT',
      permissions: ['books', 'reports'],
    },
  });
  expect(created.ok()).toBe(true);
  const signIn = async () => {
    const login = await request.post('/api/v1/auth/staff-login', { data: credentials });
    expect(login.ok()).toBe(true);
    return { Authorization: 'Bearer ' + (await login.json()).content.token };
  };
  const staff = await signIn();
  expect((await request.get('/api/v1/staff/studio/books', { headers: staff })).ok()).toBe(true);
  const url = '/api/v1/access/roles';
  const policy = async () =>
    (await (await request.get(url, { headers })).json()).content.find(
      (r) => r.role === 'ACCOUNTANT',
    );
  const original = await policy();
  try {
    await books.uncheck();
    const saved = page.waitForResponse(
      (r) => new URL(r.url()).pathname === url + '/ACCOUNTANT' && r.request().method() === 'PUT',
    );
    await group.getByRole('button', { name: 'Save role policy' }).click();
    expect((await saved).ok()).toBe(true);
    expect((await request.get('/api/v1/auth/me', { headers: staff })).status()).toBe(401);
    const fresh = await signIn();
    expect((await request.get('/api/v1/staff/studio/books', { headers: fresh })).status()).toBe(
      403,
    );
    expect((await request.get('/api/v1/access/roles', { headers: fresh })).status()).toBe(403);
    const me = (await (await request.get('/api/v1/auth/me', { headers: fresh })).json()).content;
    expect(me.permissions).toEqual(['reports']);
  } finally {
    const current = await policy();
    if (current.revision !== original.revision) {
      const restored = await request.put(url + '/ACCOUNTANT', {
        headers,
        data: { expectedRevision: current.revision, permissions: original.permissions },
      });
      expect(restored.ok()).toBe(true);
    }
  }
});
