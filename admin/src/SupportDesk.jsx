import React, { useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { api, read, save } from '#shared/lib.js';
import { ErrorNote, Field, Kicker } from '#shared/ui.jsx';
import { onSessionExpired } from '#shared/api/client.js';
import Messages from '#shared/Messages.jsx';
import { deskSignIn, signOut } from './services/auth.js';

export function Desk({ token }) {
  const [queue, Q] = useState([]),
    [id, I] = useState(''),
    [t, T] = useState(null),
    [text, S] = useState(''),
    [error, E] = useState(''),
    [busy, B] = useState(false),
    [tick, R] = useState(0);
  useEffect(() => {
    let alive = true;
    const get = async () => {
      try {
        const [q, th] = await Promise.all([
          api('/desk', undefined, token),
          id ? api('/desk/' + id, undefined, token) : null,
        ]);
        if (alive) {
          Q(q);
          T(th);
          E('');
        }
      } catch (e) {
        if (alive) {
          T(null);
          E(e.message);
        }
      }
    };
    get();
    const it = setInterval(get, 4500);
    return () => {
      alive = false;
      clearInterval(it);
    };
  }, [id, token, tick]);
  async function post(b) {
    B(true);
    try {
      T(await api('/desk/' + id, b, token));
      S('');
      R(tick + 1);
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  }
  return (
    <div className="work-panel padded">
      <div className="row-title">
        <h2>Representative inbox</h2>
        <button className="row-action" aria-label="Refresh inbox" onClick={() => R(tick + 1)}>
          <RefreshCw size={14} />
        </button>
      </div>
      <Field label="Conversation">
        <select
          value={id}
          onChange={(e) => {
            I(e.target.value);
            T(null);
          }}
        >
          <option value="">Choose a conversation ({queue.length})</option>
          {queue.map((c) => (
            <option key={c.id} value={c.id}>
              {c.buyerName || 'Guest'} · {c.stateName} · {c.id.slice(0, 8)} ·{' '}
              {c.createdAt.slice(0, 10)}
            </option>
          ))}
        </select>
      </Field>
      {!id && (
        <p className="subtext">
          Customer requests for a human appear here. Your first reply assigns the conversation to
          you.
        </p>
      )}
      {t && (
        <>
          <Messages thread={t} rep />
          {t.stateName !== 'Closed' && (
            <form
              className="studio-actions"
              onSubmit={(e) => {
                e.preventDefault();
                post({ text });
              }}
            >
              <input
                className="desk-input"
                aria-label="Representative reply"
                required
                maxLength={1800}
                value={text}
                onChange={(e) => S(e.target.value)}
                placeholder="Reply to the customer…"
              />
              <button disabled={busy} className="button dark small">
                Reply
              </button>
              <button
                type="button"
                className="button light small"
                disabled={busy}
                onClick={() => post({ close: true })}
              >
                Close conversation
              </button>
            </form>
          )}
        </>
      )}
      <ErrorNote message={error} />
    </div>
  );
}
export function RepPortal() {
  const [auth, A] = useState(() => read('desk-session', null, true)),
    [error, E] = useState('');
  useEffect(
    () =>
      onSessionExpired(auth?.token, () => {
        save('desk-session', null, true);
        A(null);
        E('Your session has ended. Please sign in again.');
      }),
    [auth],
  );
  return (
    <div className="support-landing">
      <Kicker>SUPPORT WORKSPACE</Kicker>
      <h1>The representative desk.</h1>
      {auth ? (
        <>
          <Desk token={auth.token} />
          <button
            className="text-link"
            onClick={async () => {
              const warning = await signOut(auth.token);
              save('desk-session', null, true);
              E(warning);
              A(null);
            }}
          >
            Sign out
          </button>
        </>
      ) : (
        <form
          className="stack-form"
          onSubmit={async (e) => {
            e.preventDefault();
            try {
              const a = await deskSignIn(e.target.email.value, e.target.password.value);
              save('desk-session', a, true);
              A(a);
              E('');
            } catch (e) {
              E(e.message);
            }
          }}
        >
          <Field label="Employee email">
            <input required type="email" name="email" autoComplete="username" />
          </Field>
          <Field label="Desk password">
            <input required type="password" name="password" autoComplete="current-password" />
          </Field>
          <ErrorNote message={error} />
          <button className="button dark">Sign in to support</button>
        </form>
      )}
    </div>
  );
}
