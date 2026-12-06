import { defineConfig } from '@playwright/test';
import { resolve } from 'node:path';
import { randomUUID } from 'node:crypto';
// Mutating tests: the test-only Java launcher verifies the ephemeral MySQL owner before any writes.
process.env.ZCOMMERCE_BROWSER_PASSWORD ??= randomUUID();
process.env.ZCOMMERCE_BROWSER_ROOT_PASSWORD ??= randomUUID();
const baseURL = 'http://127.0.0.1:18081';
export default defineConfig({
  testDir: './tests',
  workers: 1,
  timeout: 35000,
  reporter: process.env.GITHUB_ACTIONS ? [['list'], ['github']] : 'list',
  use: {
    baseURL,
    viewport: { width: 1440, height: 940 },
    launchOptions: process.env.CHROME_BIN
      ? {
          executablePath: process.env.CHROME_BIN,
          args: ['--no-sandbox', '--disable-dev-shm-usage', '--disable-gpu', '--no-zygote'],
        }
      : {},
  },
  webServer: {
    command:
      'mvn -q -f backend/pom.xml test-compile spring-boot:test-run -Dspring-boot.run.main-class=com.zeronotzeroit.zcommerce.testing.BrowserFixture',
    env: {
      ZCOMMERCE_UI_DIST: resolve('frontend/dist'),
      ZCOMMERCE_ADMIN_DIST: resolve('admin/dist'),
    },
    url: baseURL + '/fixture-ready.txt',
    timeout: 120000,
    reuseExistingServer: false,
  },
});
