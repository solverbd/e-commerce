# ১০ · REST API v1, কর্মীর সেশন ও অডিট

**সংস্করণ নোট:** নিচের স্তর ও login উদাহরণ PR #৬-এর ভিত্তি। বর্তমান feature-first প্যাকেজ (যেমন `catalog.controller`, `access.service`), পণ্য ও permission চুক্তি একসঙ্গে আছে `docs/reference/Z-Commerce-Requirements-and-Architecture.bn.md`-এ।

Z Commerce-এর API ও React ক্লায়েন্ট [Standard-Rest-API-and-Security-এর এই সংস্করণের](https://github.com/hridoykrisnadas/Standard-Rest-API-and-Security/tree/6dd13cf10c8d3e4e79ca2de9c090206281cbab99) প্যাকেজের দায়িত্ব, versioned product route, validation ও response DTO অনুসরণ করে। উদাহরণটি Java backend; নিচের React client এই দোকানের নিজস্ব। পুরোনো দোকান/অর্ডারের ID, ব্যবসার নিয়ম বা গ্রাহকের রসিদ বদলানো হয়নি।

| Java প্যাকেজ (`com.zeronotzeroit.zcommerce`-এর পরে) | এই প্রকল্পে দায়িত্ব |
|---|---|
| `config` | `SecurityConfig`-এ পথ ও ভূমিকার অনুমতি; `AuthenticationConfiguration`-এ UTC clock ও signing key; `AuditConfiguration`-এ কর্মীর audit ID; `ProviderRoutes`-এ provider-এর পরিবেশ |
| `controller` | `AuthController`, `ProductController` ও feature controller অনুরোধ নেয়। `ApiResponseAdvice` সফল JSON সাজায়, `Errors` validation ও ব্যর্থ HTTP ফল পাঠায়। পুরোনো login/product write আলাদা adapter |
| `dto` | `LoginDto`, `LoginResponseDto`, `ProductDto`, `ResponseDto`, `ErrorResponseDTO`। এগুলি database entity নয়; ক্লায়েন্ট audit field বা role বসাতে পারে না |
| `filter` | `JwtAuthenticationFilter` প্রতিটি ব্যক্তিগত API অনুরোধে পরিচয় যাচাই করিয়ে Spring Security context-এ principal ও authority বসায়; `SecurityErrors` MVC-র আগের 401/403-কেও JSON-এ দেয়; `ResponseHeaders` cache নীতি স্থির করে |
| `model` | `ProductDetails`, `OrderDraft`, `PageResult`, audited `BaseModel` ও `InventoryEdit` |
| `repository` | `CatalogRepository`, `OrderRepository`, `InventoryRepository` ও `MarketRepository`-এ JDBC query/lock; `InventoryEditRepository` হল Spring Data JPA repository |
| `service` / `service.impl` | ইন্টারফেস ও তার বাস্তবায়ন (উদাহরণের `service/IMPL`)। `InventoryServiceImpl` একই transaction-এ মালিকানা/মজুত মেলায়, পণ্য ও অডিট লেখে |
| `utility` | উদাহরণের `utli`-র সমতুল্য: `URLConstraint`, `ResponseBuilder`; সঙ্গে ভাগ করা input, টাকা/ওজন/তারিখের নিয়ম ও request limit |
| `authentication` | Z Commerce-এর অতিরিক্ত প্যাকেজ: `JwtSessionTokens`, `StaffSessions`, `StaffPrincipal`, credential ও role। পরিচয় **শুধু** request body-র দাবি থেকে আসে না |

## কোন ঠিকানা ব্যবহার করব?

**নতুন ক্লায়েন্টের জন্য `/api/v1`।** নিচের পথগুলি এর পরে যোগ করতে হবে। যেমন `GET /product/details/mango` হল `GET /api/v1/product/details/mango`। Login-এ JSON body-সহ **POST**; উদাহরণের GET-with-body নয়। Credentials কখনও query string-এ নয়।

| পদ্ধতি ও পথ | ইনপুট → ফল |
|---|---|
| `POST /auth/login` | `{ "username": "manager", "password": "…" }`; ভেন্ডরের `username` হল তার shop ID। `content`-এ `username`, `token`, `tokenType`, `expiresAt`, `role`, `vendorId`, `name` |
| `POST /auth/desk/login` | একই দুটি field; `username` হল প্রতিনিধির email। কর্মীকে সক্রিয় ও support-agent হিসেবে অনুমোদিত হতে হবে |
| `POST /auth/logout` | Bearer header; ওই সেশন বাতিল হয় |
| `POST /product/create` | পূর্ণ পণ্যের JSON; ম্যানেজার বা নিজের দোকানের ভেন্ডর। সফল হলে `201`, `content.id`-তে সার্ভারের দেওয়া ID |
| `PUT /product/update/{id}` | পূর্ণ পণ্য, ঐচ্ছিক `previousStock`। **পথের ID** দিয়ে সম্পাদনা, অজানা ID-তে `404`; নতুন পণ্য বসে না |
| `DELETE /product/delete/{id}` | তালিকা থেকে আড়াল (`listed=false`), মুছে ফেলা নয়। পুরোনো অর্ডার/দাম থাকে। আবার archive করলে দ্বিতীয় audit revision হয় না |
| `GET /product/details/{id}` | ম্যানেজার বা নিজের দোকানের ভেন্ডরের সম্পাদনাযোগ্য তথ্য। অন্য দোকানের পণ্য detail-এ `404` |
| `GET /product/all-products` | অনুমোদিত inventory-র পাতা। `q` নাম/category/দোকানের নাম মেলায়; `status` হল `All`, `Listed`, `Hidden` বা `Low stock` |

লেখার উদাহরণ (অনুমোদিত `vendorId` ব্যবহার করুন):

```json
{"vendorId":"padma","name":"Garden Mango","category":"Tropical","photo":"mango","unit":"kg","price":180,"stock":12,"weightGrams":1000,"description":"Fresh garden mangoes","listed":true}
```

`price` পূর্ণ টাকা, `stock` পূর্ণ বিক্রয় একক। `badge`, `warnAt`, `unitCost`, `featured` ঐচ্ছিক; featured অবস্থার সিদ্ধান্ত শুধু ম্যানেজারের। `previousStock` দিলে মাঝখানে stock বদলে গেলে PUT প্রত্যাখ্যাত হয়। বিক্রেতা নিজের `vendorId` পাঠালেও অন্যের পণ্য বদলাতে পারবেন না: লেখার আগে সংরক্ষিত মালিকও পরীক্ষা হয়।

**সামঞ্জস্য:** `/api/store`, `/api/staff/workspace`, `POST /api/staff/products`, আগের login/logout, payment callback ও [আগের API তালিকা](integrations.md) আগের wire format-এ আছে। একই সেশন দুই সংস্করণেই চলে। Auth ও product write-এর উপরের নাম-বদল ছাড়া বিদ্যমান business route-গুলির v1 পথ পেতে `/api`-র জায়গায় `/api/v1` দিন। যেমন `POST /api/v1/orders`-এ রসিদ এখন `content`-এ; পুরোনো `/api/orders`-এ root-এই থাকে। provider-এ দেওয়া callback URL বদলানো বাধ্যতামূলক নয়।

## JSON উত্তর ও পেজিনেশন

প্রথমে **HTTP status** দেখুন। v1 JSON-এ `timestamp` (Unix milliseconds), `statusCode` (HTTP status-এর সমান), `status`, `message` থাকে। সফল বস্তুর তথ্য `content`-এ। তালিকায় `numberOfElement` বর্তমান ফলের সংখ্যা। পাতা চাইলে `rowCount` হল filter ও অনুমতি মেলা **সমস্ত** সারির সংখ্যা। `page` শূন্য থেকে (`0–100000`), `size` সাধারণত `25` (সীমা `1–100`), `q` সর্বোচ্চ ১২০ অক্ষর। `GET /api/v1/products?q=NoMatch&page=0&size=5`-এর মতো উত্তরের উদাহরণ:

```json
{"timestamp":1780000000000,"statusCode":200,"status":"OK","message":"OK","content":[],"numberOfElement":0,"rowCount":0,"pagination":{"page":0,"size":5,"totalPages":0,"hasNext":false,"hasPrevious":false}}
```

`GET /products` শুধু প্রকাশ্য, দৃশ্যমান ফল; সেখানে private `unitCost` নেই। `/staff/orders`, `/staff/vendors` ও `/staff/products` ভেন্ডরের জন্য নিজের দোকানে সীমিত; `/staff/customers`, `/staff/inventory-audits` শুধু ম্যানেজারের। মোট গণনা ও পাতা একই পরিসরের। শেষ পাতার পরে চাইলে খালি `content` হলেও আসল `rowCount` থাকে। `/api`-র পুরোনো page-এ `content`, `page`, `size`, `totalElements`, `totalPages`, `hasNext`, `hasPrevious` আগের মতো সরাসরি root-এ। Aggregate `/staff/workspace`-এর `ordersTotal` ও `customersTotal`-ও অপরিবর্তিত।

অবৈধ DTO-তে `400`; যেমন `errorResponseDTO: [{"field":"price","message":"must be greater than or equal to 1"}]`। প্রত্যাখ্যাত password বা request body ফেরত দেওয়া হয় না। ব্যবসার নিয়ম ভাঙলে নিরাপদ `message` পড়ুন; সব error-এ field তালিকা থাকে না। `401`-এ আবার প্রবেশ করতে হয়; `403`-এ সেশন ঠিক, কাজটির অনুমতি নেই। **সব উত্তর JSON নয়**: `/visits`-এ `204` ও খালি body, payment return-এ `303` ও `Location`, সফল backup download-এ `application/octet-stream`।

## JWT ও সেশন দুটিই কেন লাগে?

1. স্বাভাবিক প্রোফাইলে ম্যানেজারের `ADMIN_PASSWORD` ১২–১৮০ অক্ষর। পাসওয়ার্ডের শুরু/শেষের স্পেসসহ প্রতিটি অক্ষর মেলে; নামের মতো trim হয় না। CI-তে provider অনুকৃত হলেও password বাধ্যতামূলক।
2. পরের ব্যক্তিগত request-এ `Authorization: Bearer <token>` দিন। HS256 JWT-তে `iss`, `aud`, `sub`, `role`, `jti`, `iat`, `exp` থাকে। স্বাক্ষর মানে এনক্রিপশন নয়; এতে পাসওয়ার্ড বা গ্রাহকের তথ্য নেই।
3. Filter স্বাক্ষর, issuer, audience ও মেয়াদ যাচাই করায়। তারপর `jti` দিয়ে সার্ভারের সচল সেশন, subject, role ও expiry মেলায়। ভেন্ডর/প্রতিনিধির অ্যাকাউন্ট সক্রিয় ও credential অপরিবর্তিত হতে হয়। শুধু বৈধ স্বাক্ষর যথেষ্ট নয়।
4. ম্যানেজার প্রশাসনিক কাজ করেন। ভেন্ডর কেবল নিজের অর্ডার-লাইন pack করতে পারেন। প্রতিনিধির বরাদ্দ ও manager role যাচাইয়ের পরেই ব্যক্তিগত কথোপকথন পড়া যায়। অতিথির রসিদ বা chat token কর্মীর JWT নয়।
5. Logout-এ একটি সেশন বাতিল হয়। অ্যাকাউন্টের অনুমতি/পাসওয়ার্ড বদলের transaction commit হলে সংশ্লিষ্ট সেশনগুলি বাতিল হয়। অন্যথায় সর্বোচ্চ মেয়াদ **৮ ঘণ্টা**। `STATELESS` কেবল servlet-এর cookie session-এর জন্য; Z Commerce-এর server session বাদ যায়নি।

**একটি ব্যাকএন্ড ইনস্ট্যান্সের জন্য:** সচল সেশন মেমরিতে, DB বা backup-এ নয়। আপগ্রেড বা restart-এর পরে পুনরায় login লাগে, একই signing key রাখলেও। একাধিক instance-এর আগে অভিন্ন session store/revocation দরকার। `JWT_SECRET` ঐচ্ছিক Base64 মান (decode করলে অন্তত ৩২ random byte)। স্থায়ী চাবির জন্য private terminal-এ `openssl rand -base64 32` দিয়ে **আলাদা** মান বানিয়ে private environment-এ দিন। ফাঁকা রাখলে প্রতি startup-এ নতুন key; ভুল বিন্যাস/ছোট key-তে startup থামে। এটি `BACKUP_KEY` বা `ADMIN_PASSWORD` নয়।

## React থেকে একটি inventory edit

`frontend/shared/api/client.js` `/api/v1` ব্যবহার করে; fetch, error, JSON ও binary আলাদা করে। কর্মীদের canonical পথ `admin/src/services/routes.js`-এ। `admin/src/services/auth.js` ও `admin/src/services/products.js` পর্দার input-কে wire DTO-তে নেয়। `features/inventory/useInventoryPage.js` নতুন page/search/filter চাইলে পুরোনো request বাতিল করে। Workspace details পড়ে form খোলে, PUT/DELETE-র ফল পেলে তালিকা আবার আনে। Storefront, checkout, private chat ও business studio-ও একই v1 transport ব্যবহার করে। সক্রিয় token-এর `401` শুধু সেই workspace-এর প্রবেশ সরায়; `403`, অতিথির token বা অন্য কর্মীর পুরোনো response দিয়ে সেটি হয় না।

## অডিট ও পুরোনো ডেটা

`BaseModel` হল `@Data` ও `@MappedSuperclass`-সহ abstract ক্লাস; `@EntityListeners(AuditingEntityListener.class)` সক্রিয়। এর `String id` JPA-তে UUID, `createdBy` ও `updateBy` হল `Integer`, `createdAt` ও `updateAt` হল UTC `LocalDateTime`, `isActive` হল `Boolean`। insert-এ নতুন রেকর্ড active হয়; update-এ পরিবর্তনের সময় লেখা হয়। `AuditConfiguration`-এর `AuditorAware<Integer>` **যাচাই করা** কর্মী থেকে ID নেয়, request body থেকে নয়। `createdBy` ও `createdAt` অপরিবর্তনীয়। `updateBy`-তে ইচ্ছাকৃতভাবে `updatable=false` নেই: তা থাকলে দ্বিতীয় কর্মী সম্পাদনা করলেও JPA প্রথম কর্মীর ID-ই রেখে দিত।

`schema.sql` পুরোনো দোকান বা অর্ডারের primary key বদলায় না। `audit_actors` পুরোনো string পরিচয় ও ভূমিকার জোড়াকে স্থায়ী সংখ্যায় মেলায়; `inventory_edits` প্রতি পণ্যের প্রথম ও সর্বশেষ কর্মী, সময় ও revision রাখে। এটি **সম্পূর্ণ পরিবর্তন-ইতিহাস নয়**, আর stock reservation-কে staff edit হিসেবে দেখায় না। পুরোনো সারির জন্য কাল্পনিক সম্পাদক বানানো হয় না। JDBC ও JPA একই datasource/transaction manager ব্যবহার করে; Hibernate-কে পুরোনো টেবিল পুনর্গঠনের অনুমতি দেওয়া নেই।

আপগ্রেডের আগে [ব্যাকআপ নিয়ে DB ছাড়াই ফাইল যাচাই করুন](backup-restore.bn.md)। নতুন backup-এ দুটি অডিট টেবিল থাকে, JWT বা সচল সেশন থাকে না। আগের flat package থেকে আপগ্রেড করলে অ্যাপ বন্ধ করে পুরোনো compiled class সরিয়ে **clean build** নিন; MySQL বা `.data` মুছবেন না। প্রকল্পের মূলে `mvn -f backend/pom.xml clean`, তারপর `npm run build` (backup-এর source bundle আবার বানায়) ও `mvn -f backend/pom.xml package`। IntelliJ-তে Maven project reload করুন এবং Lombok annotation processing সক্রিয় রাখুন। পরীক্ষার জন্য [এক MySQL-এ নিরাপদ যাচাইয়ের নির্দেশনা](verification.md) অনুসরণ করুন; মাসের দোকানের DB-তে টেস্ট চালাবেন না।

## Marketplace API (`/api/v1`)

| পথ | অনুমতি ও আচরণ |
|---|---|
| `POST /account/register`, `/account/login` | Customer realm: নাম/ইমেইল/password দিয়ে registration; email/password দিয়ে আলাদা opaque ৮ ঘণ্টার bearer। কেবল hash রাখা হয়; staff JWT নয়। |
| `GET /account/me`, `POST /account/logout` | শুধু ক্রেতার bearer; logout-এ 204। |
| `GET /account/orders`, `POST /account/orders`, `GET /account/orders/{id}` | নিজের paged history, account-bound checkout, receipt। Owner server principal থেকে; guest credentials বা body-র `buyerId` থেকে নয়। |
| `GET/POST /account/chats`, `GET/POST /account/chats/{id}` | নিজের সাম্প্রতিক thread, তৈরি, পড়া ও message/handoff। Staff desk-এর পৃথক authentication লাগে। |
| `POST /auth/staff-login`, `/auth/vendor-login` | একই username/password DTO, কিন্তু অন্য portal-এর account গ্রহণ করে না। Vendor কেবল Multi-তে। পুরোনো `/auth/login` এবং legacy API-তেও resource scope প্রযোজ্য। |
| `GET /access/roles`, `PUT /access/roles/{role}` | Super Admin; `expectedRevision` ও `permissions`। Root policy immutable, stale edit 409। |
| `PUT /access/users/{id}/role` | কেবল Super Admin। `expectedRevision`, `role`। শুধু named store staff-এর job বদলানো যায়; user ID/credential থাকে, অমিল grant বাদ যায়। |
| `GET /staff/workspace?view=pulse` | `overview` grant। Scoped metrics, সাত দিন, প্রয়োজনীয় grant থাকলে সাম্প্রতিক order ও stock warning। Customer/connection directory ফেরায় না। |
| `POST /staff/reports/{id}/generate?from=YYYY-MM-DD&to=YYYY-MM-DD` | `reports` এবং report-এর data feature; JSON `requestKey` (৩২–৬৪ alphanumeric/hyphen)। স্পষ্ট generate-এ operation notification; `GET /staff/reports/{id}` read-only। |
| `POST /staff/events/deliveries/{id}/retry` | `integrations`; শুধু নিশ্চিত প্রত্যাখ্যান, live settings/recipient আবার যাচাই ও একই delivery ID। |
