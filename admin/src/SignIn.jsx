import React, { useEffect, useState } from 'react';
import { ArrowRight, KeyRound, Store } from 'lucide-react';
import { api } from '#shared/lib.js';
import { Blank, ErrorNote, Field } from '#shared/ui.jsx';
import { signIn } from './services/auth.js';

// A staff login needs neither catalog data nor a storefront session.
export function StaffSignIn(props) {
  return <SignInForm {...props} />;
}

export function VendorSignIn(props) {
  const [shops, setShops] = useState(null),
    [loadError, setLoadError] = useState(''),
    [attempt, retry] = useState(0);
  useEffect(() => {
    const abort = new AbortController();
    setLoadError('');
    api('/vendor-directory', undefined, undefined, abort.signal)
      .then(setShops)
      .catch((e) => {
        if (!abort.signal.aborted) setLoadError(e.message);
      });
    return () => abort.abort();
  }, [attempt]);
  if (loadError)
    return (
      <Blank
        icon={Store}
        title="Could not load the shop directory"
        label="Try again"
        action={() => retry((n) => n + 1)}
      >
        {loadError}
      </Blank>
    );
  if (!shops)
    return (
      <div className="initial-load" role="status">
        Loading shop directory…
      </div>
    );
  if (!shops.length)
    return (
      <Blank icon={Store} title="Shop owner sign-in is unavailable">
        This portal is only available for active shops in multi-vendor mode.
      </Blank>
    );
  return <SignInForm shops={shops} {...props} />;
}

function SignInForm({ shops, login, error: sessionError }) {
  const vendorOnly = Boolean(shops);
  const [username, setUsername] = useState(shops?.[0]?.id || ''),
    [password, setPassword] = useState(''),
    [error, setError] = useState(''),
    [busy, setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      login(await signIn(username, password, vendorOnly));
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <section className="login-card" aria-labelledby="login-title">
      <span className="login-mark">
        {vendorOnly ? <Store size={24} /> : <KeyRound size={24} />}
      </span>
      <h1 id="login-title">{vendorOnly ? 'Shop owner sign in' : 'Admin sign in'}</h1>
      <p>
        {vendorOnly
          ? 'Choose your shop to manage its inventory and orders.'
          : 'Use your assigned staff username. For Super Admin, enter superadmin.'}
      </p>
      <form className="stack-form" onSubmit={submit}>
        {vendorOnly ? (
          <Field label="Choose your shop">
            <select value={username} onChange={(e) => setUsername(e.target.value)}>
              {shops.map((shop) => (
                <option key={shop.id} value={shop.id}>
                  {shop.name}
                </option>
              ))}
            </select>
          </Field>
        ) : (
          <Field label="Username">
            <input
              required
              maxLength={120}
              autoComplete="username"
              autoCapitalize="none"
              spellCheck={false}
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </Field>
        )}
        <Field label="Workspace password">
          <input
            required
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </Field>
        <ErrorNote message={error || sessionError} />
        <button className="button dark block" disabled={busy}>
          {busy ? 'Signing in…' : 'Sign in'} <ArrowRight size={16} />
        </button>
      </form>
    </section>
  );
}
