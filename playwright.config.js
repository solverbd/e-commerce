import { defineConfig } from '@playwright/test';
import { resolve } from 'node:path';
// Isolated, in-memory fixture only. Never point these tests at a shared store.
const baseURL = 'http://127.0.0.1:18081';
export default defineConfig({
  testDir: './tests',
  workers: 1,
  timeout: 35000,
  reporter: 'list',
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
  webServer:
    process.env.FRUITPOP_USE_TEST_FIXTURE === '1'
      ? undefined
      : {
          command: `mvn -q -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=demo '-Dspring-boot.run.arguments=--server.port=18081 --server.address=127.0.0.1 --spring.datasource.url=jdbc:h2:mem:ui;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=UNIT --spring.web.resources.static-locations=file:${resolve('frontend/dist')}/'`,
          url: baseURL + '/api/v1/store',
          timeout: 120000,
          reuseExistingServer: false,
        },
});
