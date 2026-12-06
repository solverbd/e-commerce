import React from 'react';
import { Activity } from 'lucide-react';
import { money } from '#shared/lib.js';
export default function SalesPulse({ days, updated }) {
  if (!days?.length) return null;
  const max = Math.max(1, ...days.map((d) => Number(d.amount)));
  return (
    <section className="sales-pulse">
      <div className="pulse-heading">
        <div>
          <small>SALES INTELLIGENCE</small>
          <h2>This week at a glance</h2>
        </div>
        <span>
          <Activity size={14} /> Updates every 15s
        </span>
      </div>
      <div className="pulse-layout">
        <div>
          <small>ORDER VALUE · 7 DAYS</small>
          <strong>{money(days.reduce((n, d) => n + Number(d.amount), 0))}</strong>
          <p>{days.reduce((n, d) => n + Number(d.orders), 0)} orders · Asia/Dhaka</p>
          <small>Last refreshed {new Date(updated).toLocaleTimeString()}</small>
        </div>
        <div
          className="pulse-bars"
          role="img"
          aria-label={
            'Daily order value: ' + days.map((d) => d.day + ' ' + money(d.amount)).join(', ')
          }
        >
          {days.map((d) => (
            <div key={d.day} title={`${d.day}: ${money(d.amount)} · ${d.orders} orders`}>
              <i
                style={{ height: Math.max(3, Math.round((68 * Number(d.amount)) / max)) + 'px' }}
              />
              <small>{d.day.slice(-2)}</small>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
