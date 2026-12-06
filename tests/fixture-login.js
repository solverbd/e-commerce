// Test worker secret only; neither the production bundle nor the store environment imports this.
export async function enterWorkspace(page) {
  await page.getByLabel('Workspace password').fill(process.env.ZCOMMERCE_BROWSER_PASSWORD);
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
}
