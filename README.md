# FruitPop Market

বাংলাদেশের ফলের জন্য **React + Java Spring Boot + MySQL** সিঙ্গেল ও মাল্টি-ভেন্ডর ই-কমার্স অ্যাপ। ৪টি নমুনা দোকান, ১০ ধরনের ফল, স্থানীয় ছবি, টাকায় দাম এবং ঢাকা শহরের ডেলিভারি এলাকা দিয়ে শুরু হয়। একই অ্যাপ স্টোরফ্রন্ট এবং ম্যানেজমেন্ট ওয়ার্কস্পেস পরিবেশন করে।

## নির্দেশিকা: কোথা থেকে শুরু করবেন

| আপনার কাজ | বাংলা গাইড |
|---|---|
| নিজের কম্পিউটারে development | [VS Code-এ React, IntelliJ IDEA-তে Spring Boot: demo ও MySQL](docs/setup-local.bn.md) |
| VPS-এ install, চালানো, backup ও upgrade | [Docker Compose + Nginx + HTTPS](docs/setup-vps.bn.md) |
| দোকান ব্যবহার ও নির্দিষ্ট গ্রাহককে ছাড় দেওয়া | [ক্রেতা, ম্যানেজার, ভেন্ডর ও প্রতিনিধির ব্যবহারবিধি](docs/user-guide.bn.md) |
| নিজের credentials দিয়ে provider যাচাই | [Staging acceptance: পদ্ধতি, evidence ও বর্তমান blockers](docs/staging.bn.md) |

**Customer coupons:** Store manager → Customers → গ্রাহকের সারির টিকিট চিহ্ন। নির্দিষ্ট টাকা বা শতাংশ, ন্যূনতম কেনাকাটা, সর্বোচ্চ ছাড়, মেয়াদ ও ব্যবহারসীমা দিন। গ্রাহক একই delivery mobile ও private code দিয়ে checkout-এ Apply করবেন। ছাড় দোকান বহন করে; invoice, collection ও হিসাব net অঙ্কে মেলে।

## ব্যবহার করে দেখুন

- **Shop** — ক্যাটাগরি, সার্চ, দাম অনুযায়ী সাজানো, পণ্যের বিবরণ, পছন্দের তালিকা ও কার্ট। এক অর্ডারেই একাধিক দোকানের পণ্য নেওয়া যায়।
- **Our growers** — বিক্রেতার প্রোফাইল ও নিজস্ব ক্যাটালগ।
- **Checkout → Track order** — ক্যাশ অন ডেলিভারি বা সক্রিয় অনলাইন গেটওয়ে। রসিদের অর্ডার নম্বর ও মোবাইল নম্বর দিয়ে স্ট্যাটাস দেখুন। একই ডিভাইসে সাম্প্রতিক রসিদও থাকে।
- **Store manager** — উপরের বারে। অর্ডার, গ্রাহকের প্রোফাইল, স্টক, পণ্যের দাম, দোকান, পেমেন্ট ও কুরিয়ার, সাইট সেটিংস এবং সার্ভিস হেলথ এখান থেকে পরিচালনা করুন।
- **Vendor portal** — ফুটারে। বিক্রেতা কেবল নিজের পণ্য, দোকান ও অর্ডারের নিজস্ব অংশ দেখতে ও প্যাক করতে পারেন। ম্যানেজার দোকান সম্পাদনার সময় বিক্রেতার পাসওয়ার্ড সেট করেন।

**ডেমোতে বাস্তব টাকা কাটা বা পার্সেল বুক হয় না।** প্রদর্শনীর ওয়ার্কস্পেসে `Enter demo workspace` চাপলেই ঢোকা যায়। নমুনা ঠিকানা/নম্বর ব্যবহার করুন। এই মোডে বাস্তব গ্রাহকের তথ্য রাখবেন না।

## নতুন স্টুডিও কোথায় পাবেন

| প্রয়োজন | মেনু |
| --- | --- |
| দোকানের মডেল বদল, থিম/রং, ওজনভিত্তিক চার্জ, ইনভয়েস ডিফল্ট | Store manager → Site settings |
| হিসাব, জার্নাল, ভেন্ডর পাওনা, কোটেশন ও ইনভয়েস | Business studio → Accounting / Trade documents |
| কর্মী, হাজিরা, বেতন ও সাপোর্ট প্রতিনিধি | Business studio → Employees / Support inbox |
| পোস্টার (PNG), নিউজলেটার, রিভিউ, সব রিপোর্টের PDF ও Excel | Business studio → Poster designer / Newsletter / Review moderation / Reports |
| ম্যানুয়াল ও অটোমেটিক ব্যাকআপ, রিটেনশন, আর্কাইভ | Business studio → Project backups |
| Featured / Trending / Reviewed, উন্নত ফিল্টার, লাইভ প্রতিনিধির অনুরোধ | Fruit market → The fruit stand / Market help |

একই স্টোরে Single ↔ Multi বদলালে পুরোনো অর্ডার, দোকান বা হিসাব মুছে যায় না। **[স্টুডিও ও ব্যাকআপ গাইড](docs/studio.md)**-এ ওজনের সূত্র, হিসাবের পোস্টিং, কাস্টম টেমপ্লেট, রিস্টোর ও CI/CD কনফিগারেশন দেওয়া আছে। **[SQA রেকর্ড](docs/verification.md)**-এ যাচাই করা কাজ ও সীমাবদ্ধতা আলাদা করা আছে।

## MySQL দিয়ে চালানো (Docker Compose)

Docker Engine এবং Compose v2 প্রয়োজন।

```bash
cp .env.example .env
# Set separate random MYSQL_ROOT_PASSWORD, DB_PASSWORD and ADMIN_PASSWORD in .env.
# ADMIN_PASSWORD must be at least 12 characters.
docker compose up --build -d
```

Open **http://localhost:8080**. This starts MySQL 8.4 on the private Compose network and builds the React frontend into the Spring Boot JAR. The database is not published. Data is retained in the `market-data` volume across restarts. The first successful startup creates the schema and seeds the catalog once; later restarts do not overwrite shop changes.

The default profile always uses MySQL and requires the manager password. Payment, courier and webhook connections start **disabled** on a fresh non-demo database. COD checkout works without third-party credentials. Set a real support email in **Site settings**, rotate secrets, and put a TLS reverse proxy in front of the app before accepting real customers. Do not share a production database with demo or test instances.

## Local development

Requirements: Node 22, JDK 17 or 21, Maven 3.9+, and (for the default profile) MySQL 8.x.

```bash
# Terminal 1: start the API. Create the MySQL database/user first.
export DB_URL='jdbc:mysql://127.0.0.1:3306/fruitpop?connectionTimeZone=UTC'
export DB_USER=fruitpop
# Export DB_PASSWORD and ADMIN_PASSWORD from a local secret store.
mvn -f backend/pom.xml spring-boot:run

# Terminal 2: React with hot reload; /api is proxied to Spring Boot.
npm ci
npm run dev
```

Visit the Vite URL (default port 5173). All browser requests use relative URLs; no browser-to-localhost API URLs, remote image hosts or externally hosted fonts are required.

**Self-contained development demo:** `./scripts/demo.sh` builds the UI and runs Spring Boot at port 8080. This explicit `demo` profile uses a file-backed H2 database by default; to use a dedicated **MySQL** demo database instead, set `DEMO_DB_URL`, `DEMO_DB_USER`, `DEMO_DB_PASSWORD`. H2 is optional and is never a silent fallback when MySQL is unavailable. Live provider calls are blocked in the demo profile regardless of environment credentials.

## Included catalog

| Vendor | Location | Fruits |
| --- | --- | --- |
| Padma Orchards | Rajshahi | Himsagar Mango, Sabri Bananas |
| Berry Fields | Gazipur | Sweet Strawberries, Plump Blueberries |
| Green Valley Farm | Sylhet | Malta Oranges, Honey Pineapple |
| Hilltop Harvest | Rangamati | Green Kiwi, Royal Gala Apples, Pink Dragon Fruit, Ruby Pomegranate |

The seed is in `backend/src/main/resources/seed.json`. All shop identities are illustrative. The generated fruit photographs are optimized local WebP assets.

## Order and operations workflow

1. Checkout validates quantities, active listings and vendors, and computes BDT prices/delivery **on the server**. Transactions lock product rows in a consistent order. An idempotency key prevents a repeated checkout from deducting stock twice. Order lines snapshot price, vendor, pack size and shipping weight.
2. COD orders start as **Placed**. Online orders reserve stock as **Awaiting payment**. Simulated payments never request card data; abandoned demo reservations expire after 30 minutes.
3. In **Orders**, confirm, pack, book a courier, then mark delivery/collection. If **Site settings → Automatic delivery booking** is enabled, a background worker books the preferred enabled courier after confirmation (checks every 20 seconds). A single booking reservation prevents duplicate consignments. The courier reference is available on the customer tracking page.
4. Cancelling an eligible order releases its stock exactly once. Booked shipments cannot be silently cancelled. A live paid order requires external refund reconciliation; the app does **not** invent a completed refund. Delivery completion is confirmed by staff, not inferred from creating a consignment.
5. **Store health** reports measured database query latency, engine, uptime and visit counts. Maintenance mode keeps browsing/tracking available while blocking new checkouts and automatic dispatch. Order/customer search and pagination are server-side. Images are lazy-loaded, static assets are cached and compressed, and the workspace bundle loads on demand.

See **[integration setup & API reference](docs/integrations.md)** for SSLCommerz, Steadfast, RedX, Pathao and signed CRM/analytics webhooks. A successful configuration check is not a live provider acceptance test. Verify your merchant account, area mappings, pricing and callback delivery in staging before going live.

## Verification

```bash
# Integration suite on an isolated in-memory H2 database
mvn -f backend/pom.xml test

# Same suite against MySQL: use ONLY a disposable database named fruitpop_test.
export MYSQL_TEST_URL='jdbc:mysql://127.0.0.1:3306/fruitpop_test?connectionTimeZone=UTC'
export MYSQL_TEST_USER=fruitpop
# Set MYSQL_TEST_PASSWORD locally. The tests replace fixtures in fruitpop_test.
mvn -f backend/pom.xml test

# Real browser journeys. Starts a separate in-memory test server on port 18081.
npm ci
npx playwright install --with-deps chromium
npm run test:e2e
```

Tests cover totals, atomic reservations, last-unit concurrency, retries, cancellation, vendor isolation, demo payment authorization, all three automatic courier adapters, maintenance, search, editing profiles/listings and tracking. Browser tests cover desktop browsing and a mobile multi-vendor purchase through fulfillment. CI runs the API suite on both H2 and MySQL, and the storefront and business-studio browser journeys on an isolated fixture. The release workflow publishes only a verified main build.

## Repository layout

- `frontend/` — React storefront, checkout, tracking and staff workspaces; bundled fonts and local fruit imagery.
- `backend/` — Spring Boot 3.5, JDBC, relational schema, seed, fulfillment worker and provider adapters.
- `tests/` — Playwright end-to-end journeys.
- `Dockerfile`, `compose.yaml`, `.env.example` — single-origin deployment and secret configuration.

Staff bearer sessions are short-lived (8 hours), server-side and invalidated on restart; vendor passwords are salted PBKDF2 hashes. Customer tracking uses the order number plus mobile or an unguessable receipt token. Cart/favorites and receipt tokens are kept on the customer's device, not used as an authoritative order database. This deployment is intended for a single application instance. For a larger rollout, add managed backups, external monitoring and shared staff sessions, and agree provider-specific refund and customer-data retention policies.
