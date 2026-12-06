import React, { useEffect, useState } from 'react';
import { envelope, request } from '#shared/api/client.js';
import { ErrorNote, Field, Kicker, Modal, Status } from '#shared/ui.jsx';

import RolePolicies from './RolePolicies';

const jobs = [
  'MANAGER',
  'SUPER_MANAGEMENT',
  'ADMIN',
  'ACCOUNTANT',
  'DIGITAL_MARKETER',
  'PRODUCT_MANAGER',
  'CUSTOMER_SERVICE',
  'SALESPERSON',
];
const users = '/access/users';
const title = (s) => s.toLowerCase().replaceAll('_', ' ');

// The API returns only subordinate accounts, and only feature keys this administrator may assign.
export default function Directory({ token, role }) {
  const [page, setPage] = useState(0),
    [search, setSearch] = useState(''),
    [q, setQ] = useState('');
  const [list, setList] = useState(null),
    [error, setError] = useState(''),
    [revision, reload] = useState(0);
  const [editing, edit] = useState(null),
    [creating, create] = useState(false);
  useEffect(() => {
    const abort = new AbortController();
    setList(null);
    setError('');
    envelope(users + '?' + new URLSearchParams({ page, q }), { token, signal: abort.signal })
      .then((dto) => !abort.signal.aborted && setList(dto))
      .catch((e) => !abort.signal.aborted && setError(e.message));
    return () => abort.abort();
  }, [token, page, q, revision]);
  const saved = () => {
    edit(null);
    create(false);
    reload((n) => n + 1);
  };
  return (
    <>
      <div className="workspace-title">
        <div>
          <Kicker>ACCESS CONTROL</Kicker>
          <h1>
            User permissions<em>.</em>
          </h1>
          <p>Choose who can use each workspace feature. A change signs the affected user out.</p>
        </div>
        {['Super Admin', 'Super Management'].includes(role) && (
          <button className="button dark small" onClick={() => create(true)}>
            Create management account
          </button>
        )}
      </div>
      {role === 'Super Admin' && <RolePolicies token={token} />}
      <div className="work-panel padded">
        <form
          className="studio-actions"
          onSubmit={(e) => {
            e.preventDefault();
            setPage(0);
            setQ(search.trim());
          }}
        >
          <Field label="Username or email">
            <input
              type="search"
              value={search}
              maxLength={120}
              onChange={(e) => setSearch(e.target.value)}
            />
          </Field>
          <button className="button light small">Search accounts</button>
        </form>
        <ErrorNote message={error} />
        {error ? (
          <button className="text-link" onClick={() => reload((n) => n + 1)}>
            Retry
          </button>
        ) : !list ? (
          <p role="status">Loading accounts…</p>
        ) : !list.content.length ? (
          <p>No matching accounts in your scope.</p>
        ) : (
          <div className="scroll-table">
            <table>
              <thead>
                <tr>
                  <th>Username</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Access</th>
                  <th>Permissions</th>
                </tr>
              </thead>
              <tbody>
                {list.content.map((u) => (
                  <tr key={u.userId}>
                    <td>{u.username}</td>
                    <td>{u.email}</td>
                    <td>{title(u.role)}</td>
                    <td>
                      <Status>{u.active ? 'Active' : 'Paused'}</Status>
                    </td>
                    <td>
                      <button className="text-link" onClick={() => edit(u.userId)}>
                        Manage {u.username}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {list && (
          <div className="pager">
            <span>
              {list.rowCount} accounts · Page {page + 1}
            </span>
            <button
              className="button light small"
              disabled={!page}
              onClick={() => setPage(page - 1)}
            >
              Previous page
            </button>
            <button
              className="button light small"
              disabled={!list.pagination.hasNext}
              onClick={() => setPage(page + 1)}
            >
              Next page
            </button>
          </div>
        )}
      </div>
      {editing && (
        <Account
          root={role === 'Super Admin'}
          key={editing}
          id={editing}
          token={token}
          close={() => edit(null)}
          saved={saved}
        />
      )}
      {creating && (
        <NewAccount
          role={role}
          token={token}
          close={() => create(false)}
          saved={(id) => {
            saved();
            edit(id);
          }}
        />
      )}
    </>
  );
}
function Account({ id, token, close, saved, root }) {
  const path = users + '/' + encodeURIComponent(id);
  const [d, setD] = useState(null),
    [error, fail] = useState(''),
    [busy, wait] = useState(false),
    [email, setEmail] = useState(''),
    [baseline, setBaseline] = useState(null),
    [refresh, reload] = useState(0);
  useEffect(() => {
    const abort = new AbortController();
    request(path, { token, signal: abort.signal })
      .then((data) => {
        if (!abort.signal.aborted) {
          setD(data);
          setBaseline(data);
          setEmail(data.user.email);
        }
      })
      .catch((e) => !abort.signal.aborted && fail(e.message));
    return () => abort.abort();
  }, [path, token, refresh]);
  async function submit(e, route, body) {
    e.preventDefault();
    wait(true);
    fail('');
    try {
      await request(path + '/' + route, { method: 'PUT', token, body });
      saved();
    } catch (e) {
      if (['permissions', 'role'].includes(route) && e.status === 409) {
        // Never replay a stale draft. Fetch the committed policy before allowing another edit.
        setD(null);
        reload((n) => n + 1);
      }
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  return (
    <Modal
      title={d?.user.username || 'Account permissions'}
      kicker="USER DIRECTORY"
      onClose={busy ? undefined : close}
    >
      <ErrorNote message={error} />
      {!d ? (
        <>
          <p role="status">Loading permissions…</p>
          {error && (
            <button className="text-link" onClick={() => reload((n) => n + 1)}>
              Reload account
            </button>
          )}
        </>
      ) : (
        <>
          <p className="muted-mini">
            User code: {d.user.userCode}
            <br />
            User ID: {d.user.userId}
          </p>
          {root && jobs.includes(d.user.role) && d.user.username !== 'manager' && (
            <form
              className="stack-form"
              onSubmit={(e) =>
                submit(e, 'role', {
                  role: e.currentTarget.elements.job.value,
                  expectedRevision: d.revision,
                })
              }
            >
              <Field label="Assigned job role">
                <select name="job" defaultValue={d.user.role}>
                  {jobs.map((j) => (
                    <option key={j} value={j}>
                      {title(j)}
                    </option>
                  ))}
                </select>
              </Field>
              <small>
                Changing the job retains only compatible grants. Assign any new features separately.
              </small>
              <button disabled={busy} className="button light small">
                Change job role
              </button>
            </form>
          )}
          {d.user.role !== 'REPRESENTATIVE' && (
            <form className="stack-form" onSubmit={(e) => submit(e, 'email', { email })}>
              <Field label="Account email">
                <input
                  type="email"
                  required
                  maxLength={120}
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                />
              </Field>
              <button disabled={busy || email === d.user.email} className="button light small">
                Update email
              </button>
            </form>
          )}
          <form
            className="stack-form"
            onSubmit={(e) =>
              submit(e, 'permissions', {
                expectedRevision: d.revision,
                active: d.user.active,
                permissions: d.permissions,
              })
            }
          >
            <fieldset>
              <legend>Allowed features</legend>
              {Array.from(new Set([...d.assignable, ...baseline.permissions]))
                .sort()
                .map((key) => (
                  <label key={key} className="check-inline">
                    <input
                      type="checkbox"
                      checked={d.permissions.includes(key)}
                      onChange={(e) =>
                        setD({
                          ...d,
                          permissions: e.target.checked
                            ? [...d.permissions, key]
                            : d.permissions.filter((x) => x !== key),
                        })
                      }
                    />{' '}
                    {title(key)}
                    {!d.assignable.includes(key) &&
                      ' (existing grant; once removed, you cannot grant it again)'}
                  </label>
                ))}
            </fieldset>
            <label className="check-inline">
              <input
                type="checkbox"
                disabled={
                  !baseline.user.active &&
                  !d.user.active &&
                  d.permissions.some((key) => !d.assignable.includes(key))
                }
                checked={d.user.active}
                onChange={(e) => setD({ ...d, user: { ...d.user, active: e.target.checked } })}
              />{' '}
              Account active
            </label>
            {!baseline.user.active && d.permissions.some((key) => !d.assignable.includes(key)) && (
              <small>Reactivation requires authority over all retained features.</small>
            )}
            <button
              className="button dark"
              disabled={
                busy ||
                (!baseline.user.active &&
                  d.user.active &&
                  d.permissions.some((key) => !d.assignable.includes(key)))
              }
            >
              {busy ? 'Saving…' : 'Save permissions'}
            </button>
          </form>
        </>
      )}
    </Modal>
  );
}
function NewAccount({ role, token, close, saved }) {
  const [error, fail] = useState(''),
    [busy, wait] = useState(false);
  async function submit(e) {
    e.preventDefault();
    const fields = Object.fromEntries(new FormData(e.currentTarget));
    wait(true);
    fail('');
    try {
      const d = await request(users, {
        token,
        method: 'POST',
        body: { ...fields, permissions: [] },
      });
      saved(d.user.userId);
    } catch (e) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  return (
    <Modal
      title="Create management account"
      kicker="USER DIRECTORY"
      onClose={busy ? undefined : close}
    >
      <form className="stack-form" onSubmit={submit}>
        <p>No features are granted until you assign them.</p>
        <Field label="New username">
          <input
            name="username"
            required
            autoComplete="off"
            pattern="[A-Za-z][A-Za-z0-9._\-]{2,39}"
            maxLength={40}
          />
        </Field>
        <Field label="Email">
          <input name="email" type="email" required maxLength={120} />
        </Field>
        <Field label="New password">
          <input
            name="password"
            type="password"
            autoComplete="new-password"
            minLength={12}
            maxLength={180}
            required
          />
        </Field>
        <Field label="Role">
          <select name="role">
            <option value="MANAGER">Management</option>
            {role === 'Super Admin' &&
              jobs
                .filter((j) => !['SUPER_MANAGEMENT', 'MANAGER'].includes(j))
                .map((r) => (
                  <option key={r} value={r}>
                    {title(r)}
                  </option>
                ))}
            {role === 'Super Admin' && <option value="SUPER_MANAGEMENT">Super management</option>}
          </select>
        </Field>
        <ErrorNote message={error} />
        <button disabled={busy} className="button dark">
          Create account
        </button>
      </form>
    </Modal>
  );
}
