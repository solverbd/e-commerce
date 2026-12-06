import React from 'react';
import { Status } from '#shared/ui.jsx';
export default function DeliveryActivity({ activity: a, busy, retry }) {
  if (!a) return null;
  return (
    <section className="work-panel padded">
      <h2>Event delivery center</h2>
      <p>
        Order emails: <b>{a.emailLive ? 'Live' : 'Preview'}</b> · Support webhook:{' '}
        <b>{a.webhookLive ? 'Live' : 'Preview'}</b> · Operations inbox:{' '}
        <b>{a.operationsInboxConfigured ? 'Set' : 'Not set'}</b>
      </p>
      <small>
        Preview never contacts a provider. Accepted means the provider acknowledged the event, not
        that an email reached the inbox.
      </small>
      {a.recent.length ? (
        <div className="scroll-table">
          <table>
            <thead>
              <tr>
                <th>Event</th>
                <th>Channel</th>
                <th>Reference</th>
                <th>State</th>
              </tr>
            </thead>
            <tbody>
              {a.recent.map((n) => (
                <tr key={n.id}>
                  <td>
                    <details>
                      <summary>{n.eventName}</summary>
                      <p className="notice-preview">{n.bodyText}</p>
                    </details>
                  </td>
                  <td>
                    {n.channel}
                    <small>{n.audience}</small>
                  </td>
                  <td>{n.resourceRef}</td>
                  <td>
                    <Status>{n.stateName}</Status>
                    {n.stateName === 'Failed' && (
                      <button className="text-link" disabled={busy} onClick={() => retry(n.id)}>
                        Retry delivery
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <p>No notification events yet.</p>
      )}
    </section>
  );
}
