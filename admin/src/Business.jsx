import React, { useState, useEffect, useCallback, useRef } from 'react';
import {
  BookOpen,
  FileText,
  Contact,
  Image,
  ChartColumn,
  Database,
  Mail,
  Headphones,
  Star,
  Plus,
} from 'lucide-react';
import { api, uid, money, todayBD } from '#shared/lib.js';
import { downloadArchive } from '#shared/api/client.js';
import { routes } from './services/routes.js';
import { Kicker, Modal, Field, Status, ErrorNote } from '#shared/ui.jsx';
import { DocForm, Poster, layouts } from './Trade';
import { DocView } from '#shared/Documents.jsx';
import { Desk } from './SupportDesk';
import { pdf, xlsx, download, label } from '#shared/exports.js';
const tools = [
  ['books', 'Accounting', BookOpen, 'Post balanced journals and inspect the books.'],
  [
    'documents',
    'Trade documents',
    FileText,
    'Issue quotations, accept a quote, or collect an invoice.',
  ],
  ['team', 'Employees', Contact, 'Manage the team, attendance and salary payments.'],
  ['reports', 'Reports', ChartColumn, 'Run the same report for the screen, PDF and Excel.'],
  ['poster', 'Poster designer', Image, 'Turn a product into a social-ready image.'],
  ['news', 'Newsletter', Mail, 'Manage consent, schedule campaigns and track deliveries.'],
  ['desk', 'Support inbox', Headphones, 'Respond to customers requesting a representative.'],
  ['reviews', 'Review moderation', Star, 'Publish or hide customer reviews.'],
  [
    'backups',
    'Project backups',
    Database,
    'Plan encrypted, restorable project and data snapshots.',
  ],
];
const prefix = '/staff/studio/';
function Table({ cols, rows, action }) {
  return (
    <div className="scroll-table">
      <table>
        <thead>
          <tr>
            {cols.map((k) => (
              <th key={k}>{label(k)}</th>
            ))}
            {action && <th>Actions</th>}
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={`${r.id || 'row'}-${i}`}>
              {cols.map((k) => (
                <td key={k}>
                  {k === 'stateName' ? (
                    <Status>{r[k]}</Status>
                  ) : typeof r[k] === 'boolean' ? (
                    r[k] ? (
                      'Yes'
                    ) : (
                      'No'
                    )
                  ) : (
                    String(r[k] ?? '—')
                  )}
                </td>
              ))}
              {action && (
                <td>
                  <div className="studio-actions">{action(r)}</div>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
      {!rows.length && <p className="empty-row">No records yet.</p>}
    </div>
  );
}
function Btn({ children, onClick, disabled }) {
  return (
    <button type="button" className="button light small" onClick={onClick} disabled={disabled}>
      {children}
    </button>
  );
}
function Input({ label: caption, name, defaultValue = '', type = 'text', ...props }) {
  return (
    <Field label={caption}>
      <input name={name} defaultValue={defaultValue ?? ''} type={type} {...props} />
    </Field>
  );
}
const fields = (e) => {
  e.preventDefault();
  return Object.fromEntries(new FormData(e.currentTarget));
};
function Journal({ data, save, busy }) {
  const [ls, L] = useState([
      { account: '1000', debit: '', credit: '', party: '' },
      { account: '3000', debit: '', credit: '', party: '' },
    ]),
    [key] = useState(uid);
  const ch = (i, k, v) => L(ls.map((x, j) => (j === i ? { ...x, [k]: v } : x)));
  return (
    <form
      className="stack-form"
      onSubmit={(e) =>
        save({
          ...fields(e),
          requestKey: key,
          lines: ls.map((l) => ({ ...l, debit: l.debit || 0, credit: l.credit || 0 })),
        })
      }
    >
      <div className="form-grid">
        <Input
          label="Posting date"
          name="date"
          type="date"
          required
          max={todayBD()}
          defaultValue={todayBD()}
        />
        <Input label="Entry memo" name="memo" required minLength={3} maxLength={240} />
      </div>
      {ls.map((l, i) => (
        <div key={i} className="form-grid doc-line-form">
          <Field label={'Account ' + (i + 1)}>
            <select value={l.account} onChange={(e) => ch(i, 'account', e.target.value)}>
              {data.accounts.map((a) => (
                <option key={a.code} value={a.code}>
                  {a.code} · {a.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Party / vendor ID">
            <input
              value={l.party}
              maxLength={100}
              onChange={(e) => ch(i, 'party', e.target.value)}
            />
          </Field>
          {['debit', 'credit'].map((k) => (
            <Field label={label(k)} key={k}>
              <input
                type="number"
                min="0"
                step="0.01"
                placeholder="0.00"
                value={l[k]}
                onChange={(e) => ch(i, k, e.target.value)}
              />
            </Field>
          ))}
        </div>
      ))}
      <Btn
        disabled={ls.length >= 50}
        onClick={() => L([...ls, { account: '1010', debit: '', credit: '', party: '' }])}
      >
        <Plus size={14} />
        Add posting line
      </Btn>
      <p className="subtext">
        Debits {money(ls.reduce((a, l) => a + Number(l.debit), 0))} · Credits{' '}
        {money(ls.reduce((a, l) => a + Number(l.credit), 0))}
      </p>
      <button disabled={busy} className="button dark">
        Post journal entry
      </button>
    </form>
  );
}
function EmployeeForm({ person: p = {}, credentials, busy, save }) {
  const [agent, setAgent] = useState(!!p.supportAgent);
  const [active, setActive] = useState(p.active ?? true);
  const enabling = agent && (!p.supportAgent || (active && !p.active));
  return (
    <form
      className="stack-form"
      onSubmit={(e) => {
        const f = fields(e);
        save({
          ...f,
          id: p.id || '',
          active,
          supportAgent: credentials ? !!f.supportAgent : !!p.supportAgent,
        });
      }}
    >
      <div className="form-grid">
        {[
          ['Name', 'name'],
          ['Email', 'email', 'email'],
          ['Job title', 'designation'],
          ['Department', 'department'],
          ['Joining date', 'joinedOn', 'date'],
          ['Monthly salary (BDT)', 'salary', 'number'],
        ].map(([l, k, t]) => (
          <Input
            key={k}
            label={l}
            name={k}
            type={t}
            defaultValue={p[k] ?? (k === 'joinedOn' ? todayBD() : '')}
            min={t === 'number' ? 0 : undefined}
            step={t === 'number' ? '.01' : undefined}
            readOnly={k === 'email' && p.supportAgent && !credentials}
            required
          />
        ))}
      </div>
      <label className="check-inline">
        <input
          name="active"
          type="checkbox"
          checked={active}
          onChange={(e) => setActive(e.target.checked)}
          disabled={!credentials && !!p.supportAgent}
        />{' '}
        Active employee
      </label>
      {!credentials && p.supportAgent && (
        <small>
          Desk sign-in, active status and login email require desk and access permissions.
        </small>
      )}
      {credentials && (
        <>
          <label className="check-inline">
            <input
              name="supportAgent"
              type="checkbox"
              checked={agent}
              onChange={(e) => setAgent(e.target.checked)}
            />{' '}
            Allow representative desk sign-in
          </label>
          {agent && (
            <Input
              label={
                enabling
                  ? 'New desk password (required to enable)'
                  : 'New desk password (leave blank to keep)'
              }
              required={enabling}
              name="password"
              type="password"
              minLength={12}
              maxLength={180}
              autoComplete="new-password"
            />
          )}
        </>
      )}
      <button className="button dark" disabled={busy}>
        Save employee
      </button>
    </form>
  );
}
function TimeForm({ people, pay, save, busy }) {
  return (
    <form className="stack-form" onSubmit={(e) => save(fields(e))}>
      <Field label="Employee">
        <select name="employeeId" required>
          {people
            .filter((p) => p.active)
            .map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
        </select>
      </Field>
      {pay ? (
        <>
          <Input
            label="Payroll month"
            name="month"
            type="month"
            required
            defaultValue={todayBD().slice(0, 7)}
          />
          <p className="subtext">
            Records the salary as paid from bank. No external money transfer is made.
          </p>
        </>
      ) : (
        <>
          <Input label="Work day" name="day" type="date" required defaultValue={todayBD()} />
          <Field label="Attendance">
            <select name="presence">
              <option>Present</option>
              <option>Leave</option>
              <option>Absent</option>
            </select>
          </Field>
        </>
      )}
      <button className="button dark" disabled={busy}>
        {pay ? 'Record salary payment' : 'Record attendance'}
      </button>
    </form>
  );
}
function Campaign({ c = {}, busy, save }) {
  const [state, S] = useState(c.stateName || 'Draft');
  return (
    <form
      className="stack-form"
      onSubmit={(e) => {
        const f = fields(e);
        save({
          ...f,
          id: c.id || '',
          state,
          sendAt: f.sendAt ? new Date(f.sendAt).toISOString() : '',
        });
      }}
    >
      <Input
        label="Subject line"
        name="subject"
        required
        minLength={3}
        maxLength={120}
        defaultValue={c.subjectLine}
      />
      <Field label="Letter">
        <textarea
          name="body"
          rows={6}
          minLength={5}
          maxLength={4000}
          defaultValue={c.bodyText}
          required
        />
      </Field>
      <Field label="Campaign status">
        <select value={state} onChange={(e) => S(e.target.value)}>
          <option>Draft</option>
          <option>Scheduled</option>
        </select>
      </Field>
      {state === 'Scheduled' && (
        <Input
          label="Send at (local time; blank = now)"
          name="sendAt"
          type="datetime-local"
          defaultValue={
            c.scheduledFor
              ? new Date(
                  new Date(c.scheduledFor).getTime() - new Date().getTimezoneOffset() * 60000,
                )
                  .toISOString()
                  .slice(0, 16)
              : ''
          }
        />
      )}
      <button disabled={busy} className="button dark">
        Save campaign
      </button>
    </form>
  );
}
function ReportView({ token, list }) {
  const retry = useRef(null);
  const [r, R] = useState(null),
    [error, E] = useState(''),
    [busy, B] = useState(false);
  const go = async (e) => {
    const f = fields(e);
    const signature = JSON.stringify(f);
    if (retry.current?.signature !== signature) retry.current = { signature, key: uid() };
    B(true);
    E('');
    R(null);
    try {
      R(
        await api(
          '/staff/reports/' +
            f.report +
            '/generate?' +
            new URLSearchParams({ from: f.from, to: f.to }),
          { requestKey: retry.current.key },
          token,
        ),
      );
      retry.current = null;
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  };
  const file = async (fn) => {
    B(true);
    E('');
    try {
      await fn(r);
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  };
  if (!list.length) return <p>No reports available for your assigned features.</p>;
  return (
    <div className="work-panel padded">
      <form className="form-grid" onSubmit={go}>
        <Field label="Report">
          <select name="report">
            {list.map((s) => (
              <option key={s.id} value={s.id}>
                {s.name}
              </option>
            ))}
          </select>
        </Field>
        <Input
          label="From"
          name="from"
          type="date"
          defaultValue={todayBD().slice(0, 7) + '-01'}
          required
        />
        <Input label="Through" name="to" type="date" defaultValue={todayBD()} required />
        <button className="button dark small" disabled={busy}>
          Run report
        </button>
      </form>
      <ErrorNote message={error} />
      {r && (
        <>
          <div className="studio-actions">
            <h3>{r.title}</h3>
            <Btn disabled={busy} onClick={() => file(pdf)}>
              Export PDF
            </Btn>
            <Btn disabled={busy} onClick={() => file(xlsx)}>
              Export Excel
            </Btn>
          </div>
          <p className="muted-mini">
            {r.period} · {r.rows.length} rows. Preview up to 50; both exports include every result.
          </p>
          <Table cols={r.columns} rows={r.rows.slice(0, 50)} />
        </>
      )}
    </div>
  );
}
export const studioFeatures = tools.map(([key]) => key);

export default function Business({ ws, token, refresh, notify, initial = 'books' }) {
  const [tab, T] = useState(
      ws.permissions.includes(initial)
        ? initial
        : tools.find(([id]) => ws.permissions.includes(id))[0],
    ),
    [data, D] = useState(null),
    [error, E] = useState(''),
    [busy, B] = useState(false),
    [modal, M] = useState(null),
    [tick, K] = useState(0);
  const gate = useRef(false);
  const get = useCallback(
    (url, b) => api(url.startsWith('/') ? url : prefix + url, b, token),
    [token],
  );
  useEffect(() => {
    let alive = true;
    D(null);
    E('');
    if (!['desk', 'poster'].includes(tab))
      get(tab === 'reports' ? '/staff/reports' : tab)
        .then((r) => alive && D(r))
        .catch((e) => alive && E(e.message));
    return () => {
      alive = false;
    };
  }, [get, tab, tick]);
  const act = async (path, body, after, mutate = true) => {
    if (gate.current) return;
    gate.current = true;
    B(true);
    E('');
    try {
      const r = await get(path, body);
      if (mutate) {
        K((k) => k + 1);
        notify('Saved to the market studio');
        refresh?.();
      }
      after ? after(r) : M(null);
    } catch (e) {
      E(e.message);
    } finally {
      gate.current = false;
      B(false);
    }
  };
  const open = (type, value) => {
      E('');
      M({ type, value });
    },
    button = (text, fn) => (
      <Btn disabled={busy} onClick={fn}>
        {text}
      </Btn>
    ),
    table = (title, cols, rows, action) => (
      <section className="work-panel">
        <div className="work-panel-head">
          <h2>{title}</h2>
        </div>
        <Table cols={cols.split(' ')} rows={rows} action={action} />
      </section>
    );
  const tool = tools.find((x) => x[0] === tab);
  const dlg = (title, inside) => (
    <Modal title={title} kicker="MARKET STUDIO" wide onClose={busy ? undefined : () => M(null)}>
      <ErrorNote message={error} />
      {inside}
    </Modal>
  );
  return (
    <>
      <div className="workspace-title">
        <div>
          <Kicker>BUSINESS STUDIO</Kicker>
          <h1>
            {tool[1]}
            <em>.</em>
          </h1>
          <p>{tool[3]}</p>
        </div>
        {!['desk', 'poster'].includes(tab) && (
          <Btn disabled={busy} onClick={() => K((k) => k + 1)}>
            Refresh records
          </Btn>
        )}
      </div>
      <nav className="studio-menu" aria-label="Business studio tools">
        {tools
          .filter(([key]) => ws.permissions.includes(key))
          .map(([k, t, I]) => (
            <button
              key={k}
              className={tab === k ? 'on' : ''}
              onClick={() => {
                if (tab !== k) {
                  D(null);
                  T(k);
                  M(null);
                  E('');
                }
              }}
            >
              <I size={14} />
              {t}
            </button>
          ))}
      </nav>
      {!modal && <ErrorNote message={error} />}{' '}
      {tab === 'poster' ? (
        <Poster ws={ws} token={token} />
      ) : tab === 'desk' ? (
        <Desk token={token} />
      ) : !data ? (
        <p className="subtext">
          {error ? <button onClick={() => K(tick + 1)}>Retry</button> : 'Loading studio records…'}
        </p>
      ) : tab === 'reports' ? (
        <ReportView token={token} list={data} />
      ) : tab === 'books' ? (
        <>
          <div className="studio-actions">
            {button('New journal entry', () => open('journal'))}
            {button('Close a period', () => open('period'))}
            <small>Locked through: {data.policy.booksClosed || 'No closed periods'}</small>
          </div>
          {table('Journal entries', 'entryDay id memo amount', data.entries, (r) =>
            button('View lines', () =>
              act('journal/' + r.id, undefined, (ls) => open('lines', { ...r, ls }), false),
            ),
          )}
          {table(
            'Vendor payables',
            'id name outstanding',
            data.vendors,
            (v) =>
              v.outstanding > 0 &&
              button('Record payout', () => open('settle', { ...v, key: uid() })),
          )}
          {table('Chart of accounts · BDT', 'code name kind debit credit net', data.balances)}
        </>
      ) : tab === 'documents' ? (
        <>
          <div className="studio-actions">
            {button('New document', () => open('document'))}
            {button('Design a template', () => open('template'))}
          </div>
          {ws.templates?.length > 0 &&
            table('Custom stationery', 'title layoutName heading isDefault', ws.templates, (t) =>
              button('Edit template', () => open('template', t)),
            )}
          {table('Document register', 'id kind customer issueDay stateName total', data, (d) =>
            button('Open', () =>
              act('documents/' + d.id, undefined, (r) => open('sheet', r), false),
            ),
          )}
        </>
      ) : tab === 'team' ? (
        <>
          <div className="studio-actions">
            {button('Add employee', () => open('person'))}
            {button('Record attendance', () => open('attendance'))}
            {button('Record payroll', () => open('payroll'))}
          </div>
          {table(
            'Employee directory',
            'name email designation department salary active',
            data.people,
            (p) => button('Edit employee', () => open('person', p)),
          )}
          {table('Attendance register', 'workDay name presence', data.attendance)}
          {table('Payroll register', 'payMonth name amount entryId', data.payroll)}
        </>
      ) : tab === 'news' ? (
        <>
          <div className="studio-actions">
            {button('New campaign', () => open('campaign'))}
            <Status>{data.mode}</Status>
          </div>
          {table(
            'Campaigns',
            'subjectLine stateName scheduledFor',
            data.campaigns,
            (c) =>
              ['Draft', 'Scheduled'].includes(c.stateName) &&
              button('Edit campaign', () => open('campaign', c)),
          )}
          {table(
            'Subscriber consent',
            'email stateName',
            data.subscribers,
            (s) =>
              s.stateName !== 'Unsubscribed' &&
              button('Unsubscribe', () =>
                open('confirm', {
                  title: 'Unsubscribe this address?',
                  path: 'news/' + s.id + '/unsubscribe',
                }),
              ),
          )}
          {table(
            'Delivery log',
            'campaign email stateName',
            data.deliveries,
            (j) =>
              j.stateName === 'Failed' && button('Retry', () => act('news/' + j.id + '/retry', {})),
          )}
        </>
      ) : tab === 'reviews' ? (
        table('Moderation queue', 'name authorName stars commentText stateName', data, (r) =>
          ['Published', 'Hidden']
            .filter((s) => s !== r.stateName)
            .map((s) => (
              <Btn key={s} disabled={busy} onClick={() => act('reviews/' + r.id, { state: s })}>
                {s === 'Published' ? 'Publish' : 'Hide'}
              </Btn>
            )),
        )
      ) : tab === 'backups' ? (
        <>
          <form
            className="work-panel padded stack-form"
            onSubmit={(e) => {
              const f = fields(e);
              act('backups/plan', { ...f, backupAuto: f.mode === 'Automatic' });
            }}
          >
            <h2>Backup plan</h2>
            <div className="form-grid">
              <Field label="Backup mode">
                <select name="mode" defaultValue={data.policy.backupAuto ? 'Automatic' : 'Manual'}>
                  <option>Manual</option>
                  <option>Automatic</option>
                </select>
              </Field>
              <Input
                name="backupHours"
                label="Interval (hours)"
                defaultValue={data.policy.backupHours}
                type="number"
                min={1}
                max={720}
                required
              />
              <Input
                label="Successful archives to keep"
                name="backupKeep"
                defaultValue={data.policy.backupKeep}
                type="number"
                min={1}
                max={60}
                required
              />
            </div>
            <p className="subtext">
              Archives contain project sources and a consistent database snapshot. Keep the
              decryption key separately. Demo uses a local key; live backup{' '}
              {data.keyConfigured ? 'key is configured' : 'requires BACKUP_KEY'}.
            </p>
            <div className="studio-actions">
              <button disabled={busy} className="button dark small">
                Save backup plan
              </button>
              {button('Back up now', () => act('backups', {}))}
            </div>
          </form>
          {table(
            'Snapshot history',
            'createdAt triggerKind stateName byteCount detail',
            data.runs,
            (r) =>
              r.stateName === 'Ready' &&
              button('Download archive', async () => {
                try {
                  download(
                    await downloadArchive(routes.backup(r.id), token),
                    'zcommerce-' + r.id + '.fpop',
                  );
                } catch (e) {
                  E(e.message);
                }
              }),
          )}
        </>
      ) : null}
      {modal?.type === 'settle' &&
        dlg(
          'Record vendor payout',
          <form
            className="stack-form"
            onSubmit={(e) =>
              act('settle', { ...fields(e), vendorId: modal.value.id, requestKey: modal.value.key })
            }
          >
            <p>
              {modal.value.name} · Outstanding {money(modal.value.outstanding)}
            </p>
            <Input
              label="Paid from bank (BDT)"
              type="number"
              name="amount"
              min="0.01"
              step="0.01"
              max={modal.value.outstanding}
              required
              defaultValue={modal.value.outstanding}
            />
            <small>Posts a bank payment to vendor payables. Does not initiate a transfer.</small>
            <button className="button dark" disabled={busy}>
              Post payout
            </button>
          </form>,
        )}
      {modal?.type === 'journal' &&
        data &&
        dlg(
          'New journal entry',
          <Journal data={data} busy={busy} save={(b) => act('journal', b)} />,
        )}
      {modal?.type === 'period' &&
        dlg(
          'Close the books',
          <form className="stack-form" onSubmit={(e) => act('close-period', fields(e))}>
            <p>
              New entries cannot be posted on or before the closed date. This lock is permanent.
            </p>
            <Input label="Close through" type="date" name="through" required />
            <button disabled={busy} className="button dark">
              Confirm period close
            </button>
          </form>,
        )}
      {modal?.type === 'lines' &&
        dlg(
          modal.value.id,
          <>
            <p>{modal.value.memo}</p>
            <Table
              cols={['accountCode', 'name', 'party', 'debit', 'credit']}
              rows={modal.value.ls}
            />
            {modal.value.sourceRef.startsWith('manual:') &&
              button('Post reversing entry', () =>
                act('journal/' + modal.value.id + '/reverse', {}),
              )}
          </>,
        )}
      {modal?.type === 'template' &&
        dlg(
          'Custom invoice stationery',
          <form
            className="stack-form"
            onSubmit={(e) => {
              const f = fields(e);
              act('templates', {
                ...f,
                id: modal.value?.id || '',
                showAddress: !!f.showAddress,
                showWeights: !!f.showWeights,
                priceFirst: !!f.priceFirst,
              });
            }}
          >
            <div className="form-grid">
              <Input
                label="Template name"
                name="title"
                minLength={2}
                maxLength={60}
                required
                defaultValue={modal.value?.title}
              />
              <Field label="Base layout">
                <select name="layoutName" defaultValue={modal.value?.layoutName || 'Harvest'}>
                  {layouts.map((k) => (
                    <option key={k}>{k}</option>
                  ))}
                </select>
              </Field>
              <Input
                label="Document heading"
                name="heading"
                maxLength={90}
                defaultValue={modal.value?.heading}
              />
              <Input
                name="accent"
                label="Accent ink"
                type="color"
                defaultValue={modal.value?.accent || ws.settings.accent}
              />
              <Input
                name="footerNote"
                label="Standard footer"
                maxLength={300}
                defaultValue={modal.value?.footerNote || ws.settings.invoiceFooter}
              />
            </div>
            {[
              ['showAddress', 'Print billing address', true],
              ['showWeights', 'Print parcel and item weights', true],
              ['priceFirst', 'Place unit price before quantity', false],
            ].map(([k, l, fallback]) => (
              <label className="check-inline" key={k}>
                <input type="checkbox" name={k} defaultChecked={modal.value?.[k] ?? fallback} />
                {l}
              </label>
            ))}
            <p className="muted-mini">
              Select this design when issuing documents or set it as the store default in Site
              settings. Issued documents never change.
            </p>
            <button className="button dark" disabled={busy}>
              Save template
            </button>
          </form>,
        )}
      {modal?.type === 'document' &&
        dlg(
          'New trade document',
          <DocForm
            token={token}
            busy={busy}
            ws={ws}
            onSubmit={(b) => act('documents', b, (r) => open('sheet', r))}
          />,
        )}
      {modal?.type === 'sheet' &&
        dlg(
          'Document preview',
          <>
            <DocView doc={modal.value} />
            <div className="studio-actions">
              {(modal.value.stateName === 'Issued'
                ? ['Paid', 'Void']
                : modal.value.stateName === 'Open'
                  ? ['Convert', 'Void']
                  : []
              ).map((action) => (
                <Btn
                  key={action}
                  disabled={busy}
                  onClick={() =>
                    act('documents/' + modal.value.id, { action }, (r) => open('sheet', r))
                  }
                >
                  {action === 'Paid'
                    ? 'Record collection'
                    : action === 'Convert'
                      ? 'Accept & create invoice'
                      : 'Void document'}
                </Btn>
              ))}
            </div>
          </>,
        )}
      {modal?.type === 'person' &&
        dlg(
          modal.value ? 'Edit employee' : 'Add employee',
          <EmployeeForm
            credentials={ws.permissions.includes('access') && ws.permissions.includes('desk')}
            person={modal.value}
            save={(b) => act('team', b)}
            busy={busy}
          />,
        )}
      {['attendance', 'payroll'].includes(modal?.type) &&
        data &&
        dlg(
          modal.type === 'payroll' ? 'Record payroll' : 'Record attendance',
          <TimeForm
            people={data.people}
            pay={modal.type === 'payroll'}
            busy={busy}
            save={(b) => act(modal.type, b)}
          />,
        )}
      {modal?.type === 'campaign' &&
        dlg(
          'Campaign editor',
          <Campaign c={modal.value} busy={busy} save={(b) => act('news', b)} />,
        )}
      {modal?.type === 'confirm' &&
        dlg(
          modal.value.title,
          button('Confirm', () => act(modal.value.path, {})),
        )}
    </>
  );
}
