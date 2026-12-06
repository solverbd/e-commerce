import { test, expect } from '@playwright/test';

// Test the actual packaged entry documents, not a renamed tab on the shopper page.
test('the admin entry opens without a catalog and does not use a shopper session as staff access', async ({
  page,
}) => {
  const apiCalls = [];
  await page.route(
    (u) => u.pathname.startsWith('/api/'),
    (route) => {
      apiCalls.push(new URL(route.request().url()).pathname);
      return route.abort();
    },
  );
  await page.addInitScript(() => {
    sessionStorage.setItem('zcommerce:buyer-session', JSON.stringify({ token: 'fixture-buyer' }));
    localStorage.setItem('zcommerce:cart', '{"mango":2}');
  });
  await page.goto('/admin');
  await expect(page).toHaveURL(/\/admin\/$/);
  await expect(page).toHaveTitle('Administration · Z Commerce');
  await expect(page.getByRole('heading', { name: 'Admin sign in' })).toBeVisible();
  await expect(page.getByLabel('Username', { exact: true })).toBeEditable();
  await expect(page.locator('script[type="module"]')).toHaveAttribute('src', /^\/admin\/assets\//);
  await expect(
    page.locator('.cart-nav, .department-band, .main-nav, .chat-launch, footer'),
  ).toHaveCount(0);
  expect(apiCalls).toEqual([]); // no /store, no visit and no use of the buyer token to open the workspace
  expect(
    await page.evaluate(() => [
      sessionStorage.getItem('zcommerce:staff-session'),
      localStorage.getItem('zcommerce:cart'),
    ]),
  ).toEqual([null, '{"mango":2}']);
});

test('the marketplace does not expose a staff login, including through old hash bookmarks', async ({
  page,
}) => {
  // A staff session in the bundled, same-origin installation must not be sent by the market.
  await page.addInitScript(() =>
    sessionStorage.setItem('zcommerce:staff-session', '{"token":"fixture-staff"}'),
  );
  const storeRequests = [];
  await page.route(
    (u) => u.pathname === '/api/v1/store',
    (route) => {
      storeRequests.push(route.request().headers().authorization ?? null);
      return route.fulfill({
        json: {
          statusCode: 200,
          content: { products: [], vendors: [], areas: [], settings: { vendorMode: 'Multi' } },
        },
      });
    },
  );
  await page.route(
    (u) => u.pathname === '/api/v1/visits',
    (route) => route.fulfill({ status: 204 }),
  );
  const privateCalls = [];
  page.on('request', (req) => {
    if (
      /^\/api\/(?:v1\/)?(?:auth|staff|access|desk|product)(?:\/|$)/.test(
        new URL(req.url()).pathname,
      )
    )
      privateCalls.push(req.method());
  });
  await page.goto('/');
  await expect(page.getByRole('link', { name: 'Customer account' })).toBeVisible();
  await expect(page.locator('a[href*="/admin"], a[href="#manage"], .manager-shortcut')).toHaveCount(
    0,
  );
  await expect(
    page.getByRole('button', { name: /^(Store manager|Vendor portal|Representative desk)$/ }),
  ).toHaveCount(0);
  for (const hash of ['manage', 'vendor-portal', 'desk']) {
    await page.goto('/#' + hash);
    await expect(page.getByRole('heading', { name: 'Page not found' })).toBeVisible();
    await expect(page.getByLabel('Workspace password')).toHaveCount(0);
    await expect(page.getByLabel('Desk password')).toHaveCount(0);
  }
  expect(storeRequests.length).toBeGreaterThan(0);
  expect(storeRequests.every((auth) => auth === null)).toBe(true);
  expect(privateCalls).toEqual([]);
});
