# ১০ · ব্যাকএন্ড: একটি অনুরোধ থেকে ডেটাবেস পর্যন্ত

মূল Java প্যাকেজ `backend/src/main/java/com/fruitpop/market/`। চালুর ক্লাস আগের মতোই `MarketApplication`। উদাহরণ: `POST /api/staff/products` এলে আগে কর্মীর পরিচয় যাচাই হয়। কন্ট্রোলার তখন পণ্যের তথ্য এবং **সার্ভারে যাচাই করা** পরিচয় `InventoryService`-কে দেয়। সার্ভিস দেখে পণ্যটি ওই দোকানের কি না, মজুত ইতিমধ্যে বদলেছে কি না, একক ও দাম বৈধ কি না। সফল হলে পণ্য, বিক্রির নিয়ম ও সম্পাদকের অডিট একই লেনদেনে লেখা হয়। একটি ব্যর্থ হলে কোনোটিই জমা হয় না।

| প্যাকেজ | দায়িত্ব / উদাহরণ |
|---|---|
| `controller` | HTTP পথ, ইনপুট নেওয়া, status/response। `WorkspaceController`-এ SQL, পাসওয়ার্ড যাচাই বা মজুতের হিসাব নেই |
| `model` | ব্যবসার তথ্য ও API চুক্তি: `ProductDetails`, `OrderDraft`, `PageResult`। স্থায়ী অডিটের জন্য `BaseModel` ও `InventoryEdit` |
| `service` | কন্ট্রোলারের নির্ভরতা: `InventoryService`, `StorefrontService`, `AuthenticationService`-এর মতো ইন্টারফেস |
| `service.impl` | যাচাই, অনুমতি, দাম, স্টক, লেনদেন ও একাধিক কাজের সমন্বয়। যেমন `InventoryServiceImpl`; checkout-এ `Orders` কুপন, লেজার ও নথির কাজ সমন্বয় করে |
| `repository` | কীভাবে তথ্য পড়া/লেখা ও lock নেওয়া হবে। `OrderRepository`, `InventoryRepository`, `CatalogRepository` ও পুরোনো SQL-এর `MarketRepository` JDBC ব্যবহার করে; `InventoryEditRepository` হল Spring Data JPA repository |
| `configuration` | JWT signing key, MVC interceptor নিবন্ধন, UTC সময়, `AuditConfiguration`, response headers ও provider-এর পরিবেশ |
| `authentication` | `JwtSessionTokens` স্বাক্ষর যাচাই করে, `StaffSessions` সচল সেশন মেলায়, `StaffPrincipal` ভূমিকা ও দোকানের সীমানা নির্ধারণ করে |
| `utility` | ভাগ করা ইনপুট যাচাই, টাকার অঙ্ক/ওজন/তারিখের নিয়ম ও request limit |

## কর্মীর পরিচয় ও অনুমতি: JWT এবং সেশন দুটোই লাগে

1. স্বাভাবিক প্রোফাইলে ম্যানেজার `POST /api/staff/login`-এ `password` দেন; ভেন্ডর দেন `vendorId` ও `password`। প্রতিনিধি `POST /api/desk/login`-এ `email` ও `password` দেন। `demo` কেবল বিচ্ছিন্ন প্রদর্শনীর জন্য; ইন্টারনেটে প্রকাশ করবেন না।
2. সফল উত্তর থেকে `token` ও `expiresAt` পাওয়া যায়। পরের ব্যক্তিগত request-এ `Authorization: Bearer <token>` header দিন। `token`-টি HS256 স্বাক্ষরিত JWT: `iss`, `aud`, `sub`, `role`, `jti`, `iat`, `exp`। **স্বাক্ষর মানে এনক্রিপশন নয়**; এতে পাসওয়ার্ড বা গ্রাহকের তথ্য রাখা হয় না।
3. `/api/staff/**` ও `/api/desk`-এর ব্যক্তিগত পথে interceptor স্বাক্ষর, issuer, audience ও মেয়াদ যাচাই করে। তারপর `jti` দিয়ে সার্ভারের সেশন, তার role, subject ও expiry মেলায়। ভেন্ডর বা প্রতিনিধির অ্যাকাউন্ট এখনও সক্রিয় ও credential অপরিবর্তিত হতে হয়। ক্লায়েন্টের JSON বা query-তে `role` বা দোকানের ID বদলে অনুমতি বাড়ে না।
4. ম্যানেজার প্রশাসনিক কাজ করেন; ভেন্ডর নিজের দোকানের পণ্য ও অর্ডার-লাইন পান; প্রতিনিধি শুধু সাপোর্ট ডেস্ক ব্যবহার করেন। `401` মানে সেশন নেই/অবৈধ/মেয়াদ শেষ; `403` মানে সেশন ঠিক আছে, কিন্তু ওই কাজের অনুমতি নেই।
5. একই header দিয়ে `POST /api/staff/logout` করলে **সেই** সেশন সঙ্গে সঙ্গে বাতিল। কর্মীর পাসওয়ার্ড বদল বা অ্যাকাউন্ট স্থগিতের পরিবর্তন commit হলে তার সব সেশন বাতিল। অন্যথায় সর্বোচ্চ মেয়াদ **৮ ঘণ্টা**। এখানে cookie-ভিত্তিক দ্বিতীয় login নেই: JWT-ই সেশনের পরিচয় বহন করে। অতিথির রসিদ ও ব্যক্তিগত chat-এর token কর্মীর JWT নয়।

এই দোকান **একটি ব্যাকএন্ড ইনস্ট্যান্সের জন্য**। সচল সেশন মেমরিতে, DB বা backup-এ নয়। আপগ্রেড বা restart-এর পরে নতুন করে login লাগবে, একই signing key রাখলেও। একাধিক instance চালাতে হলে আগে অভিন্ন session store ও revocation ব্যবস্থা দরকার।

**চাবি:** `JWT_SECRET` ঐচ্ছিক Base64 মান (decode করলে অন্তত ৩২ random byte)। স্থায়ী চাবি রাখতে নিজের private terminal-এ `openssl rand -base64 32` দিয়ে **আলাদা** মান তৈরি করুন। `.env`/IntelliJ-এর private environment-এ দিন, Git বা লগে নয়। ফাঁকা রাখলে প্রতি startup-এ নতুন নিরাপদ random key তৈরি হয়; ভুল বিন্যাস বা ছোট key দিলে startup থামে। এটি `BACKUP_KEY` বা `ADMIN_PASSWORD` নয়।

## তালিকা এক পাতা করে পড়া

সব কটি নিচের পথ `GET`; শুরু `/api`। `page` শূন্য থেকে শুরু (সর্বোচ্চ `100000`), `size` না দিলে `25`, বৈধ সীমা `1–100`। ভুল সংখ্যা বা সীমায় `400`; শেষ পাতার পরে চাইলে খালি `content`, কিন্তু মিলের আসল মোট বজায় থাকে। `q` থাকলে সর্বোচ্চ ১২০ অক্ষর। মোট গণনা ও পাতার সারি **একই অনুমোদিত পরিসর ও filter** থেকে আসে; sort-এ সমান মান হলে ID/phone দিয়ে ক্রম স্থির থাকে।

| পথ | কে / কী পাবেন |
|---|---|
| `/products` | প্রকাশ্য, শুধু দৃশ্যমান পণ্য; সক্রিয় দোকান, `Single`/`Multi` নীতি ও নামের `q` প্রযোজ্য |
| `/staff/products`, `/staff/vendors` | ম্যানেজার বা নিজের দোকানের ভেন্ডর; নামে `q` |
| `/staff/orders` | ম্যানেজার বা নিজের অর্ডার-লাইন/অঙ্কে সীমিত ভেন্ডর। `q`-তে অর্ডার নম্বর, নাম, মোবাইল; `status` ঐচ্ছিক |
| `/staff/customers` | শুধু ম্যানেজার। নাম, মোবাইল বা এলাকায় `q` |
| `/staff/inventory-audits` | শুধু ম্যানেজার। পণ্যভিত্তিক প্রথম ও সর্বশেষ সম্পাদনার তথ্য; সর্বশেষ পরিবর্তন আগে। এখানে `q` নেই |

যেমন `GET /api/products?q=Himsagar&page=0&size=5`। উত্তরের `content`-এ পণ্যের সারি থাকে। মিল না থাকলে উত্তরটির আকার:

```json
{"content":[],"page":0,"size":5,"totalElements":0,"totalPages":0,"hasNext":false,"hasPrevious":false}
```

বিদ্যমান পর্দার `GET /api/store` বা `/api/staff/workspace?view=orders&page=0` বদলাতে হবে না। আগের aggregate JSON, `ordersTotal` ও `customersTotal` থাকছে। নতুন ক্লায়েন্ট কেবল প্রয়োজনীয় তালিকাটি চাইলে উপরের page API নেবে।

## অডিট ও পুরোনো ডেটা

`BaseModel` হল `@Data` ও `@MappedSuperclass`-সহ abstract ক্লাস; `@EntityListeners(AuditingEntityListener.class)` সক্রিয়। এর `String id` JPA-তে UUID, `createdBy` ও `updateBy` হল `Integer`, `createdAt` ও `updateAt` হল UTC `LocalDateTime`, `isActive` হল `Boolean`। insert-এ নতুন রেকর্ড active হয়; update-এ পরিবর্তনের সময় লেখা হয়। `AuditConfiguration`-এর `AuditorAware<Integer>` **যাচাই করা** কর্মী থেকে ID নেয়, request body থেকে নয়। `createdBy` ও `createdAt` অপরিবর্তনীয়। `updateBy`-তে ইচ্ছাকৃতভাবে `updatable=false` নেই: তা থাকলে দ্বিতীয় কর্মী সম্পাদনা করলেও JPA প্রথম কর্মীর ID-ই রেখে দিত।

`schema.sql` পুরোনো দোকান বা অর্ডারের primary key বদলায় না। `audit_actors` পুরোনো string পরিচয় ও ভূমিকার জোড়াকে স্থায়ী সংখ্যায় মেলায়; `inventory_edits` প্রতি পণ্যের প্রথম ও সর্বশেষ কর্মী, সময় ও revision রাখে। এটি **সম্পূর্ণ পরিবর্তন-ইতিহাস নয়**, আর stock reservation-কে staff edit হিসেবে দেখায় না। পুরোনো সারির জন্য কাল্পনিক সম্পাদক বানানো হয় না। JDBC ও JPA একই datasource/transaction manager ব্যবহার করে; Hibernate-কে পুরোনো টেবিল পুনর্গঠনের অনুমতি দেওয়া নেই।

আপগ্রেডের আগে [ব্যাকআপ নিয়ে আলাদা DB-তে ফেরান](backup-restore.bn.md)। নতুন backup-এ দুটি অডিট টেবিল থাকে, JWT বা সচল সেশন থাকে না। আগের flat package থেকে আপগ্রেড করলে অ্যাপ বন্ধ করে পুরোনো compiled class সরিয়ে **clean build** নিন; MySQL বা `.data` মুছবেন না। প্রকল্পের মূলে `mvn -f backend/pom.xml clean`, তারপর `npm run build` (backup-এর source bundle আবার বানায়) ও `mvn -f backend/pom.xml package`। IntelliJ-তে Maven project reload করুন এবং Lombok annotation processing সক্রিয় রাখুন। পরীক্ষার জন্য [H2 ও বিচ্ছিন্ন MySQL নির্দেশনা](verification.md) অনুসরণ করুন; মাসের দোকানের DB-তে টেস্ট চালাবেন না।
