# লোকালে চালানো: VS Code-এ React, IntelliJ IDEA-তে Spring Boot

লক্ষ্য: ব্রাউজারে `http://127.0.0.1:5173` খুললে দোকান পাবেন; React-এর `/api` অনুরোধ Vite পাঠাবে `127.0.0.1:8080`-এর Spring Boot-এ। দুই IDE **একই checkout** খুলবে। আলাদা frontend `.env`, CORS পরিবর্তন বা JavaScript-এ API key লাগবে না।

| কী করতে চান | কোনটি বেছে নেবেন |
|---|---|
| প্রথমবার দেখে শেখা, UI/API ডিবাগ | নিচের **A: demo**। MySQL, Docker, পাসওয়ার্ড বা provider লাগে না |
| বাস্তব DB/login নিয়ে development | **B: MySQL**। আলাদা লোকাল ডেটাবেস, কোনো live key নয় |
| IDE ছাড়া প্যাকেজ করা অ্যাপ | শেষে **Compose**। একই পোর্টে Vite/IDE ও Compose চালাবেন না |

## ১. টুল ও প্রকল্প

Git, Node.js **22.12+ (22 LTS)** / npm, **JDK 21** (17-ও সমর্থিত), IntelliJ IDEA ও VS Code ইনস্টল করুন। কমান্ড লাইনে Spring চালাতে Maven **3.9+** লাগবে; IntelliJ-তে bundled Maven ব্যবহার করা যায়।

```sh
git clone https://github.com/solverbd/e-commerce.git
cd e-commerce
node -v
npm -v
java -version
mvn -v
```

যে সংস্করণ ইনস্টল করছেন তাতে `frontend/src/CustomerCoupons.jsx` আছে কি দেখুন (এই ফিচারটি merge হওয়ার আগে শুধু পুরোনো `main` নিলে থাকবে না)। প্রথমবার Maven Central ও npm registry থেকে dependencies নামানোর সংযোগ রাখুন। Windows-এ Git/PowerShell terminal ব্যবহার করতে পারেন; নিচের IDE পদ্ধতিতে `export` লাগবে না।

## ২. IntelliJ IDEA: API চালু করুন

1. **File → Open → `e-commerce/backend/pom.xml` → Open as Project**। Maven import শেষ হতে দিন। Project Structure → Project SDK-তে JDK 21, Maven-এর importer/runner-তেও একই JDK দিন।
2. `src/main/java/com/fruitpop/market/MarketApplication.java` খুলুন। `main`-এর পাশে Run বোতাম দিয়ে একটি **Application** configuration বানান (Spring Boot-specific IDE plugin প্রয়োজন নেই)। **Run → Edit Configurations**-এ main class `com.fruitpop.market.MarketApplication`, classpath `market` module, working directory `e-commerce/backend` দিন। **Store as project file** বন্ধ রাখুন।
3. Environment variables-এর editor-এ নিচের A **অথবা** B দিন। `.env.example` হল Compose-এর নমুনা; IDEA/Java নিজে repository-র `.env` পড়ে না। `application.properties` বা `VITE_*`-এ গোপন তথ্য লিখবেন না।

### A. দ্রুত, নিরাপদ demo

| Name | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `demo` |
| `SERVER_ADDRESS` | `127.0.0.1` |
| `PORT` | `8080` |

**Run** (breakpoint-এর জন্য **Debug**)। `http://127.0.0.1:8080/api/store` খুলে `"demo":true`, `products` ও `areas` দেখুন। এখানে H2 ফাইল working directory-র `.data/`-তে থাকে; restart-এ অর্ডার মুছে যায় না। **Passwordless demo** শুধু নিজের কম্পিউটার/বিচ্ছিন্ন QA-তে, জনসাধারণের VPS-এ নয়।

### B. MySQL-এ আসল login, লোকাল data

লোকাল MySQL 8.x চালু করুন। অ্যাডমিন হিসেবে `mysql -u root -p` (পাসওয়ার্ড prompt-এ) বা MySQL Workbench খুলুন। **একবার** খালি dev schema ও শুধুমাত্র তার user তৈরি করুন:

```sql
CREATE DATABASE fruitpop_dev CHARACTER SET utf8mb4;
CREATE USER 'fruitpop_dev'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT ALL PRIVILEGES ON fruitpop_dev.* TO 'fruitpop_dev'@'localhost';
```

MySQL যে generated password দেখায় সেটি নিজের password manager-এ রাখুন। IDEA-তে **দ্বিতীয়** run configuration তৈরি করে `SPRING_PROFILES_ACTIVE=demo` **সরান**, A-র server address/port রাখুন, এগুলি যোগ করুন:

| Name | Value |
|---|---|
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/fruitpop_dev?connectionTimeZone=UTC&characterEncoding=UTF-8` |
| `DB_USER` / `DB_PASSWORD` | `fruitpop_dev` / আগের ধাপের dev DB password (আলাদা দুই variable) |
| `ADMIN_PASSWORD` | নতুন আলাদা random password, অন্তত ১২ অক্ষর; DB root password নয় |
| `ENABLE_LIVE_INTEGRATIONS` / `ENABLE_LIVE_MAIL` | দুটোই `false`; AI variables খালি |
| `BACKUP_KEY` (backup পরীক্ষা করলে) | `openssl rand -base64 32` দিয়ে স্থানীয়ভাবে তৈরি; `.fpop` থেকে আলাদা রাখুন |

একই পোর্টের demo process বন্ধ করে **Run**। প্রথমবার schema তৈরি হবে ও নমুনা catalog বসবে। `/api/store`-এ `"demo":false`; DB বন্ধ থাকলে Java **ব্যর্থ হবে**, H2-তে চলে যাবে না। MySQL port ইন্টারনেটে খুলবেন না। IDE-র বদলে একই environment নিয়ে repo root-এ `mvn -f backend/pom.xml spring-boot:run` চালানো যায়।

## ৩. VS Code: storefront ও hot reload

**File → Open Folder → `e-commerce`** (শুধু `frontend` নয়; `package.json` root-এ)। **Terminal → New Terminal**:

```sh
npm ci
npm run dev -- --host 127.0.0.1
```

Terminal-এ দেখানো ঠিকানা খুলুন (ডিফল্ট `http://127.0.0.1:5173`)। `frontend/src/`-তে JSX/CSS save করলে browser আপডেট হয়। Java পরিবর্তনের পর IDEA-তে rerun করুন। `8080/api/store` কাজ করে অথচ `8080/`-এ UI না থাকা split-IDE পদ্ধতিতে স্বাভাবিক। Backup-এর **project sources** ও production frontend বানাতে root থেকে `npm run build` দিন। `frontend/dist/` এবং `backend/target/backup-resources/backup/project.zip` তৈরি হবে; এগুলো commit নয়।

**প্রথম যাচাই:** একটি ফল Cart → Checkout → COD দিন। রসিদের `FP-…` নিন → Track order খুলুন। Store manager → demo login বা B-র `ADMIN_PASSWORD` → Customers-এ নম্বরটি পাবেন। এবার [কুপন ইস্যু ও ব্যবহার](user-guide.bn.md) পরীক্ষা করতে পারেন। বন্ধ করতে Vite terminal-এ `Ctrl+C`, IDEA-তে Stop।

## বিকল্প: লোকাল Compose, একটি URL

Docker Engine/Desktop + Compose v2 চালু থাকলে repo root-এ `.env.example` কপি করে `.env` করুন (PowerShell: `Copy-Item .env.example .env`)। তিনটি **আলাদা** `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD`, `ADMIN_PASSWORD` দিন। `STORE_BIND=127.0.0.1`, `STORE_PORT=8080`, live flags বন্ধ রাখুন।

```sh
docker compose config --quiet
docker compose up -d --build
docker compose ps
docker compose logs --tail=50 market
```

`http://127.0.0.1:8080`-এ UI ও API দুটোই; Vite/IDE server নয়। MySQL Compose-এর ভেতরে `db:3306`, host থেকে প্রকাশিত নয়। `docker compose stop` / `docker compose start`-এ data থাকে। **`down -v` volume মুছে দেয়**। IDE-র DB হিসেবে container-এর internal hostname `db` দেবেন না।

## সমস্যা হলে

| লক্ষণ | কী দেখবেন |
|---|---|
| `npm` package.json খুঁজছে না / Vite engine warning | repo root থেকে চালান; `node -v`, `npm ci` |
| Java release/import error | JRE নয় JDK, Project SDK ও Maven JDK মিলিয়ে **Reload All Maven Projects** |
| `Port already in use`, Vite proxy `ECONNREFUSED` | অন্য Compose/IDE process বন্ধ করুন। প্রথমে `8080/api/store` সরাসরি খুলুন। API port বদলালে `frontend/vite.config.js`-এর **server-side** proxy target-ও মিলিয়ে নিন |
| Access denied / Unknown database | DB/schema/user-grant ও কোন run configuration চলছে যাচাই করুন; অপ্রয়োজনে MySQL port বা root login প্রকাশ করবেন না |
| Login-এ demo দেখাচ্ছে / password চায় | `/api/store`-এর `demo` দেখুন। বাস্তব ডেটায় demo profile বসিয়ে login এড়িয়ে যাবেন না |
| Backup-এ source বা key error | `npm run build`, working directory, writable `BACKUP_DIR`, non-demo-তে ৩২-byte key যাচাই করুন |

**টেস্ট:** `mvn -f backend/pom.xml test` (কোনো `MYSQL_TEST_*` না থাকলে in-memory H2)। real MySQL test কেবল আলাদা, ফেলে দেওয়া যাবে এমন **`fruitpop_test`** DB-তে: suite তার সব fixture table **খালি করে**। Browser: `npx playwright install chromium` (Linux-এ প্রয়োজনে `--with-deps`) → `npm run test:e2e`; আলাদা server `18081`। বিস্তারিত [verification](verification.md)।
