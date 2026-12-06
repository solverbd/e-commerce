# ৯ · নিজের অ্যাকাউন্ট দিয়ে বাইরের সেবার আলাদা পরীক্ষা

**আপনার এক মাসের লোকাল পরীক্ষার ধাপ নয়।** লোকাল মাসে পেমেন্ট, কুরিয়ার, ইমেইল ও বাহ্যিক AI বন্ধ রাখুন। কোনো দ্বিতীয় DB, গ্রাহক তালিকার কপি বা production dump লাগবে না।

**স্টেজিং** মানে জনসাধারণের দোকান খোলার আগে একই দোকানের নিয়ন্ত্রিত pre-launch সময়। **Sandbox** এখানে সেবাদাতা প্রতিষ্ঠানের পরীক্ষার নেটওয়ার্ক/অ্যাকাউন্ট—আপনার PC-তে নকল উত্তর নয়। **Acceptance** মানে একই ঘটনার প্রমাণ *দুই জায়গায়* মেলা: Z Commerce-এ রসিদ এবং স্বাধীনভাবে provider-এর portal/inbox/model log-এ তার প্রমাণ।

**শেষ নথিভুক্ত অবস্থা (১৮ নভেম্বর ২০২৬, UTC): বাহ্যিক যাচাই হয়নি (`BLOCKED`)।** অনুমোদিত public HTTPS staging origin, operator-এর merchant sandbox credentials, test inbox/sender বা model account নিয়ে পরীক্ষা হয়নি। কোনো টাকা কাটা, পার্সেল বুক, বাইরের mail বা AI call-কে সফল বলা হচ্ছে না। নিচের ধাপগুলি **আপনি/আপনার অনুমোদিত অপারেটর নিজের credentials দিয়ে নিজের পরিবেশে** করবেন। চাবি, password, OTP, test card বা private link চ্যাট/Git-এ দেবেন না।

## ১. শুরু করার অনুমতি ও সীমা

1. [VPS নির্দেশিকা](setup-vps.bn.md) অনুযায়ী **একমাত্র `zcommerce` ও একটিমাত্র backend** রাখুন। কেবল public launch-এর **আগে**, বাস্তব গ্রাহক/লেনদেন/queue না থাকলে, HTTPS access নিয়ন্ত্রিত রেখে আর নিজের পরীক্ষার পরিচয় দিয়ে নিচের কাজ করা যায়। Sandbox অর্ডারও একই DB-তে রেকর্ড হবে। **চলমান live দোকানে এই পরীক্ষাগুলি করবেন না**; সে ক্ষেত্রে `BLOCKED` লিখুন। Live ও staging app একসঙ্গে একই DB-তে নয়।
2. দায়িত্বপ্রাপ্ত ব্যক্তি, পরীক্ষার সময়, কোন account/inbox ব্যবহার করবেন ও অনুমোদিত খরচ লিখুন। Auto-dispatch, CRM ও analytics বন্ধ। পুরোনো campaign/queued job/booking নেই নিশ্চিত করুন। একবারে এক সেবা পরীক্ষা করুন। সেবাদাতার সঙ্গে **পরীক্ষায় সত্যিই pickup/টাকা নেওয়া হবে না** নিশ্চিত না হলে সেখানে থামুন।
3. আপনার **নিজের** merchant/provider console থেকে **sandbox-এর** চাবি/ID সংগ্রহ করুন। অফিসিয়াল নথি/সহায়তা থেকে বর্তমান API, endpoint, এলাকার পরিচয় ও test instrument মেলান। কেবল production access পাওয়া গেলে সেটিকে পরীক্ষার চাবি হিসেবে ব্যবহার নয়। ইমেইলে শুধু নিজের নিয়ন্ত্রিত প্রাপক, AI-এ সীমিত quota। Credentials সার্ভারে বসান, React বা UI-র textbox-এ নয়।

| সেবা | সুরক্ষিত server environment-এ যা লাগবে | কী না পেলে থামবেন |
|---|---|---|
| SSLCommerz | সঠিক HTTPS `PUBLIC_URL`, `ENABLE_LIVE_INTEGRATIONS=true`, `SSLCOMMERZ_ENV=sandbox`, `SSLCOMMERZ_STORE_ID`, `SSLCOMMERZ_PASSWORD` | test merchant portal ও public callback দুটোই চাই |
| RedX | `ENABLE_LIVE_INTEGRATIONS=true`, `COURIER_ENV=sandbox`, `REDX_TOKEN`, `COURIER_AREAS`-এ নির্বাচিত এলাকার অনুমোদিত `redx` ID | `sandbox.redx.com.bd`-এর test account-এ parcel দেখা যাবে |
| Pathao | একই courier flags, `PATHAO_CLIENT_ID`, `PATHAO_CLIENT_SECRET`, `PATHAO_USERNAME`, `PATHAO_PASSWORD`, `PATHAO_STORE_ID`, `COURIER_AREAS`-এ `city`, `zone`, প্রয়োজনে `area` | `courier-api-sandbox.pathao.com`-এর test store ও area মেলে |
| Steadfast | **এই সংস্করণে কোনো অনুমোদিত non-dispatching sandbox route নেই** | `BLOCKED` লিখুন। `portal.packzy.com` production; সেখানে পরীক্ষার parcel নয় |
| Resend | `PUBLIC_URL`, `ENABLE_LIVE_MAIL=true`, `NEWSLETTER_API_KEY`, যাচাইকৃত `NEWSLETTER_FROM`; **`NEWSLETTER_TEST_RECIPIENT` = কেবল নিজের অনুমোদিত inbox** | sender যাচাই ও প্রকৃত inbox পড়ার ক্ষমতা চাই। এই recipient বাঁধা থাকলে অন্য ঠিকানায় subscription/queued delivery যায় না |
| বাহ্যিক AI | নিজের সীমিত `AI_CHAT_KEY`, `AI_CHAT_MODEL`, `AI_CHAT_URL`-এ বিশ্বস্ত HTTPS chat-completions-এর **পূর্ণ endpoint**, শুধু domain নয় | provider-এর request/model log দেখা চাই |

`COURIER_AREAS`-এর রূপ: `{"Dhanmondi":{"redx":<সংখ্যা>,"city":<সংখ্যা>,"zone":<সংখ্যা>}}`। `<সংখ্যা>` কোনো বৈধ ID নয়; নিজের ঐ পরিবেশের integer বসিয়েই বৈধ JSON হয়। Sandbox থেকে production-এ নীরব fallback নেই।

4. উপরের শর্ত মিটলে env change-এর পরে বিদ্যমান project ও env-file ব্যবহার করে **শুধু app** পুনরায় চালান (`market up -d --no-deps --force-recreate market`, VPS-এর `market` function দিয়ে)। Site settings-এ **Automatic delivery booking** বন্ধ আছে দেখুন। Manager → Integrations → Configure → দরকারি সেবায় Enable this connection → **External (sandbox)** → **Save connection**। `Check saved config` সবুজ হলেও তা merchant লেনদেন নয়। Mail/AI-র মান server-এই থাকে।
5. আগেই Bash terminal-এ `RUN_START=$(date -u +%FT%TZ)` দিন ও সময়টি ব্যক্তিগত খাতায় লিখুন। পরে এই একই terminal রাখুন। সব সিস্টেমে ঘড়ি সঠিক থাকা চাই। পরীক্ষার **পরে** সময় নিলে script আগের রেকর্ড গ্রহণ করবে না।

**ঐচ্ছিক প্রাথমিক তালিকা:** secret manager থেকে private process-এ মানগুলি আগে থেকেই দেওয়া থাকলে প্রকল্পের মূলে `python3 scripts/staging-check.py`। এই রূপে network ব্যবহার/কাউকে login করে না এবং `.env` নিজে পড়ে না। `CONFIG_ONLY` = মান উপস্থিত, authentication হয়নি। `BLOCKED` = প্রয়োজন মেটেনি; কোনো blocker থাকলে exit 2, Steadfast-এর ক্ষেত্রে এ সংস্করণে প্রত্যাশিত। `env`, `set -x` বা পুরো Compose config print করে গোপন মান প্রকাশ করবেন না।

## ২. কী করবেন → কোন প্রমাণ রাখবেন

### ক. পেমেন্ট — কেবল sandbox

- আগে test mobile দিয়ে COD অর্ডার করে profile বানান। [ব্যক্তিগত কুপন](user-guide.bn.md) দিন। নতুন discounted checkout-এ **Online** ও নিজের পরীক্ষার email বাছুন। net অঙ্ক নোট করুন। Hosted page-টি `https://sandbox.sslcommerz.com/…` কি না দেখুন; **provider-এর test instrument**, বাস্তব কার্ড নয়।
- সফল হলে `ZC-…`-এর সঙ্গে merchant portal-এর transaction ID, **একই net BDT**, valid status ও risk `0`, এবং return/IPN মেলান। App server-to-server যাচাইয়ের পর `Paid` ও `Placed`, Accounting-এ একটি advance চাই। Provider-এর সমর্থিত callback পুনঃপ্রেরণেও দ্বিতীয় posting নয়। Browser success পাতা একা যথেষ্ট নয়।
- পৃথক disposable order-এ fail/cancel-এ `Paid` নয় দেখুন। Pending অঙ্ক portal-এ মেলানোর আগে stock release নয়; স্বয়ংক্রিয় external refund দাবি নয়।

### খ. কুরিয়ার — RedX ও Pathao আলাদাভাবে

প্রতিটির জন্য একটি **আলাদা** discounted COD order নিন। অনুমোদিত test recipient/ঠিকানা, সঠিক mapped area ও provider গ্রহণ করে এমন parcel weight দিন। Confirm order → Book delivery; চূড়ান্ত বার্তা **provider sandbox** না বললে Confirm **করবেন না**। সঠিক হলে একবার করুন। Provider-এর sandbox portal-এ একই merchant order, একটিই parcel/consignment, ফেরত reference, area, gram/kg, COD-তে `cash_collection_amount` বা `amount_to_collect` = net payable (prepaid-এ শূন্য) মেলান। নকল reference বা হাতে link-করা tracking স্বয়ংক্রিয় booking-এর প্রমাণ নয়।

Timeout/`Needs review`-তে আবার বুক নয়। Portal-এ invoice দিয়ে খুঁজুন; থাকলে **Link verified booking**। নেই নিশ্চিত করার পরে তবেই **I verified no booking was made**। বাস্তব pickup নয়। Steadfast-এর ঘরে লিখুন “চালানো হয়নি—নিরাপদ test route নেই”।

### গ. ইমেইল — দুটি জায়গায় মিলতে হবে

1. একমাত্র অনুমোদিত inbox-এ দোকানের newsletter form-এ সম্মতি দিন। পটভূমির worker প্রায় ১৫ সেকেন্ড অন্তর কাজ দেখে। Provider-এ acceptance এবং **inbox-এ আসল confirmation mail** দুটিই দেখুন। Link খুলে নিশ্চিত করলে `Active`।
2. **Business studio → Newsletter**-এ অনন্য subject দিয়ে ছোট পরীক্ষার campaign schedule করুন। `Accepted` মানে Resend-এর 2xx ও অখালি ID, inbox delivery নয়। Provider event **এবং** নিজের inbox-এ ঐ subject মিলান।
3. Inbox-এর unsubscribe link খুলে নিশ্চিত করুন → `Unsubscribed`। পরের test campaign-এ ঐ inbox-এর জন্য নতুন delivery/Accepted নেই দেখুন। `Skipped`, `Simulated` বা campaign `Finished` মানেই চিঠি পৌঁছায়নি বা পৌঁছেছে—কোনোটিই একা প্রমাণ নয়। সন্দেহে provider মিলিয়ে তবে retry।

### ঘ. বাহ্যিক AI — সম্মতি ছাড়া নয়

Market help-এ নতুন আলোচনায় **সম্মতি না দিয়ে** delivery প্রশ্ন করুন: স্থানীয় `Market guide` উত্তর দেবে, নিজের provider log-এ call নেই। এবার **Send my question to the external AI assistant** বেছে অ-ব্যক্তিগত একটি প্রশ্ন করুন। UI-তে `AI assistant`-এর অখালি উত্তর **এবং** ঐ UTC সময় ও model-এর provider-side request log চাই। স্থানীয় fallback বা “AI is unavailable” বাহ্যিক সাফল্য নয়। শেষে **Request a representative** করলে manager-এর Support inbox-এ সেই thread দেখা যায়; তখন নিচের checker-ও তা পড়তে পারে।

## ৩. একই রেকর্ডের অ্যাপ-পাশের প্রমাণ আবার পড়ুন

দুই hostname ব্যবহার করলে `STAGING_ORIGIN`-এ কেবল নিজের **স্টেজিং অ্যাডমিনের HTTPS origin** দিন (`/admin/` path নয়)। `PUBLIC_URL` থাকবে ক্রেতার staging origin। নিচের script charge/booking/mail/model call করে না। *আপনার নিয়ন্ত্রিত* HTTPS domain-এ manager হিসেবে সাময়িক login করে নির্দিষ্ট রেকর্ড পড়ে logout করে। URL নিজের কি না নিজেই মিলান; অন্য origin-এ password দেওয়া নয়। `STAGING_MANAGER_TOKEN` private runtime-এ আগে দিলে সেটি ব্যবহার করে, সেই ধার করা session-এ logout করে না। কোনো provider secret script-কে দিতে হয় না। Redirect অনুসরণ করে না।

আগের `RUN_START`-সহ সেই একই Bash terminal-এ project root থেকে **যেটি পরীক্ষা করেছেন শুধু তার লাইন** চালান। `<…>` পেস্ট না করে `read`-এর প্রশ্নে স্থানীয় রেকর্ড নম্বর দিন:

```bash
read -rp 'Staging admin HTTPS origin: ' STAGING_ORIGIN; export STAGING_ORIGIN
read -rp 'Payment order ID: ' PAYMENT_ORDER_ID
python3 scripts/staging-check.py --case payment --ref "$PAYMENT_ORDER_ID" --since "$RUN_START"
read -rp 'RedX order ID: ' REDX_ORDER_ID
python3 scripts/staging-check.py --case redx --ref "$REDX_ORDER_ID" --since "$RUN_START"
read -rp 'Pathao order ID: ' PATHAO_ORDER_ID
python3 scripts/staging-check.py --case pathao --ref "$PATHAO_ORDER_ID" --since "$RUN_START"
read -rp 'Campaign ID: ' CAMPAIGN_ID
python3 scripts/staging-check.py --case mail --ref "$CAMPAIGN_ID" --since "$RUN_START"
read -rp 'Handed-off thread ID: ' THREAD_ID
python3 scripts/staging-check.py --case ai --ref "$THREAD_ID" --since "$RUN_START"
```

Order ID রসিদে। Campaign/আলোচনার UUID দরকার হলে নিজের manager browser-এ Developer tools → Network → সংশ্লিষ্ট তালিকা আবার খুলুন। `/api/staff/studio/news`-এ `campaigns[].id`, `/api/desk`-এ আলোচনার `id` নিন, **token নয়**। পূর্ণ response/HAR export নয়। Mail checker নিজের পরীক্ষার inbox আলাদাভাবে চাইবে; সদ্য করা confirmation/campaign ব্যবহার করুন, delivery log-এ সাম্প্রতিক ১০০টি থাকে। `--case steadfast` কোনো অনুরোধ না করেই blocked ফেরায়।

`APP_EVIDENCE` ও exit 0 = নির্দিষ্ট সময়ের পরে অ্যাপের রেকর্ড মেলেছে; **চূড়ান্ত ছাড়পত্র নয়**। `NOT_VERIFIED` বা nonzero হলে কারণ না মেটা পর্যন্ত live নয়। শুধু আগের test-এর রসিদ দিয়ে নতুন তারিখে pass দেখাবেন না।

## ৪. সই করার আগে খাতা

| সেবা | UTC সময় / tested commit | রেকর্ডের আড়াল-করা পরিচয় | অ্যাপের ফল | portal / inbox / model-এর প্রমাণ | ব্যর্থ হওয়ার পরীক্ষার ফল | দায়িত্বপ্রাপ্ত / সিদ্ধান্ত |
|---|---|---|---|---|---|---|
| … | … | … | … | … | … | … · পাস / ব্যর্থ / অবরুদ্ধ |

পূর্ণ transaction map শুধু অনুমোদিত ব্যক্তির কাছে রাখুন। Ticket-এ পূর্ণ মোবাইল, ঠিকানা, coupon, conversation, gateway payload বা unsubscribe/confirmation link নয়। শেষে সংযোগ ও flags বন্ধ করে app recreate, pending payment/booking/campaign মেলান, সাময়িক session logout ও পরীক্ষার চাবি প্রয়োজনমতো revoke/rotate করুন। **এক সেবার পাস অন্যটির ছাড়পত্র নয়।**
