# VPS-এ FruitPop: private MySQL, HTTPS ও স্থায়ী ডেটা

এটি **একটি app instance**-এর উদাহরণ: Ubuntu 24.04 LTS + Docker Compose v2 + host Nginx + Let's Encrypt। Browser → `https://shop.example.com` → Nginx → `127.0.0.1:8080` → Spring/React → private `db:3306`। VPS-এ Node, IntelliJ বা Maven লাগবে না; multi-stage Dockerfile সেগুলি দিয়ে build করে। নিচের domain/path নিজেরটি দিয়ে বদলান। নতুন server দিয়ে শুরু করুন; বিদ্যমান দোকান upgrade করলে আগে নিচের **Upgrade** পড়ুন।

## ১. নেটওয়ার্ক ও runtime

- SSH key-সহ sudo user রাখুন। domain-এর DNS A record VPS-এর public IPv4-এ দিন; ব্যবহারযোগ্য IPv6 থাকলেই AAAA দিন। cloud firewall ও host firewall-এ HTTP 80/HTTPS 443 এবং **শুধু আপনার SSH port** অনুমোদন করুন। 3306, 5173, 8080 বাইরে খুলবেন না। SSH access পরীক্ষা না করে firewall enable করবেন না।
- distro-র Docker packages ব্যবহার করলে (আগেই official Docker CE থাকলে দ্বিতীয় engine বসাবেন না):

```sh
sudo apt update
sudo apt install -y git curl openssl python3 docker.io docker-compose-v2 nginx certbot python3-certbot-nginx
sudo systemctl enable --now docker nginx
sudo docker compose version
```

এখানে `sudo docker` ব্যবহার করেছি। `docker` group মূলত root-এর সমান ক্ষমতা দেয়। build-এর জন্য RAM/disk পর্যাপ্ত রাখুন বা CI-তে তৈরি **যাচাই করা image digest** ব্যবহার করুন। staging ও production-এ পৃথক database, Compose project, domain, env-file, key ও backup রাখুন।

## ২. কোড ও server-only configuration

```sh
sudo install -d -o "$USER" -g "$(id -gn)" -m 750 /opt/fruitpop
git clone https://github.com/solverbd/e-commerce.git /opt/fruitpop/app
cd /opt/fruitpop/app
git rev-parse HEAD   # রিলিজের পরীক্ষিত commit-এর সঙ্গে মিলিয়ে নিন
sudo install -d -m 700 /etc/fruitpop
sudo install -m 600 .env.example /etc/fruitpop/market.env   # শুধু নতুন installation-এ
sudoedit /etc/fruitpop/market.env
```

- `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD`, `ADMIN_PASSWORD`-এ **তিনটি পৃথক random** দিন (`openssl rand -hex 32` প্রতিটির জন্য; clipboard/terminal নিরাপদ রাখুন)। `.env`-তে কোনো উদাহরণ password অপরিবর্তিত রাখবেন না। DB root শুধু DB admin-এ ব্যবহৃত হয়।
- `STORE_BIND=127.0.0.1`, `STORE_PORT=8080`, `PUBLIC_URL=https://shop.example.com` (শেষে slash নয়)। `BACKUP_KEY` = `openssl rand -base64 32`-এর output; encrypted archive-এর বাইরে offline escrow রাখুন।
- প্রথম start-এ `ENABLE_LIVE_INTEGRATIONS=false`, `ENABLE_LIVE_MAIL=false`, AI URL/key/model খালি। **`SPRING_PROFILES_ACTIVE=demo` দেবেন না।** Staging verification শেষ না করে production payment/courier চালু করবেন না। `.env` Git, source ZIP, CI logs বা support chat-এ যাবে না। Compose-এর পূর্ণ rendered config-এ secret দেখা যেতে পারে; যাচাইয়ে `--quiet` ব্যবহার করুন।

## ৩. Build, start ও smoke check

নিচের shell function-টি একই terminal-এ সংজ্ঞায়িত করুন। পরে নতুন SSH session-এ আবার দিন। **project name পরিবর্তন করলে নতুন volumes দেখা যাবে**। আগে থেকে চলা deployment-এ তার বর্তমান project name-ই ব্যবহার করুন।

```sh
cd /opt/fruitpop/app
market() { sudo docker compose -p fruitpop --env-file /etc/fruitpop/market.env -f /opt/fruitpop/app/compose.yaml "$@"; }
market config --quiet
market up -d --build
market ps
market logs --tail=50 market
curl -fsS http://127.0.0.1:8080/api/store | python3 -c 'import json,sys; s=json.load(sys.stdin); assert s["demo"] is False; print("OK; fruits:",len(s["products"]))'
```

Feature release এখনো `main`-এ না থাকলে clone-এর বদলে একই পরীক্ষিত source tree ব্যবহার করুন; deployment-এর SHA মিলিয়ে নিন। প্রথম build/DB init-এ সময় লাগে। `db` healthy ও `market` running চাই। `market port market 8080`-এ `127.0.0.1:8080`; DB-র host port নেই। App private MySQL user দিয়ে schema/seed একবার বসায়। DB অপ্রাপ্য হলে app-কে demo-তে নামাবেন না।

## ৪. DNS, Nginx ও TLS

`/etc/nginx/sites-available/fruitpop`-এ নিজের domain দিয়ে:

```nginx
server {
    listen 80;
    server_name shop.example.com;
    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-For $remote_addr;
        proxy_read_timeout 90s;
    }
}
```

```sh
sudo ln -s /etc/nginx/sites-available/fruitpop /etc/nginx/sites-enabled/fruitpop   # একবার
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d shop.example.com --redirect
sudo certbot renew --dry-run
curl -fsS https://shop.example.com/api/store | python3 -c 'import json,sys; assert json.load(sys.stdin)["demo"] is False; print("HTTPS OK")'
```

`/` ও `/api/` **একই origin**। `/api/payments/ipn` এবং `/api/payments/return/{success,fail,cancel}`-এ provider-এর POST ঢুকতে হবে; এগুলিকে static route, blanket Basic Auth বা cache-এ ঢেকে দেবেন না। `#manage` ইত্যাদি hash browser-এ ব্যবহৃত হয়, Nginx-এ আলাদা rewrite নয়। Staging-এ operator ছাড়া কেউ checkout না করতে পারে এমন access control রাখুন, কিন্তু যাচাইকৃত callback paths-এ gateway পৌঁছাতে পারবে কি না পরীক্ষা করুন। Proxy পেছনে rate-limit hits এক IP-তে জমলে trusted proxy/client-IP configuration পর্যালোচনা করুন; public forwarded header অন্ধভাবে বিশ্বাস করবেন না।

**হস্তান্তরের আগে:** private window-এ দোকান খুলুন → manager login-এ password চাইতে হবে → Site settings-এ নাম, support email, charges, vendor mode দিন → Inventory-তে seed weight/price/stock, Vendor shops-এ password ঠিক করুন। লোকাল বা staging-এ [কেনা থেকে ডেলিভারি](user-guide.bn.md) পুরোটা চালান। Real provider mode-এর আগে [স্টেজিং গেট](staging.bn.md) পূরণ করুন।

## ৫. দৈনন্দিন কাজ, backup, upgrade ও rollback

| কাজ | পদ্ধতি |
|---|---|
| দেখা / থামানো / চালু | `market ps`, `market logs --since=10m market`, `market stop`, `market start`; `restart: unless-stopped` host reboot-এ সহায়তা করে |
| env পরিবর্তন | `sudoedit /etc/fruitpop/market.env`, তারপর `market up -d --no-deps --force-recreate market`। শুধু `restart` নতুন env পড়ে না। চলমান DB volume-এর password `.env` বদলালে DB-তে বদলায় না; আগে DB-র জন্য সমন্বিত rotation plan করুন |
| ডেটা | named volumes `market-data` (MySQL) ও `market-backups`। **`down -v`, volume prune, live DB-র ফাইল কপি করবেন না।** Disk space, logs, TLS expiry ও off-host backup নিয়মিত monitor করুন |
| Backup | Business studio → Project backups → Back up now → Ready → Download archive। Automatic interval/retention ঠিক করুন। `.fpop` encrypted হলেও তাতে customer PII, private voucher ও database আছে; access-restricted off-host storage-এ নিন। Source bundle-এ deploy secrets নেই |

**Restore drill** (production ছুঁয়ে নয়): আলাদা recovery machine/venv-তে `python3 -m venv .venv` → `. .venv/bin/activate` → `pip install cryptography pymysql` → `python scripts/restore.py /private/path/backup.fpop`। Key prompt-এ দিন। Source উদ্ধার করতে `--project-zip /private/path/new-sources.zip`। DB ফেরাতে MySQL-এ **খালি** `fruitpop_restore_drill` schema ও শুধু তার user তৈরি করে:

```sh
python scripts/restore.py /private/path/backup.fpop --database fruitpop_restore_drill --host 127.0.0.1 --port 3306 --user fruitpop_restore
```

এটি recovery DB-র local/private address, live Compose DB নয়। key ও DB password prompt হয়। non-empty schema-তে restore প্রত্যাখ্যাত হয়। DDL আংশিক হলে নতুন খালি schema নিন। Restore-এর পরে outbound বন্ধ, maintenance চালু; আলাদা **non-demo** instance-এ provider key ছাড়াই পরীক্ষা করুন। Manifest counts, invoice net total, coupon usage, ledger debit=credit ও stock মিলিয়ে নিন। Archive storage, TLS, `.env` ও encryption key আলাদাভাবে ফিরিয়ে আনতে হবে।

**Upgrade:** (১) maintenance on, auto-dispatch off; pending payment/parcel/mail reconcile, নতুন writes থামান। (২) off-host backup + restore যাচাই; পুরোনো commit/image digest এবং volume/project name নোট করুন। (৩) staging-এ প্রথমে নতুন code/image ও schema চালান। কুপন upgrade-এ দুই companion table ও GL `5300` যোগ হয়; পুরোনো অর্ডার rewrite হয় না। (৪) VPS-এ পরীক্ষিত revision নিয়ে `market up -d --build` (published digest হলে env-তে `MARKET_IMAGE=ghcr.io/...@sha256:...`, `market pull market` → `market up -d --no-build market`)। উপরের দুই smoke check, manager login, tracking ও history যাচাই করে maintenance ছাড়ুন।

**এই সংস্করণের সতর্কতা:** authenticated courier-এর জন্য `COURIER_ENV=production` এখন **explicit opt-in**; missing/ভুল value-তে real booking বন্ধ। `STORE_BIND`-এর default loopback; আগে দূরের load balancer ব্যবহার করলে আগে private routing/firewall ঠিক করুন। নতুন sandbox payment-এর mode `sandbox`; আগের `live`-লেবেলযুক্ত sandbox pending order থাকলে **পুরোনো instance/merchant portal-এ আগে reconcile** করুন। পুরোনো DB/keys দিয়ে sandbox ↔ production বদলে pending order মেটাবেন না।

**Rollback:** নতুন checkout না খুলে maintenance রেখেই আগের digest/config-এ ফিরুন। **ছাড়সহ অর্ডার থাকলে পুরোনো coupon-না-বোঝা binary-তে fulfilment চালাবেন না** (invoice/ledger ভুল হবে)। Image rollback ডেটা rollback নয়; প্রয়োজনে verified backup একটি *নতুন* DB-তে ফিরিয়ে intervening transactions মিলিয়ে তারপর cutover। কোনো test এই VPS-এ deployment বা সফল rollback প্রমাণ করে না। Protected runner/CD-র বিকল্প নির্দেশনা [studio.md](studio.md)-তে।
