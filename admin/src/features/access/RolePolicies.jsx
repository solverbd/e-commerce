import React, { useEffect, useState } from 'react';
import { request } from '#shared/api/client.js';
import { Field, ErrorNote } from '#shared/ui.jsx';
export default function RolePolicies({ token }) {
  const [policies, setPolicies] = useState([]),
    [selected, select] = useState('ACCOUNTANT');
  const [keys, grant] = useState([]),
    [busy, wait] = useState(false),
    [error, fail] = useState(''),
    [tick, reload] = useState(0);
  const policy = policies.find((r) => r.role === selected);
  useEffect(() => {
    const abort = new AbortController();
    setPolicies([]);
    request('/access/roles', { token, signal: abort.signal })
      .then((rows) => {
        if (!abort.signal.aborted) setPolicies(rows);
      })
      .catch((e) => {
        if (!abort.signal.aborted) fail(e.message);
      });
    return () => abort.abort();
  }, [token, tick]);
  useEffect(() => grant(policy?.permissions || []), [policy]);
  async function save(e) {
    e.preventDefault();
    wait(true);
    fail('');
    try {
      const fresh = await request('/access/roles/' + selected, {
        token,
        method: 'PUT',
        body: { permissions: keys, expectedRevision: policy.revision },
      });
      setPolicies((all) => all.map((p) => (p.role === fresh.role ? fresh : p)));
    } catch (e) {
      fail(e.message);
      if (e.status === 409) reload((n) => n + 1);
    } finally {
      wait(false);
    }
  }
  return (
    <details className="work-panel padded role-policies">
      <summary>Role permissions · Super admin</summary>
      <p>
        Limit a role for every account in it. Staff also need an individual grant. Saving signs
        affected sessions out.
      </p>
      <ErrorNote message={error} />
      {!policy ? (
        <button className="text-link" onClick={() => reload((n) => n + 1)}>
          Reload role policies
        </button>
      ) : (
        <form className="stack-form" onSubmit={save}>
          <Field label="Staff role">
            <select value={selected} disabled={busy} onChange={(e) => select(e.target.value)}>
              {policies.map((p) => (
                <option key={p.role} value={p.role}>
                  {p.role.replaceAll('_', ' ')}
                </option>
              ))}
            </select>
          </Field>
          <fieldset>
            <legend>Features allowed for this role</legend>
            {policy.ceiling
              .slice()
              .sort()
              .map((k) => (
                <label className="check-inline" key={k}>
                  <input
                    type="checkbox"
                    checked={keys.includes(k)}
                    onChange={(e) =>
                      grant(e.target.checked ? [...keys, k] : keys.filter((x) => x !== k))
                    }
                  />
                  {k}
                </label>
              ))}
          </fieldset>
          <button className="button dark small" disabled={busy}>
            Save role policy
          </button>
        </form>
      )}
    </details>
  );
}
