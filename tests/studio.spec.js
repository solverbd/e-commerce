import { test, expect } from '@playwright/test';
import { enterWorkspace } from './fixture-login.js';
import fs from 'node:fs/promises';
import { unzipSync, strFromU8 } from 'fflate';
const btn = (page, name) => page.getByRole('button', { name, exact: true });
const choose = (page, tab) => btn(page, tab).click();
async function manager(page) {
  await page.goto('/admin/');
  await enterWorkspace(page);
  await expect(page.getByRole('heading', { name: 'Market overview.' })).toBeVisible();
}
async function studio(page, tab) {
  await manager(page);
  await choose(page, 'Business studio');
  await choose(page, tab);
}
async function file(page, action) {
  const [d] = await Promise.all([page.waitForEvent('download'), action()]);
  expect(await d.failure()).toBeNull();
  return { bytes: await fs.readFile(await d.path()), name: d.suggestedFilename() };
}

test('settings round-trip changes public shop and theme; combined filters and parcel fee', async ({
  page,
}) => {
  await manager(page);
  await choose(page, 'Site settings');
  const mode = page.getByLabel('Vendor mode');
  await mode.selectOption('Single');
  await page.getByLabel('Single storefront').selectOption('padma');
  await page.getByLabel('Store theme').selectOption('Berry');
  await choose(page, 'Save settings');
  await expect(page.getByRole('status')).toHaveText('Site settings saved');
  await expect(page.locator('html')).not.toHaveAttribute('data-theme', 'Berry');
  await page.goto('/admin/#vendor');
  await expect(
    page.getByRole('heading', { name: 'Shop owner sign-in is unavailable' }),
  ).toBeVisible();
  await expect(page.getByLabel('Workspace password')).toHaveCount(0);
  await page.goto('/#shop');
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'Berry');
  await expect(page.locator('.product-card')).toHaveCount(2);
  await choose(page, 'Filters');
  await page.getByLabel('Maximum price').fill('100');
  await expect(page.locator('.name-link')).toHaveText('Sabri Bananas');
  await choose(page, 'Clear all');
  await choose(page, 'Reviewed');
  await expect(page.locator('.name-link')).toHaveText('Himsagar Mango');
  await choose(page, 'Add Himsagar Mango to cart');
  await page.locator('.cart-nav').click();
  for (let n = 0; n < 3; n++) await choose(page, 'Increase Himsagar Mango quantity');
  await expect(page.locator('.totals .grand')).toContainText('৳800');
  await expect(page.getByRole('dialog')).toContainText('4000 g');
  await choose(page, 'Continue to checkout');
  await expect(page.getByRole('dialog')).toContainText('৳800');
  await choose(page, 'Close dialog');
  await page.goto('/admin/');
  await choose(page, 'Site settings');
  await mode.selectOption('Multi');
  await page.getByLabel('Store theme').selectOption('Orchard');
  await choose(page, 'Save settings');
  await expect(page.getByRole('status')).toHaveText('Site settings saved');
  await page.goto('/#shop');
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'Orchard');
});

test('custom quotation converts to invoice, downloads an actual PDF and records collection', async ({
  page,
}) => {
  await studio(page, 'Trade documents');
  await choose(page, 'New document');
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Bill to').fill('Studio Buyer');
  await dialog.getByRole('combobox', { name: 'Template', exact: true }).selectOption('Classic');
  await dialog.getByRole('combobox', { name: 'Item 1', exact: true }).selectOption('mango');
  await dialog.getByLabel('Quantity', { exact: true }).fill('4');
  await dialog.getByText('Customize appearance & wording').click();
  await dialog.getByLabel('Custom heading').fill('Orchard supply offer');
  await dialog.getByLabel('Footer note').fill('Prepared for Studio Buyer');
  await expect(dialog).toContainText('Total ৳800');
  await choose(dialog, 'Issue quotation');
  await expect(dialog).toContainText('Orchard supply offer');
  await expect(dialog).toContainText('4000 g');
  await choose(dialog, 'Accept & create invoice');
  await expect(dialog).toContainText('Issued');
  const f = await file(page, () => choose(dialog, 'Download PDF'));
  expect(f.name).toMatch(/^INV-.*\.pdf$/);
  expect(f.bytes.subarray(0, 5).toString()).toBe('%PDF-');
  await choose(dialog, 'Record collection');
  await expect(dialog.locator('.status')).toHaveText('Paid');
  const proof = await file(page, () => choose(dialog, 'Download money receipt'));
  expect(proof.name).toMatch(/^MR-JE-.*\.pdf$/);
  expect(proof.bytes.subarray(0, 5).toString()).toBe('%PDF-');
  const memo = await file(page, () => choose(dialog, 'Download sales memo'));
  expect(memo.name).toMatch(/^MEMO-INV-.*\.pdf$/);
});

test('every report has a working PDF and typed Excel export', async ({ page }) => {
  test.setTimeout(150000);
  await studio(page, 'Reports');
  const sel = page.getByRole('combobox', { name: 'Report', exact: true });
  await expect(sel).toBeVisible();
  const ids = await sel.locator('option').evaluateAll((os) => os.map((o) => o.value));
  expect(ids.length).toBeGreaterThanOrEqual(20);
  for (const id of ids) {
    await sel.selectOption(id);
    await choose(page, 'Run report');
    const reportName = await sel.locator('option:checked').innerText();
    await expect(page.locator('.studio-actions h3')).toHaveText(reportName);
    const excel = await file(page, () => choose(page, 'Export Excel'));
    expect(excel.name).toBe(reportName + '.xlsx');
    const xml = strFromU8(unzipSync(excel.bytes)['xl/worksheets/sheet1.xml']);
    expect(xml).toContain('sheetData');
    expect(xml).toContain('autoFilter');
    expect(xml).not.toContain('<f>');
    const pdf = await file(page, () => choose(page, 'Export PDF'));
    expect(pdf.name).toBe(reportName + '.pdf');
    expect(pdf.bytes.subarray(0, 5).toString()).toBe('%PDF-');
  }
});

test('designs 1080×1920 social posters and downloads an encrypted project backup', async ({
  page,
}) => {
  await studio(page, 'Poster designer');
  await page.getByLabel('Poster product').selectOption('kiwi');
  await page.getByLabel('Social format').selectOption('Story');
  await page.getByLabel('Art direction').selectOption('Night market');
  await choose(page, 'Generate copy');
  await expect(page.getByLabel('Campaign draft')).toHaveValue(/সংগ্রহে/);
  const copy = await file(page, () => choose(page, 'Download copy'));
  expect(copy.bytes.toString('utf8')).toContain('৳');
  await page.getByLabel('Campaign line').fill('An orchard original');
  const png = await file(page, () => choose(page, 'Download PNG'));
  expect(png.name).toBe('kiwi-story.png');
  expect(png.bytes.readUInt32BE(16)).toBe(1080);
  expect(png.bytes.readUInt32BE(20)).toBe(1920);
  await choose(page, 'Project backups');
  await page.getByLabel('Backup mode').selectOption('Automatic');
  await page.getByLabel('Successful archives to keep').fill('2');
  await choose(page, 'Save backup plan');
  await expect(page.getByLabel('Backup mode')).toHaveValue('Automatic');
  await choose(page, 'Back up now');
  await expect(page.locator('.scroll-table')).toContainText('Ready');
  const f = await file(page, () => btn(page, 'Download archive').first().click());
  expect(f.name).toMatch(/\.fpop$/);
  expect(f.bytes.subarray(0, 6).toString()).toBe('FPOP2\n');
  await page.getByLabel('Backup mode').selectOption('Manual');
  await choose(page, 'Save backup plan');
});

test('employee attendance, payroll and customer to representative chat on separate sessions', async ({
  page,
  browser,
  baseURL,
}) => {
  test.setTimeout(65000);
  const person = 'Desk ' + Date.now(),
    email = 'desk-' + Date.now() + '@example.test',
    pw = 'sample-private-desk-pass';
  await studio(page, 'Employees');
  await choose(page, 'Add employee');
  const dialog = page.getByRole('dialog');
  for (const [field, v] of [
    ['Name', person],
    ['Email', email],
    ['Job title', 'Representative'],
    ['Department', 'Care'],
    ['Monthly salary (BDT)', '5000'],
  ])
    await dialog.getByLabel(field, { exact: true }).fill(v);
  await dialog.getByLabel('Allow representative desk sign-in').check();
  await dialog.getByLabel('New desk password (required to enable)').fill(pw);
  await choose(dialog, 'Save employee');
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await choose(page, 'Record attendance');
  await dialog
    .getByRole('combobox', { name: 'Employee', exact: true })
    .selectOption({ label: person });
  await choose(dialog, 'Record attendance');
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await choose(page, 'Record payroll');
  await dialog
    .getByRole('combobox', { name: 'Employee', exact: true })
    .selectOption({ label: person });
  await choose(dialog, 'Record salary payment');
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(page.locator('.work-panel').filter({ hasText: 'Payroll register' })).toContainText(
    '5000',
  );
  const ctx = await browser.newContext({ baseURL }),
    customer = await ctx.newPage();
  try {
    await customer.goto('/');
    await choose(customer, 'Open market support');
    await choose(customer, 'Start a chat');
    await choose(customer, 'Delivery');
    await expect(customer.locator('.chat-log')).toContainText('3000 g');
    await choose(customer, 'Request a representative');
    await expect(customer.getByRole('dialog').locator('.status')).toHaveText('Waiting');
    await page.goto('/admin/#desk');
    await page.getByLabel('Employee email').fill(email);
    await page.getByLabel('Desk password', { exact: true }).fill(pw);
    await choose(page, 'Sign in to support');
    const sel = page.getByRole('combobox', { name: 'Conversation', exact: true });
    const id = await customer.evaluate(
      () => JSON.parse(sessionStorage.getItem('zcommerce:conversation')).id,
    );
    await sel.selectOption(id);
    await page.getByLabel('Representative reply').fill('Welcome to the grower desk.');
    await choose(page, 'Reply');
    await expect(customer.locator('.chat-log')).toContainText('Welcome to the grower desk.', {
      timeout: 12000,
    });
    await choose(page, 'Close conversation');
    await expect(customer.getByRole('dialog').locator('.status')).toHaveText('Closed', {
      timeout: 12000,
    });
  } finally {
    await ctx.close();
  }
});

test('double opt-in newsletter and editable campaign draft', async ({ page }) => {
  await page.goto('/');
  await page.getByLabel('Newsletter email').fill('reader-' + Date.now() + '@example.test');
  await page.getByLabel('I agree to receive market letters.').check();
  await choose(page, 'Join the list');
  await page.getByRole('link', { name: 'Open demo confirmation' }).click();
  await choose(page, 'Confirm subscription');
  await expect(page.locator('.support-landing')).toContainText('You’re on the list');
  await studio(page, 'Newsletter');
  await choose(page, 'New campaign');
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Subject line').fill('Weekly orchard news');
  await dialog
    .getByLabel('Letter', { exact: true })
    .fill('Here are the fruits in season this week.');
  await choose(dialog, 'Save campaign');
  const row = page.getByRole('row').filter({ hasText: 'Weekly orchard news' }).first();
  await expect(row).toContainText('Draft');
  await choose(row, 'Edit campaign');
  await dialog.getByLabel('Campaign status').selectOption('Scheduled');
  await choose(dialog, 'Save campaign');
  await expect(row).toContainText(/Scheduled|Queued|Finished/);
});

test('reusable invoice stationery and a balanced manual journal', async ({ page }) => {
  await studio(page, 'Trade documents');
  const name = 'Wholesale ' + Date.now();
  await choose(page, 'Design a template');
  const dlg = page.getByRole('dialog');
  await dlg.getByLabel('Template name').fill(name);
  await dlg.getByLabel('Document heading').fill('Supply invoice');
  await dlg.getByLabel('Print parcel and item weights').uncheck();
  await dlg.getByLabel('Place unit price before quantity').check();
  await choose(dlg, 'Save template');
  await expect(page.getByRole('row').filter({ hasText: name })).toBeVisible();
  await choose(page, 'New document');
  await dlg.getByRole('combobox', { name: 'Document type' }).selectOption('Invoice');
  await dlg
    .getByRole('combobox', { name: 'Template', exact: true })
    .selectOption({ label: 'Custom · ' + name });
  await dlg.getByLabel('Bill to').fill('Local Kitchen');
  await choose(dlg, 'Issue invoice');
  await expect(dlg.locator('.trade-sheet h2')).toHaveText('Supply invoice');
  await expect(dlg.locator('.doc-lines')).not.toContainText('g each');
  await choose(dlg, 'Close dialog');
  await choose(page, 'Accounting');
  await choose(page, 'New journal entry');
  await dlg.getByLabel('Entry memo').fill('Browser opening capital');
  await dlg.getByLabel('Debit', { exact: true }).nth(0).fill('1000');
  await dlg.getByLabel('Credit', { exact: true }).nth(1).fill('1000');
  await choose(dlg, 'Post journal entry');
  await expect(
    page.getByRole('row').filter({ hasText: 'Browser opening capital' }).first(),
  ).toContainText('1000');
});
