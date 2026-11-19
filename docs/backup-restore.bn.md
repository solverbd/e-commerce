# ৪ · ব্যাকআপ নিয়ে সত্যিই ফেরানো যায় কি না দেখুন

**ব্যাকআপ** মানে কোনো এক সময়ের দোকানের একটি আলাদা কপি। **রিস্টোর** মানে সেই কপি থেকে তথ্য উদ্ধার। ফাইল ডাউনলোড হয়েছে আর আপনার অর্ডার ফেরানো যাচ্ছে—দুটি আলাদা পরীক্ষা। প্রথম দিনই একবার পুরো পথটি করুন; মাসজুড়ে প্রতি সপ্তাহে নতুন কপি দিয়ে আবার দেখুন।

## ১. ব্যাকআপ নেওয়ার আগে

- IDEA-তে চালালে [লোকাল সেটআপের](setup-local.bn.md) মতো প্রকল্পের মূলে `npm ci`, `npm run build` শেষ করুন। `backend/target/backup-resources/backup/project.zip` থাকতে হবে। কোড বদলালে আবার build করে ব্যাকএন্ড পুনরায় চালান। Docker দিয়ে build করলে সোর্স প্যাকেটটি অ্যাপের JAR-এ থাকে।
- `BACKUP_DIR` হল যেখানে ব্যাকএন্ড archive লিখবে। নিজের অফিস/PC-র অন্য কেউ যেন তা পড়তে না পারেন। পাথ না দিলে চলমান প্রকল্পের সাপেক্ষে `./.data/backups`, Compose-এ `/app/backups` volume। পর্যাপ্ত disk space আছে দেখুন।
- `BACKUP_KEY` হল ফাইল খোলার **চাবি**, DB বা ম্যানেজার পাসওয়ার্ড নয়। প্রথমবার ব্যক্তিগত টার্মিনালে `node -p "require('node:crypto').randomBytes(32).toString('base64')"` (অথবা `openssl rand -base64 32`)। পাওয়া এক লাইনের মান ব্যাকএন্ডের environment-এ দিন। কপি নিরাপদ পাসওয়ার্ড ম্যানেজার/আলাদা গোপন ভান্ডারে রাখুন। **প্রতিদিন নতুন চাবি বানাবেন না**; কখনো বদলালে আগের archive-এর জন্য আগের চাবিও লাগবে।
- প্রাথমিক তুলনা রাখুন: নতুন অর্ডারের ID/মোট, মোট অর্ডার, inventory-তে নির্বাচিত ফলের stock, কুপনের ব্যবহারের সংখ্যা, ও প্রয়োজনে invoice/হিসাব। এগুলি **backup নেওয়ার মুহূর্তের** তথ্য। মেলানো পর্যন্ত নতুন অর্ডার/সম্পাদনা না করাই সহজ।

## ২. ম্যানেজার হয়ে একটি কপি নিন

1. **Store manager → Business studio → Project backups**। **Back up now** চাপুন। `Snapshot history`-তে `Ready`, সময় ও শূন্যের চেয়ে বড় `byteCount` খুঁজুন। `Failed` হলে key, folder permission, disk ও source bundle দেখুন। সমস্যাটি মেটানোর আগে আগের ভালো কপি সরাবেন না।
2. নতুন `Ready` সারির **Download archive** চাপুন। `fruitpop-….fpop` ফাইলটি Downloads থেকে **নিজের সুরক্ষিত** `FruitPopPrivate`-এ রাখুন। কোন দিনের কপি তা বোঝাতে *ডাউনলোড করা কপির* নাম `week1.fpop` দিতে পারেন। অ্যাপের নিজস্ব `BACKUP_DIR`-এর ফাইল সরাবেন বা নাম পাল্টাবেন না।
3. একটি কপি PC-র **বাইরে**, যেমন নিজের এনক্রিপ্টেড বাহ্যিক ডিস্কে রাখুন। একই ডিস্কের দুই ফোল্ডার ডিস্ক নষ্ট হওয়া থেকে বাঁচায় না। চাবি ও ফাইল একই USB/ইমেইলে নয়। একজন অনুমোদিত ব্যক্তি চাবি ফিরে পাবেন কি না পরীক্ষা করুন।
4. ইচ্ছা করলে Backup mode → **Automatic**, Interval (hours) `24`, Successful archives to keep `7`, **Save backup plan**। অনুমোদিত ব্যবধান ১–৭২০ ঘণ্টা, রাখা কপি ১–৬০। চালু ব্যাকএন্ড প্রায় প্রতি মিনিটে সময় হয়েছে কি না দেখে; নির্দিষ্ট রাত ১২টায় চলার নিশ্চয়তা নয়। নতুন সফল কপি এলে retention অনুযায়ী পুরোনো সফল স্থানীয় কপি `Expired` হয়। PC বন্ধ থাকলে scheduler চলে না। সকালেই শেষ `Ready` সময় দেখুন।

**কী থাকে?** `.fpop`-এ AES-256-GCM দিয়ে সুরক্ষিত সোর্স প্যাকেট, টেবিলের কাঠামো (`schema.sql`), একই সময়ের সারিগুলি, এবং *manifest* অর্থাৎ কোন টেবিলে কত সারি ছিল তার তালিকা। কোডের এই সংস্করণে ৩৪টি টেবিল: আগের ৩২টির সঙ্গে `audit_actors` ও `inventory_edits`। কর্মীর JWT, signing key ও সচল সেশন থাকে না। ছবি, অনুমোদিত কোড ও লকের ফাইল থাকে; `.git`, `.env`, সার্ভারের গোপন environment, MySQL-এর পুরো volume, পুরোনো archive বা TLS certificate থাকে না। ভেতরে কিন্তু গ্রাহকের তথ্য, ব্যক্তিগত কুপন ও পাসওয়ার্ডের hash থাকে—এটি প্রকাশ্য ফাইল নয়। অনলাইনের “unzip” সাইটে দেবেন না।

**কপির অখণ্ডতা:** উৎস ও বাহ্যিক ডিস্কের ফাইলের SHA-256 (ফাইলের আঙুলের ছাপ) মেলান। Windows: `Get-FileHash "$HOME\FruitPopPrivate\week1.fpop" -Algorithm SHA256`; Linux: `sha256sum "$HOME/FruitPopPrivate/week1.fpop"`; Mac: `shasum -a 256 "$HOME/FruitPopPrivate/week1.fpop"`। প্রয়োজনে মাসের DB-তে শুধু পড়ুন: `SELECT id, sha256 FROM backup_runs WHERE state_name='Ready' ORDER BY created_at DESC;`। ডাউনলোডের UUID-র সঙ্গে `id` মিলিয়ে নেবেন। হ্যাশ মিললেও চাবি ঠিক কি না নিচের ধাপে পরীক্ষা করতে হবে।

## ৩. ফাইল খুলে যাচাই — এখনো কোনো DB-তে লিখবে না

বিশ্বস্ত কম্পিউটারে Python 3.10 বা নতুন বসান ([Python ডাউনলোড](https://www.python.org/downloads/))। Windows-এ Python launcher/`py`, Linux/macOS-এ `python3` দিয়ে সংস্করণ দেখুন। প্রকল্পের মূল ফোল্ডারে terminal খুলুন। নিচে ধরে নিয়েছি **কপি**টির নাম `week1.fpop` ও জায়গা `FruitPopPrivate`। ফাইল বড় হলে পুরো decrypted payload রাখার মতো RAM-ও লাগবে। আলাদা Python পরিবেশের লাইব্রেরি আপনার সিস্টেমের অন্য প্রকল্প বদলাবে না।

**Windows PowerShell:**

```powershell
py -3 --version
py -3 -m venv "$HOME\FruitPopPrivate\restore-tools"
$py = "$HOME\FruitPopPrivate\restore-tools\Scripts\python.exe"
& $py -m pip install cryptography PyMySQL
& $py scripts/restore.py "$HOME\FruitPopPrivate\week1.fpop" --project-zip "$HOME\FruitPopPrivate\sources-w1.zip"
```

**Mac/Linux:**

```sh
python3 --version
python3 -m venv "$HOME/FruitPopPrivate/restore-tools"
py="$HOME/FruitPopPrivate/restore-tools/bin/python"
"$py" -m pip install cryptography PyMySQL
"$py" scripts/restore.py "$HOME/FruitPopPrivate/week1.fpop" --project-zip "$HOME/FruitPopPrivate/sources-w1.zip"
```

Ubuntu-তে `venv` অনুপস্থিত হলে `sudo apt install python3-venv` দিয়ে আবার করুন। পরের সপ্তাহে tools আবার বসাবেন না; নতুন terminal হলে শুধু `$py = ...` বা `py=...`-এর লাইনটি দিন।

`Backup key:` প্রম্পটে archive নেওয়ার সময়কার চাবি দিন (লেখা দেখাবে না)। আগে থেকে `BACKUP_KEY` set থাকলে প্রোগ্রাম সেটি নেয়; ভুল চাবি set করে রাখবেন না। নতুন কপিতে `Verified 34 tables and project sources, snapshot …` চাই। পুরোনো archive তার নিজের manifest ও schema ব্যবহার করে, তাই সেখানে আগের সংখ্যা (যেমন ৩২) স্বাভাবিক। এতে GCM যাচাই, ZIP পরীক্ষা, সোর্সের schema ও manifest-এর সারি গোনা হয়। `--project-zip` শুধু **নতুন** ফাইল বানায়; আবার চালালে নতুন নাম দিন বা এই অপশন বাদ দিন। এতে এনক্রিপশনবিহীন প্রকল্পের সোর্স থাকে; ব্যক্তিগত রিপোজিটরির মতোই সুরক্ষিত রাখুন।

## ৪. এবার একেবারে খালি অনুশীলনের DB বানান

**কখনো `fruitpop_month`, `fruitpop`, `fruitpop_test` বা চালু দোকানের connection দেবেন না।** এখানে উদাহরণ প্রথম সপ্তাহ `fruitpop_restore_w1`; দ্বিতীয় সপ্তাহ `fruitpop_restore_w2` **এবং আলাদা user**। সম্ভব হলে অন্য মেশিনে করুন। একই স্থানীয় MySQL server-এ করলেও সম্পূর্ণ পৃথক schema ও অধিকার বাধ্যতামূলক। Compose মাসের দোকান বেছে নিলে তার ভেতরের DB বাইরে প্রকাশ করবেন না; [লোকাল সেটআপ ধাপ ২](setup-local.bn.md) অনুযায়ী একটি আলাদা recovery MySQL বসিয়ে তার loopback ঠিকানা ব্যবহার করুন।

MySQL প্রশাসক হিসেবে বিশ্বস্ত recovery server-এ প্রবেশ করুন (`mysql -h 127.0.0.1 -P 3306 -u root -p` অথবা স্থানীয় socket-এ `sudo mysql`)। `SHOW DATABASES LIKE 'fruitpop_restore_w1';`-এ আগে থেকেই কিছু থাকলে থামুন, **অন্য নতুন নাম** নিন; পুরোনো schema মুছবেন না। নতুন হলে (নিচের `GRANT` দেওয়ার আগে `SELECT @@global.partial_revokes;` দেখুন; `1` হলে শুধু `GRANT` লাইনে `\_`-এর বদলে `_` নিন):

```sql
CREATE DATABASE fruitpop_restore_w1 CHARACTER SET utf8mb4;
CREATE USER 'recover_w1'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, CREATE, REFERENCES ON `fruitpop\_restore\_w1`.* TO 'recover_w1'@'127.0.0.1';
```

দ্বিতীয় লাইনে পাওয়া password আলাদা রাখুন। `exit` দিয়ে বের হন। `mysql -h 127.0.0.1 -P 3306 -u recover_w1 -p fruitpop_restore_w1` দিয়ে ঢুকে `SELECT DATABASE(), CURRENT_USER();` ও `SHOW TABLES;` দেখুন: সঠিক নাম ও **Empty set** চাই। `exit`। দোকানের চলমান IDEA configuration বদলানোর প্রয়োজন নেই।

**Windows** (ধাপ ৩-এর একই PowerShell-এ):

```powershell
& $py scripts/restore.py "$HOME\FruitPopPrivate\week1.fpop" --database fruitpop_restore_w1 --host 127.0.0.1 --port 3306 --user recover_w1
```

**Mac/Linux** (আগের একই terminal-এ):

```sh
"$py" scripts/restore.py "$HOME/FruitPopPrivate/week1.fpop" --database fruitpop_restore_w1 --host 127.0.0.1 --port 3306 --user recover_w1
```

চাবি, তারপর **`Staging DB password:`-এ `recover_w1`-এর password** দিন। `RESTORE_DB_PASSWORD` আগে set থাকলে prompt-এর পরিবর্তে সেটি ব্যবহৃত হয়। সফল হলে `Restored to staging in maintenance mode` বার্তা পাবেন। নাম অবশ্যই `fruitpop_restore_`-এর পর ছোট ইংরেজি অক্ষর/অঙ্ক/আন্ডারস্কোর; একটি টেবিল থাকলেও script লেখে না। মাঝপথে ব্যর্থ হলে MySQL-এর DDL (টেবিল তৈরি) আগেই স্থায়ী হয়ে থাকতে পারে; সেটিতে জোর করে আবার চালাবেন না। কারণ ঠিক করে নতুন খালি খাতা নিন।

## ৫. কোন তথ্য ফিরে পেলেন?

আবার **`recover_w1` দিয়ে উদ্ধারকৃত DB-তেই** ঢুকে শুধু নিচের পড়ার নির্দেশ দিন:

```sql
SELECT DATABASE();
SELECT COUNT(*) AS order_count FROM market_orders;
SELECT id, status, subtotal, delivery, total FROM market_orders ORDER BY created_at DESC LIMIT 5;
SELECT name, stock FROM fruits WHERE id='mango';
SELECT COUNT(*) AS coupons, COALESCE(SUM(used_count),0) AS uses_so_far FROM customer_coupons;
SELECT COUNT(*) AS invoices, COALESCE(SUM(total),0) AS invoice_totals FROM trade_docs WHERE kind='Invoice';
SELECT COALESCE(SUM(debit),0) AS debit, COALESCE(SUM(credit),0) AS credit FROM gl_lines;
SELECT maintenance, auto_dispatch FROM site_settings;
SELECT COUNT(*) AS enabled_connections FROM integrations WHERE enabled=true;
SELECT backup_auto FROM market_policy;
```

একই রসিদ, অঙ্ক, কুপন এবং stock ধাপ ১-এর সঙ্গে মিলবে। হিসাবের দুই দিক সমান (এখনও কোনো posting না হলে দুটোই শূন্য)। শেষ তিনটির প্রত্যাশা যথাক্রমে `1, 0`; `0`; `0`। উদ্ধারকৃত কপিতে নতুন checkout, স্বয়ংক্রিয় shipment ও backup বন্ধ থাকে, বাইরের সংযোগ নিষ্ক্রিয়, পাঠানোর অপেক্ষায় থাকা কাজ থামানো ও পুরোনো archive অপ্রাপ্য দেখানো হয়। এগুলি ইচ্ছাকৃত সুরক্ষা, অর্ডার হারানোর লক্ষণ নয়। ম্যানুয়াল SQL দিয়ে এগুলি চালু করবেন না।

ব্যক্তিগত খাতায় ফাইলের তারিখ/আঙুলের ছাপ, ফেরাতে কত সময় লেগেছে, নির্বাচিত অঙ্ক এবং ফল লিখুন। **মাসের আসল দোকান আগের DB-তেই চলবে।** কপি থেকে পড়া সম্ভব হলেই মূল DB সরানো বা কপি দিয়ে বিক্রি শুরু নয়। দুর্ঘটনায় সত্যিই মূল PC হারালে সর্বশেষ যাচাই করা কপি নতুন সার্ভারে তুলুন, গোপন configuration আলাদা করে উদ্ধার করুন, কপির তারিখের পরের লেনদেন একজন দায়িত্বপ্রাপ্ত ব্যক্তির সঙ্গে মেলান, তারপরই দোকান বদলের সিদ্ধান্ত নিন।

[এক মাসের খাতায় ফিরুন](local-month.bn.md) · [সফটওয়্যারের আলাদা পরীক্ষার নিয়ম](verification.md)
