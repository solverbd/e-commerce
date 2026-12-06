// Test worker secret only; neither the production bundle nor the store environment imports this.
export async function enterWorkspace(page) {
  await page.getByLabel('Workspace password').fill(process.env.ZCOMMERCE_BROWSER_PASSWORD);
  const username = page.getByLabel('Username', { exact: true });
  if (await username.count()) await username.fill('manager');
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
}
