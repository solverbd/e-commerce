import React, { useEffect, useState } from 'react';
import { ArrowRight, MessageCircle, Package, ShieldCheck, ShoppingBag } from 'lucide-react';
import { api, money, date } from '#shared/lib.js';
import { envelope } from '#shared/api/client.js';
import { ErrorNote, Field, Kicker, Modal, Status } from '#shared/ui.jsx';
import { ReceiptView } from '../../Shopping';
import { DocView } from '#shared/Documents.jsx';
import { ReviewForm } from '../../Community';

export default function CustomerAccount({
  buyer,
  signedIn,
  signedOut,
  browse,
  chat,
  payment,
  refreshKey,
}) {
  const [register, mode] = useState(false),
    [error, fail] = useState(''),
    [busy, wait] = useState(false);
  const [page, next] = useState(0),
    [history, rows] = useState(null),
    [threads, chats] = useState([]);
  const [receipt, show] = useState(null),
    [tick, reload] = useState(0);
  useEffect(() => {
    if (!buyer) return;
    const abort = new AbortController();
    fail('');
    rows(null);
    Promise.all([
      envelope(`/account/orders?page=${page}&size=10`, {
        token: buyer.token,
        signal: abort.signal,
      }),
      api('/account/chats', undefined, buyer.token, abort.signal),
    ])
      .then(([orders, list]) => {
        if (!abort.signal.aborted) {
          rows(orders);
          chats(list);
        }
      })
      .catch((e) => {
        if (!abort.signal.aborted) fail(e.message);
      });
    return () => abort.abort();
  }, [buyer, page, tick, refreshKey]);
  async function submit(e) {
    e.preventDefault();
    if (busy) return;
    const fields = Object.fromEntries(new FormData(e.currentTarget));
    wait(true);
    fail('');
    try {
      if (register) {
        await api('/account/register', fields);
        mode(false);
      }
      signedIn(await api('/account/login', { email: fields.email, password: fields.password }));
    } catch (e) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  async function openReceipt(id) {
    wait(true);
    fail('');
    try {
      show(await api('/account/orders/' + encodeURIComponent(id), undefined, buyer.token));
    } catch (e) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  if (!buyer)
    return (
      <section className="account-gate">
        <div className="account-intro">
          <Kicker>CUSTOMER ACCOUNT</Kicker>
          <h1>
            Your market,
            <br />
            <em>in one place.</em>
          </h1>
          <p>
            Keep your orders and invoices together. Pick up your conversations with the store on any
            device.
          </p>
          <span>
            <ShieldCheck size={18} /> Your personal shopper space
          </span>
        </div>
        <div className="account-form panel">
          <div className="account-switch">
            <button
              type="button"
              aria-pressed={!register}
              onClick={() => {
                mode(false);
                fail('');
              }}
            >
              Customer sign in
            </button>
            <button
              type="button"
              aria-pressed={register}
              onClick={() => {
                mode(true);
                fail('');
              }}
            >
              Create account
            </button>
          </div>
          <form className="stack-form" key={register} onSubmit={submit}>
            <h2>{register ? 'Become a customer' : 'Welcome back'}</h2>
            {register && (
              <Field label="Your name">
                <input autoComplete="name" name="name" required minLength={2} maxLength={90} />
              </Field>
            )}
            <Field label="Customer email">
              <input type="email" autoComplete="username" name="email" required maxLength={120} />
            </Field>
            <Field label="Customer password">
              <input
                type="password"
                autoComplete={register ? 'new-password' : 'current-password'}
                name="password"
                required
                minLength={register ? 12 : 1}
                maxLength={180}
              />
            </Field>
            {register && (
              <small>
                Use at least 12 characters. Guest orders remain on the device where they were
                placed.
              </small>
            )}
            <ErrorNote message={error} />
            <button className="button dark" disabled={busy}>
              {busy ? 'Please wait…' : register ? 'Create my account' : 'Sign in to my account'}{' '}
              <ArrowRight size={16} />
            </button>
          </form>
        </div>
      </section>
    );
  return (
    <section className="customer-home">
      <div className="account-welcome">
        <div>
          <Kicker>CUSTOMER HOME</Kicker>
          <h1>
            Hello, <em>{buyer.name}.</em>
          </h1>
          <p>{buyer.email}</p>
        </div>
        <button
          className="button light small"
          disabled={busy}
          onClick={async () => {
            wait(true);
            let message = 'Signed out of customer account.';
            try {
              await api('/account/logout', {}, buyer.token);
            } catch (e) {
              if (e.status !== 401)
                message = 'Signed out on this device. Server sign-out could not be confirmed.';
            } finally {
              signedOut(message);
            }
          }}
        >
          Sign out of account
        </button>
      </div>
      <ErrorNote message={error} />
      <div className="customer-grid">
        <div className="panel">
          <div className="row-title">
            <h2>
              <ShoppingBag size={20} /> My orders
            </h2>
            <button className="text-link" onClick={() => reload(tick + 1)}>
              Refresh orders
            </button>
          </div>
          {!history ? (
            <p role="status">{error ? 'Could not load orders.' : 'Loading your orders…'}</p>
          ) : history.content.length ? (
            <>
              {history.content.map((o) => (
                <button
                  className="buyer-order"
                  disabled={busy}
                  key={o.id}
                  onClick={() => openReceipt(o.id)}
                >
                  <Package size={20} />
                  <span>
                    <b>{o.id}</b>
                    <small>{date(o.createdAt)}</small>
                  </span>
                  <Status>{o.status}</Status>
                  <strong>{money(o.total)}</strong>
                  <ArrowRight size={15} />
                </button>
              ))}
              <div className="pager">
                <button disabled={!page} onClick={() => next(page - 1)}>
                  Previous orders
                </button>
                <span>Page {page + 1}</span>
                <button disabled={!history.pagination.hasNext} onClick={() => next(page + 1)}>
                  Next orders
                </button>
              </div>
            </>
          ) : (
            <>
              <p>No orders placed while signed in yet.</p>
              <button className="button dark small" onClick={browse}>
                Explore the market
              </button>
            </>
          )}
        </div>
        <div className="panel">
          <h2>
            <MessageCircle size={20} /> Help inbox
          </h2>
          <p>Talk to the store or request a human from the help counter.</p>
          <button className="button dark small" onClick={() => chat('')}>
            New support chat
          </button>
          {threads.map((c) => (
            <button className="buyer-thread" key={c.id} onClick={() => chat(c.id)}>
              <span>
                {c.stateName} · {date(c.createdAt)}
              </span>
              <ArrowRight size={14} />
            </button>
          ))}
        </div>
      </div>
      {receipt && (
        <Modal title="Order details" kicker="YOUR PURCHASE" onClose={() => show(null)}>
          <ReceiptView order={receipt} />
          {receipt.invoice && <DocView doc={receipt.invoice} />}
          {receipt.status === 'Delivered' && (
            <ReviewForm o={receipt} token={receipt.receiptToken} />
          )}
          {receipt.status === 'Awaiting payment' && (
            <button
              className="button dark"
              onClick={() => {
                show(null);
                payment(receipt);
              }}
            >
              Resume payment
            </button>
          )}
        </Modal>
      )}
    </section>
  );
}
