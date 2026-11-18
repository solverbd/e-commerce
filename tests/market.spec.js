import { test, expect } from '@playwright/test';

test('market browsing, filters, sort, search, favorites and vendor storefronts', async ({
  page,
}) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Good fruit, better days.' })).toBeVisible();
  for (const width of [320, 390, 768, 1024, 1440]) {
    await page.setViewportSize({ width, height: width < 700 ? 844 : 940 });
    await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
  }
  await page.getByRole('button', { name: 'More fresh finds' }).click();
  await expect(page.locator('.product-card')).toHaveCount(10);
  await page.getByRole('button', { name: 'Berries', exact: true }).click();
  await expect(page.locator('.product-card')).toHaveCount(2);
  await page.getByLabel('Sort fruits').selectOption('high');
  await expect(page.locator('.name-link').first()).toHaveText('Plump Blueberries');
  await page.getByRole('button', { name: 'Save Plump Blueberries', exact: true }).click();
  await page.getByRole('button', { name: 'View saved fruits' }).click();
  await expect(page.locator('.product-card')).toHaveCount(1);
  await page.getByRole('button', { name: 'Search fruits', exact: true }).click();
  await page.getByLabel('Search the market').fill('kiwi');
  await page.getByRole('button', { name: 'View 1 fruit', exact: true }).click();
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
  await page.getByRole('button', { name: 'Enter demo workspace' }).click();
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
  await page.getByRole('button', { name: 'Enter demo workspace' }).click();
  await page.getByRole('button', { name: 'Inventory', exact: true }).click();
  await page.getByLabel('Edit Royal Gala Apples').click();
  await page.getByLabel('Stock quantity').fill('24');
  await page.getByRole('button', { name: 'Save fruit' }).click();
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
  await page.getByRole('button', { name: 'Enter demo workspace' }).click();
  await page.getByRole('button', { name: 'Inventory', exact: true }).click();
  await expect(page.getByLabel('Edit Sweet Strawberries')).toBeVisible();
  await expect(page.getByLabel('Edit Himsagar Mango')).toHaveCount(0);
  await expect(page.locator('.workspace-tabs')).not.toContainText('Integrations');
});
