# ৬ · দোকানের একটি MySQL নিরাপদে যাচাই

## চলমান দোকান: শুধু পড়ুন

লোকাল, হাতে টেস্ট ও প্রোডাকশন—তিনটিই একই MySQL। বিদ্যমান সার্ভার, schema ও ব্যবহারকারীর নাম বসিয়ে `mysql` client-এ ঢুকুন (পাসওয়ার্ড প্রম্পটে, কমান্ডে নয়)। প্রকল্পের মূল ফোল্ডার থেকে উদাহরণ:

```sh
mysql -h 127.0.0.1 -P 3306 -u zcommerce -p zcommerce
```

```sql
SOURCE scripts/check-store.sql;
```

`store_schema` **ও** `mysql_instance` আপনার নথিভুক্ত জোড়ার সঙ্গে মিলবে। দোকানের নাম, maintenance, vendor mode এবং `directory_initialized=1` দেখুন। এটি read-only transaction; কোনো test row, অর্ডার বা table লেখে না। API থেকে শুধু পড়তে `GET /api/v1/store`। হাতে checkout/payroll/setting save-কে dry run ভাববেন না: সেটি এই একই খাতায় লেখা হবে।

## নিজের মেশিন: DB না ছুঁয়ে কোড পরীক্ষা

```sh
npm ci
npm run test:client
npm run build
mvn -f backend/pom.xml test
python3 -m unittest discover -s tests -p 'test_*.py'
bash tests/deploy-smoke.sh
```

সাধারণ Maven `test`/`package` unit ও MVC পরীক্ষা চালায়, DB-লেখা স্যুট নয়। H2 driver, `demo` database বা passwordless staff login নেই। ব্যাকআপ ফাইলও [DB না খুলেই যাচাই](backup-restore.bn.md) করা যায়।

## CI: ডেটা বদলানোর পূর্ণ স্যুট

`.github/workflows/verify.yml` প্রতি job-এ নিজস্ব MySQL 8.4 service-এর **একটি** `zcommerce` schema পায়। Java API, JPA ও Chromium একই fixture ধারাবাহিকভাবে ব্যবহার করে; job শেষে service চলে যায়। এই MySQL আপনার দোকানেরটি নয়; **আপনাকে দ্বিতীয় ডাটাবেজ রাখতে বা পরিষ্কার করতে হবে না**।

রানার নিজের কনটেইনারের ভেতরে প্রতি job-এ একবার random credential ও ownership marker বসায়। Test-only launcher শুধু সেই loopback port ও `zcommerce_ci` নেয়; অ্যাপের `DB_URL`/`DB_PASSWORD` নেয় না। Schema init/seed-এর **আগে** এবং reset করার **একই connection-এ** marker যাচাই হয়। ভুল সংযোগ/অসম্পূর্ণ প্রমাণে থামে। `-Pmysql-fixture test` ও Playwright-এর লেখার test নিজের চলমান দোকানের দিকে ঘোরাবেন না, দোকানে fixture marker বানাবেন না।

## আলাদা অ্যাডমিন ও মার্কেটপ্লেসের যাচাই

`npm run build` দুটি স্বাধীন ওয়েব অ্যাপ বানায়; একটির পর্দা অন্যটি import করলে build ব্যর্থ হয়। CI-র `portal-boundary.spec.js` `/admin` → `/admin/`, catalog/API ছাড়াই staff sign-in এবং প্রকাশ্য বাজারে পুরোনো `/#manage`, `/#vendor-portal`, `/#desk` দিয়ে কর্মীর login না-আসা পরীক্ষা করে। Role policy ও অন্যান্য পূর্ণ browser পরীক্ষা এখন `/admin/`-এ যায়। স্থানীয়ভাবে দুই dev port-এ Chromium ও নিয়ন্ত্রিত API দিয়ে session পৃথক থাকা, login form এবং vendor/desk প্রবেশপথও যাচাই করা হয়েছে; এটি বাস্তব MySQL-সহ login-এর ফল নয়।

## আগের PR #১১-এর marketplace সম্প্রসারণ

**এই শাখায় স্থানীয়ভাবে পাস করেছে:**

| যাচাই | ফল ও তার সীমা |
|---|---|
| ক্লায়েন্ট ও চালানোর প্রস্তুতি | production React build, Node client/content **৮/৮**, Python staging/restore **১২/১২**, deployment rollback stub। দুই Compose configuration-এ mail/webhook বন্ধ থাকার defaults মিলেছে; কোনো live deployment নয়। |
| ব্রাউজার | Chromium-এ নিয়ন্ত্রিত API উত্তর দিয়ে category → account checkout → নতুন login-এ order/PDF, chat/handoff; role-policy editor, ১৫ সেকেন্ডের dashboard refresh, বাংলা campaign copy ও Single portal gate। Demo/sandbox money receipt-এর পর্দা ও PDF ফাইলের নাম store-recorded receipt থেকে আলাদা। Storefront-এর ২১টি প্রস্থে নাম/লেআউট পরীক্ষা। **এগুলি আসল backend/DB-সহ end-to-end ফল নয়।** |
| আর্কাইভ | আগের ৩৬ ও বর্তমান ৪২ টেবিলের schema দিয়ে বানানো নমুনা encrypted archive থেকে schema/manifest যাচাই এবং `--project-zip` দিয়ে হুবহু সোর্স উদ্ধার, **DB সংযোগ ছাড়াই**। বর্তমান bundle-এ source, schema এবং হালনাগাদ guide আছে; দোকানের ডেটা ফেরানোর দাবি নয়। |

**CI-তে চালানোর জন্য যোগ করা হয়েছে:** `BuyerSessionsTest` ও `DeliveryTransportTest` (কোনো DB/provider নয়); `MarketplaceIntegrationTest`-এ account/guest/অন্য ক্রেতার সীমানা, checkout retry, private chat, Single/Multi, রসিদ/reversal, report, ব্যর্থ posting-এ outbox rollback ও কেবল `Failed` delivery retry; `DirectoryApiIntegrationTest`-এ role policy ও role change। Browser fixture-এ `superadmin` ও manager-এর আলাদা ক্ষণস্থায়ী password; root-পর্দা থেকে role কমানোর পরে পুরোনো staff session বাতিল ও নতুন login-এর সীমা পরীক্ষার case আছে।

**পরবর্তী hosted ফল:** [PR #১১](https://github.com/solverbd/e-commerce/pull/11)-এর শেষ [verification](https://github.com/solverbd/e-commerce/actions/runs/47628821690)-এ Java/MySQL এবং Chromium সফল হয়েছে। সেটি এই দুই-অ্যাপ বিভাজনের আগের ফল। তথ্যসহ ৪২-টেবিলের পূর্ণ recovery বা বাস্তব provider acceptance এই ফল প্রমাণ করে না।

## নাম ও আপগ্রেডের পরীক্ষা

নতুন build-এ npm পরিচয় `@zeronotzeroit/zcommerce`; executable JAR `zcommerce-1.0.0.jar`-এর `Start-Class` হবে `com.zeronotzeroit.zcommerce.ZCommerceApplication`। CI দুটো Compose configuration দেখে: নতুন `DB_NAME=zcommerce` এবং পুরোনো `.env`-তে `DB_NAME` না থাকা। MySQL regression-এ পুরোনো factory name ও email বদলালেও দোকানদারের নিজস্ব নাম/ঠিকানা ও ইস্যু করা নথির brand অক্ষত থাকতে হবে। `FP-` ও `ZC-` দুই প্রজন্মের রসিদ দিয়েই payment return পরীক্ষা হয়।

Node test-এ পুরোনো browser key থেকে রসিদ ও session data স্থানান্তর, নতুন key-র অগ্রাধিকার এবং storage পূর্ণ থাকলেও রসিদ পড়া যায় কি না দেখা হয়। মোবাইল থেকে ডেস্কটপ পর্যন্ত পুরো **Z Commerce** নামটি দেখানোর browser check-ও আছে।

**এই নাম পরিবর্তনের স্থানীয় ফল:** Node client **৬/৬**, Python staging/restore **৯/৯**, production UI build ও deployment stub সফল। Compose v2.40.3 `config` দিয়ে নতুন, পুরোনো `.env`-এর defaults, নিজস্ব schema/user ও app-only সংযোগ যাচাই হয়েছে; কোনো container বা দোকানের DB চালানো হয়নি। Build করা UI-তে Chromium 141 দিয়ে নমুনা API উত্তরে ৩২০–১৪৪০px-এ নাম, পুরোনো রসিদ স্থানান্তর ও নিজের দোকানের title যাচাই হয়েছে। Java প্যাকেজ/ফাইল ও import যাচাই হয়েছে; এটি Maven compile বা বাস্তব MySQL-সহ পূর্ণ browser suite-এর ফল নয়।

## আগের permission ও MySQL আপডেটের পরীক্ষা

সীমিত permission বহাল রাখা, পুনঃসক্রিয় করার সীমা, পুরোনো form-এ `409`, desk চালুতে নতুন password ও ইমেইল পুনর্ব্যবহার Java suite-এ আছে। Chromium-এ পুরোনো dialog পুনরায় লোড এবং ২৪ category-তে desktop/mobile layout পরীক্ষা হয়।

**PR #৯-এ, নাম পরিবর্তনের আগে পাওয়া ফল:** কোনো DB ছাড়াই Java **১০/১০**; MySQL 8.0.29-সহ পূর্ণ Java suite **৬৭/৬৭** (ঐ ১০টিও অন্তর্ভুক্ত), Chromium **১৬/১৬**, Node client **৪/৪**, production UI build, Python staging/restore নিয়ম **৯/৯** ও deployment safety stub সফল। Fixture পরিচয় অনুপস্থিত বা ভুল হলে পূর্ণ Java suite Spring চালুর আগেই থেমেছে।

**এক-DB recovery মহড়া:** runner-এর তথ্যভরা `fruitpop`-এ read-only SQL ও archive-only verify সফল। একই DB-তে restore চেষ্টা প্রত্যাখ্যাত; ৩৬ টেবিলের সারি ও guard অপরিবর্তিত। সেই MySQL বন্ধ করে একই port-এ একেবারে নতুন খালি প্রতিস্থাপন `fruitpop` চালিয়ে নিশ্চিতকরণসহ ফেরানো হয়েছে। **৩৬/৩৬** row count, user ID/revision, grant, অর্ডারের মোট/লাইন, maintenance on ও outbound off মিলেছে। এই ফল আপনার চলমান দোকান বা hosted deploy-এর নয়।

## আগের সংস্করণের নথিভুক্ত ফল (বর্তমান setup-এর নির্দেশ নয়)

**REST v1 ও React ক্লায়েন্ট:** Java ২১-এ Maven/JUnit ৫ (স্থানীয় compile: ECJ, Java ১৭ target)। H2-তে পুরো স্যুট **৫৮/৫৮**, বিচ্ছিন্ন MySQL 8.0.29 বেছে পুরো স্যুট **৫৮/৫৮**। প্রতিটি রানে ৪৭টি real-HTTP test নির্বাচিত DB ব্যবহার করে; বাকি unit/Mockito, `@WebMvcTest` ও H2 `@DataJpaTest`। স্বাভাবিক (non-demo) login, exact password/rotation, logout/expiry, role ও shop/desk ownership, v1 বনাম legacy JSON, 400/401/403/404/405, খালি পাতা, archive-এর পর পুরোনো রসিদ, audit, 204/303/binary পরীক্ষা অন্তর্ভুক্ত। নতুন test-এর অবস্থান `backend/src/test/java/com/zeronotzeroit/zcommerce/{controller,repository,service/impl,utility}`।

Node client contract **৪/৪**; Chromium 141-এ **১৩/১৩** ব্যবহারপথ। নতুন inventory ও session case `tests/api-workspace.spec.js`-এ: ২৬টি লুকানো পণ্য দুই পাতায় দেখা, filter বদলানো, আর ভেন্ডরের সেশন বাতিল হলেও ম্যানেজারের workspace সচল। আগের checkout retry, PDF/Excel, backup ও chat-ও বাস্তব UI থেকে চলে। `npm run build`, ৫/৫ offline staging নিয়ম ও deployment rollback smoke আলাদা পরীক্ষা। এগুলি payment/courier provider বা production deploy-এর প্রমাণ নয়।

**[স্তরভিত্তিক ব্যাকএন্ড](backend-architecture.bn.md):** বিচ্ছিন্ন পরিবেশে Java ২১-এ Java ১৭-target (ECJ ও Lombok) দিয়ে Maven package হয়েছে। H2-তে **৪২/৪২**, MySQL 8.0.29-এ **৪২/৪২**, Chromium 141-এ বিদ্যমান ব্যবহারপথ **১১/১১** পাস। নতুন কেসে JWT-র স্বাক্ষর/মেয়াদ, logout ও credential বদলে সেশন বাতিল, ভেন্ডর/প্রতিনিধির অনুমতি, পেজের সীমানা/মোট, দুই কর্মীর সম্পাদনায় অডিট ও সমসাময়িক revision যাচাই হয়েছে। আগের ৩২-টেবিলের schema-তে একটি বাংলা গ্রাহক-সারি রেখে স্বাভাবিক প্রোফাইলে আপগ্রেড করা হয়েছে; আলাদা খালি MySQL-এ `.fpop` ফিরিয়ে **৩৪/৩৪** টেবিলের সারি-গণনা, ঐ গ্রাহক, নতুন অর্ডার, প্রথম/শেষ সম্পাদক এবং maintenance/বাইরের সংযোগ বন্ধ থাকা মিলেছে। এটি লোকাল পরীক্ষা, hosted CI বা বাস্তব payment/courier-এর প্রমাণ নয়।

নিচেরগুলি **২০২৬-১১-১৮ UTC-তে আগে সম্পন্ন** সংস্করণের নথিভুক্ত ফল। এগুলি আপনার মেশিনে আজকের ফল বা ৩০ দিন চালু থাকার প্রমাণ নয়। পরীক্ষা লেখা আছে `backend/src/test/java/com/zeronotzeroit/zcommerce/integration/MarketIntegrationTest.java`, `tests/market.spec.js`, `tests/studio.spec.js`-এ।

| আগের ধাপ | পাওয়া ফল / সীমা |
|---|---|
| স্টুডিও প্রকাশের সময় | React build, Java ১৭-target compile (ECJ), Java ২১ ও Spring Boot 3.5.16-এ চালানো। H2 2.3.232 **২৫/২৫**, MySQL 8.0.29 **২৫/২৫**, Chromium 141 **১০/১০**। ছয় একক, ওজনের প্রথম/বাড়তি ধাপ, Single/Multi বদল, আগের ডেটা সংরক্ষণ, আগের দামের কোটেশন, role, stock ও period lock যাচাই |
| ফাইল ও পর্দা | ম্যানেজারের ২৫ report-এর PDF + XLSX নামানো; Excel পাঠকে numeric debit=credit (তখন ১৪ হিসাব) ও PDF পাঠকে ফাইল খোলা। ৩২০, ৩৯০, ৭৬৮, ১০২৪, ১৪৪০ পিক্সেলে প্রস্থ পরীক্ষা। PNG story, inventory, review, HR, প্রতিনিধি, private handoff, newsletter ও simulated consent/campaign-ও বিচ্ছিন্ন পরিবেশে |
| আগের উদ্ধার অনুশীলন | আলাদা খালি MySQL-এ ৩০ টেবিলের সারি মিলেছে; debit=credit **৳১,২২১.১০**, বাংলা invoice ও maintenance/outbound সুরক্ষা অক্ষত। এটি আপনার off-site কপির প্রমাণ নয় |
| গ্রাহক-কুপন সংস্করণ | H2 **৩৩/৩৩**, প্রকৃত MySQL 8.0.29 **৩৩/৩৩**। মোবাইল/code বাঁধন, তারিখ, minimum, cap/rounding, পুরোনো quote প্রত্যাখ্যান, একসঙ্গে শেষ stock/ব্যবহার চাওয়া, retry, বাতিল/reuse, free COD, vendor dues, invoice ও payment/courier পরিবেশের বাধা। কুপনসহ এখন ১৫ GL হিসাব |
| একই সংস্করণের ব্রাউজার | বিচ্ছিন্ন Chromium 141-এ **১১/১১ (৫৭.৬ সেকেন্ড)**। ভুল নম্বরে ছাড় হয়নি, সঠিক নম্বরে Apply/Remove/Apply, **অর্ডার commit-এর পরে উত্তর হারিয়ে** Retry saved checkout-এ একই discounted রসিদ ও tracking |
| একই সংস্করণের MySQL ও ব্যাকআপ | স্বাভাবিক পাসওয়ার্ডে প্রবেশ, নতুন সংযোগ disabled; `680−80+60=660`। সে সময় *অনুকৃত* কুরিয়ারে delivered করা হয়েছিল, বাস্তব parcel নয়। `.fpop` (৯২৯,৯২৭ বাইট, `2026-11-18T10:43:41.814923970Z`) থেকে নতুন restricted DB-তে **৩২/৩২** টেবিলের গণনা মেলে; ব্যবহার ১, ছাড় ৮০, order ও invoice ৳৬৬০, বাংলা নাম, debit=credit ৳৭৪০.০০, maintenance চালু, dispatch/সংযোগ বন্ধ |
| সহায়ক যাচাই | ৫/৫ offline staging-evidence নিয়ম, deployment stub smoke ও YAML যাচাই। তখন `npm audit --omit=dev`-এ ০ production finding; পূর্ণ audit-এ dev-only Vite/picomatch শাখায় এক advisory-র ৪টি high entry ছিল। এটি ভবিষ্যতের নিরাপত্তা নিশ্চয়তা নয়; Vite public server হিসেবে ব্যবহার নয় |

আগের sandbox-এর compiled-app পরীক্ষা নিজে Docker image বানানো বা TLS-সহ VPS rollout ছিল না। কুপন পরিবর্তনের PR #৩-র hosted `verify` checks আলাদাভাবে merge-এর আগে সফল হয়েছিল; তা আপনার কম্পিউটারে uptime, GHCR rollout বা provider acceptance প্রমাণ করে না। বড় load, বাইরের monitoring, হিসাব/কর পর্যালোচনা ও production disaster recovery আলাদা কাজ।

**এখনও বাহ্যিক সেবা যাচাইকৃত নয়।** Operator-এর নিজস্ব অনুমোদিত staging origin, merchant account, inbox ও model log ছাড়া SSLCommerz, RedX/Pathao, Steadfast, Resend বা external AI-কে পাস বলা যাবে না। `CONFIG_ONLY`-ও পাস নয়। মাসের নথিতে এগুলি **চালানো হয়নি** রাখুন; পরে [স্টেজিং পদ্ধতি](staging.bn.md) অনুসরণ করুন।
