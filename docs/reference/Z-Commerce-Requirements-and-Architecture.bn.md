# Z Commerce — সম্পন্ন কাজ, রিকোয়ারমেন্ট ও সিস্টেম আর্কিটেকচার

**প্রকল্পের পরিচয়:** পণ্যের নাম **Z Commerce**, প্রতিষ্ঠান **ZeroNotZeroIt**। Java `com.zeronotzeroit.zcommerce`, Maven `com.zeronotzeroit:zcommerce`, npm `@zeronotzeroit/zcommerce`। আগের installation-এর MySQL বা Compose volume-এর নাম এর অংশ নয়।

**লক্ষ্য:** Z Commerce এখন ঢাকায় পণ্য কেনাবেচার সাধারণ মার্কেটপ্লেস। ফল একটি নমুনা ক্যাটালগ, পণ্যের ধরন নয়। একই দোকানে খাতা, পোশাক বা ইলেকট্রনিকসও তালিকাভুক্ত করা যায়। একাধিক দোকানের পণ্য এক কার্টে যায়; মজুত, মূল্য, ডেলিভারি ও বিক্রির হিসাব সার্ভারে নির্ধারিত হয়। **Settings → Vendor mode** থেকে Single ও Multi দুদিকেই ফেরা যায়।

**সংস্করণ ও পরিসর:** [PR #১০](https://github.com/solverbd/e-commerce/pull/10) পর্যন্ত মার্জ হওয়া কাজ এবং এই শাখার marketplace সম্প্রসারণ একই নথিতে আছে। শাখার পরীক্ষা আর `main`-এর release এক নয়। এই সংস্করণের checkout মজুতযোগ্য, পাঠানো যায় এমন পণ্য এবং BDT/ঢাকা ডেলিভারির জন্য। ডিজিটাল ফাইল সরবরাহ, subscription billing, service booking, SKU variant বা দেশভেদে করের পৃথক workflow এখনও নেই।

**সূচি:** [কাজের ইতিহাস](#history) · [আর্কিটেকচার](#architecture) · [ভূমিকা](#access) · [ফিচার ও মানদণ্ড](#features) · [API](#api) · [ডেটা ও অডিট](#data) · [পরিচালনা](#operations) · [বাইরের সেবা](#integrations) · [যাচাইয়ের ফল](#verification)

<a id="history"></a>

## ১. কোন ধাপে কী হয়েছে

| মার্জ হওয়া পরিবর্তন | সেই ধাপের ফল |
|---|---|
| [PR #1 — ফলের বাজার](https://github.com/solverbd/e-commerce/pull/1) | React, Spring Boot ও MySQL; ৪ দোকানের ১০ ফল, বহু-দোকানের কার্ট, checkout, tracking, manager/vendor workspace, payment/courier adapter, CRM/analytics webhook ও Compose। |
| [PR #2 — ব্যবসা স্টুডিও](https://github.com/solverbd/e-commerce/pull/2) | ইতিহাস অক্ষত রেখে Single/Multi পরিবর্তন, ওজনভিত্তিক ডেলিভারি, হিসাব, কোটেশন/ইনভয়েস, কর্মী, রিপোর্ট, পোস্টার, রিভিউ, সাপোর্ট, নিউজলেটার, এনক্রিপ্টেড ব্যাকআপ ও শর্তসাপেক্ষ রিলিজ। |
| [PR #3 — ব্যক্তিগত কুপন ও স্টেজিং](https://github.com/solverbd/e-commerce/pull/3) | গ্রাহকের মোবাইল-নির্দিষ্ট কুপন, একই checkout পুনরায় পাঠানোর সুরক্ষা, রসিদ ও হিসাবে ছাড়, sandbox/production আলাদা রাখা এবং বাইরের সেবার প্রমাণ মেলানোর ব্যবস্থা। |
| [PR #4 — বাংলা ব্যবহারপুস্তক](https://github.com/solverbd/e-commerce/pull/4) | IntelliJ + VS Code + স্থানীয় MySQL সেটআপ, ৩০ দিনের অনুশীলন ও ফল লেখার ছক, ব্যাকআপ থেকে উদ্ধারের মহড়া, VPS নির্দেশনা এবং এক ফাইলের অফলাইন বই। |
| [PR #5 — স্তরভিত্তিক ব্যাকএন্ড](https://github.com/solverbd/e-commerce/pull/5) | controller/service/repository আলাদা; JWT **ও** বাতিলযোগ্য server session, সীমাবদ্ধ পেজিনেশন, `BaseModel`, inventory auditing এবং পুরোনো ডেটা রক্ষাকারী schema upgrade। |
| [PR #6 — standard REST API ও React আপগ্রেড](https://github.com/solverbd/e-commerce/pull/6) | `/api/v1`, একরকম JSON উত্তর ও validation, Spring Security, product CRUD/আর্কাইভ, role/ownership সংশোধন, v1-নির্ভর storefront ও কর্মীদের পর্দা। পুরোনো `/api`-ও বহাল। |
| [PR #7 — রিকোয়ারমেন্ট ও আর্কিটেকচার](https://github.com/solverbd/e-commerce/pull/7) | প্রয়োজন, architecture ও যাচাইয়ের প্রমাণের মূল বাংলা নথি। |
| [PR #8 — সাধারণ পণ্য ও user directory](https://github.com/solverbd/e-commerce/pull/8) | পণ্যনিরপেক্ষ storefront, feature package, user identity ও delegated permission। |
| [PR #9 — permission ও একই MySQL](https://github.com/solverbd/e-commerce/pull/9) | অর্পিত অনুমতির সীমা ও desk account সংশোধন; দোকানের তথ্য না বদলে CI-তে পূর্ণ পরীক্ষা। |
| [PR #10 — Z Commerce](https://github.com/solverbd/e-commerce/pull/10) | নতুন পণ্য ও Java প্যাকেজের নাম; আগের MySQL, Compose volume ও রসিদের সামঞ্জস্য। |

**PR #৮-এ:** ক্যাটাগরি/ছবি/সম্পাদনা ও storefront পণ্যনিরপেক্ষ; feature-ভিত্তিক Java প্যাকেজ; কর্মীর একক পরিচয়, অধস্তনকে permission দেওয়া, প্রত্যাহার, workspace projection ও মেনু; additive DB upgrade ও সংশ্লিষ্ট পরীক্ষা। আগের ৪ দোকান, ১০ ফল, ID, রসিদ এবং settings toggle রাখা হয়েছে।

**PR #৯-এ:** পুরোনো permission form শনাক্তকরণ, অর্পণ ও প্রত্যাহারের পৃথক নিয়ম, desk password/ইমেইলের জীবনচক্র, অনেক category-র layout এবং সব পরিবেশে অপারেটরের একই MySQL।

<a id="architecture"></a>

## ২. সিস্টেম কীভাবে যুক্ত

এটি **ফিচারভিত্তিক মডিউলে সাজানো একটি Spring Boot অ্যাপ্লিকেশন**, আলাদা microservice-এর সমষ্টি নয়। দাম, মজুত, অর্ডার, অনুমতি ও হিসাবের চূড়ান্ত সিদ্ধান্ত সার্ভারের। ব্রাউজারের কার্ট বা তার গণনা বিক্রির রেকর্ড নয়।

```text
Guest / Customer / Store staff / Super Admin / Vendor / Representative
                    |
              React storefront & workspaces
                    |  relative /api/v1 (older clients: /api)
          Vite proxy (local) / HTTPS reverse proxy (VPS)
                    |
         Spring Boot — one application instance
                    |
         SecurityFilterChain -> Controller + DTO -> Service
                |                                     |
         JWT + session + current grant        transaction / ownership
         (staff requests only)                        |
                                         JDBC repositories + JPA audit
                                                      |
                                                    MySQL

  Same application: provider adapters + scheduled jobs -> gateway, courier, mail, webhooks
                    snapshot writer -> encrypted .fpop -> offline restore to a NEW database
```

- **ফ্রন্টএন্ড:** React 19, Vite 7, Node 22। `Storefront.jsx` ও `Shopping.jsx` কেনাকাটা সামলায়; `Workspace.jsx` কর্মীর কাজ; `Business.jsx`, `Trade.jsx`, `Community.jsx` ও `CustomerCoupons.jsx` সংশ্লিষ্ট ব্যবসার পর্দা। `api/client.js` HTTP status, JSON, field error, 204 ও binary আলাদা করে; `api/routes.js` পথ নির্ধারণ করে। `services/auth.js`, `services/products.js` এবং `features/inventory/useInventoryPage.js` login ও inventory-কে পর্দা থেকে আলাদা রাখে। সব পথ `frontend/src/`-এর সাপেক্ষে।
- **ব্যাকএন্ড:** Java 17 target, প্রস্তাবিত JDK 21, Maven 3.9.x, Spring Boot 3.5.16, Spring MVC/Security/Validation, JDBC ও Spring Data JPA। লোকাল, টেস্ট ও প্রোডাকশন অ্যাপ একই MySQL ব্যবহার করে; কোনো embedded driver বা environment-specific schema নেই। JDBC-তে পণ্য লেখা ও JPA-তে তার audit একই transaction-এ commit হয়।
- **চালানোর ধরন:** স্থানীয় উন্নয়নে Vite `5173` থেকে `/api` backend `8080`-এ proxy করে। কনটেইনার build-এ React-এর static files Spring Boot JAR-এ থাকে। Compose-এ অ্যাপ ও MySQL 8.4 আলাদা service; MySQL port প্রকাশ করা হয় না। VPS-এ HTTPS proxy সামনে থাকে।

### ফিচারের সীমানা ও লেখার নিয়ম

মূল namespace `com.zeronotzeroit.zcommerce`। **প্রথমে feature, তার মধ্যে layer**। ফিচার নিজে HTTP endpoint, DTO, service ও তার প্রয়োজনীয় repository রাখে। Auth, হিসাব ও checkout আলাদা deployment নয়: একটি checkout transaction-এ stock, order lines ও coupon use সবকটি সফল হবে, না হলে কোনোটিই থাকবে না।

| কোথায় | দায়িত্ব / প্রবাহ |
|---|---|
| `catalog/{controller,dto,service,repository,model}` | `ProductController` → `InventoryService` → `InventoryRepository` / `InventoryEditRepository`। Path দিয়ে পণ্য চেনা, service-এ আসল মালিক/মজুত যাচাই, JDBC write ও JPA audit একই transaction-এ। `ProductDto` থেকে অনুমোদিত input; `ProductResponse` ও `InventoryAuditResponse` আউটপুট। |
| `access/{controller,dto,service,repository,model}` | `AuthController` ও `AccessController` → authentication/directory service → `StaffAccountRepository` / `AccessUserRepository`। `AccessUser` বা password hash REST-এ ফেরে না। |
| `checkout`, `payments`, `workspace`, `collections` | Storefront/অর্ডার, gateway callback, কর্মীদের কাজ, এবং paged read model। Order lock ও line snapshot `checkout.repository`-তে। `integrations` নির্দিষ্ট provider-এ পাঠায়, `bootstrap.MarketSeed` পুরোনো ডেটা বজায় রেখে শুরুর রেকর্ড বসায়। |
| `studio`, `reports`, `support`, `newsletter`, `backup` | নিজস্ব controller ও service; অপর feature প্রয়োজনে ব্যবসার operation ব্যবহার করে। পুরোনো SQL-ভিত্তিক অংশ একটি shared `MarketRepository` gateway ব্যবহার করে। |
| shared `config`, `authentication`, `filter` | `AuditConfiguration`, `SecurityConfig`, JWT/session, actor ও role, feature authority, request headers। Public guest capability ও staff JWT আলাদা। |
| shared `model`, `dto`, `controller`, `utility` | `BaseModel`, `PageQuery`/`PageResult`, response envelope, `ApiResponseAdvice` ও কেন্দ্রীয় `Errors`, field/ওজন/টাকা যাচাই। |

**নতুন endpoint-এর চুক্তি:** controller HTTP input/status পর্যন্ত; ব্যবসার সিদ্ধান্ত service-এ, persistence repository-তে। Request/Response DTO, Bean Validation ও server-side semantic validation আবশ্যিক। JPA entity সরাসরি serialize বা client body থেকে save করা যাবে না। পুরোনো map-ভিত্তিক JSON adapter-গুলির চুক্তি বজায় আছে; এগুলি typed DTO নয়, আবার JPA entity-ও নয়। নতুন কাজের নমুনা `catalog` ও `access`।

**React:** `features/access/Directory.jsx`-তে অধস্তন account-এর search, পাতায় যাতায়াত, permission editing; `Workspace.jsx` ও `Business.jsx` server-এর `permissions` থেকে মেনু বানায়। ক্যাটালগে category তালিকা দৃশ্যমান পণ্য থেকে আসে, হার্ডকোড করা পাঁচটি ফলের group থেকে নয়। Loading, খালি ফল, validation error ও retry আলাদা অবস্থা; ফর্মে label, ছবিতে alt, dialog-এ keyboard focus এবং ছোট পর্দায় scroll-যোগ্য table রাখতে হবে।

<a id="access"></a>

## ৩. কার কী অধিকার

| ব্যবহারকারী | অনুমোদিত কাজ | যে সীমানাটি জরুরি |
|---|---|---|
| অতিথি | প্রকাশ্য ক্যাটালগ, কার্ট, checkout, নিজের রসিদ ও tracking, কেনা পণ্যের review, ব্যক্তিগত chat | কর্মীর অ্যাকাউন্ট লাগে না। Order ID + একই delivery mobile বা private receipt token দিয়ে tracking; সব অর্ডার বা সব কুপনের প্রকাশ্য তালিকা নেই। মোবাইল নম্বর এখানে OTP-যাচাইকৃত পরিচয় নয়। |
| Management (`MANAGER`) · `/#manage` | বরাদ্দ থাকলে: সব দোকানের পণ্য/অর্ডার, গ্রাহক-কুপন, কর্মী, হিসাব, রিপোর্ট, সাপোর্ট, সংযোগ, সেটিংস ও ব্যাকআপ | শুধু UI নয়, server-এ feature ও resource scope দুটোই যাচাই হয়। সার্ভারের গোপন চাবি frontend-এ পাঠানোর প্রয়োজন নেই। |
| নিবন্ধিত ক্রেতা · `/#account` | নিজের paged order history, receipt, payment ও সহায়তা | লগইন করে checkout-এ owner link হয়; legacy phone/email দিয়ে claim নয়। |
| চাকরিভিত্তিক কর্মী · `/#manage` | Admin, Accountant, Digital Marketer, Product Manager, Customer Service, Salesperson | Role ceiling, root policy ও ব্যক্তির grant-এর ছেদ। Role বদলে নতুন feature নিজে থেকে নয়। |
| ভেন্ডর (শুধু Multi) · `/#vendor-portal` | নিজের দোকানের প্রোফাইল, পণ্য/স্টক, অর্ডারের নিজের লাইন pack, নিজের রিপোর্ট ও পোস্টার | বহু দোকানের অর্ডারে নিজের অংশ ও subtotal দেখেন; অন্য দোকানের মজুত, পূর্ণ অর্ডারের অঙ্ক, গ্রাহকের কুপন, payroll বা backup নয়। |
| প্রতিনিধি · `/#desk` | সক্রিয় ও support-enabled কর্মী email/password দিয়ে handoff queue, কথোপকথন নেওয়া, উত্তর ও close | নিজের বরাদ্দের সীমা প্রযোজ্য; অন্য প্রতিনিধির বরাদ্দ, inventory, ledger বা ম্যানেজারের অধিকার পান না। |

**স্থায়ী পরিচয়:** যাঁরা staff login করেন তাঁদের প্রত্যেকের আলাদা `userId` (UUID), `userCode` (`U-` + UUID), canonical username ও email। চারটিতেই DB uniqueness; username ও email ছোট হাতের অক্ষরে সংরক্ষণ। আগের ম্যানেজারের username `manager`, দোকানের username পুরোনো shop ID, প্রতিনিধির directory username `desk.<employeeId>`; প্রতিনিধির sign-in আগের employee email দিয়েই। যাঁর পুরোনো রেকর্ডে email ছিল না, তাঁকে অনন্য `@accounts.invalid` ঠিকানা দেওয়া হয়। এটি যোগাযোগের ঠিকানা বা যাচাইকৃত inbox নয়: directory-তে আসল ঠিকানা দিন; প্রতিনিধির email বদলাতে Employee record ব্যবহার করুন। Guest checkout, subscriber ও employee মাত্রই login account নয়।

**কে কাকে অনুমতি দিতে পারে:**

| দাতা (`access` থাকতে হবে) | কাদের পরিচালনা করতে পারেন |
|---|---|
| Super Admin (`superadmin`, `SUPER_ADMIN`) | সকল non-root ভূমিকা ও অনুমতি; named staff-এর job role। নিজেকে সম্পাদনা বা আরেকটি bootstrap admin তৈরি নয়। |
| Super Management (`SUPER_MANAGEMENT`) | Management, Vendor ও Representative; সমপদস্থ বা ঊর্ধ্বতন নয়। |
| Management (`MANAGER`) | Vendor ও Representative। নিজের/অন্য manager-এর policy নয়। |
| Vendor / Representative | কাউকেই নয়। Vendor-এর সর্বোচ্চ পরিসর নিজের shop; প্রতিনিধিরটি support desk। |

- **চালু করা:** operator `SUPER_ADMIN_EMAIL` ও `SUPER_ADMIN_PASSWORD` দুটিই দিয়ে অ্যাপ চালান। password ১২–১৮০ অক্ষর এবং `ADMIN_PASSWORD` থেকে আলাদা; দুটিই খালি থাকলে bootstrap login বন্ধ। অনুকৃত provider থাকলেও password ছাড়া staff login নেই। `/#manage` → Username `superadmin` → **User permissions**। নতুন management account পর্দা থেকে তৈরি করলে প্রথমে শূন্য permission; পরের ধাপে checkbox বেছে save করুন। কোনো secret Git-এ নয়।
- **নীতি:** কোনো দাতা নিজের নেই এমন **নতুন** feature দিতে পারেন না; আগে থেকেই থাকা grant রাখতে বা প্রত্যাহার করতে পারেন। স্থগিত account পুনরায় চালু করতে সব বহাল grant দেওয়ার ক্ষমতা চাই। কোনো grant role-এর সর্বোচ্চ সীমা বা দোকানের মালিকানা পেরোয় না। পরিবর্তন commit হলে আগের token দিয়ে পরের private call `401`; নতুন login-এ permission না থাকলে `403`। শূন্য grant মানে কোনো private feature নয়। সমষ্টিগত workspace-এ অন্য feature-এর orders/customers/costs/health ইত্যাদিও ফেরানো চলবে না। Reports-এর জন্য `reports` এবং সংশ্লিষ্ট data feature লাগে; vendor settlement কেবল নিজের scoped report। Backup দেওয়া মানে **সম্পূর্ণ encrypted store snapshot** নেওয়ার ক্ষমতা—শুধু বিশ্বস্ত operator-কে দিন।
- **প্রতিনিধি:** HR metadata সম্পাদনা আর desk login বদল এক নয়। `team`-এর পাশাপাশি desk credential, login email বা যোগ্যতা বদলাতে `access`, `desk` ও অধস্তন পরিচালনার ক্ষমতা লাগে। Desk চালুর সময় নতুন password আবশ্যক; প্রতিনিধিত্ব সরালে hash ও directory-র contact email মুক্ত হয়। UUID, audit ও policy থাকে।
- **Upgrade:** মূল manager আগের সব কাজ এবং অধস্তন পরিচালনা করতে পারেন; পুরোনো vendor/rep নিজেদের আগের বৈধ পরিসর পান। পরের startup-এ পরিবর্তিত grants আবার default-এ ফেরে না।

**নিরাপত্তার আবশ্যিক চুক্তি:** কর্মীর প্রতিটি ব্যক্তিগত request-এ `Authorization: Bearer …`-তে **বৈধ HS256 JWT এবং সার্ভারের সচল সেশন দুটিই** লাগে। `iss=zcommerce`, `aud=zcommerce-staff`, `sub`, `role`, `jti`, `iat`, `exp` যাচাই হয়। `jti` দিয়ে session, subject, role ও মেয়াদ মেলে; ভেন্ডর/প্রতিনিধির বর্তমান account ও credential-ও পরীক্ষা হয়। তারপর account active ও policy revision মেলে; route-এ feature authority, service/query-তে role ও মালিকানা মেলে।

- সর্বোচ্চ মেয়াদ **৮ ঘণ্টা**। Logout ওই সেশনটি সরায়; পাসওয়ার্ড/প্রাসঙ্গিক অনুমতি বদল বা account স্থগিতের পরিবর্তন commit হলে সংশ্লিষ্ট সেশন বাতিল হয়। Restart-এ সবাইকে আবার login করতে হয়। Servlet-এর `STATELESS` মানে cookie session নেই; `StaffSessions` বাদ যায়নি। একাধিক app instance চালাতে হলে আগে অভিন্ন session store ও revocation ব্যবস্থা লাগবে।
- ম্যানেজারের `ADMIN_PASSWORD` ১২–১৮০ অক্ষর; ভেন্ডর ও প্রতিনিধির password salted PBKDF2 hash হিসেবে থাকে। Password-এর শুরু/শেষের space-ও অক্ষর। `JWT_SECRET` দিলে Base64 decode করে অন্তত ৩২ byte হতে হয়; না দিলে startup-এ নতুন random key হয়। এটি `BACKUP_KEY` নয়।
- Guest receipt ও chat token কর্মীর JWT নয়। React-এ manager/vendor/desk session আলাদা; সক্রিয় token-এর `401` শুধু সংশ্লিষ্ট workspace থেকে সরায়, `403` বা অন্য session-এর দেরিতে আসা উত্তর নয়।

<a id="features"></a>

## ৪. কার্যকরী রিকোয়ারমেন্ট ও গ্রহণের মানদণ্ড

নিচের তালিকা অ্যাপে কী থাকতে হবে এবং তা কাজ করছে বলতে কী বোঝায়—দুটিই ধরে। বাইরের সংযোগের বাস্তব যাচাই [৮ নম্বর অংশে](#integrations) আলাদা করে দেওয়া আছে।

### বাজার, অর্ডার ও ডেলিভারি

| রিকোয়ারমেন্ট | বাস্তবায়ন / প্রত্যাশিত ফল |
|---|---|
| F01 · বাজার ও খোঁজ | প্রথম সেটআপে Padma Orchards, Berry Fields, Green Valley Farm ও Hilltop Harvest-এর মোট ১০টি ফল। দোকানভিত্তিক পাতা, ছবি/বিবরণ, search, sort, category/দাম/একক/stock/rating filter, saved products ও মোবাইল-উপযোগী কার্ট। Featured ম্যানেজারের পছন্দ; Trending গত ৩০ ঢাকার দিনের delivered units; Reviewed প্রকাশিত review-নির্ভর। |
| F02 · বাজারের ধরন ও নকশা | Settings থেকে Multi ↔ Single; Single-এ নির্বাচিত সক্রিয় দোকান, Multi-তে সক্রিয় দোকানের তালিকাভুক্ত পণ্য। পরিবর্তনে আগের রসিদ, দোকানের পরিচয় বা বিক্রির সময়কার কমিশন বদলায় না। নাম, support email, theme (Orchard/Berry/Citrus), accent ও delivery policy সম্পাদনাযোগ্য। |
| F03 · পণ্য ও মজুত | তৈরি, details, পূর্ণ সম্পাদনা, আড়াল/আর্কাইভ, unit cost, warning threshold, ছবি/badge ও listed অবস্থা। অনুমোদিত পরিসরে server-side search, filter ও পাতা। `previousStock` পাঠালে মাঝখানে বিক্রির কারণে stock বদলে গেলে পুরোনো পরিমাণ দিয়ে চাপা পড়ে না। আর্কাইভে আগের order line থাকে। |
| F04 · ওজন ও ফি | বিক্রয় একক `kg`, `g`, `250 g`, `500 g`, `মণ`, `piece`, `set`, `dozen`, `box`, `pack`, `pair`, `roll`, `bottle`। এই বাজারে ১ মণ = ৪০,০০০ গ্রাম; ওজন-নির্ধারিত নয় এমন এককে প্রতি বিক্রয় এককের ওজন লাগে। ডিফল্ট: প্রথম ৩,০০০ গ্রাম ৳৬০, অতিরিক্ত প্রতি শুরু হওয়া ১,০০০ গ্রামে ৳২০; ছাড়ের **আগের** পণ্যমূল্য ৳১,৫০০ বা বেশি হলে ডেলিভারি ফ্রি। Checkout ও বাণিজ্যিক নথিতে একই fee নীতি। |
| F05 · বহু-দোকানের checkout | এক কার্ট, ঢাকা delivery area, প্রাপক/মোবাইল/ঠিকানা, COD বা সক্রিয় online payment। সার্ভার দাম, যোগ্যতা, ওজন ও stock আবার মেলায়। Stock সংরক্ষণ, order/line ও coupon redemption একই transaction-এ; একটি লাইন ব্যর্থ হলে আংশিক অর্ডার থাকে না। |
| F06 · retry, tracking ও বাতিল | উত্তর হারালে একই `requestKey` ও অপরিবর্তিত checkout দিয়ে আগের রসিদ ফেরে; দ্বিতীয়বার stock/ছাড় কাটে না। Order ID, রসিদ ও shipment reference দিয়ে অগ্রগতি বোঝা যায়। অনুমোদিত pre-shipment cancellation-এ stock ও coupon use একবার ফেরে। পেমেন্ট হয়ে যাওয়া বাইরের অর্ডারকে অ্যাপ নিজে থেকে refunded বলে না। |
| F07 · গ্রাহক ও ব্যক্তিগত কুপন | আগের অর্ডারের গ্রাহককে ম্যানেজার private code দেন। একই normalized mobile, code, minimum merchandise subtotal, তারিখ, enabled state ও use limit মেলাতে হয়। Fixed BDT বা ১–১০০%, শতাংশে ঐচ্ছিক cap; এক অর্ডারে এক কুপন। Preview-তে কাটে না; চূড়ান্ত checkout-এ কাটে। ছাড় দোকানের ব্যয়, ভেন্ডরের gross পাওনা কমে না। গ্রাহকের ঠিকানা পরে বদলালেও আগের রসিদ বদলায় না। |
| F08 · অর্ডার পরিচালনা | ম্যানেজার confirm/pack করেন; ভেন্ডর কেবল নিজের লাইন pack করেন। Confirmed/Packed অর্ডারে একটি shipment booking; ম্যানুয়াল বা পছন্দের কুরিয়ারে automatic booking। অনিশ্চিত booking `Needs review`: provider-এর রেকর্ড না মিলিয়ে দ্বিতীয় booking নয়। Maintenance নতুন checkout ও automatic dispatch থামায়; browsing/tracking থাকে। Store health-এ DB, সাড়া দেওয়ার সময়, uptime ও visits দেখা যায়। |

**ফল নয় এমন পণ্য চালানোর উদাহরণ:** Inventory → **Add product**: `A5 notebook pack`, category `অফিস সামগ্রী`, price ৳১৪০, stock ৮, unit `pack`, ওজন ৩৫০ গ্রাম। ফলের ছবি বাছার দরকার নেই। `photo` বাদ দিলে local `product.svg` parcel দেখায়। নিজের ছবি build-এ যোগ করতে `frontend/public/images/<key>.webp` দিন; lowercase key সর্বোচ্চ ৬০ অক্ষর, অক্ষর/সংখ্যা/`_`/`-`, প্রথমটি অক্ষর/সংখ্যা। আবার build করলে সেটি picker-এ পাওয়া যায়। অচেনা key-তে neutral ছবি; URL, file path বা remote upload নয়। Category-তে বাংলা/ইংরেজি নাম সর্বোচ্চ ২৪ অক্ষর। দুই pack-এর subtotal ৳২৮০, default delivery ৳৬০, total **৳৩৪০**, stock **৬**।

**একটি গ্রহণযোগ্যতার উদাহরণ:** ২ × ৳১৮০ আম + ১ × ৳৩২০ স্ট্রবেরি = ৳৬৮০। ১৫% ছাড়ের cap ৳৮০ এবং delivery ৳৬০ হলে প্রদেয় **৳৬৬০**, ৳৭৪০ নয়। একই অর্ডারের রসিদ, invoice ও report-এ একই ছাড় থাকতে হবে। ১০% commission উদাহরণে ভেন্ডরদের পাওনা ৳৬১২, কমিশন ৳৬৮; কুপনের ৳৮০ ভেন্ডরের কাছ থেকে আবার কাটা যাবে না।

**অর্ডারের অবস্থা:** COD শুরু `Placed`; online শুরু `Awaiting payment`, সফল যাচাইয়ের পর `Placed`। এরপর `Confirmed` → প্রয়োজনে `Packed` → সফল booking-এ `Dispatched` → পৌঁছানো নিশ্চিত হলে `Delivered`। একজন ভেন্ডরের pack পুরো marketplace order dispatch করে না। `Cancelled` আলাদা অনুমোদিত পথ।

### হিসাব, কর্মী, সাপোর্ট ও প্রচার

| রিকোয়ারমেন্ট | বাস্তবায়ন / প্রত্যাশিত ফল |
|---|---|
| F09 · কোটেশন ও ইনভয়েস | Catalog বা custom line, একক/ওজন/দাম, validity, PDF। মেয়াদের মধ্যে quotation একবার invoice হয়; মাঝখানে catalog বদলালেও আগের দাম, delivery ও নকশা থাকে। Standalone invoice issue/collection/যোগ্য void এবং delivered order-এর invoice আলাদা। স্বতন্ত্র নথি checkout stock বা ব্যক্তিগত কুপন কাটে না। Harvest/Classic/Minimal ও পুনর্ব্যবহারযোগ্য custom stationery আছে। |
| F10 · দ্বৈত হিসাব ও নিষ্পত্তি | প্রতিটি posting-এ debit = credit; দুই দশমিক BDT, manual journal, reversal ও period close। যাচাইকৃত অগ্রিম payment আর delivered sale এক ঘটনা নয়। Multi-তে commission/vendor payable, Single-এ sale ও cost; গ্রাহকের ছাড় আলাদা ব্যয়। Invoice receivable/collection ও vendor payout নথিভুক্ত হয়; পাওনার বেশি payout নয়। এটি নিজে ব্যাংক transfer বা VAT return করে না। |
| F11 · কর্মী ও বেতন | Employee profile, বিভাগ/পদ, যোগদানের দিন, active/support-agent অনুমতি, তারিখভিত্তিক attendance ও মাসিক payroll। একই কর্মী-মাসের বেতন দুবার লেখা যাবে না; payroll খাতায় তোলা মানে ব্যাংকে টাকা পাঠানো নয়। |
| F12 · রিপোর্ট ও রপ্তানি | ম্যানেজারের ২৬ ধরনের রিপোর্ট (মানি রসিদসহ): বিক্রি/পণ্য/পেমেন্ট/কুরিয়ার, stock, হিসাব, trial balance, লাভ-ক্ষতি, balance sheet, settlement, নথি, কর্মী ও অন্যান্য কার্যক্রম। ভেন্ডরের চারটি: নিজের product sales, inventory, stock warning ও settlement। তারিখ/ভূমিকা মেনে PDF ও Excel (`.xlsx`); numeric cell সংখ্যা থাকে। পর্দার preview ছোট হলেও ফাইল matching rows নেয়; ২০,০০০ পেরোলে ফল ছেঁটে সফল দেখানোর বদলে পরিসর কমাতে হয়। |
| F13 · রিভিউ ও পোস্টার | Delivered order-এর private রসিদ দিয়ে কেনা পণ্য প্রতি অর্ডারে একবার review; ম্যানেজারের publish/hide-এর পর প্রকাশ্য score বদলায়। নিজের পণ্য দিয়ে square ১০৮০×১০৮০ বা story ১০৮০×১৯২০ PNG বানানো যায়; সামাজিক মাধ্যমে নিজে থেকে প্রকাশ নয়। |
| F14 · ক্রেতা সহায়তা | আলাদা private thread, বাংলা/ইংরেজি প্রশ্নের স্থানীয় intent/FAQ, প্রয়োজনে মানব প্রতিনিধির কাছে handoff, reply ও close। বাইরের AI ঐচ্ছিক; ক্রেতার সম্মতিতে বর্তমান প্রশ্ন ও প্রকাশ্য বাজারের প্রাসঙ্গিক তথ্য যায়, পুরোনো private history নয়। সেবা না পেলে স্থানীয় উত্তর। |
| F15 · নিউজলেটার | Double opt-in: সম্মতি → confirmation link → active subscriber। Campaign draft/schedule, outbox, পাঠানোর আগে consent পরীক্ষা ও unsubscribe। স্টেজিংয়ে পরীক্ষকের নির্দিষ্ট inbox-এ সীমিত করা যায়। Provider-এর `Accepted` মানে inbox-এ পৌঁছানোর প্রমাণ নয়। |

**Marketplace সম্প্রসারণ:** হেডারের Departments থেকে category filter; account-bound checkout ও Support inbox; Multi-only owner portal; root-এর role-wide policy ও job assignment; scoped ১৫-সেকেন্ডের overview; sales memo/order receipt/GL-ভিত্তিক money receipt; বাংলা ও ইংরেজি marketing copy। Order ধাপ, payment, report run, accounting/document, account registration, role policy ও human chat-এর outbox আলাদা। Signed webhook-এ chat transcript নেই। [ব্যবহার](../user-guide.bn.md), [event ও server gates](../integrations.md), [API](../backend-architecture.bn.md)।

### এই পরিবর্তনের যাচাইযোগ্য শর্ত

| আইডি | গ্রহণের শর্ত |
|---|---|
| F16 · সাধারণ catalog | পরিষ্কার ইনস্টলে ১০ ফল/৪ দোকান। একটি নতুন category ও `pack` দিয়ে ১১তম পণ্য যোগ করলে তা filter/search, cart, checkout ও রসিদে সঠিক নামে/এককে আসে। Single-এ অন্য দোকান হলে পণ্য লুকায় ও checkout `409`; একই দোকান হলে কেনা যায়; Multi-তে ফিরে ১১ পণ্য, আগের receipt lines অপরিবর্তিত। |
| F17 · user directory | চার পরিচয় unique ও স্থায়ী। একই username/email-এর case বদলে POST করলে `409`, অবৈধ role/feature combination-এ `400` বা scope অনুযায়ী `403`; login/তালিকা/বিস্তারিত উত্তরে password/hash নেই। দ্বিতীয় startup-এ row সংখ্যা ও user ID অপরিবর্তিত। |
| F18 · অনুমতি ও ownership | শুধু `inventory` পাওয়া vendor অন্য shop-এর পণ্য edit করতে বা `/staff/orders` পড়তে পারবেন না; মেনুতে শুধু Inventory। উচ্চপদস্থকে edit, নিজের চেয়ে বেশি অধিকার দেওয়া ও metadata দিয়ে অন্যের credential বদল প্রত্যাখ্যাত। প্রত্যাহারের আগের সচল token-ও বাতিল। |
| N01 · pagination | account, order, customer, inventory, shop, catalog ও inventory-audit list-এ `size=1` দিলে সর্বোচ্চ এক row, filter/scope-সঙ্গত total ও স্থিতিশীল page; `size=101`-এ `400`। পূর্ণ report export-এর আলাদা সীমা F12-তে। |
| N02 · UI/validation | ৩২০–১৪৪০ px-এ storefront-এ document-level horizontal overflow নয়। নামসহ control, keyboard-চালিত dialog, loading/error/empty আলাদা। খালি category, অবৈধ photo key, ঋণাত্মক দাম সার্ভার প্রত্যাখ্যান করবে; UI-তে পণ্যের ফর্ম/ত্রুটি থেকে বের হওয়া যায়। |
| N03 · স্থায়িত্ব ও নিরাপত্তা | সব JPA entity `BaseModel` ব্যবহার করে; created fields অপরিবর্তনীয়, update actor যাচাইকৃত। CI-র নিজস্ব MySQL-এ permission/checkout suite পাস; চলমান দোকানের জন্য কেবল read-only যাচাই। Login response ছাড়া staff JWT নয়; plaintext password, provider secret বা backup key JSON/log/source ZIP-এ নয়। |

**কাজের নিয়ম / Definition of Done:** আগে বর্তমান কোড ও চুক্তি পড়া → ফাইল ও পরিকল্পনা বলা → একটি পূর্ণ ব্যবহারপথ বাস্তবায়ন → DB বদলালে non-destructive migration ও backup যাচাই → server validation/central error এবং denied-path test → প্রাসঙ্গিক backend, client, browser ও build সবুজ → বদলানো contract, প্রমাণ ও বাকি সীমা এই নথিতে লেখা। শুধু mock UI বা demo login সফল হলেই Done নয়।

<a id="api"></a>

## ৫. REST API ও সামঞ্জস্যের চুক্তি

নতুন React client-এর base **`/api/v1`**। নিচে সেই prefix বাদ দিয়ে পথ লেখা হয়েছে। উদাহরণ: `GET /product/details/mango` মানে `GET /api/v1/product/details/mango`।

| API পরিবার | পদ্ধতি ও কাজের গুরুত্বপূর্ণ পথ |
|---|---|
| পরিচয় | `POST /auth/login` (username = management username বা shop ID), `POST /auth/desk/login` (username = কর্মীর email); উভয়ে JSON `username`, `password` নেয়। `POST /auth/logout` Bearer session বাতিল করে। Login GET/query string দিয়ে নয়। |
| User directory (v1) | `GET /auth/me`; `GET /access/users?q=&page=&size=`, `GET /access/users/{id}`, `POST /access/users` → `201` (`username,email,password,role,permissions`); `PUT /access/users/{id}/permissions` (`expectedRevision,active,permissions`, সম্পূর্ণ set প্রতিস্থাপন), `PUT /access/users/{id}/email` (`email`)। Path ID হল user UUID, audit actor number নয়। |
| পণ্য | `POST /product/create` → `201` ও `content.id`; `PUT /product/update/{id}`, `DELETE /product/delete/{id}`, `GET /product/details/{id}`, `GET /product/all-products`। Update-এ **path ID** চূড়ান্ত, অজানা ID-তে নতুন পণ্য হয় না। DELETE হল `listed=false`; আবার archive করলে অকারণে নতুন revision নয়। |
| ক্রেতা | `GET /store`, `/products`, `/vendor-directory`; `POST /visits`, `/coupons/preview`, `/orders`, `/orders/track`; `GET/POST /products/{id}/reviews` (পুরোনো `/fruits/{id}/reviews`-ও চলে)। Payment শুরু `POST /payments/{id}/start`; `/payments/ipn` ও `/payments/return/{outcome}` provider callback। |
| কর্মীর workspace | `GET /staff/workspace`; পাতায় `GET /staff/orders`, `/staff/customers`, `/staff/products`, `/staff/vendors`, `/staff/inventory-audits`। গ্রাহক-কুপন `/staff/customers/{mobile}/coupons`; order status/pack/dispatch/reconcile, settings ও integrations-এর নিজস্ব command আছে। |
| স্টুডিও ও সহায়তা | `/staff/studio/`-র অধীনে books, journal, settle, close-period, templates, documents, team, attendance, payroll, reviews, news ও backups। রিপোর্ট `GET /staff/reports` ও `/staff/reports/{id}`। অতিথির `/support` ও কর্মীর `/desk` আলাদা; newsletter-এর subscribe/confirm/unsubscribe-ও আলাদা। |

**Permission বদলের উদাহরণ:** `PUT /api/v1/access/users/{userId}/permissions`-এ `{"expectedRevision":3,"active":true,"permissions":["inventory"]}` পাঠালে এটি পুরোনো grant-এ যোগ হয় না—আগের set-টির জায়গায় **শুধু** Inventory থাকে। দাতার নিজের token লাগে। `3` উদাহরণ; GET detail থেকে পাওয়া বর্তমান `revision` দিন। revision না দিলে `400`, অন্য editor আগে save করলে `409`; UI তখন আগের draft চালায় না, সর্বশেষ অবস্থা আবার দেখায়। UI-তে একই কাজ: **User permissions → Manage → Allowed features → Save permissions**। `access`, `overview`, `orders`, `customers`, `inventory`, `vendors`, `settings`, `health`, `integrations`, `books`, `documents`, `team`, `reports`, `poster`, `news`, `desk`, `reviews`, `backups`—এগুলিই বর্তমান feature key। Account-এর response-এ `permissions` হল বর্তমান grant; `assignable` দেখে অধস্তনের editor-এ কোন checkbox দেওয়া যাবে বোঝা যায়।

**উত্তর পড়া:** HTTP status-ই সফল/ব্যর্থ হওয়ার প্রথম সংকেত। v1 JSON-এর সাধারণ ক্ষেত্র `timestamp` (epoch milliseconds), `statusCode`, `status`, `message`; সফল ফল `content`-এ। DTO validation ব্যর্থ হলে `errorResponseDTO`-তে field ও message থাকে, জমা দেওয়া password নয়। `400` ভুল ইনপুট, `401` অচল/অনুপস্থিত পরিচয়, `403` কাজটির অনুমতি নেই, `404` চাওয়া রেকর্ড পাওয়া যায়নি। `204` visit-এর body নেই, `303` payment return-এ `Location` থাকে, আর সফল `.fpop` download binary—এগুলি JSON envelope নয়।

**পেজিনেশন:** `page` শূন্য থেকে ১০০০০০; `size` ডিফল্ট ২৫, সীমা ১–১০০। Search-সমর্থিত তালিকায় `q` সর্বোচ্চ ১২০ অক্ষর। প্রকাশ্য `/products`-এ নাম/category/shop-এ `q` এবং exact `category` একসঙ্গে দেওয়া যায়। Editor-এর dropdown-ও পরের পাতা নিতে পারে: `/staff/shop-options`, `/staff/product-options?purpose=poster` বা `documents`। শেষ দুটি purpose-এ unit cost বা shop credential যায় না। Inventory-তে `All`, `Listed`, `Hidden`, `Low stock` filter। `content` সরাসরি বর্তমান পাতার সারি; `numberOfElement` পাতার সংখ্যা নয়, **এই পাতার সারির সংখ্যা**। `rowCount` অনুমোদিত পরিসর ও filter মেলা মোট সারি। ক্রম স্থিতিশীল; শেষ পাতার পরেও আসল total থাকে। যেমন একটি মেলা সারি থাকা সত্ত্বেও পরের পাতার উত্তর হতে পারে:

```json
{"timestamp":1780000000000,"statusCode":200,"status":"OK","message":"OK","content":[],"numberOfElement":0,"rowCount":1,"pagination":{"page":1,"size":25,"totalPages":1,"hasNext":false,"hasPrevious":true}}
```

**পুরোনো ক্লায়েন্ট:** `/api/store`, `/api/staff/workspace`, `POST /api/staff/login`, `/api/desk/login`, `/api/staff/logout`, `/api/staff/products` ও payment callback আগের চুক্তিতে চলে। যেমন legacy checkout-এ `id` root-এ, v1-তে `content.id`। Legacy page-এ `page`, `size`, `totalElements` ইত্যাদি root-এই। দুই সংস্করণ একই অনুমতি, সেশন ও ডেটা ব্যবহার করে; পুরোনো পথ মানে দুর্বল নিরাপত্তার পথ নয়।

<a id="data"></a>

## ৬. ডেটা মডেল, লেনদেন ও অডিট

মোট **৪২টি টেবিল**। `schema.sql` স্থায়ী কাঠামো নির্ধারণ করে; Hibernate-এর `ddl-auto=none`। Seed নতুন বাজার শুরু করে, প্রতিদিন চালুর সময় আগের অর্ডার মুছে নতুন বাজার বানায় না।

| তথ্যের দল | টেবিল |
|---|---|
| দোকান, ক্যাটালগ ও নীতি | `shops`, `fruits`, `fruit_rules`, `site_settings`, `market_policy`, `market_visits` |
| বিক্রি ও ডেলিভারি | `customers`, `market_orders`, `order_lines`, `sale_terms`, `shipments` |
| ব্যক্তিগত ছাড় | `customer_coupons`, `coupon_redemptions` |
| বাইরের সংযোগ ও পাঠানোর ঘটনা | `integrations`, `integration_events` |
| সাধারণ খাতা | `gl_accounts`, `gl_entries`, `gl_lines` |
| নথি ও মুদ্রণ নকশা | `trade_docs`, `trade_lines`, `stationery_templates`, `doc_appearance` |
| কর্মী | `employees`, `attendance`, `payroll` |
| রিভিউ ও সহায়তা | `fruit_reviews`, `conversations`, `chat_messages` |
| ইমেইল | `subscribers`, `campaigns`, `mail_outbox` |
| Marketplace সম্প্রসারণ | `buyer_accounts`, `buyer_orders`, `buyer_threads`, `staff_role_policies`, `order_notice_contacts`, `commerce_deliveries` |
| Login পরিচয় ও অনুমতি | `access_users` (UUID এবং role+subject unique), `access_grants` (user ID + feature key যৌথ PK) |
| ব্যাকআপ ও সম্পাদনার পরিচয় | `backup_runs`, `audit_actors`, `inventory_edits` |

একটি দোকানে বহু পণ্য, একটি অর্ডারে বহু দোকানের লাইন থাকতে পারে। অর্ডারের লাইন ও বিক্রির শর্তে তৎকালীন পণ্য/দোকান, দাম, পরিমাণ, ওজন, মডেল, cost ও commission-এর প্রয়োজনীয় তথ্য স্থির থাকে। কুপন ব্যবহারের রেকর্ড অর্ডারের সঙ্গে যুক্ত। একটি journal entry-র একাধিক line মিলে দুই দিক সমান করে। এই আলাদা রেকর্ডগুলির কারণেই আজ দাম বা দোকানের মডেল পাল্টালেও গতকালের রসিদ নতুন করে গণনা করতে হয় না।

### `BaseModel`-এর নির্দিষ্ট রিকোয়ারমেন্ট

`BaseModel` abstract; Lombok **`@Data`**, JPA **`@MappedSuperclass`**, এবং স্পষ্টভাবে **`@EntityListeners(AuditingEntityListener.class)`** আছে।

| ক্ষেত্র | ধরন ও নিয়ম |
|---|---|
| `id` | `String`; `@Id`, `@GeneratedValue(strategy = GenerationType.UUID)`। |
| `createdBy`, `createdAt` | `Integer` + `@CreatedBy`; UTC `LocalDateTime` + `@CreatedDate`। উভয়ই `updatable=false`। |
| `updateBy`, `updateAt` | `Integer` + `@LastModifiedBy`; UTC `LocalDateTime` + `@LastModifiedDate`। নামগুলি ইচ্ছাকৃতভাবে `updateBy` ও `updateAt`। |
| `isActive` | `Boolean`; নতুন audited record সক্রিয় হয়। পণ্যের প্রকাশ্য listing-এর `listed` থেকে এটি আলাদা। |

`@PrePersist setPreInsertData()` তৈরির সময় না থাকলে UTC সময় বসায় এবং `isActive=true` করে। `@PreUpdate setPreUpdateData()` SQL update-এর **আগে** সর্বশেষ UTC সময় লেখে। `@PostPersist` / `@PostUpdate` SQL চলার পরে, commit-এর আগে actor ও audit timestamp-এর ক্রম পরীক্ষা করে; তখন timestamp বসালে সেটি ঐ UPDATE-এ লেখা যেত না। `AuditConfiguration`-এর `@EnableJpaAuditing` ও `AuditorAware<Integer>` Spring Security-র **যাচাইকৃত** কর্মী থেকে editor ID নেয়। মূল নমুনার সঙ্গে একটি সচেতন পার্থক্য: `updateBy`-তে `updatable=false` রাখা হয়নি—দ্বিতীয় কর্মী সম্পাদনা করলে তাঁর ID লেখা না গেলে “সর্বশেষ সম্পাদক” ভুল হতো।

`audit_actors` role + পুরোনো string পরিচয়কে স্থায়ী numeric actor ID-তে মেলায়। `AccessUser` ও `InventoryEdit`—দুটি JPA entity-ই এই base class ব্যবহার করে; inventory-তে প্রতি পণ্যে প্রথম/সর্বশেষ সম্পাদক, সময় ও revision থাকে। এটি **প্রতি পরিবর্তনের পূর্ণ event log নয়**। Checkout-এর stock reservation-ও staff edit নয়। পুরোনো business ID/foreign key-কে UUID-তে পুনর্লিখন করা হয়নি।

**Migration / compatibility:** `schema.sql` নতুন table additive ভাবে তৈরি করে; এই ধাপে ছয়টি, নতুন database নয়। `MarketSeed` অনুপস্থিত account-ই backfill করে; আগের shop/employee ID, সচল কর্মীর hash, audit actor ID ও পুরোনো লেনদেন অক্ষত। আগে প্রতিনিধিত্ব হারানো কর্মীর অচল hash ও directory-তে আটকে থাকা email মেরামত হয়। DB-তে `fruits`, `fruit_rules`, `fruit_reviews` নামগুলি compatibility-র জন্য রয়ে গেছে; এগুলি category restriction নয়। Source-সহ নতুন backup-এ ৪২টি table ও access grants থাকে। প্রকৃত recovery-তে archive-এর নিজস্ব schema দিয়ে খালি প্রতিস্থাপন store ফেরানোর পরে নতুন app দিয়ে upgrade করুন। আগে private backup নিন। প্যাকেজ সরেছে: app বন্ধ করে compiled classes পরিষ্কার করে build করুন, **MySQL বা `.data` নয়**। পুরোনো binary নতুন grants বোঝে না; access প্রত্যাহারের পর যাচাই ছাড়া পুরোনো image জনসাধারণের জন্য খুলবেন না।

<a id="operations"></a>

## ৭. পরিচালনা, ব্যাকআপ ও পুনরুদ্ধারের রিকোয়ারমেন্ট

- **একটিই ডাটাবেজ:** অ্যাপের সব পরিবেশ একই MySQL host ও schema ব্যবহার করে (নতুন ইনস্টলে `zcommerce`)। IDE ও VPS-এর সংযোগপথ আলাদা হতে পারে, ডেটা নয়। আগে থেকেই MySQL থাকলে app-only `compose.app.yaml`; DB-ই না থাকলে কেবল তখন managed `compose.yaml`। একটিমাত্র চালু backend।
- **নিরাপদ যাচাই:** [`scripts/check-store.sql`](../../scripts/check-store.sql) চলমান DB-তে read-only। সাধারণ Java/Node test-এর DB লাগে না। সারি বদলায় এমন Java ও browser suite কেবল CI-র ক্ষণস্থায়ী, ownership marker-যাচাইকৃত MySQL-এ; দোকানের DB_* ব্যবহার বা reset নয়।
- **ব্যাকআপ:** ম্যানেজারের manual ও scheduled backup; ব্যবধান ১–৭২০ ঘণ্টা, সফল কপি রাখার সংখ্যা ১–৬০। `.fpop`-এ AES-256-GCM সুরক্ষিত source ZIP, schema, একই snapshot-এর table rows ও row-count manifest থাকে। `BACKUP_KEY` আলাদা করে নিরাপদে রাখতে হয়। `.env`, server secret, signing key ও সচল staff session থাকে না; **গ্রাহকের তথ্য ও password hash থাকে**, তাই archive প্রকাশ্য নয়।
- **উদ্ধার:** `scripts/restore.py` আগে decrypt করে archive, schema/source সামঞ্জস্য ও গণনা মেলায়। চাইলে শুধু যাচাই করা যায়। লিখতে হলে app বন্ধ রেখে প্রকৃত খালি প্রতিস্থাপন MySQL-এ `--database` ও `--confirm-empty`-তে একই নাম দিতে হয়। পুরোনো তথ্য থাকলে কোনো DDL-এর আগেই থামে। উদ্ধারকৃত কপি maintenance-এ থাকে; auto-dispatch, integration ও auto-backup বন্ধ, pending outbound কাজ থামানো হয়। Off-device কপি থেকে অর্ডার, ছাড়, stock ও debit/credit মিললেই মহড়া সফল।
- **CI/CD ও rollback:** push/PR-এ build ও পরীক্ষা। সফল `main` push-এর যাচাইয়ের পর GHCR image publish হয়। Production deployment আলাদা opt-in: trusted self-hosted runner, private environment ও immutable image digest লাগে। `scripts/deploy.sh` non-demo store readiness দেখে; ব্যর্থ হলে পুরোনো image-এ ফেরে বা প্রথম deploy হলে নতুন অ্যাপ থামায়। **Image rollback MySQL-এর লেনদেন rollback নয়।**
- **ভাষা ও সময়:** ক্রেতার অঙ্ক BDT, ব্যবসার দিন `Asia/Dhaka`, অডিট সময় UTC। বাংলা নাম, রসিদ/PDF, পুনরুদ্ধার ও মোবাইল পর্দা যাচাইয়ের বিষয়। বাংলা সেটআপ, ভূমিকা অনুযায়ী ব্যবহার, মাসের ফল লেখার ছক এবং অফলাইন HTML বইও সরবরাহের অংশ।

<a id="integrations"></a>

## ৮. বাইরের সেবা: কী তৈরি হয়েছে, কী এখনও প্রমাণ করতে হবে

| সংযোগ | বাস্তবায়িত নিয়ম | চালুর আগে গ্রহণযোগ্যতার প্রমাণ |
|---|---|---|
| SSLCommerz | Hosted payment; কার্ডের তথ্য Z Commerce নেয় না। Callback/IPN এলে server-side validation-এ provider status/risk, order ID, net amount ও BDT মেলালে Paid। Sandbox অর্ডার অন্য পরিবেশে verify নয়। | অনুমোদিত sandbox merchant-এ নতুন লেনদেন, portal-এ একই অঙ্ক/ID, ব্যর্থ বা বাতিল return-এ Paid না হওয়া। |
| RedX ও Pathao Courier | আলাদা adapter, area mapping, সংরক্ষিত ওজন ও আদায়যোগ্য COD, একটি অর্ডারে একটি booking। অনিশ্চিত ফল হলে reconcile। | দুটির জন্য **আলাদা** অনুমোদিত sandbox booking ও provider reference মিলতে হবে। |
| Steadfast | Adapter আছে; নিরাপদ non-dispatching sandbox endpoint নিশ্চিত নয় বলে sandbox booking বন্ধ। | Production-এ পরীক্ষামূলক parcel বানানো নয়; provider অনুমোদন ও নিরাপদ যাচাইপথ প্রয়োজন। |
| Analytics ও CRM | Outbox থেকে HTTPS receiver-এ HMAC-SHA256 signature ও idempotency key। CRM-এ নাম/ফোনও যায়; analytics-এ ওই অতিরিক্ত ক্ষেত্র নয়। | নিজস্ব receiver-এ signature, সম্মতি ও duplicate event একবার গণনা যাচাই। |
| Resend ও ঐচ্ছিক AI | Mail-এর আলাদা enable flag/verified sender; staging recipient সীমিত রাখা যায়। AI-তে trusted HTTPS endpoint ও ক্রেতার স্পষ্ট সম্মতি লাগে। | Mail-এর provider record **ও** পরীক্ষকের inbox; AI-এর সম্মতি, model log ও fallback—প্রত্যেকটি স্বাধীনভাবে মেলাতে হবে। |

নতুন স্বাভাবিক ইনস্টলে payment/courier/webhook নিজে থেকে live হয় না। Server-এর অনুমোদন, নির্দিষ্ট পরিবেশ, সংশ্লিষ্ট credentials ও integration setting লাগে। `Check saved config` বা `scripts/staging-check.py`-এর app-side evidence বাস্তব সেবার ছাড়পত্র নয়। Password, JWT, receipt/chat token, কুপন, backup key, পূর্ণ ঠিকানা বা provider payload Git, স্ক্রিনশট বা শেয়ার করা রিপোর্টে রাখা যাবে না।

<a id="verification"></a>

## ৯. SQA: কোন দাবির কী প্রমাণ আছে

Marketplace সম্প্রসারণের জন্য নিচের ঐতিহাসিক ফল পুনর্ব্যবহার করা হয়নি। বর্তমান স্থানীয় যাচাই ও বাকি MySQL/CI ধাপ [যাচাইয়ের নথিতে](../verification.md)।

**নাম পরিবর্তনের আগের স্থানীয় ফল (PR #৯):** সাধারণ Java **১০/১০** কোনো DB ছাড়াই। Runner-এর এক MySQL 8.0.29-এ পূর্ণ Java **৬৭/৬৭** (JPA audit-ও MySQL), Chromium **১৬/১৬**, Node **৪/৪**, UI build সফল। নতুন পরীক্ষা HR বনাম credential অধিকার, পুরোনো desk email/hash-এর idempotent মেরামত, stale policy `409` ও UI reload, grant retention/reactivation এবং ২৪ category-তে ১২৮০/৭৬৮/৩৯০px layout দেখেছে। Python staging/restore **৯/৯**, deployment stub সফল। তৎকালীন ভরা `fruitpop` schema অক্ষত রেখে restore প্রত্যাখ্যান ও একই নামের খালি প্রতিস্থাপনে **৩৬/৩৬** টেবিল যাচাই হয়েছে। [পদ্ধতি ও সীমা](../verification.md)।

**PR #৮-এর স্থানীয় ফল (ঐতিহাসিক):** Java/H2 **৬৩/৬৩**, MySQL 8.0.29 কনফিগার করেও **৬৩/৬৩**; দুই ক্ষেত্রেই failure/error/skip শূন্য (JPA slice H2-তে, ৫২টি real HTTP case নির্বাচিত DB-তে)। `DirectoryApiIntegrationTest`-এ hierarchy, uniqueness, policy change, aggregate ও credential boundary; `MarketIntegrationTest`-এ non-fruit checkout/fee/receipt ও দুই mode। Node client **৪/৪**, production build সফল, Chromium 141 **১৪/১৪** (নতুন category/neutral ছবি এবং permission বদলের পর vendor menu-সহ), offline staging **৫/৫**, deployment stub সফল। কোনো বাস্তব payment, email, parcel বা production deploy চালানো হয়নি।

**PR #৮-এর MySQL upgrade ও restore মহড়া (ঐতিহাসিক):** আগের ৩৪-টেবিলের schema-তে সম্পাদিত পণ্যের নাম, পুরোনো দোকান, support employee ও বাংলা order line রেখে নতুন JAR চালানো হয়েছে। ৩৬ টেবিলে ওঠার পর পুরোনো রসিদে একই নাম ও ৳২৪০ total পাওয়া গেছে। নতুন notebook ও সীমিত vendor grant-সহ encrypted backup নিয়ে `scripts/restore.py` দিয়ে পৃথক খালি DB-তে ফেরানো হয়েছে। **৩৬/৩৬ টেবিলের সারি-সংখ্যা**, user ID/code/email/revision, vendor-এর একমাত্র `inventory` grant এবং পুরোনো order line মিলেছে; recovery DB maintenance mode-এ ছিল। এটি বিচ্ছিন্ন fixture-এ recovery test, live দোকানের backup নয়।

**এখন যাচাই করতে:** [নিরাপদ যাচাইয়ের ধাপ](../verification.md) অনুসরণ করুন। `npm ci`, `npm run test:client`, `npm run build`, `mvn -f backend/pom.xml package` চালাতে কোনো test schema বানাতে হয় না। চলমান DB-তে শুধু পড়া, আর পূর্ণ Java ও Chromium suite-এর জন্য CI-র নিজস্ব fixture।

**এখনও সীমা আছে:** বড় ক্যাটালগের জন্য `/products` এবং কর্মীদের মূল collection-গুলি server-paged। পুরোনো `/store` bootstrap সম্পূর্ণ দৃশ্যমান catalog আনে; কিছু studio aggregate এখনও bounded recent-list বা পুরোনো list, পূর্ণ server-paged CRUD নয়। সব legacy DTO ও list এই মানে এসেছে বলে দাবি করা হচ্ছে না। বড় deployment-এর আগে facet-সহ public search, সব studio list-এর server paging এবং প্রকৃত load test আলাদা acceptance gate। নতুন product photo deployer build-এ যোগ করেন; browser upload/CDN নয়।

**ঐতিহাসিক প্রমাণ (PR #৬ পর্যন্ত; এই শাখার ফল নয়):**

| পরীক্ষা | ফল ও সীমা |
|---|---|
| Java · H2 | **৫৮/৫৮ পাস**; Maven package সফল। JUnit 5, Mockito, MockMvc/Spring Security, JPA audit ও real HTTP পরীক্ষা। |
| Java · বিচ্ছিন্ন MySQL 8.0.29 | **৫৮/৫৮ পাস**। প্রতি পূর্ণ রানে ৪৭টি real-HTTP test নির্বাচিত DB নেয়; JPA slice-টি H2-তেই চলে। দুটি রান মিলে ১১৬টি পৃথক test case নয়। |
| React client ও build | Node client-contract **৪/৪**, Vite production build ও backup source bundle সফল। |
| ব্রাউজার | Chromium 141-এ **১৩/১৩**। মোবাইল checkout, commit-এর পর উত্তর হারিয়ে retry, vendor isolation, ২৬টি hidden product দুই পাতায় দেখা, archive, সেশন বাতিল, সাপোর্ট handoff, report/export ও download। |
| ডেটা অক্ষত থাকা | PR #৫-এ আগের ৩২-টেবিল fixture upgrade ও পৃথক MySQL-এ encrypted restore: **৩৪/৩৪ টেবিলের** গণনা মেলে; পুরোনো বাংলা গ্রাহক, অর্ডার ও editor attribution থাকে। PR #৬ নতুন schema migration চায়নি। |
| পরিচালনার সুরক্ষা | Offline staging-evidence test **৫/৫**; readiness ও rollback smoke test পাস। এগুলি আসল টাকা, courier dispatch বা VPS rollout নয়। |
| Hosted CI ও release | PR #৬-এর [PR check](https://github.com/solverbd/e-commerce/actions/runs/44891023474) ও [branch check](https://github.com/solverbd/e-commerce/actions/runs/44891019349) সফল। মার্জের পর [main verification](https://github.com/solverbd/e-commerce/actions/runs/44891741024) সফল (Temurin 21, Node 22, MySQL 8.4, Chrome)। [Release run](https://github.com/solverbd/e-commerce/actions/runs/44892004136)-এ `publish` সফল, `deploy` **skipped**। |

**যা এখনও অপারেটরের করণীয়:** নিজের কম্পিউটারে ৩০ দিনের ব্যবহার, restart-এর পরে রসিদ মিলানো, off-device কপির নিয়মিত যাচাই ও জরুরি পুনরুদ্ধারের প্রস্তুতি, বাস্তব হিসাবরক্ষকের reconciliation, নিজস্ব provider staging এবং production monitoring/লোড/DR যাচাই। নির্দেশিকা ও পরীক্ষার ছক তৈরি হয়েছে; এগুলি দিয়ে মাসব্যাপী uptime, disaster-recovery সময় বা আইনগত হিসাবের শুদ্ধতা প্রমাণিত বলা হচ্ছে না।

### কোড ও বিস্তারিত নির্দেশিকা কোথায়

- [Java প্যাকেজ](../../backend/src/main/java/com/zeronotzeroit/zcommerce/) · [ডেটাবেস schema](../../backend/src/main/resources/schema.sql) · [React client](../../frontend/src/) · [API ও অডিটের বাংলা উদাহরণ](../backend-architecture.bn.md)
- [স্থানীয় সেটআপ](../setup-local.bn.md) · [ক্রেতা ও কর্মীর ব্যবহার](../user-guide.bn.md) · [ব্যবসা স্টুডিও](../studio.md) · [৩০ দিনের দিনপঞ্জি](../local-month.bn.md) · [এক ফাইলের অফলাইন ব্যবহারপুস্তক](../Z-Commerce-Guide.bn.html)
- [ব্যাকআপ ও restore](../backup-restore.bn.md) · [VPS ও রিলিজ](../setup-vps.bn.md) · [সংযোগের চুক্তি](../integrations.md) · [provider acceptance](../staging.bn.md) · [পরীক্ষার পদ্ধতি ও আগের ফল](../verification.md)
