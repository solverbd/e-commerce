import React, { useState } from 'react';
import { Download } from 'lucide-react';
import { money } from './lib.js';
import { ErrorNote, Status } from './ui.jsx';
import { pdf } from './exports.js';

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
