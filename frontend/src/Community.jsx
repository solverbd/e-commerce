import React, { useState, useEffect, useRef } from 'react';
import { MessageCircle, Send, ArrowRight, Mail, Headphones, RefreshCw } from 'lucide-react';
import { api, read, save } from './lib';
import { productName } from './brand.js';
import { onSessionExpired } from './api/client.js';
import { deskSignIn, signOut } from './services/auth.js';
import { Modal, Field, Kicker, ErrorNote, Status } from './ui';
export function Newsletter() {
  const [msg, M] = useState(''),
    [preview, P] = useState(''),
    [busy, B] = useState(false);
  async function sub(e) {
    e.preventDefault();
    B(true);
    P('');
    try {
      const r = await api('/newsletter/subscribe', {
        email: e.target.email.value,
        consent: e.target.consent.checked,
      });
      M(r.message);
      P(r.previewConfirm || '');
    } catch (e) {
      M(e.message);
    } finally {
      B(false);
    }
  }
  return (
    <section className="newsletter-strip">
      <div>
        <Kicker>LETTERS FROM THE MARKET</Kicker>
        <h2>News from the market.</h2>
        <p>New arrivals and news from our shops. Unsubscribe anytime.</p>
      </div>
      <form onSubmit={sub}>
        <div className="letter-input">
          <input
            aria-label="Newsletter email"
            name="email"
            required
            type="email"
            placeholder="Your email address"
          />
          <button disabled={busy}>
            Join the list <ArrowRight size={13} />
          </button>
        </div>
        <label>
          <input required type="checkbox" name="consent" /> I agree to receive market letters.
        </label>
        {msg && <p role="status">{msg}</p>}
        {preview && (
          <a className="text-link" href={'#newsletter/confirm/' + preview}>
            Open demo confirmation <ArrowRight size={12} />
          </a>
        )}
      </form>
    </section>
  );
}
export function SubscriptionLink({ path }) {
  const [, action, token] = path.split('/'),
    valid = ['confirm', 'unsubscribe'].includes(action) && token;
  const [msg, M] = useState(''),
    [busy, B] = useState(false);
  return (
    <section className="support-landing">
      <Kicker>MARKET LETTERS</Kicker>
      <h1>{action === 'confirm' ? 'Confirm your subscription' : 'Newsletter preferences'}</h1>
      <p>
        {msg ||
          (!valid
            ? 'This link is incomplete.'
            : action === 'confirm'
              ? 'Receive seasonal news from the market.'
              : 'Stop receiving market campaigns at this address.')}
      </p>
      {valid && !msg && (
        <button
          className="button dark spaced"
          disabled={busy}
          onClick={async () => {
            B(true);
            try {
              M((await api('/newsletter/' + action, { token })).message);
            } catch (e) {
              M(e.message);
            } finally {
              B(false);
            }
          }}
        >
          {action === 'confirm' ? 'Confirm subscription' : 'Unsubscribe'}
        </button>
      )}
    </section>
  );
}
function Messages({ thread, rep = false }) {
  const ref = useRef(null);
  useEffect(() => {
    if (ref.current) ref.current.scrollTop = ref.current.scrollHeight;
  }, [thread?.messages?.length]);
  return (
    <div className="chat-log" ref={ref} aria-live="polite">
      {thread?.messages.map((m) => (
        <div
          className={
            'bubble ' + ((rep ? m.speaker === 'Representative' : m.speaker === 'You') ? 'mine' : '')
          }
          key={m.id}
        >
          <b>{rep && m.speaker === 'You' ? 'Customer' : m.speaker}</b>
          {m.bodyText}
        </div>
      ))}
    </div>
  );
}
export function Chat({ close, buyer, initialId }) {
  const storageKey = buyer ? 'buyer-thread:' + buyer.id : 'conversation';
  const base = buyer ? '/account/chats' : '/support';
  const [cred, C] = useState(() =>
      initialId ? { id: initialId } : initialId === '' ? null : read(storageKey, null, true),
    ),
    [t, T] = useState(null),
    [text, S] = useState(''),
    [error, E] = useState(''),
    [busy, B] = useState(false),
    [ai, A] = useState(false);
  const start = async () => {
    B(true);
    E('');
    try {
      const r = await api(base, {}, buyer?.token),
        c = buyer ? { id: r.id } : { id: r.id, token: r.token };
      save(storageKey, c, true);
      C(c);
      T(r);
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  };
  useEffect(() => {
    if (!cred) return;
    let alive = true;
    const get = async () => {
      try {
        const r = await api(base + '/' + cred.id, undefined, buyer?.token || cred.token);
        if (alive) T(r);
      } catch (e) {
        if (alive) {
          E(e.message);
          if (e.status === 404) {
            C(null);
            T(null);
            save(storageKey, null, true);
          }
        }
      }
    };
    get();
    const it = setInterval(get, 4500);
    return () => {
      alive = false;
      clearInterval(it);
    };
  }, [cred, base, buyer?.token, storageKey]);
  async function send(b) {
    B(true);
    E('');
    try {
      T(await api(base + '/' + cred.id, { ...b, useAi: ai }, buyer?.token || cred.token));
      S('');
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  }
  return (
    <Modal title="The help counter" kicker={`${productName.toUpperCase()} SUPPORT`} onClose={close}>
      <p className="subtext">
        Our local intent assistant answers market questions. Request a person anytime. Never share
        payment details.
      </p>
      {!cred ? (
        <button className="button dark spaced" disabled={busy} onClick={start}>
          <MessageCircle size={16} /> Start a chat
        </button>
      ) : (
        t && (
          <>
            <Status>{t.stateName}</Status>
            <Messages thread={t} />
            {t.stateName === 'Guide' && (
              <>
                <div className="quick-replies">
                  {['Delivery', 'Track an order', 'Payment', 'Fresh picks'].map((q) => (
                    <button key={q} disabled={busy} onClick={() => send({ text: q })}>
                      {q}
                    </button>
                  ))}
                </div>
                {t.aiReady && (
                  <label className="check-inline">
                    <input type="checkbox" checked={ai} onChange={(e) => A(e.target.checked)} />{' '}
                    Send my question to the external AI assistant
                  </label>
                )}
                <button
                  className="text-link"
                  disabled={busy}
                  onClick={() => send({ handoff: true })}
                >
                  <Headphones size={15} /> Request a representative
                </button>
              </>
            )}
            {t.stateName === 'Closed' ? (
              <button className="button light small" onClick={start}>
                Start a new chat
              </button>
            ) : (
              <form
                className="studio-actions"
                onSubmit={(e) => {
                  e.preventDefault();
                  send({ text });
                }}
              >
                <input
                  className="desk-input"
                  aria-label="Chat message"
                  value={text}
                  onChange={(e) => S(e.target.value)}
                  placeholder="Write a message…"
                  maxLength={1200}
                  required
                />
                <button className="button dark small" disabled={busy}>
                  Send <Send size={14} />
                </button>
              </form>
            )}
          </>
        )
      )}
      <ErrorNote message={error} />
    </Modal>
  );
}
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
export function Reviews({ p }) {
  const [rows, R] = useState([]),
    [err, E] = useState('');
  useEffect(() => {
    let alive = true;
    api('/products/' + p.id + '/reviews')
      .then((r) => alive && R(r))
      .catch((e) => alive && E(e.message));
    return () => {
      alive = false;
    };
  }, [p.id]);
  return (
    <div className="review-list">
      <h3>Product reviews {p.reviews > 0 && '· ' + Number(p.rating).toFixed(1) + ' / 5'}</h3>
      {rows.map((r, i) => (
        <p key={i}>
          <b>
            {r.authorName} · {r.stars}/5
          </b>{' '}
          <small>{r.verified ? 'Verified purchase' : 'Sample review'}</small>
          <br />
          {r.commentText}
        </p>
      ))}
      {!rows.length && <p>No published reviews yet.</p>}
      <ErrorNote message={err} />
    </div>
  );
}
export function ReviewForm({ o, token }) {
  const [msg, M] = useState('');
  return (
    <details className="review-list">
      <summary>Review your purchase</summary>
      <form
        className="stack-form"
        onSubmit={async (e) => {
          e.preventDefault();
          const f = Object.fromEntries(new FormData(e.target));
          try {
            await api('/products/' + f.product + '/reviews', { ...f, orderId: o.id, token });
            M('Thank you. Your review is awaiting moderation.');
          } catch (e) {
            M(e.message);
          }
        }}
      >
        <Field label="Purchased product">
          <select name="product">
            {o.items.map((i) => (
              <option key={i.productId} value={i.productId}>
                {i.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Display name">
          <input name="author" required minLength={2} maxLength={60} />
        </Field>
        <Field label="Stars">
          <select name="stars">
            {[5, 4, 3, 2, 1].map((x) => (
              <option key={x}>{x}</option>
            ))}
          </select>
        </Field>
        <Field label="Your review">
          <textarea name="comment" required minLength={4} maxLength={700} />
        </Field>
        <button className="button light small">Submit review</button>
        {msg && <p role="status">{msg}</p>}
      </form>
    </details>
  );
}
