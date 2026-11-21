import { test, expect } from '@playwright/test';

const enter = (page) => page.getByRole('button', { name: 'Enter demo workspace' }).click();
const inventory = (page) => page.getByRole('button', { name: 'Inventory', exact: true }).click();
const tokenFor = (page, session) =>
  page.evaluate((key) => JSON.parse(sessionStorage.getItem('fruitpop:' + key)).token, session);

test('inventory creates and archives via v1; hidden results span real server pages', async ({
  page,
  request,
}) => {
  await page.goto('/#manage');
  await enter(page);
  await inventory(page);
  const prefix = 'Page fixture ' + Date.now();
  await page.getByRole('button', { name: 'Add fruit' }).click();
  const form = page.getByRole('dialog');
  await form.getByLabel('Fruit name').fill(prefix + ' first');
  await form.getByLabel('Description').fill('A fruit grown for this test.');
  await form.getByRole('button', { name: 'Save fruit' }).click();
  const edit = page.getByLabel('Edit ' + prefix + ' first', { exact: true });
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
  await page.getByLabel('Search products or growers…').fill(prefix);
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
  await enter(page);
  await expect(page.getByRole('heading', { name: 'Market overview.' })).toBeVisible();
  await page.goto('/#vendor-portal');
  await page.getByLabel('Choose your shop').selectOption('berry');
  await enter(page);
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
