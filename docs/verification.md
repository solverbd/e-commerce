# Verification and acceptance

See the executable assertions in `MarketIntegrationTest.java`, `tests/market.spec.js` and `tests/studio.spec.js`. All destructive fixture resets are restricted to an in-memory test database or exactly `fruitpop_test`. Real customer databases and production secrets must not be used for SQA.

| Scope | What is asserted |
| --- | --- |
| Shopping / fulfillment regression | Seed of ten fruits; server pricing, idempotency, concurrent last-unit stock, transaction rollback, real role isolation, order/customer search, payment authorization, demo booking for Steadfast, RedX and Pathao, maintenance, mobile order tracking. |
| Market model & data upgrade | Single and multi round trip; reject nonprimary checkout / invalid primary; earlier mixed orders deliver with original commission; new single sales retain cost terms. Additive seeding preserves pre-upgrade products and order history. |
| Accounting | Journal equality and rejection of imbalances; source replay, reversal, closed periods, advances/refund, COD, COGS, commission, payables, overpayment prevention, collections and payroll. |
| Trade & weight | Six requested units, canonical and configurable gram weights, exact boundary/started-step/free fees, snapshot vs subsequent catalog edits, quote conversion, custom lines, template version independence and delivered-order invoices. |
| Market, staff, communications | Published review averages, pending/hide/publish, delivered-only trends, stock alert thresholds, employee attendance/payroll, agent permission revocation, private two-party handoff, double opt-in/unsubscribe and idempotent simulated campaigns. |
| Browser files | Download actual quotation/invoice PDF, both PDF and zipped SpreadsheetML from every report type, PNG story dimensions, encrypted backup magic. Distinct customer and staff browser sessions. |
| Backup | Manual and automatic, retention, permission checks, SHA-256, GCM decryption and payload structure. Restore only to a separate, initially empty staging schema. |

## Reproduce

1. Use Node 22, JDK 17/21, Maven 3.9+, and an isolated MySQL 8.x test schema. `npm ci && npm run build`.
2. Run `mvn -f backend/pom.xml test` without `MYSQL_TEST_*` for H2, then with `MYSQL_TEST_URL`, `MYSQL_TEST_USER`, `MYSQL_TEST_PASSWORD` for the disposable `fruitpop_test` schema. Java-only tests have a temporary source bundle fallback; CI and release builds test the bundled project.
3. `npm run test:e2e` uses a separate Spring/H2 server at port 18081. Install Chromium via Playwright or set `CHROME_BIN` to a compatible installed Chrome. The external-fixture flag is for an isolated server only.
4. Run a backup/restore drill as described in [the operations guide](studio.md). Compare all table counts and financial totals. Perform merchant staging and deployment smoke tests in the target operator environment before going live.

## Local acceptance run — 2026-11-18 UTC

- Production React build from `npm ci` passed. The backend was compiled for Java 17 with ECJ and run on Java 21 / Spring Boot 3.5.16. The sandbox did not have Maven or a Docker daemon; this was a compiled application test, not a claim that the Docker image was built here.
- **25/25 HTTP/integration tests on real MySQL 8.0.29** and **25/25 on H2 2.3.232** passed. These include the additive v1 upgrade, sale-term freeze across a mode switch, period locks, template persistence and all six named units.
- **10/10 Playwright journeys** passed with Chromium 141 on an isolated application fixture. The reports journey downloaded **both formats for all 25 manager report types**. An independent `openpyxl` read of the trial balance found 14 accounts and matching numeric debits/credits; `pypdf` opened the PDF. Storefront widths 320, 390, 768, 1024 and 1440 px were checked for horizontal overflow.
- **Real recovery drill:** encrypted a MySQL test snapshot, authenticated/decrypted it, recovered the bundled project sources and restored into a separate, initially empty MySQL staging schema. All **30 table counts** matched the manifest. Restored debits and credits both totalled **৳1,221.10**; Bengali invoice text survived; maintenance and the outbound-job safeguards were active. This verifies recovery under test, not that an off-site production copy exists.
- Compose and both workflows validated against their public configuration schemas. The deployment smoke test exercised readiness and rollback with stubs, not production credentials. The demo on port 8080 served the real MySQL catalog (10 fruits, 4 shops); no live provider mode was enabled.
- `npm audit --omit=dev` reported **0 production dependency findings**. Full npm audit still flags the dev-only Vite/picomatch dependency chain (4 high entries for one upstream glob advisory). The production container serves static assets, not Vite; keep build patterns trusted, do not expose the dev server in production, and reassess when a compatible upstream fix is available.

**Not asserted:** a hosted GitHub Actions run, GHCR publication, live deployment/rollback, external AI model availability, mailbox delivery, or acceptance by a bank/payment/courier/CRM provider. These require the operator's connected services / staging credentials. Load/capacity testing, production monitoring and an accounting/tax review remain deployment-specific.
