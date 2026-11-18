# Connections and fulfillment API

**Default: no real-world side effects.** The explicit demo profile cannot contact a live provider. A fresh normal deployment starts with all integrations disabled. Never put credentials in frontend code, in Git or into a conversation.

## Configure a provider

1. Obtain a merchant account and the required credentials directly from your provider. Set them in your deployment secret store / local `.env` (see `.env.example`).
2. Set `ENABLE_LIVE_INTEGRATIONS=true` on a **non-demo** deployment and recreate the application container. Configure the external HTTPS `PUBLIC_URL` for payment callbacks.
3. Open **Store manager → Integrations → Configure**. Enable the service, select its mode, then save. **Check saved config** deliberately checks configuration only; it does not charge a card, create a parcel or claim to authenticate a merchant.
4. Test with the provider's staging account before enabling customer-facing transactions. An external courier connection requires explicit `COURIER_ENV=sandbox` (RedX/Pathao only) or `production` (real bookings). Missing/invalid values block booking. See [the staging runbook](staging.bn.md) before enabling. The **Demo** courier mode generates local `DEMO-…` references and sends no requests.

| Service | Server environment | Implemented operation |
| --- | --- | --- |
| SSLCommerz | `SSLCOMMERZ_STORE_ID`, `SSLCOMMERZ_PASSWORD`, `PUBLIC_URL`; `SSLCOMMERZ_ENV=sandbox` or `production` | Hosted payment session, return/IPN validation; marks paid only after a server-to-server check of status, risk, order ID, amount and BDT currency. Card details never enter FruitPop. |
| Steadfast | `STEADFAST_API_KEY`, `STEADFAST_SECRET` | Create consignment with invoice, recipient and COD amount; persist tracking code. |
| RedX | `REDX_TOKEN`, `COURIER_AREAS` | Create a parcel using the provider's delivery area ID, declared value, parcel weight and COD amount. |
| Pathao Courier | `PATHAO_CLIENT_ID`, `PATHAO_CLIENT_SECRET`, `PATHAO_USERNAME`, `PATHAO_PASSWORD`, `PATHAO_STORE_ID`, `COURIER_AREAS` | Obtain a merchant access token, create an order for the configured store, persist consignment ID. |
| Analytics | `ANALYTICS_URL`, `ANALYTICS_SECRET` | Signed order/payment lifecycle events, excluding name, phone and address. |
| CRM | `CRM_URL`, `CRM_SECRET` | Signed order events including customer name and phone for a merchant-controlled receiver. Obtain the appropriate customer consent. |

`COURIER_AREAS` is a JSON object keyed by the **exact area label used at checkout**. For each area set numeric `redx` (RedX delivery ID), `city` and `zone` (Pathao IDs) and optionally `area` (Pathao area ID). Resolve these from your courier merchant account; IDs are intentionally not guessed. The parcel weight is the sum of each line’s snapshotted `weightGrams × quantity`. Review seeded weights before live use.

A live SSLCommerz adapter uses the real **sandbox service** by default, distinct from the local no-network demo. `SSLCOMMERZ_ENV=production` selects the production gateway. Route `/api/payments/ipn` and `/api/payments/return/{success,fail,cancel}` publicly over HTTPS. New external orders pin `paymentMode=sandbox` or `live`; gateway session/validation refuses the opposite environment. Sandbox-paid orders cannot create production shipments. Pre-upgrade external orders labelled `live` are not automatically reclassified: close/reconcile outstanding legacy sandbox transactions in their original environment before upgrading. A browser return alone is never proof of payment. Failed or cancelled gateway returns do not mark a payment as paid. Verify live pending transactions in the merchant portal before cancelling/releasing them; unlike demo reservations, they do not silently expire.

## Automated delivery

Set **Site settings → Preferred courier → Automatic delivery booking**. Confirmation of a COD or verified prepaid order makes it eligible for booking. One booking is reserved per marketplace order; the operator consolidates items from its vendors before handoff. Vendors can mark their own items packed, while the marketplace manager controls the overall shipment. For distributed pickup operations, handle the physical consolidation before confirming the order.

A timeout or ambiguous provider response becomes **Needs review**, not an automatic duplicate booking. Verify the merchant invoice in the provider portal and use the order dialog to link the confirmed tracking number or explicitly release an unbooked reservation. Interrupted reservations are marked for review after ten minutes. Demo-paid orders cannot be booked with a live courier. Status/collection at delivery is confirmed by staff.

## Analytics and CRM receivers

Receivers must accept an HTTPS `POST` with `Content-Type: application/json`. Payload fields: `id`, `event`, `orderId`, `total` (integer BDT), and `currency`; only CRM adds `name` and `phone`. Examples of events are `order.created`, `payment.received`, `order.dispatched` and `order.delivered`.

Verify `X-FruitPop-Signature: sha256=<hex HMAC-SHA256 of the raw body>` using the corresponding secret and constant-time comparison. Deduplicate by the `Idempotency-Key` header / event `id`, return a 2xx response after accepting, and do any slow work asynchronously. Events live in a database outbox. Demo events remain simulations even if a provider's mode changes later. Failed deliveries can be retried explicitly in Integration activity. Destinations are server-configured, not arbitrary browser-submitted URLs.

## REST contract (same origin, `/api` prefix)

JSON unless noted. Errors have a non-2xx status and a `message`. Amounts are integer BDT, package quantities are integers, timestamps use UTC. Catalog image names refer to `/images/{photo}.webp`.

### Store and checkout

- `GET /store` — visible fruits, active vendor profiles, public settings, delivery areas and payment availability.
- `POST /visits` — record a storefront session view.
- `POST /orders` — `requestKey` (fresh UUID, reused for transport retries), `name`, `phone`, `area`, `address`, optional `note`, `paymentMethod` (`COD` or `Online`), `items` (`productId`, `quantity`). `email` is required for an external hosted checkout. Optional `couponCode` is validated for the normalized delivery mobile and cart; `expectedTotal` can reject a changed coupon quote but never sets the price. Returns the order ID and private receipt token. Never supply trusted price/totals from a client.
- `POST /coupons/preview` — `{phone, couponCode, items}`. Returns merchandise `subtotal`, `discount`, `delivery`, and net `total` in whole BDT. Does not consume a use or enumerate a customer’s offers; checkout validates again.
- `POST /orders/track` — `{ id, phone }` or `{ id, token }`. No public order enumeration. After checkout, the receipt token is kept locally to resume a pending payment on that device.
- `POST /payments/{id}/start` — `{ token }`; returns a hosted payment URL, or `{ demo: true }` for a local simulation.
- `POST /payments/{id}/demo-confirm` and `POST /orders/{id}/cancel-payment` — `{ token }`, **only** for a demo reservation.

### Staff and automation

`POST /staff/login` accepts `{ password }` for the manager, or `{ vendorId, password }` for a shop. The demo profile intentionally does not require a password. Use the returned token as `Authorization: Bearer <token>` on staff requests. `POST /staff/logout` revokes it.

- `GET /staff/workspace` — scoped overview, products, shops and recent orders. Manager-only: customers, integration states, activity and health. Pass `view=orders` or `view=customers` with `q` and zero-based `page` for server-side search/pagination (25 rows). Orders also accept `status`. `ordersTotal` / `customersTotal` count matching records; `stats` covers the whole scoped order book.
- `POST /staff/products` — create or edit a fruit (`id` for edits). Includes `vendorId`, `name`, `category`, `price`, `unit`, `stock`, `weightGrams`, `photo`, `badge`, `description`, `listed`. Send `previousStock` when editing to detect concurrent sales. Hide rather than delete purchased products.
- `POST /staff/vendors` — create/edit name, location, bio, active state and optional new vendor password. Only the manager creates/pauses shops; a vendor may edit their own profile.
- `POST /staff/customers` — manager edits the stored profile by `phone`, with `name`, `area`, `address`. Historical delivery details are immutable snapshots.
- `GET/POST /staff/customers/{mobile}/coupons` — manager only. List or issue to an existing customer. Body: `kind` (`Fixed`/`Percent`), `faceValue`, `minSubtotal`, `maxDiscount` (0 = no cap, 0 required for fixed), `startsOn`, `endsOn` (inclusive Dhaka dates), `useLimit`. Returns a private `redeemCode` and separate management `id`. `POST /staff/coupons/{id}/state` takes `{enabled: true|false}`. One code per checkout; cancellation releases the use but preserves the order snapshot.
- `POST /staff/orders/{id}/status` — `{ status }`; manager-only validated transitions. `Placed → Confirmed → Packed → Dispatched → Delivered`. Booking sets `Dispatched`, not an arbitrary status update. Eligible pre-shipment orders may be cancelled.
- `POST /staff/orders/{id}/pack` — vendor marks only their own order lines as packed.
- `POST /staff/orders/{id}/dispatch` — `{ provider: "steadfast" }` (or `redx` / `pathao`). Requires a confirmed/packed order and enabled provider. Returns the shipment and tracking reference.
- `POST /staff/orders/{id}/reconcile` — for an uncertain booking; `{ reference }` after provider confirmation or `{ notBooked: true }` only after verifying no booking exists.
- `POST /staff/settings` — update the settings document from the workspace: name, support email, delivery fee, free-delivery threshold, maintenance flag, preferred courier, automatic dispatch flag.
- `POST /staff/integrations/{code}` — `{ enabled, liveMode }`. `POST /staff/integrations/{code}/check` checks the saved configuration without sending transactions.
- `POST /staff/events/{id}/retry` — retry a failed signed webhook delivery with the same event ID.

Use the live demo only with sample information. A provider credential/merchant acceptance test must be performed by the operator on their own account before real operation.
