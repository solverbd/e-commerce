import React, { useState, useEffect, useRef } from 'react';
import {
  ArrowRight,
  ArrowLeft,
  Heart,
  Store,
  Truck,
  ShoppingBag,
  Trash2,
  MapPin,
  Check,
  Search,
  Wallet,
  CreditCard,
  ShieldCheck,
  Clock,
  Receipt,
  ChevronRight,
  PackageCheck,
  TicketPercent,
  Info,
} from 'lucide-react';
import { Reviews, ReviewForm } from './Community';
import { DocView, PaymentProof } from '#shared/Documents.jsx';
import { pdf } from '#shared/exports.js';
import { money, date, photo, api, uid } from '#shared/lib.js';
import {
  Modal,
  Kicker,
  Qty,
  Blank,
  Field,
  ErrorNote,
  Totals,
  ProductBadge,
  Status,
} from '#shared/ui.jsx';
export function Details({ p, cart, toggle, saved, add, onClose, shop }) {
  const [q, setQ] = useState(1);
  const max = Math.min(99, p.stock) - (cart[p.id] || 0);
  return (
    <Modal title="Product details" onClose={onClose} wide>
      <div className="detail-grid">
        <div className="detail-photo" style={{ background: p.color }}>
          <img src={photo(p.photo)} alt={p.name} />
          <ProductBadge badge={p.badge} />
        </div>
        <div className="detail-body">
          <Kicker>{p.category} AISLE</Kicker>
          <h2>{p.name}</h2>
          <button className="grower-link" onClick={() => shop(p.vendorId)}>
            <Store size={15} />
            {p.vendorName}
            <ChevronRight size={14} />
          </button>
          <div className="detail-price">
            {money(p.price)} <small>/ {p.unit}</small>
          </div>
          <p>{p.description}</p>
          <span className={'stock ' + (!p.stock ? 'out' : '')}>
            <i />
            {p.stock ? `${p.stock} available` : 'Currently sold out'}
          </span>
          <div className="detail-actions">
            <Qty value={q} max={max} onChange={setQ} />
            <button
              className="button dark"
              disabled={max < q}
              onClick={() => {
                add(p, q);
                onClose();
              }}
            >
              <ShoppingBag size={16} />
              Add to cart
            </button>
            <button
              className={'icon-btn outlined ' + (saved ? 'pink-text' : '')}
              onClick={() => toggle(p.id)}
              aria-label={saved ? 'Remove from saved' : 'Save product'}
              aria-pressed={saved}
            >
              <Heart size={19} fill={saved ? 'currentColor' : 'none'} />
            </button>
          </div>
          <div className="delivery-line">
            <Truck size={16} />
            Delivery across Dhaka
          </div>
        </div>
      </div>
      <Reviews p={p} />
    </Modal>
  );
}
export function SearchPanel({ products, onClose, results, details }) {
  const [q, setQ] = useState('');
  let matches = products.filter((p) =>
    (p.name + ' ' + p.vendorName + ' ' + p.category).toLowerCase().includes(q.trim().toLowerCase()),
  );
  return (
    <Modal title="Find your fresh pick" kicker="MARKET SEARCH" onClose={onClose}>
      <form
        className="search-field"
        onSubmit={(e) => {
          e.preventDefault();
          results(q);
        }}
      >
        <Search size={20} />
        <input
          autoFocus
          placeholder="Search products, categories or shops…"
          aria-label="Search the market"
          value={q}
          onChange={(e) => setQ(e.target.value)}
        />
        <button className="icon-btn" aria-label="Show all search results">
          <ArrowRight size={18} />
        </button>
      </form>
      <p className="small-label">{q ? `${matches.length} MATCHING PRODUCTS` : 'MARKET PICKS'}</p>
      <div className="search-results">
        {matches.slice(0, 5).map((p) => (
          <button key={p.id} className="search-hit" onClick={() => details(p)}>
            <span className="mini-photo" style={{ background: p.color }}>
              <img src={photo(p.photo)} alt="" />
            </span>
            <span>
              <b>{p.name}</b>
              <small>{p.vendorName}</small>
            </span>
            <strong>{money(p.price)}</strong>
            <ChevronRight size={15} />
          </button>
        ))}
      </div>
      {!matches.length ? (
        <Blank icon={Search} title="No matches yet">
          Try a product, category or shop name.
        </Blank>
      ) : (
        <button className="button light block" onClick={() => results(q)}>
          View {matches.length} {matches.length === 1 ? 'product' : 'products'}
          <ArrowRight size={15} />
        </button>
      )}
    </Modal>
  );
}
export function Basket({
  lines,
  subtotal,
  fee,
  threshold,
  onClose,
  quantity,
  checkout,
  browse,
  paused,
}) {
  const n = lines.reduce((a, l) => a + l.q, 0),
    invalid = lines.some(({ p, q }) => q > p.stock);
  return (
    <Modal
      drawer
      title="Your cart"
      kicker={`${n} ${n === 1 ? 'ITEM' : 'ITEMS'} IN YOUR BASKET`}
      onClose={onClose}
      footer={
        lines.length > 0 && (
          <>
            <Totals subtotal={subtotal} delivery={fee} total={subtotal + fee} />
            <button className="button dark block" disabled={paused || invalid} onClick={checkout}>
              {paused ? 'Checkout paused' : 'Continue to checkout'}
              <ArrowRight size={17} />
            </button>
            <div className="basket-note">
              <ShieldCheck size={13} />
              Secure checkout · BDT
            </div>
          </>
        )
      }
    >
      {lines.length ? (
        <>
          <div className="shipping-progress">
            <span>
              <Truck size={18} />
              {subtotal >= threshold ? (
                'You’ve unlocked free delivery!'
              ) : (
                <>
                  Add <b>{money(threshold - subtotal)}</b> for free delivery
                </>
              )}
            </span>
            <div>
              <i
                style={{ width: `${Math.min(100, (subtotal / Math.max(threshold, 1)) * 100)}%` }}
              />
            </div>
          </div>
          {invalid && (
            <ErrorNote message="Stock has changed. Reduce the highlighted quantity before checkout." />
          )}
          <p className="basket-note">
            Parcel weight: {lines.reduce((a, { p, q }) => a + p.weightGrams * q, 0)} g · Delivery
            calculated by weight
          </p>
          <div className="basket-list">
            {lines.map(({ p, q }) => (
              <div key={p.id} className="basket-item">
                <span className="basket-photo" style={{ background: p.color }}>
                  <img src={photo(p.photo)} alt={p.name} />
                </span>
                <div className="basket-item-copy">
                  <small>{p.vendorName}</small>
                  <b>{p.name}</b>
                  <span>
                    {money(p.price)} / {p.unit}
                  </span>
                  <Qty
                    value={q}
                    max={Math.min(p.stock, 99)}
                    onChange={(v) => quantity(p.id, v)}
                    label={p.name + ' quantity'}
                  />
                  {q > p.stock && <small className="error-text">Only {p.stock} available</small>}
                </div>
                <div className="basket-item-end">
                  <strong>{money(q * p.price)}</strong>
                  <button
                    className="icon-btn"
                    aria-label={'Remove ' + p.name}
                    onClick={() => quantity(p.id, 0)}
                  >
                    <Trash2 size={16} />
                  </button>
                </div>
              </div>
            ))}
          </div>
          <button className="text-link" onClick={browse}>
            <ArrowLeft size={15} />
            Keep shopping
          </button>
        </>
      ) : (
        <Blank title="A little empty in here" label="Explore products" action={browse}>
          Browse the catalog and add a product to your cart.
        </Blank>
      )}
    </Modal>
  );
}
export function Checkout({ buyer, data, lines, subtotal, fee, onClose, back, placed, refresh }) {
  const [f, set] = useState({
      name: buyer?.name || '',
      email: buyer?.email || '',
      emailUpdates: false,
      phone: '',
      address: '',
      area: '',
      note: '',
      paymentMethod: 'COD',
    }),
    [busy, setBusy] = useState(false),
    [error, setError] = useState('');
  const [code, setCode] = useState(''),
    [preview, setPreview] = useState(null),
    [checking, setChecking] = useState(false),
    [couponError, setCouponError] = useState(''),
    [retryOrder, setRetryOrder] = useState(null);
  const items = lines.map(({ p, q }) => ({ productId: p.id, quantity: q }));
  const signature = JSON.stringify([code.trim().toUpperCase(), f.phone, items, subtotal, fee]);
  const applied = preview?.signature === signature ? preview : null;
  const total = applied?.total ?? subtotal + fee;
  async function apply() {
    if (!code.trim() || checking || busy) return;
    setChecking(true);
    setCouponError('');
    setPreview(null);
    try {
      const result = await api('/coupons/preview', {
        phone: f.phone,
        couponCode: code.trim(),
        items,
      });
      setPreview({ ...result, signature });
      if (result.total === 0) set((prev) => ({ ...prev, paymentMethod: 'COD' }));
    } catch (e) {
      setCouponError(e.message);
    } finally {
      setChecking(false);
    }
  }
  const key = useRef(uid());
  const change = (e) => set({ ...f, [e.target.name]: e.target.value });
  async function submit(e) {
    e.preventDefault();
    if (busy || checking || (!retryOrder && code.trim() && !applied)) return;
    const payload = retryOrder ?? {
      ...f,
      requestKey: key.current,
      items,
      ...(applied ? { couponCode: code.trim(), expectedTotal: applied.total } : {}),
    };
    setBusy(true);
    setError('');
    try {
      placed(await api(buyer ? '/account/orders' : '/orders', payload, buyer?.token));
    } catch (e) {
      // A transport failure may happen AFTER commit. Do not re-preview an already consumed coupon.
      if (!e.status || e.status >= 500 || e.status === 429) {
        setRetryOrder(payload);
        setError(e.message + ' Retry this same checkout; a saved order will not be placed twice.');
      } else {
        setRetryOrder(null);
        setError(e.message);
        setPreview(null);
        refresh();
      }
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal drawer title="Checkout" kicker="THE LAST STEP" onClose={busy ? undefined : onClose}>
      <button className="back-link" onClick={back} disabled={busy || !!retryOrder}>
        <ArrowLeft size={14} />
        Back to cart
      </button>
      {data.demo && (
        <p className="info-note">
          <Info size={15} />
          Demo store · please use sample delivery details.
        </p>
      )}
      <form className="checkout-form" onSubmit={submit}>
        <fieldset className="checkout-fields" disabled={busy || !!retryOrder}>
          <h3>
            <MapPin size={18} />
            Delivery details
          </h3>
          <div className="form-grid">
            <Field label="Full name" full>
              <input
                name="name"
                autoComplete="name"
                placeholder="Recipient’s name"
                minLength={2}
                maxLength={90}
                required
                value={f.name}
                onChange={change}
              />
            </Field>
            <Field label="Mobile number">
              <input
                name="phone"
                type="tel"
                placeholder="01XXXXXXXXX"
                autoComplete="tel"
                required
                pattern="(\+?88)?01[3-9][0-9]{8}"
                title="Bangladeshi mobile number, e.g. 01700000000"
                value={f.phone}
                onChange={change}
              />
            </Field>
            <Field label="Delivery area">
              <select name="area" value={f.area} onChange={change} required>
                <option value="">Select area in Dhaka</option>
                {data.areas.map((a) => (
                  <option key={a}>{a}</option>
                ))}
              </select>
            </Field>
            <Field label="Street address" full>
              <textarea
                name="address"
                autoComplete="street-address"
                rows="2"
                required
                minLength={8}
                maxLength={400}
                placeholder="House, road and nearby landmark"
                value={f.address}
                onChange={change}
              />
            </Field>
            <Field label="Delivery note (optional)" full>
              <input
                name="note"
                maxLength={400}
                placeholder="Anything we should know?"
                value={f.note}
                onChange={change}
              />
            </Field>
          </div>
          <h3>
            <Wallet size={18} />
            Payment method
          </h3>
          <div className="payment-options">
            {[
              ['COD', 'Cash on delivery', 'Pay when your order arrives.', Wallet],
              ...(data.onlinePayment
                ? [
                    [
                      'Online',
                      data.paymentDemo
                        ? 'Online payment · demo'
                        : data.paymentEnvironment === 'sandbox'
                          ? 'Pay online · sandbox'
                          : 'Pay online',
                      'Card or mobile wallet with SSLCommerz.',
                      CreditCard,
                    ],
                  ]
                : []),
            ].map(([value, label, sub, I]) => (
              <label key={value} className={f.paymentMethod === value ? 'selected' : ''}>
                <input
                  type="radio"
                  name="paymentMethod"
                  value={value}
                  disabled={value === 'Online' && applied?.total === 0}
                  checked={f.paymentMethod === value}
                  onChange={change}
                />
                <span>
                  <b>{label}</b>
                  <small>{sub}</small>
                </span>
                <I size={21} />
              </label>
            ))}
          </div>
          <label className="check-inline">
            <input
              type="checkbox"
              checked={f.emailUpdates}
              onChange={(e) => set({ ...f, emailUpdates: e.target.checked })}
            />{' '}
            Email me order and payment updates
          </label>
          {(f.emailUpdates || (f.paymentMethod === 'Online' && !data.paymentDemo)) && (
            <Field label={f.emailUpdates ? 'Email for order updates' : 'Email for payment receipt'}>
              <input
                type="email"
                required
                maxLength={120}
                name="email"
                autoComplete="email"
                value={f.email}
                onChange={change}
              />
            </Field>
          )}
          <div className="checkout-voucher">
            <h3>
              <TicketPercent size={18} /> Customer coupon
            </h3>
            <p className="muted-mini">
              Have a private code? Use the mobile number it was issued to.
            </p>
            <div className="voucher-input">
              <Field label="Coupon code (optional)">
                <input
                  value={code}
                  maxLength={40}
                  placeholder="ZC-…"
                  autoComplete="off"
                  spellCheck={false}
                  onChange={(e) => {
                    setCode(e.target.value);
                    setPreview(null);
                    setCouponError('');
                  }}
                />
              </Field>
              {applied ? (
                <button
                  type="button"
                  className="button light small"
                  disabled={busy}
                  onClick={() => {
                    setCode('');
                    setPreview(null);
                    setCouponError('');
                  }}
                >
                  Remove
                </button>
              ) : (
                <button
                  type="button"
                  className="button light small"
                  onClick={apply}
                  disabled={busy || checking || !code.trim()}
                >
                  {checking ? 'Checking…' : 'Apply coupon'}
                </button>
              )}
            </div>
            <ErrorNote message={couponError} />
            <small aria-live="polite">
              {applied
                ? `Coupon applied · You save ${money(applied.discount)}`
                : code.trim() && !checking
                  ? 'Apply the code or clear it to continue.'
                  : ''}
            </small>
          </div>
          <details className="summary-fold">
            <summary>Order summary · {lines.reduce((n, l) => n + l.q, 0)} items</summary>
            {lines.map(({ p, q }) => (
              <p key={p.id}>
                <span>
                  {q} × {p.name}
                </span>
                <b>{money(q * p.price)}</b>
              </p>
            ))}
          </details>
          <Totals
            subtotal={applied?.subtotal ?? subtotal}
            delivery={applied?.delivery ?? fee}
            discount={applied?.discount}
            total={total}
          />
        </fieldset>
        <ErrorNote message={error} />
        <button
          className="button dark block"
          disabled={
            busy ||
            checking ||
            (!retryOrder &&
              ((!!code.trim() && !applied) || !lines.length || data.settings.maintenance))
          }
        >
          {busy
            ? 'Placing your order…'
            : retryOrder
              ? 'Retry saved checkout'
              : `Place order · ${money(total)}`}
          <ArrowRight size={16} />
        </button>
      </form>
    </Modal>
  );
}
export function ReceiptView({ order: o, full = true }) {
  const [busy, wait] = useState(false),
    [error, fail] = useState('');
  async function print() {
    wait(true);
    fail('');
    try {
      await pdf({
        title: 'Order receipt',
        filename: 'RECEIPT-' + o.id,
        period: o.id + ' · ' + date(o.createdAt),
        meta: [o.customerName, `Status: ${o.status} · ${o.paymentStatus}`],
        columns: ['product', 'quantity', 'unit', 'total'],
        rows: o.items.map((l) => ({
          product: l.name,
          quantity: l.quantity,
          unit: l.unit,
          total: money(l.price * l.quantity),
        })),
        tail: [
          `Subtotal: ${money(o.subtotal)} · Discount: ${money(o.discount)} · Delivery: ${money(o.delivery)}`,
          'Total: ' + money(o.total),
          'This order summary is not proof of payment.',
        ],
      });
    } catch (e) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  return (
    <div className="receipt-view">
      <div className="receipt-top">
        <div>
          <small>ORDER NUMBER</small>
          <b>{o.id}</b>
        </div>
        <Status>{o.status}</Status>
      </div>
      <div className="order-meta">
        <span>
          <Clock size={14} />
          {date(o.createdAt)}
        </span>
        <span>
          <Wallet size={14} />
          {o.paymentMethod === 'COD' ? 'Cash on delivery' : `Online · ${o.paymentMode}`} ·{' '}
          {o.paymentStatus}
        </span>
      </div>
      {!['Cancelled', 'Awaiting payment'].includes(o.status) && (
        <div className="tracking-steps">
          {['Placed', 'Confirmed', 'Dispatched', 'Delivered'].map((s, i) => {
            const n = { Placed: 0, Confirmed: 1, Packed: 1, Dispatched: 2, Delivered: 3 }[o.status];
            return (
              <div key={s} className={i <= n ? 'done' : ''}>
                <i>{i <= n ? <Check size={12} /> : i + 1}</i>
                <span>{s}</span>
              </div>
            );
          })}
        </div>
      )}
      {o.shipment && (
        <div className="info-note">
          <Truck size={16} />
          <span>
            {o.shipment.provider.toUpperCase()} ·{' '}
            {o.shipment.modeName === 'demo'
              ? 'Demo booking'
              : o.shipment.modeName === 'sandbox'
                ? 'Sandbox booking'
                : 'Shipment'}
            <br />
            {o.shipment.referenceNo || o.shipment.status}
          </span>
        </div>
      )}
      {full && (
        <>
          <div className="receipt-lines">
            {o.items.map((l) => (
              <div key={l.productId}>
                <img src={photo(l.photo)} alt="" />
                <span>
                  <b>{l.name}</b>
                  <small>
                    {l.quantity} × {l.unit} · {l.vendorName}
                  </small>
                </span>
                <strong>{money(l.quantity * l.price)}</strong>
              </div>
            ))}
          </div>
          <Totals
            subtotal={o.subtotal}
            delivery={o.delivery}
            discount={o.discount}
            total={o.total}
          />
          <div className="address-box">
            <MapPin size={17} />
            <div>
              <b>{o.customerName}</b>
              <span>
                {o.address}, {o.area}, Dhaka
              </span>
              <small>{o.phone}</small>
            </div>
          </div>
          <button className="text-link" disabled={busy} onClick={print}>
            Download order receipt
          </button>
          <ErrorNote message={error} />
          {!o.invoice && (
            <PaymentProof records={o.moneyReceipts} customer={o.customerName} reference={o.id} />
          )}
        </>
      )}
    </div>
  );
}
export function Payment({ o, token, onClose, done }) {
  const [busy, setBusy] = useState(false),
    [error, setError] = useState('');
  async function pay(cancel = false) {
    setBusy(true);
    setError('');
    try {
      if (cancel) {
        done(await api(`/orders/${o.id}/cancel-payment`, { token }));
        return;
      }
      if (o.paymentMode === 'demo') {
        done(await api(`/payments/${o.id}/demo-confirm`, { token }));
      } else {
        const v = await api(`/payments/${o.id}/start`, { token });
        window.location.assign(v.url);
      }
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal
      title={
        o.paymentMode === 'demo'
          ? 'Demo payment'
          : o.paymentMode === 'sandbox'
            ? 'Sandbox payment'
            : 'Secure payment'
      }
      kicker="SSLCOMMERZ CHECKOUT"
      onClose={busy ? undefined : onClose}
    >
      <div className="payment-amount">
        <CreditCard size={30} />
        <small>AMOUNT PAYABLE</small>
        <b>{money(o.total)}</b>
        <span>{o.id}</span>
      </div>
      <p className="subtext">
        {o.paymentMode === 'demo'
          ? 'This is a simulation. No card details are needed and no money will be collected. Your basket is reserved for 30 minutes.'
          : 'Continue to the hosted gateway to securely complete your payment. Your order is already reserved.'}
      </p>
      <ErrorNote message={error} />
      <button className="button dark block" disabled={busy} onClick={() => pay()}>
        {busy
          ? 'Processing…'
          : o.paymentMode === 'demo'
            ? 'Confirm demo payment'
            : 'Continue to gateway'}
        <ArrowRight size={16} />
      </button>
      {o.paymentMode === 'demo' && (
        <button className="button text block" disabled={busy} onClick={() => pay(true)}>
          Cancel reservation
        </button>
      )}
    </Modal>
  );
}
export function Tracking({ recent, startId, onPay, openShop }) {
  const [id, setId] = useState(startId || ''),
    [phone, setPhone] = useState(''),
    [order, setOrder] = useState(null),
    [error, setError] = useState(''),
    [busy, setBusy] = useState(false);
  const lookup = async (i, t, p) => {
    setBusy(true);
    setError('');
    try {
      setOrder(await api('/orders/track', { id: i, token: t, phone: p }));
      setId(i);
    } catch (e) {
      setError(e.message);
      setOrder(null);
    } finally {
      setBusy(false);
    }
  };
  useEffect(() => {
    if (startId) {
      const t = recent.find((r) => r.id === startId);
      if (t) lookup(t.id, t.token, '');
    }
  }, [startId]);
  const saved = recent.find((r) => r.id === order?.id);
  return (
    <div className="page track-page">
      <Kicker>FROM FARM TO DOOR</Kicker>
      <h1>
        Track your <em>order.</em>
      </h1>
      <p className="page-lead">
        Track a guest purchase below. For orders placed while signed in, open{' '}
        <a className="text-link" href="#account">
          My account
        </a>
        .
      </p>
      <div className="tracking-grid">
        <div className="panel">
          <h2>Find an order</h2>
          <form
            className="stack-form"
            onSubmit={(e) => {
              e.preventDefault();
              lookup(id.trim().toUpperCase(), '', phone);
            }}
          >
            <Field label="Order number">
              <input
                placeholder="ZC-XXXXXXXXXXXX"
                required
                value={id}
                onChange={(e) => setId(e.target.value)}
                maxLength={30}
              />
            </Field>
            <Field label="Delivery mobile number">
              <input
                type="tel"
                required
                placeholder="01XXXXXXXXX"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
              />
            </Field>
            <button className="button dark" disabled={busy}>
              {busy ? 'Checking…' : 'Track order'}
              <ArrowRight size={16} />
            </button>
          </form>
          <ErrorNote message={error} />
          {recent.length > 0 && (
            <div className="recent-orders">
              <span className="small-label">ON THIS DEVICE</span>
              {recent.slice(0, 5).map((r) => (
                <button key={r.id} onClick={() => lookup(r.id, r.token, '')} disabled={busy}>
                  <Receipt size={15} />
                  {r.id}
                  <ChevronRight size={15} />
                </button>
              ))}
            </div>
          )}
        </div>
        <div className="panel">
          {order ? (
            <>
              <ReceiptView order={order} />
              {order.invoice && (
                <details className="review-list">
                  <summary>Sales invoice</summary>
                  <DocView doc={order.invoice} />
                </details>
              )}
              {order.status === 'Delivered' && saved && (
                <ReviewForm o={order} token={saved.token} />
              )}
              {saved && order.status === 'Awaiting payment' && (
                <button className="button dark block" onClick={() => onPay(order, saved.token)}>
                  Resume payment
                  <ArrowRight size={16} />
                </button>
              )}
            </>
          ) : (
            <Blank icon={PackageCheck} title="Your delivery, at a glance">
              Enter the order number from your confirmation, or select a recent order from this
              device.
            </Blank>
          )}
        </div>
      </div>
    </div>
  );
}
