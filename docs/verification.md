# ৬ · নিজের MySQL-এ সফটওয়্যারের পরীক্ষা ও আগের ফল

**আপনি মাসজুড়ে দোকান ব্যবহার করতে চাইলে [দিনপঞ্জি](local-month.bn.md) অনুসরণ করলেই হবে।** এই পাতার *স্বয়ংক্রিয় পরীক্ষা* হল প্রোগ্রাম নিজে দ্রুত অনেক অর্ডার বানিয়ে ভুল ধরবে। সে প্রতি পরীক্ষার আগে নিজের খাতার সারি **মুছে ফেলে**। তাই এটিকে আপনার মাসের অর্ডার দেওয়া বা মাসখানেক দোকান চালানোর বিকল্প ভাববেন না।

| পরীক্ষা | কোথায় চলে | কোন প্রশ্নের উত্তর দেয় |
|---|---|---|
| ম্যানুয়াল লোকাল মাস | স্বাভাবিক প্রোফাইল; নিজের স্থায়ী `fruitpop_month` (Compose বিকল্পে `fruitpop`) | আমি ও আমার কর্মীরা কাজটি করতে পারছি? কালও আমার রসিদ আছে? |
| Java-র API/লেনদেন স্যুট | **শুধু ফেলে দেওয়ার `fruitpop_test`**, নিচের পৃথক MySQL user | একই সময়ে দুই অর্ডার এলে শেষ পণ্য/শেষ ছাড় একবারই কাটে? ভুল ভূমিকা আটকে যায়? |
| ব্রাউজারের Playwright স্যুট | `127.0.0.1:18081`-এ নিজের অস্থায়ী **in-memory** সার্ভার; মাসের DB বা উপরোক্ত MySQL নয় | ক্রেতার ক্লিক থেকে receipt, manager-এর report/file—পর্দা দিয়ে কাজ করে? |
| বাইরের provider acceptance | [নিজের আলাদা স্টেজিং](staging.bn.md) | পেমেন্ট প্রতিষ্ঠানের, কুরিয়ারের বা inbox-এর প্রকৃত প্রমাণ মিলেছে? |

## ১. কোন পরিবেশে চালাবেন

শুরু করার ছোট পথ: **Java স্যুট + সত্যিকারের MySQL**। JDK ১৭/২১ (প্রস্তাব ২১), Maven 3.9.x এবং MySQL 8.x লাগবে। প্রকল্পের মূল ফোল্ডারে `java -version`, `mvn -v`, `mysql --version` মিলান। [সেটআপে](setup-local.bn.md) React-র build তৈরি থাকলে বাস্তব source bundle-ও পরীক্ষা হয়; শুধু Java চালালে পরীক্ষাটি নিজের অস্থায়ী ছোট source bundle তৈরি করতে পারে। অ্যাপের মাসিক IntelliJ configuration, `.env` ও `BACKUP_KEY` স্পর্শ করবেন না। নতুন private terminal নিন; কোনো live credential সেখানে আনবেন না।

**Windows ব্যবহারকারী:** দৈনন্দিন MySQL/IDE দোকান Windows-এই রাখুন। পূর্ণ টেস্ট স্যুটের ক্ষণস্থায়ী backup-key ফাইল POSIX permission ব্যবহার করে এবং ব্রাউজার fixture-এর command Linux/macOS shell-এর মতো লেখা। তাই স্বয়ংক্রিয় স্যুটের সহজ সমর্থিত পথ Linux (Windows-এ WSL 2 Ubuntu বা আলাদা Linux VM), native PowerShell-এ চালিয়ে অর্ধেক pass গোনা নয়।

- WSL না থাকলে Windows-এর প্রশাসক PowerShell-এ `wsl --install -d Ubuntu-24.04`; প্রযোজ্য হলে PC restart, Ubuntu খুলে স্থানীয় Linux user/password স্থাপন করুন। `wsl -l -v`-তে সংস্করণ `2` মিলান। প্রতিষ্ঠানের PC হলে আগে অনুমতি নিন। এই পরের কমান্ডগুলি **Ubuntu terminal**-এ, Windows PowerShell-এ নয়।
- পরিষ্কার Ubuntu-তে `sudo apt update`, তারপর `sudo apt install git openjdk-21-jdk mysql-server mysql-client`। **Windows-এর মাসের সার্ভারে পরীক্ষা নয়**: WSL/VM-র নিজস্ব MySQL-এ নিজের `[mysqld]`-এ **`port=3307`**, `bind-address=127.0.0.1` রাখুন (WSL-র `/etc/mysql/mysql.conf.d/mysqld.cnf` সম্পাদনা করুন, Windows-এর `my.ini` নয়)। `sudo systemctl restart mysql` বা systemd না থাকলে `sudo service mysql restart`। `sudo mysql -e 'SELECT @@port, @@version;'`-এ `3307` চাই।
- Ubuntu-র package-এ Maven পুরোনো হলে Apache Maven-এর অফিসিয়াল **3.9.x binary tar.gz** নামিয়ে নিজের `~/tools`-এ Extract করুন। `export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` (ARM হলে আসল JDK path দিন), `export PATH="$HOME/tools/apache-maven-3.9.X/bin:$PATH"`-এ `X`-সহ ফোল্ডারের নাম **আসল নাম দিয়ে** বদলে `mvn -v` দেখুন। WSL-র **Linux home**-এ repo-র পরীক্ষিত সংস্করণের একটি কপি রাখুন (যেমন `~/Projects/e-commerce`, `/mnt/c` নয়)। ব্রাউজার স্যুটও চাইলে Linux-এর ভিতরেই Node 22.12+ বসান।
- ইতিমধ্যে Linux/macOS-এ স্থানীয় MySQL থাকলে WSL/দ্বিতীয় সার্ভার বসাতে হবে না। **একই server-এর আলাদা DB ও আলাদা user** যথেষ্ট। নিচে সাধারণ local port `3306`; WSL উদাহরণে যেখানে `3306` আছে সেখানে **`3307`** দিন। কোনটি ব্যবহার করছেন আগে লিখে নিন।

## ২. একবার কেবল স্বয়ংক্রিয় পরীক্ষার ডেটাবেস বানান

প্রশাসক হয়ে নির্বাচিত **লোকাল** MySQL-এ ঢুকুন (`sudo mysql` অথবা `mysql -h 127.0.0.1 -P 3306 -u root -p`)। আগে যাচাই:

```sql
SELECT @@port, @@version;
SHOW DATABASES LIKE 'fruitpop_test';
```

আগে থেকেই `fruitpop_test` থাকলে **খালি ধরে নেবেন না**। সেটি যে পুরোপুরি ফেলে দেওয়ার নিজের test fixture নিশ্চিত না হলে এই server-এ চালাবেন না; নতুন বিচ্ছিন্ন server নিন। `SELECT @@global.partial_revokes;` দেখুন: সাধারণত `0` এবং নিচের `GRANT` হুবহু চলবে; `1` হলে শুধু `GRANT`-এ `\_`-এর বদলে `_` নিন। এইভাবে `_` অন্য নাম মেলানোর চিহ্ন হয় না। নতুন হলে:

```sql
CREATE DATABASE fruitpop_test CHARACTER SET utf8mb4;
CREATE USER 'fruitpop_qa'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES ON `fruitpop\_test`.* TO 'fruitpop_qa'@'127.0.0.1';
SHOW GRANTS FOR 'fruitpop_qa'@'127.0.0.1';
```

দ্বিতীয় লাইন দেওয়া পাসওয়ার্ডটি **শুধু QA-র**। ফলাফলে `fruitpop_test` ছাড়া অন্য দোকানের privilege বা `ALL ... ON *.*` যেন না থাকে (শুধু `USAGE ON *.*` কোনো টেবিল পড়া বা লেখার অধিকার দেয় না)। root নয়, মাসের `fruitpop_app` নয়। `exit`।

```sh
mysql -h 127.0.0.1 -P 3306 -u fruitpop_qa -p fruitpop_test
```

```sql
SELECT DATABASE(), CURRENT_USER(), @@port;
SHOW TABLES;
```

`fruitpop_test`, `fruitpop_qa@127.0.0.1`, সঠিক port ও প্রথমবার খালি টেবিল দেখলে `exit`। মাসের `fruitpop_month`/`fruitpop` বা পুনরুদ্ধারের `fruitpop_restore_…` দেখলে পরীক্ষা **না চালিয়ে** সংযোগ ঠিক করুন।

## ৩. ঐ user দিয়ে স্যুট চালান

প্রকল্পের মূলে (যেখানে `backend/pom.xml` আছে) **Bash** খুলুন; macOS-র default shell আলাদা হলেও `bash` লিখে Enter দেওয়া যায়। নিচের নির্দেশ একই session-এ একটি করে দিন। `export` মানে এই shell থেকে চালানো প্রোগ্রামকে একটি মান জানানো, চিরস্থায়ী সেটিং নয়। `read -s`-এ টাইপ দেখা যাবে না। `set -x` বা environment dump করবেন না।

```bash
# সাধারণ স্থানীয় server-এর জন্য 3306; WSL উদাহরণে নিচের URL-এ port-টি 3307 করুন।
export MYSQL_TEST_URL='jdbc:mysql://127.0.0.1:3306/fruitpop_test?connectionTimeZone=UTC&characterEncoding=UTF-8'
export MYSQL_TEST_USER=fruitpop_qa
read -rsp 'MySQL QA password: ' MYSQL_TEST_PASSWORD; printf '\n'
export MYSQL_TEST_PASSWORD
mvn -B -ntp -f backend/pom.xml test
```

এখানে `MYSQL_TEST_URL`, `MYSQL_TEST_USER`, `MYSQL_TEST_PASSWORD` তিনটিই প্রয়োজন। `DB_URL` দিলে স্যুটের ইঞ্জিন বাছা হয় না। **`MYSQL_TEST_URL` না দিলে H2 in-memory-তে চলে**—সেটিতে সবুজ ফলকে MySQL ফল লিখবেন না। মূল অ্যাপের প্রোফাইল পাল্টাবেন না: JUnit স্যুট নিজে সাময়িক সার্ভার/প্রোফাইল বেছে নেয়, MySQL URL-টি পায় ওপরের মান থেকে। `MarketIntegrationTest`-এ URL-র নামটি পরীক্ষা হয় এবং **প্রতিটি** test-এর আগে MySQL-এ `SELECT DATABASE()` ঠিক `fruitpop_test` মিলিয়ে তারপর fixture tableগুলি `DELETE` ও seed করে। এই guard থাকলেও অসীম ক্ষমতাসম্পন্ন DB user দেওয়া যাবে না।

**শেষে দেখবেন:** Maven-এর `Tests run`, `Failures`, `Errors`, `Skipped`, `BUILD SUCCESS` বা `BUILD FAILURE`। পাসের জন্য failure/error শূন্য ও প্রত্যাশিত test গুলি বাদ না পড়া চাই। `backend/target/surefire-reports/`-এ ফল থাকে। প্রমাণ হিসেবে লিখুন: তারিখ, version, `mysql`-এ যাচাই করা DB/port/engine, test সংখ্যা ও ফল—পাসওয়ার্ড নয়। QA user-এ পুনরায় ঢুকে `SHOW TABLES;`-এ পরীক্ষার টেবিল থাকার কথা। মাসের রসিদটি আগের মতো আলাদা দোকানে আছে কি না মিলান।

```bash
unset MYSQL_TEST_URL MYSQL_TEST_USER MYSQL_TEST_PASSWORD
```

কাজ শেষে terminal বন্ধ করুন। Maven dependency নামাতে প্রথমবার internet লাগে। `Access denied`-এ user/password/port মেলান; অন্য user-এ বেশি permission দিয়ে বা trial schema-র নাম বদলে ঠিক করবেন না। DB-নাম guard বা assertion ব্যর্থ হলে **থামুন**। `Public Key Retrieval`-এর সমস্যা হলে লোকাল সেটআপের troubleshooting অনুসরণ করুন। H2-র সঙ্গে তুলনা *ইচ্ছা করলেই* উপরের variables unset অবস্থায় আবার Maven চালাতে পারেন; এই দ্বিতীয় ফল আলাদা কলামে রাখুন।

## ৪. ঐচ্ছিক: ক্লিক ও ফাইল নামানোর স্বয়ংক্রিয় অনুশীলন

Linux/macOS shell-এ পরীক্ষার কপির প্রকল্পের মূল ফোল্ডারে, Node 22.12+, JDK ও Maven আছে নিশ্চিত করে:

```sh
npm ci
npx playwright install chromium
npm run test:client
npm run test:e2e
```

Ubuntu-তে ব্রাউজারের system library না থাকলে নিজের অনুমোদিত test machine-এ `npx playwright install --with-deps chromium` ব্যবহার করুন। উপযুক্ত Chrome আগেই থাকলে executable-র প্রকৃত path `CHROME_BIN`-এ দেওয়া যায়। `npm run test:client
npm run test:e2e` frontend/source build করে; Playwright আলাদা অস্থায়ী Spring সার্ভার তৈরি করে। **পোর্ট `18081` ফাঁকা চাই**; `FRUITPOP_USE_TEST_FIXTURE` সেট করবেন না, ঠিকানাটি `5173`, `8080`, VPS বা মাসের DB-র দিকে ঘুরিয়ে দেবেন না। এ স্যুট নিজেই রেকর্ড তৈরি ও বদলায়। ব্যর্থ হলে terminal-এ কোন test/step, browser dependency, port, Maven আছে কি না দেখুন। শুধু browser pass হলেই MySQL বা কুরিয়ারের প্রমাণ নয়।

অতিরিক্ত offline পরীক্ষা: `python3 -m unittest discover -s tests -p test_staging_check.py` স্টেজিং প্রমাণ পড়ার নিয়ম যাচাই করে; `bash tests/deploy-smoke.sh` নকল deployment সরঞ্জামে readiness ও rollback-এর সিদ্ধান্ত যাচাই করে। কোনোটিই VPS-এ deploy বা provider-এ অনুরোধ করে না।

## ৫. আগে কী যাচাই হয়েছে, আর কী হয়নি?

**REST v1 ও React ক্লায়েন্ট:** Java ২১-এ Maven/JUnit ৫ (স্থানীয় compile: ECJ, Java ১৭ target)। H2-তে পুরো স্যুট **৫৮/৫৮**, বিচ্ছিন্ন MySQL 8.0.29 বেছে পুরো স্যুট **৫৮/৫৮**। প্রতিটি রানে ৪৭টি real-HTTP test নির্বাচিত DB ব্যবহার করে; বাকি unit/Mockito, `@WebMvcTest` ও H2 `@DataJpaTest`। স্বাভাবিক (non-demo) login, exact password/rotation, logout/expiry, role ও shop/desk ownership, v1 বনাম legacy JSON, 400/401/403/404/405, খালি পাতা, archive-এর পর পুরোনো রসিদ, audit, 204/303/binary পরীক্ষা অন্তর্ভুক্ত। নতুন test-এর অবস্থান `backend/src/test/java/com/fruitpop/market/{controller,repository,service/impl,utility}`।

Node client contract **৪/৪**; Chromium 141-এ **১৩/১৩** ব্যবহারপথ। নতুন inventory ও session case `tests/api-workspace.spec.js`-এ: ২৬টি লুকানো পণ্য দুই পাতায় দেখা, filter বদলানো, আর ভেন্ডরের সেশন বাতিল হলেও ম্যানেজারের workspace সচল। আগের checkout retry, PDF/Excel, backup ও chat-ও বাস্তব UI থেকে চলে। `npm run build`, ৫/৫ offline staging নিয়ম ও deployment rollback smoke আলাদা পরীক্ষা। এগুলি payment/courier provider বা production deploy-এর প্রমাণ নয়।

**[স্তরভিত্তিক ব্যাকএন্ড](backend-architecture.bn.md):** বিচ্ছিন্ন পরিবেশে Java ২১-এ Java ১৭-target (ECJ ও Lombok) দিয়ে Maven package হয়েছে। H2-তে **৪২/৪২**, MySQL 8.0.29-এ **৪২/৪২**, Chromium 141-এ বিদ্যমান ব্যবহারপথ **১১/১১** পাস। নতুন কেসে JWT-র স্বাক্ষর/মেয়াদ, logout ও credential বদলে সেশন বাতিল, ভেন্ডর/প্রতিনিধির অনুমতি, পেজের সীমানা/মোট, দুই কর্মীর সম্পাদনায় অডিট ও সমসাময়িক revision যাচাই হয়েছে। আগের ৩২-টেবিলের schema-তে একটি বাংলা গ্রাহক-সারি রেখে স্বাভাবিক প্রোফাইলে আপগ্রেড করা হয়েছে; আলাদা খালি MySQL-এ `.fpop` ফিরিয়ে **৩৪/৩৪** টেবিলের সারি-গণনা, ঐ গ্রাহক, নতুন অর্ডার, প্রথম/শেষ সম্পাদক এবং maintenance/বাইরের সংযোগ বন্ধ থাকা মিলেছে। এটি লোকাল পরীক্ষা, hosted CI বা বাস্তব payment/courier-এর প্রমাণ নয়।

নিচেরগুলি **২০২৬-১১-১৮ UTC-তে আগে সম্পন্ন** সংস্করণের নথিভুক্ত ফল। এগুলি আপনার মেশিনে আজকের ফল বা ৩০ দিন চালু থাকার প্রমাণ নয়। পরীক্ষা লেখা আছে `backend/src/test/java/com/fruitpop/market/service/impl/MarketIntegrationTest.java`, `tests/market.spec.js`, `tests/studio.spec.js`-এ।

| আগের ধাপ | পাওয়া ফল / সীমা |
|---|---|
| স্টুডিও প্রকাশের সময় | React build, Java ১৭-target compile (ECJ), Java ২১ ও Spring Boot 3.5.16-এ চালানো। H2 2.3.232 **২৫/২৫**, MySQL 8.0.29 **২৫/২৫**, Chromium 141 **১০/১০**। ছয় একক, ওজনের প্রথম/বাড়তি ধাপ, Single/Multi বদল, আগের ডেটা সংরক্ষণ, আগের দামের কোটেশন, role, stock ও period lock যাচাই |
| ফাইল ও পর্দা | ম্যানেজারের ২৫ report-এর PDF + XLSX নামানো; Excel পাঠকে numeric debit=credit (তখন ১৪ হিসাব) ও PDF পাঠকে ফাইল খোলা। ৩২০, ৩৯০, ৭৬৮, ১০২৪, ১৪৪০ পিক্সেলে প্রস্থ পরীক্ষা। PNG story, inventory, review, HR, প্রতিনিধি, private handoff, newsletter ও simulated consent/campaign-ও বিচ্ছিন্ন পরিবেশে |
| আগের উদ্ধার অনুশীলন | আলাদা খালি MySQL-এ ৩০ টেবিলের সারি মিলেছে; debit=credit **৳১,২২১.১০**, বাংলা invoice ও maintenance/outbound সুরক্ষা অক্ষত। এটি আপনার off-site কপির প্রমাণ নয় |
| গ্রাহক-কুপন সংস্করণ | H2 **৩৩/৩৩**, প্রকৃত MySQL 8.0.29 `fruitpop_test` **৩৩/৩৩**। মোবাইল/code বাঁধন, তারিখ, minimum, cap/rounding, পুরোনো quote প্রত্যাখ্যান, একসঙ্গে শেষ stock/ব্যবহার চাওয়া, retry, বাতিল/reuse, free COD, vendor dues, invoice ও payment/courier পরিবেশের বাধা। কুপনসহ এখন ১৫ GL হিসাব |
| একই সংস্করণের ব্রাউজার | বিচ্ছিন্ন Chromium 141-এ **১১/১১ (৫৭.৬ সেকেন্ড)**। ভুল নম্বরে ছাড় হয়নি, সঠিক নম্বরে Apply/Remove/Apply, **অর্ডার commit-এর পরে উত্তর হারিয়ে** Retry saved checkout-এ একই discounted রসিদ ও tracking |
| একই সংস্করণের MySQL ও ব্যাকআপ | স্বাভাবিক পাসওয়ার্ডে প্রবেশ, নতুন সংযোগ disabled; `680−80+60=660`। সে সময় *অনুকৃত* কুরিয়ারে delivered করা হয়েছিল, বাস্তব parcel নয়। `.fpop` (৯২৯,৯২৭ বাইট, `2026-11-18T10:43:41.814923970Z`) থেকে নতুন restricted DB-তে **৩২/৩২** টেবিলের গণনা মেলে; ব্যবহার ১, ছাড় ৮০, order ও invoice ৳৬৬০, বাংলা নাম, debit=credit ৳৭৪০.০০, maintenance চালু, dispatch/সংযোগ বন্ধ |
| সহায়ক যাচাই | ৫/৫ offline staging-evidence নিয়ম, deployment stub smoke ও YAML যাচাই। তখন `npm audit --omit=dev`-এ ০ production finding; পূর্ণ audit-এ dev-only Vite/picomatch শাখায় এক advisory-র ৪টি high entry ছিল। এটি ভবিষ্যতের নিরাপত্তা নিশ্চয়তা নয়; Vite public server হিসেবে ব্যবহার নয় |

আগের sandbox-এর compiled-app পরীক্ষা নিজে Docker image বানানো বা TLS-সহ VPS rollout ছিল না। কুপন পরিবর্তনের PR #৩-র hosted `verify` checks আলাদাভাবে merge-এর আগে সফল হয়েছিল; তা আপনার কম্পিউটারে uptime, GHCR rollout বা provider acceptance প্রমাণ করে না। বড় load, বাইরের monitoring, হিসাব/কর পর্যালোচনা ও production disaster recovery আলাদা কাজ।

**এখনও বাহ্যিক সেবা যাচাইকৃত নয়।** Operator-এর নিজস্ব অনুমোদিত staging origin, merchant account, inbox ও model log ছাড়া SSLCommerz, RedX/Pathao, Steadfast, Resend বা external AI-কে পাস বলা যাবে না। `CONFIG_ONLY`-ও পাস নয়। মাসের নথিতে এগুলি **চালানো হয়নি** রাখুন; পরে [স্টেজিং পদ্ধতি](staging.bn.md) অনুসরণ করুন।
