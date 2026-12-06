import { test, expect } from '@playwright/test';
import { enterWorkspace } from './fixture-login.js';

test('market browsing, filters, sort, search, favorites and vendor storefronts', async ({
  page,
}) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Local shops, one market.' })).toBeVisible();
  await expect(page.locator('header .brand')).toHaveAccessibleName('Z Commerce home');
  await expect(page).toHaveTitle('Marketplace · Z Commerce');
  await expect(page.locator('footer')).toContainText('Powered by ZeroNotZeroIt');
  await page.evaluate(() => document.fonts.ready);
  for (const width of [320, 390, 701, 768, 1024, 1440]) {
    await page.setViewportSize({ width, height: width < 700 ? 844 : 940 });
    await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
    expect(
      await page.locator('header .brand span').evaluate((e) => e.scrollWidth <= e.clientWidth),
    ).toBe(true);
  }
  await page.getByRole('button', { name: 'More products' }).click();
  await expect(page.locator('.product-card')).toHaveCount(10);
  await page.getByRole('button', { name: 'Berries', exact: true }).click();
  await expect(page.locator('.product-card')).toHaveCount(2);
  await page.getByLabel('Sort products').selectOption('high');
  await expect(page.locator('.name-link').first()).toHaveText('Plump Blueberries');
  await page.getByRole('button', { name: 'Save Plump Blueberries', exact: true }).click();
  await page.getByRole('button', { name: 'View saved products' }).click();
  await expect(page.locator('.product-card')).toHaveCount(1);
  await page.getByRole('button', { name: 'Search products', exact: true }).click();
  await page.getByLabel('Search the market').fill('kiwi');
  await page.getByRole('button', { name: 'View 1 product', exact: true }).click();
  await expect(page.locator('.name-link')).toHaveText('Green Kiwi');
  await page.getByRole('button', { name: 'View Green Kiwi' }).click();
  await expect(page.getByRole('dialog')).toContainText('emerald-green');
  await page.getByRole('button', { name: 'Hilltop Harvest' }).click();
  await expect(page.locator('.catalog-heading h2')).toHaveText('Hilltop Harvest.');
  await expect(page.locator('.product-card')).toHaveCount(4);
});

test('mobile checkout persists a multi-vendor order; manager dispatches and customer tracks it', async ({
  page,
}) => {
  const errors = [];
  page.on('pageerror', (e) => errors.push(e.message));
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/');
  await page.getByRole('button', { name: 'Add Himsagar Mango to cart' }).click();
  await page.getByRole('button', { name: 'Add Sweet Strawberries to cart' }).click();
  await page.locator('.cart-nav').click();
  await page.getByRole('button', { name: 'Increase Himsagar Mango quantity' }).click();
  await expect(page.locator('.totals .grand')).toContainText('৳740');
  await page.getByRole('button', { name: 'Continue to checkout' }).click();
  await page.getByLabel('Full name').fill('Browser Sample');
  await page.getByLabel('Mobile number').fill('01700000000');
  await page
    .getByRole('combobox', { name: 'Delivery area', exact: true })
    .selectOption('Dhanmondi');
  await page.getByLabel('Street address').fill('House 12, Sample Road');
  await page.getByRole('button', { name: /Place order/ }).click();
  await expect(page.getByRole('heading', { name: 'Order confirmed!' })).toBeVisible();
  const id = await page.locator('.receipt-top b').innerText();
  await page.getByRole('button', { name: 'Track this order' }).click();
  await expect(page.locator('.receipt-top')).toContainText(id);
  await page.reload();
  await expect(page.locator('.receipt-top')).toContainText(id);
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(390);
  await page.setViewportSize({ width: 1440, height: 940 });
  await page.getByRole('button', { name: 'Store manager', exact: true }).first().click();
  await enterWorkspace(page);
  await page.getByRole('button', { name: 'Orders', exact: true }).click();
  await page.getByLabel('Manage ' + id).click();
  await page.getByRole('button', { name: 'Confirm order', exact: true }).click();
  await page.getByRole('button', { name: 'Mark items as packed' }).click();
  await page.getByLabel('Dispatch with').selectOption('pathao');
  await page.getByRole('button', { name: 'Book delivery' }).click();
  await page.getByRole('button', { name: 'Confirm', exact: true }).click();
  await expect(page.getByRole('dialog')).toContainText('DEMO-PA-');
  await page.getByRole('button', { name: 'Close dialog' }).click();
  await page.goto('/#track/' + id);
  await expect(page.locator('.receipt-top')).toContainText('Dispatched');
  await expect(page.locator('.receipt-view')).toContainText('DEMO-PA-');
  expect(errors).toEqual([]);
});

test('inventory updates, integration settings, maintenance and vendor isolation', async ({
  page,
}) => {
  await page.goto('/#manage');
  await enterWorkspace(page);
  await page.getByRole('button', { name: 'Inventory', exact: true }).click();
  await page.getByLabel('Edit Royal Gala Apples').click();
  await page.getByLabel('Stock quantity').fill('24');
  await page.getByRole('button', { name: 'Save product' }).click();
  await expect(page.locator('tr').filter({ hasText: 'Royal Gala Apples' })).toContainText('24');
  await page.getByRole('button', { name: 'Integrations', exact: true }).click();
  await page
    .locator('.integration-card')
    .filter({ hasText: 'RedX' })
    .getByRole('button', { name: 'Configure' })
    .click();
  await page.getByRole('button', { name: 'Check saved config' }).click();
  await expect(page.getByRole('dialog')).toContainText('No external request was sent');
  await page.getByRole('button', { name: 'Close dialog' }).click();
  await page.getByRole('button', { name: 'Store health', exact: true }).click();
  await page.getByRole('button', { name: 'Schedule maintenance now' }).click();
  await page.getByRole('button', { name: 'Confirm change' }).click();
  await expect(page.locator('.maintenance-bar')).toBeVisible();
  await page.getByRole('button', { name: 'Reopen checkout', exact: true }).click();
  await page.getByRole('button', { name: 'Confirm change' }).click();
  await expect(page.locator('.maintenance-bar')).toHaveCount(0);
  await page.goto('/#vendor-portal');
  await page.getByLabel('Choose your shop').selectOption('berry');
  await enterWorkspace(page);
  await page.getByRole('button', { name: 'Inventory', exact: true }).click();
  await expect(page.getByLabel('Edit Sweet Strawberries')).toBeVisible();
  await expect(page.getByLabel('Edit Himsagar Mango')).toHaveCount(0);
  await expect(page.locator('.workspace-tabs')).not.toContainText('Integrations');
});

test('manager issues a private coupon; the assigned customer previews and redeems it', async ({
  page,
  request,
}) => {
  const phone = '01800000005',
    name = 'Voucher Browser';
  // Seed a returning customer in this isolated fixture, never in a real store.
  expect(
    (
      await request.post('/api/v1/orders', {
        data: {
          requestKey: crypto.randomUUID(),
          phone,
          name,
          address: 'House 12, Sample Road',
          area: 'Dhanmondi',
          paymentMethod: 'COD',
          items: [{ productId: 'mango', quantity: 1 }],
        },
      })
    ).ok(),
  ).toBeTruthy();
  await page.goto('/#manage');
  await enterWorkspace(page);
  await page.getByRole('button', { name: 'Customers', exact: true }).click();
  await page.getByRole('button', { name: 'Coupons for ' + name }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Discount type').selectOption('Percent');
  await dialog.getByLabel('Percentage off').fill('25');
  await dialog.getByLabel(/Maximum saving/).fill('30');
  await dialog.getByRole('button', { name: 'Issue private coupon' }).click();
  await expect(dialog.locator('.voucher-card').first()).toContainText('25% off');
  const code = await dialog.locator('.voucher-code code').first().innerText();
  await dialog.getByRole('button', { name: 'Disable coupon' }).first().click();
  await dialog.getByRole('button', { name: 'Enable coupon' }).first().click();
  await expect(dialog.getByRole('button', { name: 'Disable coupon' }).first()).toBeEnabled();
  await dialog.getByLabel('Close dialog').click();
  await page.goto('/#shop');
  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole('button', { name: 'Add Himsagar Mango to cart' }).click();
  await page.locator('.cart-nav').click();
  await page.getByRole('button', { name: 'Continue to checkout' }).click();
  await dialog.getByLabel('Full name').fill(name);
  await dialog.getByLabel('Mobile number').fill('01711111111');
  await dialog.getByLabel('Delivery area').selectOption('Dhanmondi');
  await dialog.getByLabel('Street address').fill('House 12, Sample Road');
  await dialog.getByLabel('Coupon code (optional)').fill(code);
  await dialog.getByRole('button', { name: 'Apply coupon' }).click();
  await expect(dialog).toContainText('not available for this mobile');
  await expect(dialog.getByRole('button', { name: /Place order/ })).toBeDisabled();
  await dialog.getByLabel('Mobile number').fill('+88' + phone);
  await dialog.getByRole('button', { name: 'Apply coupon' }).click();
  await expect(dialog.locator('.coupon-saving')).toContainText('−৳30');
  await dialog.getByRole('button', { name: 'Remove', exact: true }).click();
  await expect(dialog.locator('.grand')).toContainText('৳240');
  await dialog.getByLabel('Coupon code (optional)').fill(code);
  await dialog.getByRole('button', { name: 'Apply coupon' }).click();
  // Lose the response AFTER the real fixture commits the one-use coupon. Retry must use the
  // same payload/key and retrieve the original receipt without previewing or debiting again.
  let committedId;
  await page.route(
    '**/api/v1/orders',
    async (route) => {
      const saved = await route.fetch();
      expect(saved.status()).toBe(201);
      committedId = (await saved.json()).content.id;
      await route.abort('failed');
    },
    { times: 1 },
  );
  await dialog.getByRole('button', { name: 'Place order · ৳210' }).click();
  await dialog.getByRole('button', { name: 'Retry saved checkout' }).click();
  await expect(dialog.locator('.receipt-top b')).toHaveText(committedId);
  await expect(dialog.locator('.receipt-view .grand')).toContainText('৳210');
  await expect(dialog.locator('.receipt-view')).not.toContainText(code);
  await dialog.getByRole('button', { name: 'Track this order' }).click();
  await expect(page.locator('.receipt-view .coupon-saving')).toContainText('−৳30');
});

test('a general catalog keeps all categories and sorting within the page', async ({ page }) => {
  await page.route('**/api/v1/store', async (route) => {
    const res = await route.fetch();
    const dto = await res.json(),
      first = dto.content.products[0];
    dto.content.products = Array.from({ length: 24 }, (_, i) => ({
      ...first,
      id: 'group-' + i,
      category: 'Department number ' + i,
    }));
    await route.fulfill({ json: dto });
  });
  await page.goto('/');
  for (const width of [1280, 768, 390]) {
    await page.setViewportSize({ width, height: 800 });
    await expect(page.locator('.chip')).toHaveCount(25);
    await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
    const sort = await page.getByLabel('Sort products').boundingBox();
    expect(sort.x).toBeGreaterThanOrEqual(0);
    expect(sort.x + sort.width).toBeLessThanOrEqual(width);
  }
});

test('customer signs in, checks out, resumes a support thread and reads the receipt in a new session', async ({
  page,
}) => {
  const email = `shopper-${crypto.randomUUID()}@example.test`,
    password = crypto.randomUUID();
  await page.goto('/');
  await page.getByRole('link', { name: 'Browse category Berries' }).click();
  await expect(page.locator('.product-card')).toHaveCount(2);
  await page.getByRole('button', { name: 'Add Sweet Strawberries to cart' }).click();
  await page.getByRole('link', { name: 'Customer account', exact: true }).click();
  await page.getByRole('button', { name: 'Create account', exact: true }).click();
  await page.getByLabel('Your name').fill('Account Shopper');
  await page.getByLabel('Customer email').fill(email);
  await page.getByLabel('Customer password').fill(password);
  await page.getByRole('button', { name: 'Create my account' }).click();
  await expect(page.getByText('No orders placed while signed in yet.')).toBeVisible();
  await page.locator('.cart-nav').click();
  await page.getByRole('button', { name: 'Continue to checkout' }).click();
  await expect(page.getByLabel('Full name')).toHaveValue('Account Shopper');
  await page.getByLabel('Mobile number').fill('01900000021');
  await page.getByLabel('Delivery area').selectOption('Dhanmondi');
  await page.getByLabel('Street address').fill('House 12, Test Road');
  await page.getByLabel('Email me order and payment updates').check();
  await expect(page.getByLabel('Email for order updates')).toHaveValue(email);
  await page.getByRole('button', { name: /Place order/ }).click();
  const id = await page.locator('.receipt-top b').innerText();
  await page.getByRole('button', { name: 'Track this order' }).click();
  // Checkout can happen on the account page itself, without a hash change.
  await expect(page.locator('.buyer-order').filter({ hasText: id })).toBeVisible();
  await page.getByRole('button', { name: 'New support chat' }).click();
  await page.getByRole('button', { name: 'Start a chat', exact: true }).click();
  await page.getByRole('button', { name: 'Request a representative' }).click();
  await expect(page.getByRole('dialog')).toContainText('Waiting');
  await page.getByLabel('Close dialog').click();
  await expect(page.locator('.buyer-thread')).toContainText('Waiting');
  await page.getByRole('button', { name: 'Sign out of account' }).click();
  await page.reload();
  await page.getByLabel('Customer email').fill(email);
  await page.getByLabel('Customer password').fill(password);
  await page.getByRole('button', { name: 'Sign in to my account' }).click();
  await page.locator('.buyer-order').filter({ hasText: id }).click();
  await expect(page.locator('.receipt-view')).toContainText('Sweet Strawberries');
  const [download] = await Promise.all([
    page.waitForEvent('download'),
    page.getByRole('button', { name: 'Download order receipt' }).click(),
  ]);
  expect(download.suggestedFilename()).toBe(`RECEIPT-${id}.pdf`);
  expect(await page.evaluate(() => localStorage.getItem('zcommerce:receipts'))).not.toContain(id);
});
