# ৭ · পরে নিজের VPS-এ দোকান চালানো

**এখন শুধু নিজের কম্পিউটারে পরীক্ষা করবেন? এই পাতা লাগবে না।** [লোকাল সেটআপ](setup-local.bn.md) ও [এক মাসের পরিকল্পনা](local-month.bn.md) অনুসরণ করুন। নিচের কাজগুলি **পরে**, দোকান ইন্টারনেটে তোলার সিদ্ধান্ত হলে। দোকানের MySQL public করবেন না। পরিবেশ পাল্টালেও একই DB, একই তথ্য ও একটিমাত্র চালু backend থাকবে।

**আপগ্রেডে পুরোনো নামগুলি রাখুন:** নিচে `-p zcommerce`, `/etc/zcommerce` ও `/opt/zcommerce` কেবল **নতুন** installation-এর উদাহরণ। পুরোনো project, env-file ও checkout path-ই ব্যবহার করুন। Project name বদলালে Compose অন্য volume তৈরি করতে পারে।

## ১. আগে বুঝে নিন কোথায় কী থাকবে

**VPS** মানে ভাড়া নেওয়া এমন একটি কম্পিউটার যেটি আপনার ল্যাপটপ বন্ধ থাকলেও চালু থাকে। **ডোমেইন** তার মনে রাখার মতো নাম। **DNS** সেই নাম থেকে ঠিকানা খুঁজে দেয়। **SSH** দিয়ে আপনি দূরের কম্পিউটারের terminal ব্যবহার করবেন। **Docker image** হল চালানোর জন্য প্যাকেট; **container** তার চলমান রূপ; **volume** হল container বদলালেও অক্ষত থাকার পৃথক ডিস্কের জায়গা। **HTTPS** মানে ব্রাউজার ও সার্ভারের মধ্যের তথ্য এনক্রিপ্টেড।

নিচের পথ **একটি নতুন Ubuntu 24.04 LTS VPS, একটি app instance** ধরে। ব্রাউজার → বাজার `https://shop.example.com` বা কর্মীদের `https://admin.example.com/admin/` → সামনের দরজা Nginx → `127.0.0.1:8080`-এ Spring/React → আপনার private MySQL (শুধু নতুন managed installation-এ `db:3306`)। VPS-এ VS Code, IntelliJ, Maven বা Node আলাদা করে বসাতে হয় না; Docker build সেগুলি ব্যবহার করে। **`shop.example.com` ও `admin.example.com` নমুনা নাম**; নিচে প্রতিবার নিজের নাম বসান। আগে চালু দোকান থাকলে নতুন installation-এর কমান্ড না দিয়ে সরাসরি ‘সংস্করণ বদল’ অংশ পড়ুন।

## ২. সার্ভার ভাড়া, প্রবেশ ও নাম বসানো

1. VPS প্রদানকারীর control panel-এ Ubuntu 24.04 LTS নিন। disk-এ MySQL, build ও backup-এর জায়গা রাখুন। কোন region, খরচ, snapshot ও recovery console পাচ্ছেন নোট করুন। অন্য backend বা database পাশাপাশি চালাবেন না।
2. নিজের PC-তে আগে SSH key না থাকলে `ssh-keygen -t ed25519` দিয়ে বানান। **পুরোনো key overwrite নয়**, passphrase রাখুন। provider-কে কেবল `.pub`-তে শেষ হওয়া *public* অংশ দিন; private ফাইল নয়। provider-এর নির্দেশ অনুযায়ী SSH key-সহ sudo ব্যবহারের অনুমতিপ্রাপ্ত account বানান। IP, account ও SSH port লিখে রাখুন।
3. নিজের PC-র terminal-এ `ssh USER@SERVER_IP` (`USER`, `SERVER_IP` **বদলে** দিন; অন্য port হলে `ssh -p PORT USER@SERVER_IP`)। প্রথমবার host key fingerprint provider-এর console-এর সঙ্গে মিলিয়ে নিন। এবার `whoami` ও `hostname` দিন। ফল VPS-এর হলে পরের কমান্ডগুলি **VPS-এই**, নিজের PC-তে নয়। `sudo` প্রশাসকের অনুমতিতে একটি কমান্ড চালায়।
4. ডোমেইনের DNS panel-এ দোকান ও কর্মীদের **দুই** নামের A record VPS-এর public IPv4-তে দিন। সত্যিই কাজ করছে এমন IPv6 না থাকলে AAAA দেবেন না। DNS বদল ছড়াতে সময় লাগে; নিজের PC-তে `nslookup shop.example.com` ও `nslookup admin.example.com`-এ সঠিক IP আসে কি দেখুন।
5. Provider-এর cloud firewall ও host firewall-এ **80/tcp, 443/tcp** এবং প্রশাসকের **সঠিক SSH port** (সম্ভব হলে কেবল আপনার IP থেকে) অনুমোদন করুন। `3306`, `5173`, `5174`, `8080` public নয়। বিদ্যমান SSH সংযোগ রেখে **দ্বিতীয় terminal থেকে login পরীক্ষা করে** ও recovery console নিশ্চিত করে তবেই firewall নীতি প্রয়োগ করুন। SSH port অনুমোদনের আগে firewall চালু করে নিজেকে আটকে ফেলবেন না।

## ৩. VPS-এ সরঞ্জাম ও প্রকল্প রাখুন

নতুন stock Ubuntu-র package ব্যবহার করলে:

```sh
sudo apt update
sudo apt install -y git curl openssl python3 docker.io docker-compose-v2 nginx certbot python3-certbot-nginx
sudo systemctl enable --now docker nginx
sudo docker compose version
```

`v2...` চাই। আগে থেকেই official Docker Engine/Compose থাকলে পাশাপাশি আরেক engine বসাবেন না। এখানে `sudo docker` ব্যবহার করা হয়েছে; Docker group কার্যত root-সম ক্ষমতা পায়।

কোড ব্যক্তিগত রিপোজিটরির। প্রয়োজনে সার্ভারের জন্য **আলাদা read-only deploy key**-এর public অংশ repo-র অনুমোদিত administrator-কে দিয়ে access দিন। নিজের personal private key সার্ভারে কপি করবেন না। নিচের SSH clone-পথে GitHub-এর host fingerprint-ও প্রথমবার অফিসিয়ালটির সঙ্গে মিলান। বিকল্প: অনুমোদিত মাধ্যমে **পরীক্ষিত release-এর source tree** এনে `/opt/zcommerce/app`-এ রাখুন। পাসওয়ার্ড/টোকেন command line বা Git URL-এ নয়।

```sh
sudo install -d -o "$USER" -g "$(id -gn)" -m 750 /opt/zcommerce
git clone git@github.com:solverbd/e-commerce.git /opt/zcommerce/app
cd /opt/zcommerce/app
git rev-parse HEAD
```

release দায়িত্বপ্রাপ্ত ব্যক্তির পরীক্ষিত commit-এর সঙ্গে SHA মিলিয়ে তবেই চলুন। `Permission denied` বা `Repository not found` হলে অনুমতি/সঠিক repo দেখুন। শুরুতেই প্রতি reboot-এ clone করতে হবে না।

## ৪. গোপন সেটিংস — প্রথম installation-এ একবার

```sh
sudo install -d -m 700 /etc/zcommerce
sudo test ! -e /etc/zcommerce/market.env && sudo install -m 600 .env.example /etc/zcommerce/market.env
sudoedit /etc/zcommerce/market.env
```

`test ! -e` আগের ফাইল ওভাররাইট রোধ করে। `sudoedit`-এ খোলা ফাইলে প্রতি লাইনে `নাম=মান` (আসল নাম ইংরেজিতে যেমন নিচে)। editor যদি nano হয়, শেষে `Ctrl+O`, Enter, `Ctrl+X`। ফাইল শুধু প্রশাসকের পড়ার অধিকার (৬০০), Git project-এর বাইরে থাকবে।

| কোন নাম | কী মান নেবেন |
|---|---|
| `COMPOSE_FILE`, `DB_URL`, `DB_USER` | MySQL আগে থেকে থাকলে `COMPOSE_FILE=compose.app.yaml` ও কনটেইনারের private network থেকে পৌঁছানো যায় এমন **ঐ** সার্ভার/schema-র JDBC URL ও user দিন। অ্যাপের জন্য DB-এর public port বা root নয়। নতুন installation-এ Docker-ই একমাত্র DB চালালে default `compose.yaml` রাখুন। |
| `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD`, `ADMIN_PASSWORD` | প্রথমটি শুধু managed MySQL-এর bootstrap-এ লাগে। বিদ্যমান DB-র জন্য তার আসল app user/password দিন। DB password আর manager password আলাদা। |
| `JWT_SECRET` | কর্মীর JWT স্বাক্ষরের জন্য `openssl rand -base64 32` দিয়ে **আলাদা** চাবি। ফাঁকা রাখলে startup-এ নতুন চাবি হয়। restart-এ আগের session ফেরে না |
| `BACKUP_KEY` | `openssl rand -base64 32`-এর পুরো এক লাইন; আলাদা গোপন কপি না থাকলে backup হারাতে পারেন |
| `STORE_BIND`, `STORE_PORT` | যথাক্রমে `127.0.0.1`, `8080`। সামনের Nginx ছাড়া কেউ সরাসরি app port পাবে না |
| `SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD` | দুটিই ফাঁকা থাকলে root login বন্ধ। চালু করতে নিজের ইমেইল ও `ADMIN_PASSWORD` থেকে পৃথক ১২–১৮০ অক্ষরের password দিন। লগইনের username `superadmin`। |
| `PUBLIC_URL` | `https://shop.example.com`-এর বদলে নিজের সম্পূর্ণ HTTPS নাম, শেষে slash নয় |
| বাহ্যিক সেবা | প্রথমে `ENABLE_LIVE_INTEGRATIONS=false`, `COURIER_ENV=disabled`, `ENABLE_LIVE_MAIL=false`। AI URL/model/key এবং provider চাবি খালি। স্বাভাবিক MySQL প্রোফাইলই রাখুন |

পূর্ণ `docker compose config` print করলে secret দেখা যেতে পারে; নিচের মতো `--quiet` দিন। লগ বা configuration কারও সঙ্গে শেয়ার করার আগে ব্যক্তিগত মান বাদ দিন।

## ৫. প্রথম build ও ভেতরের স্বাস্থ্য পরীক্ষা

নিচে `market` একটি ছোট shell function: একই project name, config ও ফাইল ব্যবহার করে। **এটি কোনো ইনস্টল করা কমান্ড নয়**, নতুন SSH session-এ function-এর লাইনটি আবার দিন। এখানে নতুন VPS-এ project `zcommerce`; পুরোনো দোকানে তার **বিদ্যমান project name** ছাড়া চালালে অন্য volume দেখাবে। কোন file চালাবে তা `market.env`-এর `COMPOSE_FILE` স্থির করে।

```sh
cd /opt/zcommerce/app
market() { sudo docker compose -p zcommerce --env-file /etc/zcommerce/market.env "$@"; }
market config --quiet
market config --services
```

বিদ্যমান MySQL হলে শুধু `market` চাই। অপ্রত্যাশিত `db` থাকলে এখানেই থেমে `COMPOSE_FILE` ঠিক করুন, তারপর:

```sh
market up -d --build
market ps
market logs --tail=50 market
market port market 8080
curl -fsS http://127.0.0.1:8080/api/store | python3 -c 'import json,sys; d=json.load(sys.stdin); assert d["demo"] is False; print("OK",len(d["products"]))'
```

`-d` মানে SSH বন্ধ করলেও পটভূমিতে চলে। প্রথম build/init-এ কয়েক মিনিট লাগতে পারে। `market` running (managed হলে `db`-ও healthy), প্রকাশিত app port `127.0.0.1:8080`, নতুন catalog হলে `OK 10`। নতুন DB-তে পণ্য/দোকান বসে; পরের শুরুতে পুরোনো অর্ডার মুছে না। Ready না হলে `market logs --tail=50 db` ও app logs দেখুন; বারবার volume ফেলে শুরু নয়।

## ৬. ডোমেইন দিয়ে HTTPS পাতা খোলা

VPS-এ `sudoedit /etc/nginx/sites-available/zcommerce` → নিচে **আপনার নিয়ন্ত্রিত দুটি পৃথক hostname** বসান। ক্রেতার origin-এ শুধু বাজারের ফাইল ও ক্রেতার API; কর্মীর origin-এ `/admin/`-এর ফাইল এবং কর্মীর API। উভয়ের পেছনে একই backend ও DB। Browser staff session এভাবে ক্রেতার origin থেকে পড়া যায় না। শুধু একই hostname-এ দুটি path রাখলে ওই সুরক্ষা হয় না। সার্ভারের JWT, role ও feature যাচাই সব ক্ষেত্রেই প্রয়োজন।

```nginx
server {
    listen 80;
    server_name shop.example.com;
    proxy_http_version 1.1;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-For $remote_addr;
    proxy_read_timeout 90s;
    location = / { proxy_pass http://127.0.0.1:8080; }
    location ~ ^/(?:index\.html$|(?:zcommerce|cherries)\.svg$|(?:assets|images)/) {
        proxy_pass http://127.0.0.1:8080;
    }
    location ~ ^/api/(?:v1/)?(?:store|products|fruits|visits|orders|coupons|payments|support|newsletter|account|vendor-directory)(?:/|$) {
        proxy_pass http://127.0.0.1:8080;
    }
    location / { return 404; }
}
server {
    listen 80;
    server_name admin.example.com;
    proxy_http_version 1.1;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-For $remote_addr;
    proxy_read_timeout 90s;
    location = / { return 302 /admin/; }
    location = /admin { return 301 /admin/; }
    location /admin/ { proxy_pass http://127.0.0.1:8080; }
    # Read-only readiness probe used by scripts/staging-check.py, not an HTML entry.
    location = /api/store { proxy_pass http://127.0.0.1:8080; }
    location ~ ^/api/(?:v1/)?(?:auth|access|staff|desk|product|vendor-directory)(?:/|$) {
        proxy_pass http://127.0.0.1:8080;
    }
    location / { return 404; }
}
```

`PUBLIC_URL` হবে **দোকানের** HTTPS নাম; payment return ও newsletter link অ্যাডমিনে পাঠাবেন না। দুটি proxy-তেই browser নিজের origin-এ `/api` ডাকে; cross-origin access খোলার প্রয়োজন নেই। আলাদা static hosting নিলেও `frontend/dist/` দোকানের `/`-এ ও `admin/dist/` কর্মীদের `/admin/`-এ বসবে, একটির HTML fallback অন্যটিতে নয়।

```sh
sudo ln -s /etc/nginx/sites-available/zcommerce /etc/nginx/sites-enabled/zcommerce
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d shop.example.com -d admin.example.com --redirect
sudo certbot renew --dry-run
curl -fsS https://shop.example.com/api/store | python3 -c 'import json,sys; assert json.load(sys.stdin)["demo"] is False; print("HTTPS OK")'
```

প্রথম link কমান্ডটি একবার। `nginx -t` ব্যর্থ হলে reload নয়, ফাইল ও বানান ঠিক করুন। Certbot আপনার নিয়ন্ত্রিত নামের certificate নেয় ও renewal প্রস্তুত করে; prompts পড়ুন। নিজের PC-তে `https://নিজের-ডোমেইন`-এ নিরাপদ সংযোগ দেখুন, কর্মীদের `https://admin.example.com/admin/`-এ **Admin sign in** আসে ও `https://shop.example.com/admin/`-এ `404` হয় নিশ্চিত করুন (নিজের hostname বসান)। `502` হলে আগে VPS-এ `127.0.0.1:8080/api/store`; certificate না হলে DNS, A/AAAA ও 80/443 যাচাই করুন। Certificate সংক্রান্ত warning অগ্রাহ্য করে password দেবেন না।

Payment এলে `/api/payments/ipn` ও `/api/payments/return/{success,fail,cancel}`-তে provider-এর POST পৌঁছাতে হবে। এগুলি static page/cache নয়। `#track`-এর মতো অংশ ব্রাউজারেই থাকে। Staging-এ access সীমিত রাখুন কিন্তু নির্দিষ্ট callback পথটি অনুমোদিত provider-এর জন্য সচল কি না পরীক্ষা করুন। Proxy-র পেছনে সব login একই IP-র rate-limit-এ পড়লে trusted proxy/client-IP নীতি দেখুন; ইন্টারনেটের যেকোনো forwarded header সত্য ধরবেন না।

## ৭. বন্ধ/চালু, রক্ষণাবেক্ষণ ও উদ্ধার

| কাজ | কী করবেন |
|---|---|
| অবস্থা দেখা | `market ps`, `market logs --since=10m market`। disk space (`df -h`), backup, TLS renewal ও service uptime পর্যবেক্ষণের দায়িত্ব ঠিক করুন |
| বন্ধ / চালু | `market stop` / `market start`; `restart: unless-stopped` reboot-এ সহায়ক। `market-data`-তে DB, `market-backups`-এ archive। **`down -v` বা volume prune নয়**, live data files কপি করে backup নয় |
| app environment বদল | `sudoedit /etc/zcommerce/market.env`, তারপর `market up -d --no-deps --force-recreate market`। সাধারণ restart ফাইলের নতুন মান নেয় না। DB password ঘোরানো হলে আগে DB-তেও সুরক্ষিত সমন্বিত পরিবর্তনের পরিকল্পনা; পুরোনো volume-এ env edit মাত্রে password বদলায় না |
| ব্যাকআপ | Project backups থেকে `Ready` archive নামিয়ে **VPS-এর বাইরের কপি** ও আলাদা key রাখুন। [DB ছাড়া কপি যাচাই](backup-restore.bn.md) করুন; স্বাভাবিক পরীক্ষায় কোনো restore নয় |

ব্যবহারের আগে manager name/email, পণ্যের আসল stock/ওজন/মূল্য, fee, সক্রিয় দোকান ও vendor password ঠিক করুন। [ভূমিকা ও অর্ডারের অনুশীলন](user-guide.bn.md) করুন। কেবল HTTPS পাতা চলা পেমেন্ট বা delivery প্রস্তুত হওয়ার প্রমাণ নয়; [নিজের অ্যাকাউন্টে স্টেজিং যাচাই](staging.bn.md) আলাদা।

## ৮. সংস্করণ বদল ও প্রয়োজনে আগেরটিতে ফেরা

1. বর্তমান commit, image digest (প্যাকেটের অপরিবর্তনীয় পরিচয়), env ও Compose project name নোট করুন। Maintenance on, auto-dispatch off; pending payment, parcel, mail মেলান এবং নতুন লেখা থামান। off-host archive নিয়ে চাবি, source ও row-count **লেখা ছাড়াই** যাচাই করুন।
2. আগে CI-র নিজস্ব MySQL-এ নতুন সংস্করণ/স্কিমার পরীক্ষা দেখুন। কুপন সংস্করণে দুই সম্পর্কিত টেবিল ও GL `5300` যোগ হয়; পুরোনো অর্ডার আবার লেখা হয় না। পুরোনো `live`-লেবেলধারী sandbox payment থাকলে **পুরোনো পরিবেশে** আগে মেলান। বাস্তব কুরিয়ারের `COURIER_ENV=production` স্পষ্ট opt-in ছাড়া চলবে না। দূরের load balancer থাকলে loopback bind-এর জন্য বেসরকারি routing আলাদা পরিকল্পনা করুন।
3. নিজের পরীক্ষিত source tree থেকে `market up -d --build`; অথবা পরীক্ষিত private registry digest ব্যবহার করলে `market.env`-এ **আসল** `MARKET_IMAGE=ghcr.io/…@sha256:…` নির্ধারণ করে অনুমোদিত registry login-সহ `market pull market`, `market up -d --no-build market`। পুরোনো DB/user/volumes একই রাখুন। ভেতরে ও HTTPS-এ health, password login, আগের রসিদ ও হিসাব মেলার পরে তবেই maintenance ছাড়ুন।
4. ব্যর্থ হলে নতুন checkout খুলবেন না। আগের যাচাই করা image/config নিয়ে ফের চালানোকে **rollback** বলে। এতে MySQL-এ ইতিমধ্যে হওয়া লেনদেন/স্কিমা ফিরে যায় না। ছাড়সহ অর্ডার হলে কুপন বোঝে না এমন পুরোনো binary দিয়ে fulfilment নয়। শুধু দুর্যোগে যাচাইকৃত কপি থেকে **খালি প্রতিস্থাপন** DB-তে ফেরানোর পরিকল্পনা নিন; চলমান তথ্যের ওপরে নয়।

### ঐচ্ছিক: স্বয়ংক্রিয় যাচাই ও প্রকাশ (CI/CD)

এটি লোকাল মাস বা হাতে VPS install-এর পূর্বশর্ত নয়। `.github/workflows/verify.yml` build, নিজস্ব ক্ষণস্থায়ী MySQL 8.4-এ Java এবং একই MySQL-এ Chromium পরীক্ষা করে। সফল **push to main** যাচাইয়ের পরে `release.yml` পরীক্ষিত commit-এর `ghcr.io/<owner>/<repo>:sha-<commit>` image প্রকাশের জন্য বানানো; PR যাচাই নিজে প্রকাশ/deploy নয়।

স্বয়ংক্রিয় deploy চাইলে কেবল বিশ্বস্ত **পৃথক** self-hosted Linux runner (`zcommerce-production` label ও repo variable `MARKET_RUNNER_LABEL=zcommerce-production`; পুরোনো runner-এ variable অনুপস্থিত থাকলে আগের `fruitpop-production` label-ই চলবে), registry access, Docker Compose v2, Python 3, curl ও reviewers-সহ সুরক্ষিত `production` environment রাখুন। repo variable `ENABLE_MARKET_DEPLOY=true`, `COMPOSE_ENV_FILE` = host-এর আগে থেকে থাকা সুরক্ষিত env-file-এর পথ (runner-এর প্রয়োজনমতো সীমিত পড়ার অনুমতি), `MARKET_COMPOSE_PROJECT` = ঠিক **বিদ্যমান** project name। pipeline tag নয়, তৈরি হওয়া **digest** pull করে, `/api/store` ও স্বাভাবিক প্রোফাইল মেলায়। readiness ব্যর্থ হলে আগের স্থানীয় image ফিরিয়ে চালানোর চেষ্টা করে; DB rollback করে না। Workflow রাখা মানেই আপনার VPS/চাবি প্রস্তুত বা deploy সফল হয়েছে এমন নয়।
