# FruitPop ব্যবহারবিধি

প্রথমবার? **[লোকাল: VS Code + IntelliJ IDEA](setup-local.bn.md)** অথবা **[VPS: Docker + HTTPS](setup-vps.bn.md)** দিয়ে শুরু করুন। বাইরের সেবায় আসল অনুরোধ করার আগে **[স্টেজিং যাচাই](staging.bn.md)** পড়ুন। নিচের menu/button-এর নাম UI-তে যেমন আছে তেমনই দেওয়া।

## গ্রাহক: প্রথম অর্ডার থেকে ইনভয়েস

1. **Fruit market**-এ ফল, একক (`kg`, `piece`, `set` ইত্যাদি), বিক্রেতা, দাম ও stock দেখুন। Search/filter/sort ব্যবহার করুন; হৃদয় চিহ্নে পছন্দের ফল এই device-এ থাকে। Add to cart → Cart-এ পরিমাণ ঠিক করে **Continue to checkout**।
2. নাম, বাংলাদেশি মোবাইল, ঢাকা এলাকার নাম ও ঠিকানা দিন। **কুপন থাকলে** নির্ধারিত delivery mobile দিয়ে `Customer coupon → Coupon code → Apply coupon`। সবুজ **Customer discount** ও `Place order`-এর অঙ্ক দেখে তবেই অর্ডার করুন। ভুল কোডে বেশি দাম নিয়ে গোপনে অর্ডার হয় না: সঠিক কোড Apply করুন বা ঘর খালি করুন। প্রয়োগের পরে `Remove`-এ আগের মোট ফিরবে।
3. **Cash on delivery** অথবা সক্রিয় থাকলে Online বাছুন। `demo` মানে স্থানীয় simulation; `sandbox` মানে provider-এর test gateway, production টাকা নয়। আসল gateway-তে payment details শুধু তার hosted page-এই দিন। রসিদ, order ID ও কত টাকা বাকি তা রাখুন। পুনরায় পেমেন্টের আগে একই ডিভাইসে Track order → Resume payment দেখুন; নতুন অর্ডার করে দ্বিগুণ reservation করবেন না।
4. **Track order** (`/#track`) → order ID + delivery mobile। একই device-এ saved receipt থাকলে সেটিও খোলা যায়। Shipment বুক হলে courier reference; **Delivered** হলে **Sales invoice → Download PDF**। রসিদে gross পণ্যমূল্য, ছাড়, delivery ও net total থাকে, private coupon code নয়। delivered purchase-এর review এই device-এর receipt দিয়ে একবার দিতে পারেন; প্রকাশ manager-এর moderation সাপেক্ষ।

### উদাহরণ: একজন গ্রাহককে ১৫% ছাড়, সর্বোচ্চ ৳৮০

**Store manager → Customers**-এ নাম/মোবাইল দিয়ে খুঁজুন। নামের সারিতে **টিকিট চিহ্ন (Customer coupons)** চাপুন। উদাহরণে গ্রাহক আগের অন্তত একটি অর্ডার দিয়েছেন; সেটি থেকেই profile তৈরি হয়েছে।

| Field | উদাহরণ |
|---|---|
| Discount type / Percentage off | Percentage / `15` |
| Minimum merchandise subtotal | `680` (delivery বাদে) |
| Maximum saving | `80` (`0` হলে cap নেই) |
| Number of uses | `1` |
| Valid from / Valid through | নিজের পছন্দের শুরু/শেষ দিন; দুই দিনই **Asia/Dhaka** সময় ধরে অন্তর্ভুক্ত |

**Issue private coupon** চাপুন। Assigned coupons-এ তৈরি হওয়া code কপি করে **শুধু ঐ গ্রাহককে ব্যক্তিগতভাবে** দিন। স্বয়ংক্রিয় SMS বা ইমেইল পাঠানো হয় না। নির্দিষ্ট অঙ্কের ছাড় চাইলে Fixed amount (BDT) বেছে নিন। ভুল terms হলে পুরোনোটি **Disable coupon** করে নতুনটি issue করুন। Enable করলে মূল তারিখ ও অবশিষ্ট ব্যবহারসীমা বহাল থাকে।

প্রাথমিক catalog-এ দুটি ৳১৮০ আম ও এক প্যাক ৳৩২০ স্ট্রবেরি: subtotal **৳৬৮০**, ১৫% = ৳১০২, cap-এ **৳৮০ ছাড়**, delivery ৳৬০ → গ্রাহক দেবেন **৳৬৬০**। আগের default ১০% কমিশন হলে দুই দোকানের মোট payable **৳৬১২**-ই থাকে, ৳৫৩২ নয়।

**যে নিয়মগুলি জানা জরুরি**

- এটি guest checkout; profile-এর key normalized mobile (`+88017…` ও `017…` একই)। এটি OTP-যাচাইকৃত login নয়। শুধু নম্বর জানলে coupon তালিকা দেখা যায় না; ঐ নম্বর **এবং** গোপন code দুটোই লাগে। প্রকাশ্য পোস্টার বা newsletter-এ ব্যক্তিগত code দেবেন না। Vendor ও representative এই তালিকায় ঢুকতে পারেন না।
- এক অর্ডারে একটি কুপন। শতাংশের ভগ্নাংশ নিচের পূর্ণ টাকায় যায়। ছাড় merchandise subtotal ছাড়াতে পারে না, delivery fee-তে লাগে না। Free-delivery threshold **ছাড়ের আগের** subtotal দিয়ে হয়। সম্পূর্ণ free order-এ COD বেছে নিন; zero gateway charge হয় না। Standalone quotation/invoice-এ checkout coupon প্রযোজ্য নয়।
- Apply শুধু preview; stock/ব্যবহার সংরক্ষণ হয় না। Submit-এ server আবার যোগ্যতা/দাম যাচাই করে। উত্তর আসার আগে সংযোগ কেটে গেলে modal বন্ধ না করে **Retry saved checkout** চাপুন: একই request দিয়ে আগের রসিদ ফেরে, দ্বিতীয়বার stock বা ব্যবহার কাটে না। Pending payment-ও একটি ব্যবহার ধরে রাখে। অনুমোদিত **Cancelled** হলে stock ও ব্যবহার একবার ফেরে; পুরোনো রসিদের ছাড় বদলায় না। মেয়াদ শেষ/disabled হলে ব্যবহার ফিরলেও নতুন অর্ডার নেওয়া যাবে না।
- Store-funded discount: delivery-এর সময় GL **5300 Customer coupon discounts** debit হয়। Multi mode-এ gross merchandise-এর উপর কমিশন ও vendor payable; Single mode-এ gross sales ও snapshotted cost বজায় থাকে। Customer advance, gateway/COD collection ও invoice সবই **net payable** ধরে।

## ম্যানেজার: দোকান খোলা ও অর্ডার সামলানো

- `/#manage` → Store manager। স্বাভাবিক deployment-এ **ADMIN_PASSWORD**; demo-তে আলাদা `Enter demo workspace`। staff session ৮ ঘণ্টা, server restart-এ বাতিল। কাজ শেষ হলে sign out করুন।
- **Site settings:** দোকানের নাম/support email, Single/Multi, Single-এ active primary shop, delivery fee/weight steps/free threshold, theme ও invoice style দিন। প্রথমে auto-dispatch **বন্ধ**। Mode পরিবর্তন পুরোনো অর্ডারের দোকান/দাম পাল্টায় না। Maintenance-এ নতুন checkout ও automatic dispatch বন্ধ, tracking খোলা থাকে।
- **Vendor shops → Edit:** দোকান active/paused করুন ও নিজস্ব password সেট করুন। **Inventory → Add/Edit fruit:** vendor, selling unit, unit price, stock, weight, unit cost, warn threshold ও listing ঠিক করুন। `kg=1000g`, `মণ=40000g`; piece/set/dozen-এর প্রকৃত ওজন দিন। ডিফল্টে ৩ কেজি পর্যন্ত ৳৬০, পরের প্রতি শুরু-করা কেজিতে ৳২০, subtotal ৳১৫০০ থেকে free। Stock সতর্কতায় পণ্য শেষ হওয়ার আগে সরবরাহ করুন।
- **Orders:** `Placed → Confirm order → Packed → Book delivery → Dispatched → Delivered`। Online order verified না হওয়া পর্যন্ত `Awaiting payment`। পুরো marketplace order-এর পণ্য একত্র করে একটি courier-এ দিন। demo booking কখনো parcel পাঠায় না। বাস্তব delivery ও COD আদায় নিশ্চিত হলেই Delivered। গ্রাহকের address/profile পরে edit করলেও পুরোনো order snapshot অপরিবর্তিত থাকে।
- **Needs review:** booking timeout মানেই parcel হয়নি নয়। Portal-এ merchant invoice খুঁজুন। Booking থাকলে verified reference link করুন; নেই নিশ্চিত হলে তবেই reservation release/retry। Booked shipment বা paid external order নিঃশব্দে cancel/refund করা হয় না; gateway ও courier-এ reconcile করুন।
- **Integrations:** Configure → server credentials আলাদা করে সরবরাহ → environment দেখে connection mode → Save। `Check saved config` **লেনদেন করে না**। Store health-এ engine/latency/uptime দেখুন।

## বিক্রেতা ও সাপোর্ট প্রতিনিধি

**Vendor portal** (footer) → নিজের দোকান ও password। নিজের inventory/profile, order-এর **নিজের লাইন** ও shop subtotal দেখুন; `Mark my items packed` দিয়ে manager-কে জানান। অন্য দোকানের coupon, ledger বা customer book দেখার অনুমতি নেই। নিজের পণ্যের poster ও scoped reports ব্যবহার করুন। Overall dispatch/collection করবেন manager।

**Market help**-এ সাধারণ প্রশ্নের local guide আছে। External AI সক্রিয় হলে checkbox দিয়ে **বর্তমান বার্তাটি** পাঠানোর সম্মতি দিন; order token/ফোন/ব্যাংক তথ্য পাঠাবেন না। ব্যক্তি চাইলে **Request a representative**। Manager `Business studio → Employees`-এ representative access ও password দিয়ে রাখেন। প্রতিনিধি footer-এর **Representative desk**-এ email/password দিয়ে queue থেকে উত্তর/close করবেন; manager-এর জন্য **Support inbox**।

## Business studio: প্রতিদিনের কাজ

| মেনু | করণীয় ও ফলাফল |
|---|---|
| Accounting | Opening balance/cost/commission accountant-এর সঙ্গে ঠিক করুন। Journal-এ debit=credit, ভুল হলে linked reversal। Vendor settlement ও payroll অর্থ পাঠায় না—বাস্তবে দেওয়া অর্থ record করে। Period close-এর আগে reports মিলান |
| Trade documents | New quotation → expiry/lines → save → Accept & create invoice (একবার) → collect। Standalone issued invoice-এ collection/void। পূর্বের দাম, template, discount snapshot বদলায় না; delivered order-এর invoice দ্বিতীয়বার sale post করে না |
| Reports | তারিখের সীমা দিয়ে Sales orders, Invoice register, Profit & loss, Trial balance, Vendor settlements ইত্যাদি খুলে PDF/Excel download। Sales/Invoice-এ `subtotal`, `discount`, `delivery`, `total`; product sales-এর line amount হল **gross**, সেটি net collection নয় |
| Employees | directory, attendance ও মাসিক salary record। একই মাস/কর্মীকে একবার payroll; employee স্বয়ংক্রিয়ভাবে manager নন |
| Newsletter / Review moderation | explicit consent → inbox confirmation → active subscriber; draft/schedule → delivery status → unsubscribe। `Accepted` শুধু provider-এর acknowledgement। Review দেখে publish/hide করুন |
| Poster designer | নিজের পণ্য ও layout বেছে PNG download। স্বয়ংক্রিয় social post নয় |
| Project backups | manual/automatic archive, retention ও download। যাচাইয়ের জন্য আলাদা DB-তে [restore drill](setup-vps.bn.md); production volume দিয়ে অনুশীলন নয় |

আরও: [হিসাব/স্টুডিওর বিস্তারিত](studio.md) · [API ও provider contract](integrations.md) · [কী পরীক্ষা করা হয়েছে](verification.md)।
