import React, { useState, useEffect, useRef } from 'react';
import { Plus, Trash2, Download, FileText } from 'lucide-react';
import { Field, Status, ErrorNote } from './ui';
import CampaignCopy from './features/marketing/CampaignCopy';
import { money, delivery, massUnits, units, photo, todayBD } from './lib';
import { download, pdf } from './exports';
import { useChoices, ChoicePages } from './features/inventory/ChoicePages';
export const layouts = ['Harvest', 'Classic', 'Minimal'];
const testCollection = (r) => ['demo', 'sandbox'].includes(r.environment);
export function PaymentProof({ records = [], brand, accent, customer, reference }) {
  const [busy, wait] = useState(false),
    [error, fail] = useState('');
  async function print(r) {
    wait(true);
    fail('');
    try {
      await pdf({
        brand,
        accent,
        title: testCollection(r) ? 'Test money receipt' : 'Money receipt',
        filename: (testCollection(r) ? 'TEST-' : '') + r.number,
        period: r.paymentDay,
        meta: [r.number, 'Received from: ' + customer, 'Reference: ' + reference],
        columns: ['journal', 'amount'],
        rows: [{ journal: r.journalId, amount: money(r.amount) }],
        tail: testCollection(r)
          ? [`${r.environment} transaction · not proof of funds received.`]
          : ['Amount recorded as received: ' + money(r.amount)],
      });
    } catch (e) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  return (
    <>
      {records.map((r) => (
        <div className="collection-receipt" key={r.number}>
          <b>
            {testCollection(r) ? 'Test money receipt' : 'Money receipt'} · {money(r.amount)}
          </b>
          {testCollection(r) && (
            <small>{r.environment} transaction · not proof of funds received.</small>
          )}
          <small>
            {r.number} · {r.paymentDay}
          </small>
          <button className="text-link" disabled={busy} onClick={() => print(r)}>
            {testCollection(r) ? 'Download test money receipt' : 'Download money receipt'}
          </button>
        </div>
      ))}
      <ErrorNote message={error} />
    </>
  );
}
export function DocView({ doc: d }) {
  const [busy, B] = useState(false),
    [error, E] = useState('');
  const style = d.appearance || {},
    showWeight = style.showWeights ?? true,
    showAddr = style.showAddress ?? true;
  const file = async (memo) => {
    B(true);
    try {
      await pdf({
        brand: d.brand,
        accent: d.accent,
        layout: d.layoutName,
        title: memo ? 'Sales memo' : d.heading,
        filename: memo ? 'MEMO-' + d.id : d.id,
        period: d.id + ' · ' + d.stateName + ' · ' + d.issueDay,
        meta: [
          d.customer,
          ...(showAddr ? [d.address] : []),
          ...(d.validUntil ? ['Valid until: ' + d.validUntil] : []),
          ...(d.quoteId ? ['Quotation: ' + d.quoteId] : []),
        ],
        columns: [
          'description',
          ...(style.priceFirst
            ? ['unitPrice', 'quantity', 'unit']
            : ['quantity', 'unit', 'unitPrice']),
          ...(showWeight ? ['weightGrams'] : []),
          'amount',
        ],
        rows: d.lines.map((l) => ({
          ...l,
          unitPrice: money(l.price),
          amount: money(l.price * l.quantity),
        })),
        tail: [
          'Subtotal: ' + money(d.subtotal),
          ...(d.discount > 0 ? ['Customer discount: −' + money(d.discount)] : []),
          'Delivery' + (showWeight ? ' (' + d.totalGrams + ' g)' : '') + ': ' + money(d.delivery),
          'Total due / paid: ' + money(d.total) + ' · ' + d.stateName,
          d.footerNote,
        ],
      });
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  };
  return (
    <div className={'trade-sheet layout-' + d.layoutName} style={{ '--doc-accent': d.accent }}>
      <small>
        {d.brand} / {(style.templateLabel || d.layoutName).toUpperCase()} EDITION
      </small>
      <div className="row-title">
        <h2>{d.heading}</h2>
        <Status>{d.stateName}</Status>
      </div>
      <p>
        {d.id} · {d.issueDay}
        {d.validUntil ? ' · Valid until ' + d.validUntil : ''}
      </p>
      <h4>{d.customer}</h4>
      {showAddr && <p>{d.address}</p>}
      <div className="doc-lines">
        {d.lines.map((l) => (
          <div key={l.lineNo}>
            <span>
              {l.description}
              <small>
                {style.priceFirst
                  ? `${money(l.price)} / ${l.unit} × ${l.quantity}`
                  : `${l.quantity} × ${money(l.price)} / ${l.unit}`}
                {showWeight && ` · ${l.weightGrams} g each`}
              </small>
            </span>
            <b>{money(l.price * l.quantity)}</b>
          </div>
        ))}
      </div>
      <p>
        Subtotal {money(d.subtotal)}
        {d.discount > 0 && ` · Customer discount −${money(d.discount)}`} · Delivery{' '}
        {money(d.delivery)} {showWeight && `(${d.totalGrams} g)`}
      </p>
      <h3>Total {money(d.total)}</h3>
      <p>{d.footerNote}</p>
      <PaymentProof
        records={d.moneyReceipts}
        brand={d.brand}
        accent={d.accent}
        customer={d.customer}
        reference={d.id}
      />
      {d.kind === 'Invoice' && (
        <button className="button light small" disabled={busy} onClick={() => file(true)}>
          Download sales memo
        </button>
      )}
      <button className="button light small" disabled={busy} onClick={() => file(false)}>
        <Download size={14} /> {busy ? 'Preparing…' : 'Download PDF'}
      </button>
      <ErrorNote message={error} />
    </div>
  );
}
export function DocForm({ ws, token, onSubmit, busy }) {
  const cfg = ws.settings,
    initial = ws.products.filter(
      (p) =>
        p.listed &&
        ws.vendors.some((v) => v.id === p.vendorId && v.active) &&
        (cfg.vendorMode !== 'Single' || p.vendorId === cfg.singleShop),
    );
  const choices = useChoices('/staff/product-options?purpose=documents', token, initial);
  const products = choices.rows;
  const blank = () => ({
    productId: products[0]?.id || '',
    quantity: 1,
    description: '',
    unit: 'kg',
    weightGrams: 1000,
    price: 1,
  });
  const [f, F] = useState({
      kind: 'Quotation',
      layout: cfg.invoiceStyle,
      templateId: '',
      accent: cfg.accent,
      validUntil: todayBD(),
      customer: '',
      address: '',
      heading: '',
      footer: cfg.invoiceFooter,
    }),
    [ls, L] = useState([blank()]);
  const ch = (k, v) => F({ ...f, [k]: v }),
    line = (i, k, v) => L(ls.map((x, j) => (i === j ? { ...x, [k]: v } : x)));
  const resolved = ls.map((l) => {
    const p = products.find((p) => p.id === l.productId);
    return {
      q: +l.quantity,
      price: Number(p?.price ?? l.price),
      g: Number(p?.weightGrams ?? massUnits[l.unit] ?? l.weightGrams),
    };
  });
  const sub = resolved.reduce((a, l) => a + l.q * l.price, 0),
    weight = resolved.reduce((a, l) => a + l.q * l.g, 0),
    fee = delivery(cfg, sub, weight);
  return (
    <form
      className="stack-form"
      onSubmit={(e) => {
        e.preventDefault();
        onSubmit({ ...f, lines: ls });
      }}
    >
      <div className="form-grid">
        <Field label="Document type">
          <select value={f.kind} onChange={(e) => ch('kind', e.target.value)}>
            <option>Quotation</option>
            <option>Invoice</option>
          </select>
        </Field>
        <Field label="Template">
          <select
            value={f.templateId || f.layout}
            onChange={(e) => {
              const v = e.target.value,
                t = ws.templates?.find((x) => x.id === v);
              F({
                ...f,
                templateId: t?.id || '',
                layout: t?.layoutName || v,
                accent: t?.accent || cfg.accent,
                heading: t?.heading || '',
                footer: t?.footerNote ?? cfg.invoiceFooter,
              });
            }}
          >
            {layouts.map((v) => (
              <option key={v}>{v}</option>
            ))}
            {ws.templates?.map((t) => (
              <option key={t.id} value={t.id}>
                Custom · {t.title}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Bill to">
          <input
            required
            minLength={2}
            maxLength={90}
            value={f.customer}
            onChange={(e) => ch('customer', e.target.value)}
          />
        </Field>
        {f.kind === 'Quotation' && (
          <Field label="Valid until">
            <input
              type="date"
              value={f.validUntil}
              required
              min={todayBD()}
              onChange={(e) => ch('validUntil', e.target.value)}
            />
          </Field>
        )}
        <Field full label="Billing address">
          <input
            maxLength={400}
            value={f.address}
            onChange={(e) => ch('address', e.target.value)}
          />
        </Field>
      </div>
      <h3>Line items</h3>
      <ChoicePages label="products" choices={choices} />
      {ls.map((l, i) => (
        <div className="doc-line-form" key={i}>
          <div className="form-grid">
            <Field label={'Item ' + (i + 1)}>
              <select value={l.productId} onChange={(e) => line(i, 'productId', e.target.value)}>
                {products.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name} · {money(p.price)}/{p.unit}
                  </option>
                ))}
                <option value="">Custom item…</option>
              </select>
            </Field>
            <Field label="Quantity">
              <input
                type="number"
                min={1}
                max={9999}
                required
                value={l.quantity}
                onChange={(e) => line(i, 'quantity', e.target.value)}
              />
            </Field>
            {!l.productId && (
              <>
                <Field label="Item description">
                  <input
                    value={l.description}
                    minLength={2}
                    maxLength={100}
                    required
                    onChange={(e) => line(i, 'description', e.target.value)}
                  />
                </Field>
                <Field label="Unit price (BDT)">
                  <input
                    required
                    type="number"
                    min="0.01"
                    step="0.01"
                    max="1000000"
                    value={l.price}
                    onChange={(e) => line(i, 'price', e.target.value)}
                  />
                </Field>
                <Field label="Custom unit">
                  <select value={l.unit} onChange={(e) => line(i, 'unit', e.target.value)}>
                    {units.map((u) => (
                      <option key={u}>{u}</option>
                    ))}
                  </select>
                </Field>
                <Field label="Grams per unit">
                  <input
                    required
                    type="number"
                    min={1}
                    max={100000}
                    disabled={!!massUnits[l.unit]}
                    value={massUnits[l.unit] || l.weightGrams}
                    onChange={(e) => line(i, 'weightGrams', e.target.value)}
                  />
                </Field>
              </>
            )}
          </div>
          {ls.length > 1 && (
            <button
              type="button"
              className="text-link"
              onClick={() => L(ls.filter((_, j) => j !== i))}
            >
              Remove line
            </button>
          )}
        </div>
      ))}
      <button
        type="button"
        className="text-link"
        disabled={ls.length >= 50}
        onClick={() => L([...ls, blank()])}
      >
        <Plus size={14} />
        Add line
      </button>
      <details>
        <summary>Customize appearance & wording</summary>
        <div className="form-grid spaced">
          <Field label="Custom heading">
            <input
              maxLength={90}
              value={f.heading}
              placeholder={f.kind}
              onChange={(e) => ch('heading', e.target.value)}
            />
          </Field>
          <Field label="Document accent">
            <input type="color" value={f.accent} onChange={(e) => ch('accent', e.target.value)} />
          </Field>
          <Field full label="Footer note">
            <input
              maxLength={300}
              value={f.footer}
              onChange={(e) => ch('footer', e.target.value)}
            />
          </Field>
        </div>
      </details>
      <div className="info-note">
        {weight} g · Delivery {money(fee)} · Total {money(sub + fee)}
      </div>
      <p className="muted-mini">
        Standalone trade documents do not reserve inventory. An issued invoice posts to accounts
        receivable.
      </p>
      <button className="button dark" disabled={busy}>
        <FileText size={15} /> Issue {f.kind.toLowerCase()}
      </button>
    </form>
  );
}
export function Poster({ ws, token }) {
  const choices = useChoices('/staff/product-options?purpose=poster', token, ws.products);
  const ps = choices.rows;
  const [id, I] = useState(ps[0]?.id),
    [layout, L] = useState('Market card'),
    [format, F] = useState('Square'),
    [color, C] = useState(ws.settings.accent),
    [line, S] = useState('Discover this market pick'),
    [ready, R] = useState(false),
    [error, E] = useState('');
  const p = ps.find((p) => p.id === id),
    ref = useRef(null);
  useEffect(() => {
    if (!p) return;
    let active = true;
    R(false);
    E('');
    (async () => {
      await document.fonts.load('500 60px Fraunces');
      await document.fonts.load('500 30px Taka', '৳মণ');
      const img = new Image();
      img.src = photo(p.photo);
      await img.decode();
      if (!active) return;
      const c = ref.current;
      c.width = 1080;
      c.height = format === 'Story' ? 1920 : 1080;
      const g = c.getContext('2d'),
        h = c.height,
        cut = h * (format === 'Story' ? 0.58 : 0.54),
        m = 68;
      g.fillStyle = layout === 'Night market' ? '#1f3025' : '#fff9e9';
      g.fillRect(0, 0, 1080, h);
      g.fillStyle = p.color;
      g.fillRect(0, 0, 1080, cut);
      const scale = Math.min(1000 / img.width, (cut - 65) / img.height);
      g.save();
      g.globalCompositeOperation = 'multiply';
      g.drawImage(
        img,
        (1080 - img.width * scale) / 2,
        (cut - img.height * scale) / 2 + 16,
        img.width * scale,
        img.height * scale,
      );
      g.restore();
      const text = (v, x, y, n, fill, bold = false, serif = false) => {
        g.fillStyle = fill;
        g.font = `${bold ? '700' : '500'} ${n}px ${serif ? 'Fraunces' : '"DM Sans"'},Taka,sans-serif`;
        g.fillText(v, x, y, 1080 - 2 * m);
      };
      text(ws.settings.name + '  /  SHOP EDIT', m, 66, 26, '#223e2c', true);
      g.fillStyle = color;
      g.fillRect(0, cut, 1080, 12);
      const ink = layout === 'Night market' ? '#fff9e9' : '#20382b',
        start = cut + (h - cut) * 0.17;
      text(
        p.vendorName.toUpperCase() + '  ·  ' + p.category.toUpperCase(),
        m,
        start,
        23,
        ink,
        true,
      );
      text(p.name, m, start + 90, 76, ink, false, true);
      text(line, m, start + 148, 36, ink, false, true);
      text(money(p.price) + ' / ' + p.unit, m, h - 70, 59, ink, true);
      g.strokeStyle = color;
      g.lineWidth = 3;
      g.beginPath();
      g.moveTo(m, h - 154);
      g.lineTo(1012, h - 154);
      g.stroke();
      g.textAlign = 'right';
      text('SHOP THE MARKET  ↗', 1012, h - 76, 24, ink, true);
      g.textAlign = 'left';
      R(true);
    })().catch((e) => active && E(e.message));
    return () => {
      active = false;
    };
  }, [p, format, layout, color, line, ws.settings.name]);
  if (!p)
    return (
      <>
        <ChoicePages label="products" choices={choices} />
        {!choices.loading && !choices.error && <p>No products available for this poster.</p>}
      </>
    );
  return (
    <div className="poster-grid work-panel padded">
      <div className="stack-form">
        <h2>Design a product poster</h2>
        <Field label="Poster product">
          <select value={id} onChange={(e) => I(e.target.value)}>
            {ps.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
        </Field>
        <ChoicePages label="products" choices={choices} />
        <Field label="Art direction">
          <select value={layout} onChange={(e) => L(e.target.value)}>
            <option>Market card</option>
            <option>Night market</option>
          </select>
        </Field>
        <Field label="Social format">
          <select value={format} onChange={(e) => F(e.target.value)}>
            <option>Square</option>
            <option>Story</option>
          </select>
        </Field>
        <Field label="Accent ink">
          <input type="color" value={color} onChange={(e) => C(e.target.value)} />
        </Field>
        <CampaignCopy
          key={p.id + ':' + p.price + ':' + p.unit}
          store={ws.settings.name}
          product={p}
        />
        <Field label="Campaign line">
          <input maxLength={64} value={line} onChange={(e) => S(e.target.value)} />
        </Field>
        <button
          className="button dark"
          disabled={!ready}
          onClick={() =>
            ref.current.toBlob(
              (b) => b && download(b, p.id + '-' + format.toLowerCase() + '.png'),
              'image/png',
            )
          }
        >
          <Download size={15} />
          Download PNG
        </button>
        <ErrorNote message={error} />
      </div>
      <div className="poster-proof">
        <canvas ref={ref} aria-label={'Generated social poster for ' + p.name} />
        <small>PRINT PROOF · 1080 × {format === 'Story' ? 1920 : 1080} PX</small>
      </div>
    </div>
  );
}
