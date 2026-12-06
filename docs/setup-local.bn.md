# ১ · নিজের কম্পিউটারে প্রথমবার Z Commerce চালানো

**শেষে যা পাবেন:** ব্রাউজারে একটি দোকান, পাসওয়ার্ড দিয়ে ম্যানেজারের প্রবেশাধিকার এবং `zcommerce` নামে স্থায়ী MySQL ডেটাবেস। আজকের রসিদ কালও পাওয়া যাবে। লোকাল, হাতে পরীক্ষা ও পরে প্রোডাকশনেও এটিই রাখবেন। আগে থেকে আপনার ডেটা অন্য MySQL schema-তে (যেমন `fruitpop`) থাকলে তার নাম/সংযোগ অপরিবর্তিত রাখুন; ধাপ ২–৩-এ নতুন কিছু বানাবেন না। **এই পথে Docker, VPS, ডোমেইন বা কোনো পেমেন্ট চাবি লাগবে না।**

পড়া ও কাজ করার ক্রম: সফটওয়্যার বসান → কোড খুলুন → খালি ডেটাবেস ও তার ব্যবহারকারী বানান → পর্দার ফাইল তৈরি করুন → Java চালান → React চালান → প্রথম অর্ডার মিলিয়ে দেখুন। প্রতিটি ধাপের শেষে কী দেখার কথা তা দেওয়া আছে। কোথাও ভুল হলে সেখানেই থামুন; সব মুছে আবার শুরু করবেন না।

## ধাপ ০ — কোথায় কী লিখবেন?

1. **ব্রাউজার:** Chrome, Edge বা Firefox-এর উপরের ঠিকানার ঘরে `http://...` লিখবেন। এটি Google-এ খোঁজার বিষয় নয়।
2. **টার্মিনাল:** Windows-এ Start-এ `PowerShell` লিখে সাধারণ ব্যবহারকারী হিসেবে খুলুন। Mac-এ Terminal, Linux-এ আপনার Terminal খুলুন। এক লাইন লিখে Enter, সেটি শেষ হলে পরের লাইন। `$`, `PS C:\…>` বা `mysql>` ধরনের *প্রম্পট* কপি করবেন না।
3. **MySQL-এর নিজস্ব পর্দা:** পরে `mysql` প্রোগ্রামে ঢুকলে `mysql>` দেখাবে। শুধু `sql` লেখা বাক্সের নির্দেশ এখানে দেবেন। প্রতিটি SQL বাক্যের শেষে `;` লাগে। বের হতে `exit`।
4. **কোন অংশ আপনার?** মূল ধাপ Windows-এর উদাহরণসহ; Mac/Linux-এর আলাদা কমান্ড শুধু সেই সিস্টেমে দিন। পথের মধ্যে ‘আপনার নাম’/‘নিজের মান’ লেখা থাকলে নিজের কম্পিউটারের মান বসাবেন। ফোল্ডারের নামে ফাঁকা জায়গা থাকলে কমান্ডে পথটি উদ্ধৃতি চিহ্নে রাখুন।

## ধাপ ১ — প্রয়োজনীয় সফটওয়্যার বসান (একবার)

নিজের অপারেটিং সিস্টেম এবং প্রসেসর (যেমন Windows x64, Apple Silicon/ARM64) মেলান। অফিসিয়াল সাইট থেকে নিন। প্রথমবার প্যাকেজ নামাতে ইন্টারনেট, ডিস্কে সফটওয়্যার **ও** এক মাসের ডেটা/ব্যাকআপের জন্য ফাঁকা জায়গা রাখুন।

| কী বসাবেন | কেন / ইনস্টল করার সময় কী বাছবেন | নতুন টার্মিনালে যাচাই |
|---|---|---|
| [Git](https://git-scm.com/downloads) | অনুমোদিত রিপোজিটরির ফাইল একসঙ্গে নামায়। Windows installer-এ command line থেকে Git ব্যবহারের বিকল্প রাখুন | `git --version` |
| [Node.js](https://nodejs.org/en/download) **22.x, অন্তত 22.12** | React-এর সরঞ্জাম চালায়। Node-এর সঙ্গেই npm আসে; Windows installer-এ `Add to PATH` রাখুন | `node -v`-তে `v22.…`; `npm -v`-তে সংখ্যা |
| [JDK 21](https://adoptium.net/temurin/releases/?version=21) | Java চালানো **ও কম্পাইল** করার কিট। JRE নয়, JDK নিন। Windows MSI-তে PATH ও `JAVA_HOME` সেট করার বিকল্প থাকলে দিন | `java -version` **ও** `javac -version`-এ 21 |
| [IntelliJ IDEA](https://www.jetbrains.com/idea/download/) | ব্যাকএন্ডের কোড খুলে Run/Debug করবেন। সাধারণ Java **Application** দিয়েই হবে | অ্যাপ খুললে `Open` দেখা যায় |
| [VS Code](https://code.visualstudio.com/download) | React-এর ফাইল ও টার্মিনাল একই জানালায় পাবেন | File → Open Folder দেখা যায় |
| [MySQL Community **Server** 8.4](https://dev.mysql.com/downloads/mysql/) | স্থায়ী ডেটা রাখার সেবা। শুধু Workbench (ডেটা দেখার সরঞ্জাম) ইনস্টল করলে সার্ভার হয় না | নিচের ধাপ ২-তে সংযোগ দিয়ে যাচাই |
| [Maven 3.9.x](https://maven.apache.org/download.cgi) | টার্মিনাল থেকে Java-র স্বয়ংক্রিয় টেস্ট চালাতে লাগবে। শুরুতে IntelliJ-এর **Bundled Maven** দিয়েই অ্যাপ চালাতে পারবেন | আলাদা করে বসালে `mvn -v`-তে 3.9.x ও Java 21 |

**ইনস্টলার আগে কখনো চালাননি?** Windows-এ ডাউনলোড করা `.msi`/`.exe` ডাবল-ক্লিক → প্রকাশক/সফটওয়্যারের নাম মিলিয়ে Next → Install → Finish। Node/npm ও JDK-এর ক্ষেত্রে উপরের PATH নির্বাচনটি বাদ দেবেন না। Mac-এ অফিসিয়াল `.pkg` installer অনুসরণ করুন; IDE-র `.dmg` খুললে অ্যাপটিকে Applications-এ নিন। Ubuntu-তে Git/JDK-এর জন্য `sudo apt update` ও `sudo apt install git openjdk-21-jdk`, Node-এর জন্য অফিসিয়াল ডাউনলোড পাতার Linux-এ Node 22 বসানোর নির্দেশ নিন (`apt`-এর পুরোনো Node দিয়ে শুরু নয়)। React বা Spring Boot নামে আলাদা সফটওয়্যার খুঁজে বসাতে হবে না—প্রকল্প থেকেই সঠিক সংস্করণ আসবে।

**PATH** হল কমান্ড খুঁজতে কম্পিউটার যে ফোল্ডারগুলি দেখে। Windows-এ টার্মিনাল `mvn` না চিনলে Maven-এর **binary zip** খুলে রাখুন, যেমন `C:\Tools`-এর ভেতরে। Start → `Edit environment variables for your account` → `Path` → Edit → New-তে খোলা Maven ফোল্ডারের **`bin`**-এর পুরো পথ দিন। `JAVA_HOME`-এ JDK ফোল্ডার (শেষে `bin` নয়), আর `Path`-এ `%JAVA_HOME%\bin` দিন। বিদ্যমান `Path` মুছবেন না। **টার্মিনাল ও IDE বন্ধ করে নতুন করে খুলে** সংস্করণ দেখুন। PowerShell-এ `npm.ps1 cannot be loaded` এলে `npm.cmd -v` ব্যবহার করুন; কম্পিউটারের নিরাপত্তানীতি বন্ধ করার দরকার নেই। নিচে `npm`-এর বদলে Windows-এ সর্বত্র `npm.cmd` চলবে।

## ধাপ ২ — স্থানীয় MySQL সার্ভার প্রস্তুত ও চালু করুন

**Windows (নতুন ইনস্টল):**

1. MySQL Server 8.4-এর MSI চালান। ইনস্টল শেষে MySQL Configurator খুলুন। শুধু নিজের মেশিনে পরীক্ষার জন্য `Development Computer`, TCP/IP পোর্ট `3306` রাখুন। **Open Windows Firewall ports for network access** বাছবেন না। আগে থেকেই MySQL থাকলে দ্বিতীয় সার্ভার একই পোর্টে বসাবেন না।
2. `root`-এর জন্য শক্ত, আলাদা পাসওয়ার্ড বানিয়ে নিজের পাসওয়ার্ড ম্যানেজারে রাখুন। এটি **MySQL প্রশাসকের**, দোকানের ম্যানেজারের নয়। Windows Service হিসেবে নিবন্ধন ও স্বয়ংক্রিয় চালু রাখুন; Configurator-এ দেখানো service-এর নাম নোট করুন → Execute/Finish।
3. Start → `Services` → ঐ MySQL service-এ `Running` দেখুন। শুধু নিজের PC-তে শোনার জন্য MySQL-এর সক্রিয় `my.ini`-এর `[mysqld]` অংশে `bind-address=127.0.0.1` রাখুন (X Protocol চালু থাকলে `mysqlx-bind-address=127.0.0.1`-ও)। আগে ফাইলের কপি রাখুন, একই অপশন দুবার নয়। service-এর Properties-এ `--defaults-file` থাকলে সেটিই সক্রিয় ফাইল। পরিবর্তন করলে প্রশাসক হিসেবে service restart করুন। অফিসের পরিচালিত PC হলে IT-র সহায়তা নিন।
4. `mysql --version` চালান। কমান্ড না চিনলে MySQL Server-এর `bin` PATH-এ যোগ করুন বা Start থেকে **MySQL Command Line Client** খুলুন। সরাসরি PowerShell থেকেও সম্ভব, যেমন `& "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -p`।

**Ubuntu 24.04-এ:** ডিস্ট্রিবিউশনের MySQL 8.x-ও চলে। নতুন মেশিনে `sudo apt update`, `sudo apt install mysql-server mysql-client`, তারপর `sudo systemctl enable --now mysql`। `systemctl status mysql`-তে `active (running)` চাই (`q` দিয়ে বের হন)। স্থানীয় socket প্রশাসক সেট করা থাকলে `sudo mysql` দিয়ে প্রবেশ করুন। সার্ভারের `[mysqld]`-এ loopback binding রাখুন; সাধারণত `/etc/mysql/mysql.conf.d/mysqld.cnf`।

**macOS-এ:** নিজের প্রসেসরের MySQL Community Server প্যাকেজ খুলে installer শেষ করুন, প্রশাসকের পাসওয়ার্ড রাখুন। ইনস্টলারের MySQL প্যানেল/সেবা থেকে Server চালু করুন। টার্মিনালে `mysql` না পেলে `/usr/local/mysql/bin/mysql -u root -p` চেষ্টা করুন। এই ইনস্টলেও বাইরের নেটওয়ার্কের জন্য DB খুলবেন না।

**যাচাই:** টার্মিনালে `mysql -h 127.0.0.1 -P 3306 -u root -p` (অথবা Ubuntu-র `sudo mysql`)। `-h` সার্ভারের ঠিকানা, বড় `-P` পোর্ট, `-u` ব্যবহারকারীর নাম; ছোট `-p` পাসওয়ার্ড চাইবে। `-p`-এর পরে পাসওয়ার্ড লিখবেন না; Enter-এর পর গোপন প্রম্পটে দিন। টাইপ করার সময় অক্ষর না দেখানো স্বাভাবিক। `mysql>` এলে `SELECT VERSION();` দিন। 8.x না এলে কোন সার্ভারে ঢুকেছেন দেখুন। রাউটারে port forwarding বা firewall-এ `3306` খোলার কোনো ধাপ নেই। স্বাভাবিক প্রোফাইলে MySQL অপ্রাপ্য হলে অ্যাপ ত্রুটি দেবে; নীরবে অন্য কোনো অস্থায়ী DB-তে যাবে না।

## ধাপ ৩ — মাসের খাতা ও শুধু তার জন্য একজন DB ব্যবহারকারী

**শুধু প্রথমবার**, আগের ধাপের প্রশাসকের `mysql>` পর্দায় প্রথমে দেখুন:

```sql
SHOW DATABASES LIKE 'zcommerce';
```

নতুন ইনস্টলে খালি ফল। **আগেই নিজের দোকানের DB থাকলে `CREATE` চালাবেন না**—তার স্বাভাবিক সংযোগে ঢুকে `SELECT DATABASE(), @@server_uuid;` দিয়ে সঠিক DB শনাক্ত করে সেই সংযোগ নিন। অন্যের একই নামের schema ব্যবহার করবেন না। সম্পূর্ণ নতুন দোকান হলেই নিচের তিনটি বাক্য **একটি করে** চালান:

```sql
CREATE DATABASE zcommerce CHARACTER SET utf8mb4;
CREATE USER 'zcommerce'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES ON `zcommerce`.* TO 'zcommerce'@'127.0.0.1';
```

- `utf8mb4` বাংলা লেখা রাখতে পারে। `CREATE USER` নতুন এলোমেলো পাসওয়ার্ড একবার **ফলাফলে** দেখায়। সেটি ব্যক্তিগতভাবে সংরক্ষণ করুন: এটাই পরে `DB_PASSWORD`। শেষ বাক্য শুধু এই খাতায় অ্যাপকে টেবিল তৈরি, সম্পর্ক রাখা ও ডেটা ব্যবহারের অধিকার দেয়। অ্যাপকে `root` বা সব ডেটাবেসের অনুমতি দেবেন না।
- `exit` দিয়ে বেরিয়ে **নতুন ব্যবহারকারী হিসেবে** সংযোগ করুন:

```sh
mysql -h 127.0.0.1 -P 3306 -u zcommerce -p zcommerce
```

```sql
SELECT DATABASE(), CURRENT_USER();
SHOW TABLES;
```

ফলে `zcommerce`, `zcommerce@127.0.0.1` এবং প্রথম চালুর আগে খালি টেবিল তালিকা পাবেন। **ঠিক আছে**: Spring Boot নিজেই `schema.sql` চালাবে। টেবিল বা অর্ডার হাতে বসাতে হবে না। `exit` দিন।

## ধাপ ৪ — কোডের একটি কপি ও ব্যক্তিগত ফোল্ডার

অনুমতিযুক্ত GitHub অ্যাকাউন্টে প্রবেশ করে `solverbd/e-commerce` দেখা যাচ্ছে কি না নিশ্চিত করুন। Windows PowerShell-এর উদাহরণ:

```powershell
New-Item -ItemType Directory -Force "$HOME\Projects" | Out-Null
Set-Location "$HOME\Projects"
git clone https://github.com/solverbd/e-commerce.git
Set-Location e-commerce
Get-ChildItem
```

Mac/Linux-এ একই কাজ:

```sh
mkdir -p "$HOME/Projects"
cd "$HOME/Projects"
git clone https://github.com/solverbd/e-commerce.git
cd e-commerce
ls
```

`clone` লাগবে **একবার**। ব্যক্তিগত রিপোজিটরিতে Git আপনার ব্রাউজারে অনুমোদন চাইতে পারে; চাবি বা টোকেন URL-এ লিখবেন না। ইতিমধ্যে কপি থাকলে শুধু সেই ফোল্ডার খুলুন। প্রয়োজনে অনুমোদিত অ্যাকাউন্ট থেকে **Code → Download ZIP** নিয়ে আগে Extract করুন। `package.json`, `backend`, `frontend`, `docs` **পাশাপাশি** যে ফোল্ডারে, সেটিই প্রকল্পের মূল বা *root*। Git দিয়ে নিলে `git rev-parse --short HEAD`-এর ফল টেস্ট খাতায় লিখুন; ZIP হলে ডাউনলোডের তারিখ ও সংস্করণ লিখুন।

ব্যাকআপ ও ব্যক্তিগত নোট প্রকল্পের **বাইরে** রাখুন। Windows-এ `New-Item -ItemType Directory -Force "$HOME\ZCommercePrivate\backups"` দিন; Mac/Linux-এ `mkdir -p -m 700 "$HOME/ZCommercePrivate" "$HOME/ZCommercePrivate/backups"`। নিজের অ্যাকাউন্ট ছাড়া কাউকে এতে প্রবেশাধিকার দেবেন না। Windows Explorer/Finder থেকে **backups** ফোল্ডারের পুরো পথ নোট করুন।

## ধাপ ৫ — VS Code-এ প্রথম প্রস্তুতি

1. VS Code → **File → Open Folder** → আগের ধাপের প্রকল্পের মূল ফোল্ডার। আপনার নিজের যাচাই করা কোড হলেই workspace-টি বিশ্বাস করার অনুমতি দিন।
2. **Terminal → New Terminal**। তালিকায় `package.json` আছে নিশ্চিত করে দিন:

```sh
npm ci
npm run build
```

প্রথম কমান্ড `package-lock.json` দেখে নির্দিষ্ট সংস্করণের লাইব্রেরি `node_modules`-এ নামায়। শেষ না হওয়া পর্যন্ত দ্বিতীয়টি নয়। দ্বিতীয়টি তৈরি মার্কেটপ্লেস `frontend/dist/`-এ, স্বতন্ত্র অ্যাডমিন `admin/dist/`-এ এবং ব্যাকআপের জন্য সোর্সের প্যাকেট `backend/target/backup-resources/backup/project.zip`-এ রাখে। **এটি এখনো দোকান চালু করেনি**। IDE পদ্ধতিতেও ব্যাকআপ নেওয়ার আগে এই build দরকার। `mvn clean` দিয়ে `target` মুছে ফেললে আবার build করুন।

## ধাপ ৬ — IntelliJ IDEA-তে Spring Boot-এর স্থায়ী চালানোর সেটিং

1. IDEA-র Welcome → **Open** (অথবা File → Open) → `e-commerce/backend/pom.xml` → **Open as Project**। `pom.xml` হল Maven-এর Java লাইব্রেরির তালিকা। নিচে download/indexing শেষ হতে দিন। Maven প্যানেলে প্রয়োজনে **Reload All Maven Projects** চাপুন।
2. **File → Project Structure → Project SDK**: JDK 21। তালিকা খালি হলে Add SDK → ইনস্টল করা JDK ফোল্ডার। Settings → Build Tools → Maven-এ Bundled Maven, importer/runner-এর JDK-ও Project SDK দিন।
3. **Run → Edit Configurations → + → Application**। নাম দিন `Z Commerce Local Month`। Main class: `com.zeronotzeroit.zcommerce.ZCommerceApplication`; classpath/module: `backend/pom.xml` থেকে আসা `zcommerce` মডিউল। Working directory: আপনার **`e-commerce/backend`** ফোল্ডারটি নির্বাচন করুন। বিকল্প: ঐ Java ফাইলের `main`-এর পাশে সবুজ ত্রিভুজ থেকে configuration বানিয়ে **চালানোর আগে** Edit করুন।
4. **Environment variables**-এর তালিকা সম্পাদক খুলুন (প্রয়োজনে Modify options থেকে দেখান)। নিচের প্রতি সারি একটি Name/Value; মানে উদ্ধৃতি চিহ্ন নয়। `Store as project file` চালু করবেন না। স্থানীয় IDE-র setting মানেই এনক্রিপ্টেড ভান্ডার নয়; PC-র account লক রাখুন, `.idea` ফোল্ডার শেয়ার করবেন না। এই তালিকা IDEA-র **ঐ Run**-এর; VS Code-এ `.env` বানালেই Java তা পড়বে না।

| Name (হুবহু) | Value / কোথা থেকে নেবেন |
|---|---|
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/zcommerce?connectionTimeZone=UTC&characterEncoding=UTF-8` |
| `DB_USER` | `zcommerce` |
| `DB_PASSWORD` | ধাপ ৩-এ MySQL যে মান দিয়েছে |
| `ADMIN_PASSWORD` | ম্যানেজারের জন্য **অন্য** নতুন পাসওয়ার্ড, অন্তত ১২ অক্ষর (সীমা ১৮০)। স্থানীয় টার্মিনালে `node -p "require('node:crypto').randomBytes(24).toString('hex')"` দিয়ে তৈরি করতে পারেন |
| `SUPER_ADMIN_EMAIL` ও `SUPER_ADMIN_PASSWORD` | ঐচ্ছিক Super Admin-এর নিজের ইমেইল ও ১২–১৮০ অক্ষরের পৃথক পাসওয়ার্ড। `ADMIN_PASSWORD` নয়। বন্ধ রাখতে দুটিই ফাঁকা। |
| `JWT_SECRET` | ঐচ্ছিক; খালি থাকলে startup-এ নতুন JWT signing key হয়। স্থায়ী মান ও login/session নিয়ম [ব্যাকএন্ড অধ্যায়ে](backend-architecture.bn.md) |
| `BACKUP_KEY` | স্থানীয় টার্মিনালে **একবার** `node -p "require('node:crypto').randomBytes(32).toString('base64')"`। ফল পুরোটা রাখুন, শেষের `=` বাদ নয়। মাসজুড়ে একই চাবি; আলাদা নিরাপদ কপি রাখুন |
| `BACKUP_DIR` | ধাপ ৪-এর **পুরো** পথ, যেমন নিজের `C:\Users\…\ZCommercePrivate\backups` বা `/home/…/ZCommercePrivate/backups`। উদাহরণের `…` নয়, নিজের আসল পথ দিন |
| `SERVER_ADDRESS` | `127.0.0.1` — শুধু এই কম্পিউটার থেকে ব্যাকএন্ডে ঢুকতে পারবেন |
| `PORT` | `8080` |
| `ENABLE_LIVE_INTEGRATIONS` | `false` |
| `COURIER_ENV` | `disabled` |
| `ENABLE_LIVE_MAIL` | `false` |

**ফাঁকা থাকবে:** Active profiles / `SPRING_PROFILES_ACTIVE`। স্বাভাবিক প্রোফাইলই MySQL চায়। বাইরের সেবার `PUBLIC_URL`, পেমেন্ট/কুরিয়ার চাবি, নিউজলেটার চাবি, `AI_CHAT_URL`, `AI_CHAT_KEY`, `AI_CHAT_MODEL` দেবেন না। আগে মেশিনে অন্য প্রকল্পের এ-জাতীয় variable বসানো থাকলে যাতে এই Run-এ না আসে তা যাচাই করুন। অ্যাপের আলাদা test datasource নেই। পাসওয়ার্ড/চাবিসহ পর্দার ছবি শেয়ার করবেন না।

5. Apply → OK → ঐ নাম বেছে সবুজ **Run**। Run console-এ Tomcat-এর `8080`, অ্যাপ শুরু হওয়ার বার্তা এবং চলমান process দেখবেন। লাল Stop চাপবেন না।
6. **ব্রাউজারে** `http://127.0.0.1:8080/api/store` খুলুন। লেখা ও বন্ধনীর মধ্যে `products`, `areas`, **`"demo":false`** এবং নতুন দোকানে **`"onlinePayment":false`** খুঁজুন (`Ctrl+F`)। এটি তথ্যের ফরম্যাট *JSON*, ভাঙা ওয়েবপেজ নয়। শুধু `8080/`-এ দোকানের ছবি না আসা এই দুই-IDE পদ্ধতিতে স্বাভাবিক। ভুল প্রোফাইল হলে এখানেই থেমে configuration ঠিক করুন।

**আগে থেকেই live দোকান থাকলে:** চালু backend-এর পাশে দ্বিতীয়টি চালাবেন না। নিচের পরীক্ষার অর্ডারও বাস্তব খাতায় লেখা হবে। সেই ক্ষেত্রে অর্ডার না দিয়ে [read-only যাচাই](verification.md) করুন।

## ধাপ ৭ — VS Code-এ React চালিয়ে কেনাকাটা

আগের VS Code terminal-এ, **প্রকল্পের মূলে** দিন:

```sh
npm run dev -- --host 127.0.0.1 --strictPort
```

টার্মিনাল চালু রাখুন। **`http://127.0.0.1:5173`** খুলুন। `5173` থেকে `/api`-র অনুরোধ Vite নিজেই `8080`-এ পাঠায়। JavaScript ফাইলে DB password বা API address বসাবেন না। সবসময় একই ঠিকানা ও ব্রাউজার ব্যবহার করলে সেই ডিভাইসের কার্ট/সাম্প্রতিক রসিদ পাওয়া সহজ হবে।

কর্মীদের অ্যাপ চালাতে **দ্বিতীয়** VS Code terminal-এ একই প্রকল্পের মূলে দিন:

```sh
npm run dev:admin -- --host 127.0.0.1 --strictPort
```

**`http://127.0.0.1:5174/admin/`** খুলুন। এটি `5173`-এর বাজার নয়; ক্রেতার ব্রাউজারেও এই আলাদা পোর্টের session থাকে না। দুটো Vite-ই একই `8080`-এ `/api` পাঠায়। Compose পদ্ধতিতে Vite লাগে না; অ্যাডমিনের ঠিকানা `http://127.0.0.1:8080/admin/` (অন্য `STORE_PORT` হলে সেটি দিন)।

**প্রথম সাফল্যের পরীক্ষা:**

1. অ্যাডমিনে **Username** `manager` ও **Workspace password**-এ `ADMIN_PASSWORD` দিয়ে **Sign in**। `superadmin`-এর জন্য [পৃথক সেটআপ](user-guide.bn.md) লাগবে। **Store health**-এ database engine `MySQL`; **Integrations**-এ সব সংযোগ বন্ধ; **Site settings**-এ `Automatic delivery booking` বন্ধ।
2. [ব্যবহারবিধির প্রথম অর্ডার](user-guide.bn.md) অনুসরণ করে একটি COD অর্ডার দিন। `ZC-…` রসিদ নম্বর ও মোট লিখে রাখুন। Orders-এ একই নম্বর খুঁজুন।
3. ধাপ ৩-এর মতো `zcommerce` দিয়ে `zcommerce`-এ ঢুকে **শুধু পড়ার** এই পরীক্ষা করুন:

```sql
SELECT DATABASE();
SELECT id, status, subtotal, delivery, total FROM market_orders ORDER BY created_at DESC LIMIT 3;
```

নতুন `ZC-…` ও মোট মিলে গেলে ব্রাউজার নয়, MySQL-এ সত্যিই অর্ডারটি রয়েছে। **আজই [প্রথম ব্যাকআপ](backup-restore.bn.md) নিন।**

## বন্ধ করে পরের দিন ফের চালানো

অসমাপ্ত ফর্ম আগে সংরক্ষণ করুন। দুই React terminal-এ `Ctrl+C`, IDEA-তে Stop। MySQL service চালু থাকলেও সমস্যা নেই। PC বন্ধ করলে দোকান চলবে না, কিন্তু ডিস্কের DB মুছে যায় না। পরদিন **MySQL service → একই IDEA configuration Run → একই ফোল্ডারে VS Code-এ ধাপ ৭-এর কমান্ড**। আবার clone, `CREATE DATABASE` বা নতুন চাবি তৈরি নয়। ম্যানেজারকে আবার প্রবেশ করতে হতে পারে; গতকালের `ZC-…` খুঁজে পাওয়াই স্থায়িত্বের পরীক্ষা। এবার [এক মাসের দিনপঞ্জি](local-month.bn.md) অনুসরণ করুন।

## আটকে গেলে — লক্ষণ থেকে কারণ খুঁজুন

| কী দেখছেন | কোন জায়গাটি আগে দেখবেন |
|---|---|
| `Repository not found` বা ওয়েব লিংকে `404` | ঠিক অ্যাকাউন্টে ব্যক্তিগত রিপোজিটরির অনুমতি আছে কি? নিজের ডাউনলোডে `docs` ফোল্ডার সরাসরি খোলা যায় |
| `command not found` / `not recognized` | নাম ও PATH ঠিক? installer শেষ করে নতুন terminal খুলেছেন? `java` ঠিক হলেও `javac`-এর সংস্করণ দেখুন |
| `Unknown database` / `Access denied` | ধাপ ৩-এর একই host/port/user দিয়ে CLI login পরীক্ষা। `DB_PASSWORD` ম্যানেজারের পাসওয়ার্ড নয়। IDEA-তে সংশোধন করে Stop/Run |
| `Public Key Retrieval is not allowed` | আগে সঠিক MySQL 8 TLS/driver ও loopback নিশ্চিত করুন। **শুধু এই ব্যক্তিগত loopback পরীক্ষায়** প্রয়োজনে `DB_URL`-এর শেষে `&allowPublicKeyRetrieval=true` যোগ করুন; দূরের DB-র TLS বন্ধ করবেন না |
| Maven import লাল / dependency নামছে না | `pom.xml` প্রকল্প খুলেছেন? JDK, ইন্টারনেট/প্রতিষ্ঠানের অনুমোদিত proxy দেখুন; Reload Maven। TLS যাচাই বন্ধ নয় |
| `ENOENT ... package.json` | ভুল ফোল্ডারে npm চলছে; `frontend` বা `backend` নয়, এক ধাপ উপরে `package.json` আছে যেখানে |
| `port ... in use` | একই IDEA Run/React terminal বা Compose আগেই চলছে? আগে সেই **নিজের** process স্বাভাবিকভাবে থামান; অচেনা process বন্ধ নয় |
| `ECONNREFUSED`, দোকান খালি বা API পাওয়া যাচ্ছে না | আগে `8080/api/store`, তারপর `5173`। Java console-এ প্রথম কারণ (`Caused by`) দেখুন; DB/service ঠিক করুন, প্রদর্শনী মোডে বদলাবেন না |
| পাসওয়ার্ড ছাড়াই manager খুলছে | পুরোনো session বাদ দিতে private window-তে দেখুন; `/api/store`-এ `demo` অবশ্যই `false`। ভুল configuration-এ কোনো মাসিক ডেটা দেবেন না |
| restart-এর পর দোকান নতুন মনে হচ্ছে | `DB_URL`, `SELECT DATABASE()`, app user ও আগের order ID মেলান। browser বদলালে saved cart ফাঁকা হতে পারে। DB খালি বা পুনরায় তৈরি করবেন না |
| ব্যাকআপ `Failed` | key ৩২ বাইটের Base64 কি না, writable `BACKUP_DIR`, ফাঁকা disk, working directory ও ধাপ ৫-এর `project.zip` দেখুন |
