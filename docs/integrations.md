# ৮ · বাইরের সংযোগ ও অ্যাপের ঠিকানার অভিধান

**এক মাসের লোকাল দোকান চালাতে এই পাতার কোনো সংযোগ সক্রিয় করবেন না।** [প্রথম অর্ডার](user-guide.bn.md) সরাসরি MySQL ও COD দিয়েই হয়। পরে নিজের অনুমোদিত অ্যাকাউন্টে যাচাই বা কোড রক্ষণাবেক্ষণের সময় এই পাতাটি কাজে লাগবে।

## সহজ ভাষায় চারটি শব্দ

- **Provider / সেবাদাতা:** যেমন পেমেন্ট নেয় SSLCommerz, parcel নেয় কুরিয়ার। Z Commerce তাদের খাতায় টাকা বা parcel নিজে থেকে সত্য বলে ধরে নেয় না।
- **Sandbox / স্টেজিং:** প্রতিষ্ঠানের আসল নেটওয়ার্কে *পরীক্ষার* অ্যাকাউন্ট। **Production** মানে সত্যিকারের টাকা, ডাক বা ডেলিভারি। স্থানীয় অনুকরণ ও কোনো চাবি আছে কি না দেখা—কোনোটিই প্রতিষ্ঠানের যাচাই নয়।
- **Callback / IPN:** পেমেন্টের পরে সেবাদাতা আমাদের সার্ভারে যে খবর পাঠায়। শুধু ক্রেতার ব্রাউজারে “success” লেখা টাকা পাওয়ার প্রমাণ নয়।
- **Webhook / outbox:** দোকানে ঘটনা ঘটলে নির্দিষ্ট গ্রাহক-ব্যবস্থাপনা বা বিশ্লেষণ সার্ভারে খবর যায়। যাওয়ার আগে DB-র পাঠানোর খাতায় থাকে। সাময়িক ব্যর্থতায় একই ঘটনার দ্বিতীয় কপি যেন নতুন বিক্রি হিসেবে না ধরা হয় তারও পরিচয় থাকে।

## কার কী প্রয়োজন (শুধু **সার্ভারে**)

আগে [নিয়ন্ত্রিত pre-launch শর্ত](staging.bn.md) মিলিয়ে নিজের provider test account নিন। চলমান live খাতায় sandbox লেনদেন নয়। চাবিগুলি secret manager/সুরক্ষিত environment file-এ দিন। React, Git, চ্যাট বা স্ক্রিনশটে নয়। External payment/courier/webhook-এর জন্য স্বাভাবিক প্রোফাইল ও `ENABLE_LIVE_INTEGRATIONS=true` লাগবে। পরিবর্তনের পরে **অ্যাপ** নতুন environment নিয়ে চালান। তারপর Store manager → **Integrations → Configure** → দরকারি একটি সংযোগ enable, সঠিক mode, Save। **Check saved config** টাকা কাটে না, parcel বানায় না, merchant authentication-ও প্রমাণ করে না।

| কোন সেবা | কোন মান লাগে | কী ঘটে |
|---|---|---|
| SSLCommerz | `SSLCOMMERZ_STORE_ID`, `SSLCOMMERZ_PASSWORD`, বাহ্যিক HTTPS `PUBLIC_URL`, `SSLCOMMERZ_ENV=sandbox` বা `production` | সেবাদাতার নিজস্ব পেমেন্ট পাতা খোলে; কার্ডের তথ্য Z Commerce নেয় না |
| RedX | `REDX_TOKEN`, `COURIER_AREAS`; `COURIER_ENV=sandbox` বা `production` | সেবাদাতার area ID, পণ্যের ঘোষিত মূল্য, parcel weight ও আদায়যোগ্য COD দিয়ে parcel |
| Pathao Courier | `PATHAO_CLIENT_ID`, `PATHAO_CLIENT_SECRET`, `PATHAO_USERNAME`, `PATHAO_PASSWORD`, `PATHAO_STORE_ID`, `COURIER_AREAS`; একই `COURIER_ENV` | merchant token নিয়ে নির্দিষ্ট দোকানের consignment তৈরি; তার রেফারেন্স রাখা হয় |
| Steadfast | `STEADFAST_API_KEY`, `STEADFAST_SECRET`; শুধু অনুমোদিত **production**-এ `COURIER_ENV=production` | invoice, প্রাপক, COD দিয়ে consignment। এই adapter-এ নিরাপদ sandbox route নেই; পরীক্ষার জন্য production নয় |
| Analytics / CRM | `ANALYTICS_URL`, `ANALYTICS_SECRET` / `CRM_URL`, `CRM_SECRET` | ম্যানেজারের নিয়ন্ত্রিত HTTPS receiver-এ স্বাক্ষরসহ খবর। **CRM-এ নাম ও ফোন যায়**; যথাযথ সম্মতি ছাড়া নয় |
| নিউজলেটার | `ENABLE_LIVE_MAIL=true`, `NEWSLETTER_API_KEY`, verified `NEWSLETTER_FROM`, HTTPS `PUBLIC_URL`; স্টেজিংয়ে `NEWSLETTER_TEST_RECIPIENT` | সম্মতি নিশ্চিত করার link ও প্রচারপত্র; সেবাদাতা Resend। স্টেজিংয়ে কেবল নিজের পরীক্ষার inbox |
| বাহ্যিক AI | `AI_CHAT_URL`, `AI_CHAT_MODEL`, `AI_CHAT_KEY` | বিশ্বস্ত HTTPS chat-completions endpoint-এ স্পষ্ট সম্মতি দেওয়া বর্তমান প্রশ্ন; স্থানীয় সহায়তা চালাতে এগুলি লাগবে না |

`COURIER_AREAS`-এ JSON-এর key হল checkout-এর **হুবহু** এলাকার নাম, যেমন `Dhanmondi`। ভিতরে RedX-এর `redx`, Pathao-র `city`, `zone`, ঐচ্ছিক `area` হল provider-এর নম্বর। আন্দাজ নয়, নিজের **সংশ্লিষ্ট পরিবেশের** merchant portal থেকে নিন। ওজন আসে অর্ডারের প্রতিটি লাইনে সংরক্ষিত `weightGrams × quantity`-এর যোগফল থেকে।

**পেমেন্টের সীমা:** `/api/payments/ipn` ও `/api/payments/return/{success,fail,cancel}` HTTPS-এ পৌঁছাতে হবে। নতুন বাইরের অর্ডার তৈরির সময় `paymentMode=sandbox` অথবা `live` স্থির হয়। সেশন/যাচাইয়ের সময় তার বিপরীত পরিবেশ নেয় না। সার্ভার provider-এর কাছে status (`VALID` বা `VALIDATED`), risk, অর্ডার ID, net অঙ্ক ও BDT মেলানোর পরই Paid। Fail/Cancel return-এ Paid হয় না। Pending বাহ্যিক payment নিজে থেকে মেয়াদ ফুরিয়ে stock ছাড়ে না। পুরোনো সংস্করণে `live` লেখা কোনো আসলে sandbox order ঝুলে থাকলে পুরোনো পরিবেশে সেটি আগে মেলান।

**কুরিয়ার:** Confirmed/Packed অর্ডারের **একটি** booking; vendor-দের পণ্য আগে এক জায়গায় আনতে হয়। ম্যানেজার চাইলে অনুমোদিত সেবায় Site settings → Preferred courier → Automatic delivery booking; চালু থাকলে পটভূমির worker প্রায় ২০ সেকেন্ড অন্তর যোগ্য অর্ডার দেখে। কোনো পেমেন্টের sandbox shipment production-এ বা উল্টো দিকে নয়; `COURIER_ENV` অনুপস্থিত/ভুল হলে external booking বন্ধ। উত্তর অস্পষ্ট বা মাঝপথে বন্ধ হলে `Needs review` (আটকে থাকা reservation প্রায় ১০ মিনিট পরে পর্যালোচনায় যায়)। আরেকবার Book চাপার আগে portal-এ merchant invoice খুঁজুন। রেফারেন্স পাওয়া গেলে যাচাই করে link, না হওয়ার স্বাধীন প্রমাণ থাকলেই release। Delivered ও COD আদায় *মানুষ* নিশ্চিত করে।

## ওয়েবহুক গ্রহণকারীর চুক্তি (পরবর্তী রক্ষণাবেক্ষণ)

নিজের HTTPS receiver-এ `POST` ও `Content-Type: application/json` নিন। `id`, `event`, `orderId`, `total` (পূর্ণ টাকা), `currency`; শুধু CRM-এ অতিরিক্ত `name`, `phone`। যেমন `order.created`, `payment.received`, `order.dispatched`, `order.delivered`। **মূল request body-র bytes** ও সংশ্লিষ্ট secret দিয়ে HMAC-SHA256 মেলান; `X-ZCommerce-Signature` (পুরোনো receiver-এর জন্য একই মান `X-FruitPop-Signature`-এও পাঠানো হয়) হল `sha256=`-এর পরে hex। তুলনায় constant-time পদ্ধতি ব্যবহার করুন। গ্রহণের পরে 2xx দিন, ধীর কাজ পরে করুন। `Idempotency-Key`/event `id` আগে নেওয়া হলে দ্বিতীয়বার কাজ নয়। Integration activity-তে ব্যর্থ বার্তা স্পষ্টভাবে Retry করা যায়; আগের স্থানীয় অনুকরণের ঘটনা পরে mode বদলালেও বাস্তবে পাঠানো হয় না। Receiver-র ঠিকানা server configuration থেকে, ক্রেতার input নয়।

## API পড়ার নিয়ম

**API** হল পর্দার সঙ্গে সার্ভারের চুক্তি। `GET` মানে পড়া; `POST` মানে সার্ভারে তথ্য পাঠিয়ে কাজ চাওয়া। এই পাতার **পুরোনো, এখনও সমর্থিত** ঠিকানাগুলির শুরু `/api`: নিচে `GET /store` মানে ব্রাউজারে `http://127.0.0.1:8080/api/store`। `{id}` মানে নির্দিষ্ট রেকর্ড নম্বরের জায়গা। `JSON` হল নাম ও মানে সাজানো তথ্য। সাধারণ উত্তর 2xx হলে সফল; ব্যর্থ request-এ non-2xx ও ত্রুটির `message` দেখুন। `401` হলে প্রবেশাধিকার নেই/মেয়াদ শেষ, `403` হলে ঐ ভূমিকার অনুমতি নেই। Checkout-এর অঙ্ক পূর্ণ টাকা (BDT), quantity পূর্ণ বিক্রয় একক; হিসাবের journal-এ দুই দশমিক চলে। Timestamp সাধারণত UTC, ব্যবসার তারিখ ঢাকা।

**নতুন কোডে `/api/v1` ব্যবহার করুন।** আলাদা login, product create/update/archive, `content` থেকে ফল ও `pagination` পড়ার উদাহরণ [v1 API ও অনুমতির চুক্তিতে](backend-architecture.bn.md) আছে। নিচের provider callback ও পুরোনো clients পাল্টানো বাধ্যতামূলক নয়।

### ক্রেতার দিক

| পদ্ধতি ও পথ | চাওয়া / ফল |
|---|---|
| `GET /store`, `GET /vendor-directory`, `POST /visits` | দৃশ্যমান ফল, প্রকাশ্য সেটিংস, সক্রিয় দোকান, checkout area ও payment availability; vendor sign-in-এর দোকানতালিকা; visit গণনা। পণ্যের ছবি `/images/{photo}.webp` |
| `POST /coupons/preview` | `phone`, `couponCode`, `items` (`productId`, `quantity`)। কেবল হিসাব: `subtotal`, `discount`, `delivery`, `total`; কোনো ব্যবহার কাটে না বা code-এর তালিকা দেয় না |
| `POST /orders` | `requestKey` (নতুন checkout-এ নতুন UUID, উত্তর হারালে **একই key ও অপরিবর্তিত payload**), `name`, `phone`, `area`, `address`, ঐচ্ছিক `note`, `paymentMethod` (`COD`/`Online`), `items`; বাহ্যিক Online-এ `email` আবশ্যক। `couponCode` ঐচ্ছিক; `expectedTotal` অমিল হলে বাতিল করতে পারে, price বসাতে পারে না। উত্তর: order ID ও private receipt token |
| `POST /orders/track` | `{id, phone}` বা `{id, token}`। সবার অর্ডারের কোনো প্রকাশ্য তালিকা নেই |
| `POST /payments/{id}/start` | `{token}` দিয়ে নিজের pending অর্ডারের hosted payment URL। বহিরাগত payment ছাড়াই টাকা পাওয়ার কোনো বিকল্প endpoint নেই; `/payments/{id}/demo-confirm` ও `/orders/{id}/cancel-payment` কেবল অনুকৃত reservation-এর জন্য, এই মাসের পথ নয় |
| `GET/POST /products/{id}/reviews` (পুরোনো `/fruits/{id}/reviews`-ও চলে) | প্রকাশিত review পড়া; দিতে হলে token-সহ সংশ্লিষ্ট delivered অর্ডারে সত্যিই কেনা পণ্য হতে হবে |

### কর্মী ও ব্যবস্থাপনা

`POST /staff/login`: ম্যানেজার `{password}`, ভেন্ডর `{vendorId, password}`। প্রতিনিধির আলাদা `POST /desk/login`। ফেরত পাওয়া token-টি অনুমোদিত request-এর `Authorization: Bearer …` header-এ যায়; password প্রতিবার পাঠাতে হয় না। এটি JWT; সার্ভার স্বাক্ষরের সঙ্গে সচল সেশনও মেলায়। `POST /staff/logout`-এ session বাতিল। Token হাতে পেলে অন্য কেউ তার মেয়াদে অধিকার পেতে পারে; লগ/চ্যাটে কপি নয়।

| পদ্ধতি ও পথ (`/api`-এর পরে) | কাজ / বাধা |
|---|---|
| `GET /staff/workspace` | ভূমিকা অনুযায়ী সারাংশ। `view=orders`/`customers`, `q`, `page` (প্রথম পাতা ০, প্রতি পাতায় ২৫), orders-এ `status`। `ordersTotal`/`customersTotal` মিলে যাওয়া রেকর্ডের সংখ্যা; `stats` পুরো অনুমোদিত পরিসরের |
| `POST /staff/products` | তৈরি/সম্পাদনা (`id`)। `vendorId`, `name`, `category`, `price`, `unit`, `stock`, `weightGrams`, `photo`, `badge`, `description`, `listed`। edit-এ `previousStock` পাঠিয়ে মধ্যবর্তী বিক্রির মজুত চাপা পড়া ঠেকান |
| `POST /staff/vendors`, `POST /staff/customers` | ম্যানেজার shop তৈরি/স্থগিত/পাসওয়ার্ড নির্ধারণ; ভেন্ডর নিজের প্রোফাইল। ম্যানেজার `phone` দিয়ে গ্রাহকের `name`, `area`, `address` সম্পাদনা—পুরোনো order অপরিবর্তিত |
| `GET/POST /staff/customers/{mobile}/coupons` | শুধু ম্যানেজার, বিদ্যমান গ্রাহক। `kind=Fixed` বা `Percent`, `faceValue`, `minSubtotal`, `maxDiscount` (Fixed-এ ০, Percent-এ ০ মানে cap নেই), `startsOn`, `endsOn` (উভয় দিনসহ), `useLimit`। `redeemCode` গ্রাহকের গোপন code; `id` ব্যবস্থাপনার জন্য |
| `POST /staff/coupons/{id}/state` | `{enabled: true}` বা `false`। ব্যবহার ও ঐতিহাসিক অঙ্ক অক্ষত থাকে |
| `POST /staff/orders/{id}/status`, `POST /staff/orders/{id}/pack` | ম্যানেজার `{status}`-এ অনুমোদিত পরিবর্তন; ভেন্ডরের pack কেবল নিজের লাইনে। `Dispatched` status ইচ্ছামতো বসানো যায় না। অনুমোদিত pre-shipment cancellation-এ stock/কুপনের ব্যবহার একবার ফেরে |
| `POST /staff/orders/{id}/dispatch`, `POST /staff/orders/{id}/reconcile` | যথাক্রমে `{provider: "redx"}` (বা `steadfast`/`pathao`) দিয়ে booking; অস্পষ্ট booking যাচাই শেষে `{reference}` অথবা নিশ্চিত না-বুক হলে `{notBooked: true}` |
| `POST /staff/settings` | workspace-এর settings form থেকে নাম, support email, delivery নীতি, vendor mode, maintenance, preferred courier, auto-dispatch ইত্যাদি |
| `POST /staff/integrations/{code}`, `POST /staff/integrations/{code}/check` | `{enabled, liveMode}` সংরক্ষণ; দ্বিতীয়টি **শুধু configuration পরীক্ষা** |
| `POST /staff/events/{id}/retry` | ব্যর্থ webhook একই event ID-তে পুনরায় পাঠানোর অনুরোধ |
| `GET /staff/reports` ও `GET /staff/reports/{id}` | অনুমোদিত report তালিকা ও প্রয়োজনমতো `from`/`to` তারিখে তথ্য। PDF ও Excel পর্দা থেকে বের হয় |

দৈনন্দিন কাজের জন্য এসব POST নিজে লেখার দরকার নেই। [ব্যবহারবিধি](user-guide.bn.md) ও [স্টুডিও](studio.md)-র ফর্মই সঠিক অনুরোধ বানায়। বাইরের টাকা/পার্সেল/ইমেইল/মডেল যাচাই করতে হলে [স্টেজিংয়ের প্রমাণপত্র](staging.bn.md) অনুসরণ করুন।

## অর্ডারের ইমেইল, রিপোর্ট ও অ্যাকাউন্ট চ্যাটের webhook

Newsletter-এর `mail_outbox` নয়: `commerce_deliveries`-এ ব্যবসায়িক পরিবর্তনের সঙ্গে একই transaction-এ ঘটনা লেখা হয়। **Integrations → Event delivery center**-এ ঘটনা খুললে তার টেক্সট ও অবস্থা দেখা যায়; গ্রাহকের ইমেইল, credentials বা chat transcript এই তালিকায় আসে না।

| ঘটনা | প্রাপক ও বিষয় |
|---|---|
| অর্ডার তৈরি (COD Placed / online Awaiting payment), payment received, confirm, pack, dispatch, delivery, COD collection, cancellation | Checkout-এ updates চাওয়া ঠিকানা; পৃথকভাবে operator-এর operations inbox। শুধু vendor-এর কিছু লাইন pack করা পুরো অর্ডারের Packed ধাপ নয়। |
| ক্রেতা নিবন্ধন, role policy change, journal posted, quotation/invoice issue, conversion, collection ও void | Operations inbox-এ সংক্ষিপ্ত রেফারেন্স; password, receipt token বা ব্যক্তিগত ledger line নয়। |
| **Run report** | রিপোর্টের নাম, period ও row count operations inbox-এ; export বা customer list সংযুক্ত হয় না। শুধু GET preview, dashboard refresh বা PDF আবার নামালে নতুন ইমেইল নয়। একই generate request key-র retry দ্বিতীয় notification করে না। |
| অ্যাকাউন্টধারীর human handoff, message, desk reply ও close | Operations inbox ও signed webhook। অতিথির কথোপকথন বা FAQ বার্তা বাইরে পাঠানো হয় না। |

**লোকালে কিছুই পাঠাতে হয় না।** ইমেইল চালাতে স্বাভাবিক (non-demo) app, নিজের HTTPS `PUBLIC_URL`, যাচাইকৃত Resend sender `NEWSLETTER_FROM`, `NEWSLETTER_API_KEY`, এবং **দুটি** switch `ENABLE_LIVE_MAIL=true`, `ENABLE_COMMERCE_MAIL=true` লাগে। `COMMERCE_OPERATIONS_EMAIL` ফাঁকা থাকলে operations mail preview-তেই থাকবে। Staging-এ শুধু নিজের পরীক্ষার ঠিকানা `NEWSLETTER_TEST_RECIPIENT` দিন; অন্য ঠিকানায় পাঠানো হবে না। Sandbox/demo payment বা অনুকৃত shipment-যুক্ত order notice preview থাকে। পুরোনো Preview পরে switch চালালেও লাইভ হয় না।

**চ্যাট সংযোগ:** নিজের HTTPS `SUPPORT_WEBHOOK_URL`, আলাদা random `SUPPORT_WEBHOOK_SECRET` (অন্তত ৩২ অক্ষর), non-demo backend এবং `ENABLE_LIVE_INTEGRATIONS=true`। Receiver-এ raw POST body-র HMAC-SHA256 মিলিয়ে নিন: `X-ZCommerce-Signature: sha256=<hex>`। Body-তে কেবল `id`, `event`, `conversationId`, `messageId`, `createdAt`। Event হল `chat.handoff`, `chat.message`, `chat.reply` বা `chat.closed`। `Idempotency-Key`/`id` দিয়ে duplicate বাদ দিন। Webhook কোনো login বা বার্তা পড়া/লেখার credential নয়। প্রকৃত বার্তা ও উত্তর authenticated account/desk API-তেই থাকে; UI সেগুলি কয়েক সেকেন্ড অন্তর নেয়। AI আলাদা ও ঐচ্ছিক।

**নিরাপদ যাচাই:** (১) নিয়ন্ত্রিত inbox দিয়ে COD test order-এ consent দিন, (২) confirm করে event ও provider-এর sending log ও inbox মিলিয়ে দেখুন, (৩) account chat থেকে handoff ও desk reply করে receiver-এর signature ও event ID মেলান, (৪) একবার **Run report** করে operation email-এ শুধু সারাংশ আছে কি না দেখুন। কোনো বাস্তব টাকা বা পার্সেল দিয়ে এই যাচাই করবেন না। `Accepted` মানে provider-এর স্বীকৃতি, inbox delivery নয়। সরাসরি প্রত্যাখ্যাত `Failed` delivery-তে config ঠিক করে **Retry delivery** করা যায়। Timeout, অনিশ্চিত উত্তর বা interrupted send → `Needs review`; receiver/provider log না মিলিয়ে আবার পাঠাবেন না। Restore pending/sending notification skip করে।
