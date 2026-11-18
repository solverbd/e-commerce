# Operator staging acceptance: কী চালাবেন, কী প্রমাণ রাখবেন

**বর্তমান অবস্থা (২০২৬-১১-১৮ UTC): BLOCKED — কোনো authenticated provider acceptance হয়নি।** এই workspace-এ operator-এর public HTTPS staging origin, merchant sandbox account/credentials, test inbox/sender বা AI key/model provision করা নেই। এই sandbox থেকে ঐ provider host-গুলিতে outbound access-ও নেই। কোনো charge, parcel, email বা AI call করা হয়নি। নিচের ধাপগুলি operator-এর অনুমোদিত staging VPS/network থেকে চালাতে হবে। **Key/password/token চ্যাট, PR, screenshot বা Git-এ দেবেন না।**

| সেবা | এই run-এর ফল | কোন প্রমাণ ছাড়া sign-off নয় |
|---|---|---|
| SSLCommerz | BLOCKED | sandbox portal-এ order ID/BDT/amount, verified Paid, callback/IPN, একবার advance posting |
| RedX / Pathao | উভয়ই BLOCKED | সংশ্লিষ্ট sandbox merchant-এ অনন্য parcel/consignment, সঠিক weight/COD/area |
| Steadfast | BLOCKED, sandbox booking নিষিদ্ধ | provider-confirmed non-dispatching test endpoint/account ও অনুমোদিত adapter না পাওয়া পর্যন্ত নয় |
| Resend mail | BLOCKED | provider acceptance **ও** নিজের mailbox-এ confirmation/campaign, কার্যকর unsubscribe |
| External AI | BLOCKED | explicit consent-এর পর প্রকৃত model response **ও** নিজের account-এর matching request log |

`demo` স্থানীয় test double। `sandbox` এখানে বাস্তব বহিরাগত **test API**, production নয়। `Check saved config`, কেবল HTTP 200, offline test বা portal login একা acceptance নয়।

## নিরাপদ প্রস্তুতি

1. [VPS setup](setup-vps.bn.md) অনুসরণ করে আলাদা DB/volumes/domain/Compose project নামের **non-demo staging** চালান। production backup/PII/recipient list import নয়। Network egress শুধু অনুমোদিত provider-এ; payment callback paths public HTTPS। Test budget/অনুমোদিত প্রাপক, operator ও সময়সীমা লিখে রাখুন। Auto-dispatch, CRM ও analytics **বন্ধ**; পুরোনো queued job/campaign নেই নিশ্চিত করুন।
2. **নিজের provider console** থেকে sandbox store, test merchant/area IDs, নিজের inbox ও সীমিত AI project credentials সংগ্রহ করুন। Provider-এর docs/support-এ বর্তমান base URL, API version ও sandbox সক্ষমতা নিশ্চিত করুন। `/etc/fruitpop/staging.env` mode `0600` বা secret manager দিয়ে কেবল server-এ দিন; নতুন key ঢোকালে container recreate করুন। Login ও secret-এর **মান নয়**, শুধু environment নামগুলি নিচে আছে।

| সেবা | server-এ প্রয়োজন |
|---|---|
| Payment | `PUBLIC_URL=https://<staging-domain>`, `ENABLE_LIVE_INTEGRATIONS=true`, `SSLCOMMERZ_ENV=sandbox`, `SSLCOMMERZ_STORE_ID`, `SSLCOMMERZ_PASSWORD` |
| RedX | `ENABLE_LIVE_INTEGRATIONS=true`, `COURIER_ENV=sandbox`, `REDX_TOKEN`, `COURIER_AREAS`-এ checkout area-র **আসল sandbox** `redx` ID |
| Pathao | একই courier flags, `PATHAO_CLIENT_ID`, `PATHAO_CLIENT_SECRET`, `PATHAO_USERNAME`, `PATHAO_PASSWORD`, `PATHAO_STORE_ID`; `COURIER_AREAS`-এ sandbox `city`, `zone`, প্রয়োজনে `area` |
| Mail | `PUBLIC_URL`, `ENABLE_LIVE_MAIL=true`, `NEWSLETTER_API_KEY`, verified `NEWSLETTER_FROM`, `NEWSLETTER_TEST_RECIPIENT` = **একটি নিজের অনুমোদিত inbox**। শেষটি set থাকলে অন্য ঠিকানায় subscription/queued delivery-ও যায় না |
| AI | trusted HTTPS **chat-completions endpoint** `AI_CHAT_URL` (শুধু host নয়), `AI_CHAT_KEY`, `AI_CHAT_MODEL`। নিজের সীমিত quota/budget ও log access |

`COURIER_AREAS`-এর JSON shape যেমন `{"Dhanmondi":{"redx":<number>,"city":<number>,"zone":<number>}}` — `<number>` **নমুনা placeholder**, বৈধ JSON integer দিয়ে প্রতিস্থাপন করুন। Sandbox-এ RedX host `sandbox.redx.com.bd`, Pathao `courier-api-sandbox.pathao.com`; অন্য host-এ silent fallback নেই। Steadfast-এর `portal.packzy.com` **production**, `COURIER_ENV=production` দিয়ে test করা বিকল্প নয়। Merchant শুধুমাত্র production access দিলে সেবাটিকে blocked-ই রাখুন।

3. Manager → **Integrations → Configure** থেকে প্রয়োজনীয় payment/courier-টি enable করে **External (sandbox)** mode save করুন। `Check saved config`-এ credential presence দেখলেও এখনও **NOT TESTED**। Mail/AI settings server-side; demo profile-এ বন্ধ। পরীক্ষার আগেই `date -u +%FT%TZ` লিখে রাখুন (`RUN_START`)। ঘড়ি sync রাখুন।
4. ঐচ্ছিক offline preflight: secret manager থেকে একই server variables আগে থেকেই private shell/process environment-এ inject থাকলে `python3 scripts/staging-check.py`। এটি `.env` নিজে খোলে না, network ব্যবহার করে না; **শুধু missing variable-এর নাম**, `CONFIG_ONLY` বা `BLOCKED` দেখায়। Blocker থাকলে exit 2 (Steadfast sandbox এই সংস্করণে সবসময় blocked)। Secret দেখতে `env`, `set -x` বা `docker compose config` dump করবেন না।

## নিয়ন্ত্রিত লেনদেন — প্রতিটি ধাপ আলাদা

**১. SSLCommerz.** নিজের test mobile/profile-এ private coupon issue করে checkout-এ Apply দিন, Online বাছুন। আগে net BDT ও `FP-…` নোট করুন। Hosted page অবশ্যই `https://sandbox.sslcommerz.com/…`; **sandbox-এর test instrument**, নিজের real card নয়। সফল flow-তে portal amount/currency/transaction ↔ app total মিলান। Gateway-এর return ও IPN রেকর্ড দেখুন; app server-to-server validation-এ order, amount, BDT, valid status ও risk `0` মেলায়। `Paid/Placed`, Accounting-এ একটাই advance/deposit; provider-supported callback replay-তেও duplicate নয়। আরেক disposable order-এ hosted cancel/fail → `Paid` নয়। শুধু browser success URL দেখিয়ে sign-off নয়। Pending external payment নিজের থেকে release হয় না; portal reconcile করে তবেই cancel।

**২. Courier.** প্রতি testable courier-এর জন্য **আলাদা** discounted COD order, কেবল operator-approved sandbox delivery details, provider-এর গ্রহণযোগ্য weight। Confirm → Book delivery → **provider sandbox** নাম দেখে একবার confirm। Returned reference, order ID, gram/kg ও `cash_collection_amount`/`amount_to_collect` ↔ net COD portal-এ মিলান (prepaid হলে COD `0`)। Demo `DEMO-…` বা manager-এর হাতে link-করা reference automatic API acceptance নয়। Timeout/`Needs review` → সঙ্গে সঙ্গে থামুন, invoice দিয়ে sandbox portal-এ খুঁজুন। Parcel পাওয়া গেলে verified reference link; না থাকার লিখিত প্রমাণ ছাড়া retry নয়। কোনো বাস্তব pickup/start dispatch চাইবেন না।

**৩. Email.** একমাত্র অনুমোদিত test inbox নিয়ে footer newsletter consent দিন। Provider dashboard-এ accepted ও inbox-এ confirmation আসা দুইটিই দেখুন (worker প্রায় ১৫ সেকেন্ড অন্তর কাজ করে)। Link খুলে confirm → Active। Unique test subject দিয়ে campaign schedule করুন; provider event ও inbox-এ বার্তাটি মেলান। Unsubscribe link → preferences confirm → Unsubscribed। পরের test campaign-এ সেই inbox-এ নতুন delivery/Accepted নেই যাচাই করুন। Demo preview, `Simulated`, `Skipped`, `Finished` বা শুধু `Accepted` দেখা inbox delivery প্রমাণ নয়।

**৪. External AI.** নিজের project console-এর request log দেখার ব্যবস্থা রাখুন। নতুন Market help thread-এ consent **না দিয়ে** সাধারণ delivery প্রশ্ন করুন → `Market guide`, provider call নয়। এবার AI checkbox-এ সম্মতি দিয়ে অ-ব্যক্তিগত test question পাঠান; matching সময়/model/request log ও UI-তে **AI assistant**-এর non-empty reply চাই। Fallback `AI is unavailable…`/`Market guide` **fail**, AI success নয়। **Request a representative** করলে thread manager-এর Support inbox-এ দৃশ্যমান হবে।

## একই record পুনরায় যাচাই (read-only evidence collector)

এটি payment শুরু, booking, mail পাঠানো বা AI invocation করে না। Operator-এর মালিকানাধীন HTTPS origin-এ non-demo পরীক্ষা করে private terminal-এ manager password prompt করে স্বল্পস্থায়ী session খোলে ও শেষে logout করে। চাইলে runtime secret store-এ `STAGING_MANAGER_TOKEN` আগে inject করুন (তাহলে ঐ session-এ logout করে না)। Provider secret এই script-এর দরকার নেই। Redirect follow করে না। **Origin নিজে যাচাই করুন।**

```sh
# Operator terminal. RUN_START ধার্য করুন *পরীক্ষার আগে*, শেষে নয়।
export STAGING_ORIGIN=https://staging.example.com
RUN_START=$(date -u +%FT%TZ)
# উপরের UI ধাপগুলি এখন চালান; কেবল নিজের সদ্য তৈরি record IDs স্থানীয়ভাবে নিচের variables-এ বসান।
python3 scripts/staging-check.py --case payment --ref "$PAYMENT_ORDER_ID" --since "$RUN_START"
python3 scripts/staging-check.py --case redx    --ref "$REDX_ORDER_ID"    --since "$RUN_START"
python3 scripts/staging-check.py --case pathao  --ref "$PATHAO_ORDER_ID"  --since "$RUN_START"
python3 scripts/staging-check.py --case mail    --ref "$CAMPAIGN_ID"      --since "$RUN_START"
python3 scripts/staging-check.py --case ai      --ref "$THREAD_ID"        --since "$RUN_START"
```

Order ID রসিদে। Campaign UUID ও handed-off conversation UUID প্রয়োজনে নিজের manager session-এর Network tab-এ `/api/staff/studio/news`-এর `campaigns[].id` ও `/api/desk`-এর `id` থেকে নিন; **token নয়**, পুরো response/HAR export করবেন না। Mail checker নিজের inbox prompt করে; নতুন test inbox/confirmation ব্যবহার করুন। News deliveries সাম্প্রতিক ১০০টি দেখায়—বিচ্ছিন্ন test store-এ run-এর পরপর check করুন। `--case steadfast` সরাসরি blocked ফেরায়।

`APP_EVIDENCE` + exit 0 = ঐ run-এ app-side evidence মিলেছে, **provider-side চূড়ান্ত sign-off নয়**। `NOT_VERIFIED`/nonzero = record, consent, time window, credentials বা outcome মেলেনি; কারণ না মিটিয়ে live করবেন না। `--since`-এর পরের record ছাড়া পুরোনো সাফল্য গ্রহণ করে না।

**Private sign-off sheet:** এক সারিতে `service | UTC run window | tested commit/image | record fingerprint | app outcome | redacted portal/inbox/log evidence | negative-case result | reviewer | PASS/FAIL/BLOCKED`। পূর্ণ transaction mapping operator-এর protected system-এ রাখুন; ticket-এ masked reference ও ফলাফলই যথেষ্ট। Raw gateway payload, address, email, private code, conversation, key, password বা confirm/unsubscribe URL প্রকাশ নয়। শেষে test integrations/flags বন্ধ, scheduled jobs ও unresolved payments/bookings reconcile, test keys revoke/rotate, temporary staff session logout করুন। এক সেবার pass অন্যটির বদলি নয়।
