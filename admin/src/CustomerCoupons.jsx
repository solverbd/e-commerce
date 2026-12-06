import React, { useEffect, useState } from 'react';
import { TicketPercent, Copy } from 'lucide-react';
import { Modal, Field, ErrorNote, Status } from '#shared/ui.jsx';
import { api, money, todayBD } from '#shared/lib.js';

export default function CustomerCoupons({ customer, token, close, notify }) {
  const path = '/staff/customers/' + encodeURIComponent(customer.phone) + '/coupons';
  const today = todayBD();
  const [form, setForm] = useState({
    kind: 'Fixed',
    faceValue: 50,
    minSubtotal: 0,
    maxDiscount: 0,
    startsOn: today,
    endsOn: today,
    useLimit: 1,
  });
  const [rows, setRows] = useState(null),
    [busy, setBusy] = useState(false),
    [error, setError] = useState('');
  useEffect(() => {
    const abort = new AbortController();
    api(path, undefined, token, abort.signal)
      .then(setRows)
      .catch((e) => {
        if (!abort.signal.aborted) setError(e.message);
      });
    return () => abort.abort();
  }, [path, token]);
  const change = (name, v) => setForm((f) => ({ ...f, [name]: v }));
  async function write(endpoint, body, notice) {
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      await api(endpoint, body, token);
      setRows(await api(path, undefined, token));
      notify(notice);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal title="Customer coupons" kicker="PRIVATE OFFERS" onClose={busy ? undefined : close}>
      <div className="voucher-owner">
        <TicketPercent size={22} />
        <div>
          <b>{customer.name}</b>
          <small>{customer.phone} · Only this mobile can redeem these codes.</small>
        </div>
      </div>
      <form
        className="editor"
        onSubmit={(e) => {
          e.preventDefault();
          write(
            path,
            { ...form, maxDiscount: form.kind === 'Percent' ? form.maxDiscount : 0 },
            'Customer coupon issued',
          );
        }}
      >
        <div className="form-grid">
          <Field label="Discount type">
            <select value={form.kind} onChange={(e) => change('kind', e.target.value)}>
              <option value="Fixed">Fixed amount (BDT)</option>
              <option value="Percent">Percentage</option>
            </select>
          </Field>
          <Field label={form.kind === 'Fixed' ? 'Amount off (BDT)' : 'Percentage off'}>
            <input
              type="number"
              min="1"
              max={form.kind === 'Fixed' ? 1000000 : 100}
              required
              value={form.faceValue}
              onChange={(e) => change('faceValue', e.target.value)}
            />
          </Field>
          <Field label="Minimum merchandise subtotal (BDT)">
            <input
              type="number"
              min="0"
              max="1000000"
              required
              value={form.minSubtotal}
              onChange={(e) => change('minSubtotal', e.target.value)}
            />
          </Field>
          {form.kind === 'Percent' && (
            <Field label="Maximum saving (BDT; 0 = no cap)">
              <input
                type="number"
                min="0"
                max="1000000"
                required
                value={form.maxDiscount}
                onChange={(e) => change('maxDiscount', e.target.value)}
              />
            </Field>
          )}
          <Field label="Number of uses">
            <input
              type="number"
              min="1"
              max="1000"
              required
              value={form.useLimit}
              onChange={(e) => change('useLimit', e.target.value)}
            />
          </Field>
          <Field label="Valid from (Dhaka)">
            <input
              type="date"
              required
              value={form.startsOn}
              onChange={(e) => change('startsOn', e.target.value)}
            />
          </Field>
          <Field label="Valid through (Dhaka)">
            <input
              type="date"
              min={form.startsOn > today ? form.startsOn : today}
              required
              value={form.endsOn}
              onChange={(e) => change('endsOn', e.target.value)}
            />
          </Field>
        </div>
        <p className="muted-mini">
          The store funds the saving. Delivery fees and vendor earnings are unchanged.
        </p>
        <button className="button dark" disabled={busy || !rows}>
          <TicketPercent size={16} /> Issue private coupon
        </button>
      </form>
      <ErrorNote message={error} />
      <h3 className="voucher-heading">Assigned coupons</h3>
      {!rows?.length && (
        <p className="muted-mini">
          {rows
            ? 'No coupons issued yet.'
            : error
              ? 'Close and reopen to reload.'
              : 'Loading coupons…'}
        </p>
      )}
      {rows?.map((c) => (
        <article className="voucher-card" key={c.id}>
          <div className="row-title">
            <b>{c.kind === 'Fixed' ? money(c.faceValue) : c.faceValue + '%'} off</b>
            <Status>
              {!c.enabled
                ? 'Disabled'
                : c.endsOn < today
                  ? 'Expired'
                  : c.startsOn > today
                    ? 'Upcoming'
                    : c.usedCount >= c.useLimit
                      ? 'Used up'
                      : 'Active'}
            </Status>
          </div>
          <small>
            Minimum {money(c.minSubtotal)}
            {c.maxDiscount > 0 ? ' · Up to ' + money(c.maxDiscount) : ''} · {c.usedCount}/
            {c.useLimit} used
            <br />
            {c.startsOn} – {c.endsOn}
          </small>
          <div className="voucher-code">
            <code>{c.redeemCode}</code>
            <button
              type="button"
              className="icon-btn"
              aria-label="Copy private coupon code"
              onClick={async () => {
                try {
                  await navigator.clipboard.writeText(c.redeemCode);
                  notify('Code copied — share privately');
                } catch {
                  setError('Select the code and copy it manually.');
                }
              }}
            >
              <Copy size={15} />
            </button>
          </div>
          <button
            className="text-link"
            type="button"
            disabled={busy}
            onClick={() =>
              write('/staff/coupons/' + c.id + '/state', { enabled: !c.enabled }, 'Coupon updated')
            }
          >
            {c.enabled ? 'Disable coupon' : 'Enable coupon'}
          </button>
        </article>
      ))}
    </Modal>
  );
}
