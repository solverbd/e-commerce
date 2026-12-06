import React, { useState, useEffect, useCallback, useRef } from 'react';
import {
  LayoutDashboard,
  Package,
  Users,
  Boxes,
  Store,
  Plug,
  Settings2,
  Activity,
  ArrowRight,
  ArrowUpRight,
  ArrowLeft,
  LogOut,
  RefreshCw,
  Plus,
  Search,
  Pencil,
  ShoppingBag,
  Wallet,
  Leaf,
  Truck,
  CreditCard,
  ChartNoAxesColumn,
  Contact,
  Check,
  MapPin,
  ShieldCheck,
  Clock,
  Database,
  Eye,
  SlidersHorizontal,
  Power,
  BriefcaseBusiness,
  TriangleAlert,
  TicketPercent,
} from 'lucide-react';
import { api, read, save, money, date, photo, pictures, categoriesOf } from './lib';
import { Kicker, Modal, Field, Blank, Status, ErrorNote } from './ui';
import Business, { studioFeatures } from './Business';
import Directory from './features/access/Directory';
import { units, massUnits } from './lib';
import { layouts } from './Trade';
import CustomerCoupons from './CustomerCoupons';
import { onSessionExpired } from './api/client.js';
import { signIn, signOut } from './services/auth.js';
import { archiveProduct, productDetails, saveProduct } from './services/products.js';
import { useInventoryPage } from './features/inventory/useInventoryPage.js';
import { useChoices, ChoicePages } from './features/inventory/ChoicePages';
import './workspace.css';
const menus = [
  ['overview', 'Overview', LayoutDashboard],
  ['orders', 'Orders', Package],
  ['customers', 'Customers', Users],
  ['inventory', 'Inventory', Boxes],
  ['vendors', 'Vendor shops', Store],
  ['business', 'Business studio', BriefcaseBusiness],
  ['access', 'User permissions', Users],
  ['integrations', 'Integrations', Plug],
  ['settings', 'Site settings', Settings2],
  ['health', 'Store health', Activity],
];
import SalesPulse from './features/dashboard/SalesPulse';
import DeliveryActivity from './features/dashboard/DeliveryActivity';
const courierName = (c) =>
  ({ steadfast: 'Steadfast', redx: 'RedX', pathao: 'Pathao Courier' })[c] || c;
const normalize = (s) => String(s ?? '').toLowerCase();
export default function Workspace({ store, vendorOnly, refreshStore, notify }) {
  const key = vendorOnly ? 'vendor-session' : 'staff-session';
  const [auth, setAuth] = useState(() => read(key, null, true)),
    [ws, setWs] = useState(null),
    [error, setError] = useState(''),
    [busy, setBusy] = useState(false),
    [requestedTab, setTab] = useState('overview'),
    [studioStart, studioTab] = useState('books'),
    [dialog, setDialog] = useState(null),
    [term, setTerm] = useState(''),
    [filter, setFilter] = useState('All');
  const [page, setPage] = useState(0),
    [appliedTerm, setAppliedTerm] = useState('');
  const requestVersion = useRef(0),
    dialogVersion = useRef(0);
  const [revision, setRevision] = useState(0);
  const can = (key) => ws?.permissions.includes(key);
  const menu = menus.filter(([key]) => (key === 'business' ? studioFeatures.some(can) : can(key)));
  const tab = menu.some(([key]) => key === requestedTab) ? requestedTab : menu[0]?.[0];
  const inventoryPage = useInventoryPage(
    tab === 'inventory' ? auth?.token : null,
    page,
    appliedTerm,
    filter,
    revision,
  );
  useEffect(() => {
    const t = setTimeout(() => setAppliedTerm(term.trim()), 180);
    return () => clearTimeout(t);
  }, [term]);
  const listQuery = ['orders', 'customers', 'vendors'].includes(tab)
    ? '?' + new URLSearchParams({ view: tab, page: String(page), q: appliedTerm, status: filter })
    : '';
  const logout = useCallback(() => {
    requestVersion.current++;
    dialogVersion.current++;
    save(key, null, true);
    setAuth(null);
    setWs(null);
    setDialog(null);
    setTab('overview');
    setTerm('');
    setAppliedTerm('');
    setFilter('All');
    setPage(0);
  }, [key]);
  useEffect(
    () =>
      onSessionExpired(auth?.token, () => {
        logout();
        setError('Your session has ended. Please sign in again.');
      }),
    [auth, logout],
  );
  const load = useCallback(async () => {
    if (!auth) return;
    const version = ++requestVersion.current;
    try {
      const w = await api('/staff/workspace' + listQuery, undefined, auth.token);
      if (version !== requestVersion.current) return;
      if (vendorOnly !== (w.role === 'Vendor')) {
        logout();
        setError('Please use the portal for this account.');
        return;
      }
      setWs({ orders: [], products: [], vendors: [], ...w, refreshedAt: Date.now() });
      setError('');
      return w;
    } catch (e) {
      if (version === requestVersion.current) setError(e.message);
    }
  }, [auth, listQuery, logout, vendorOnly]);
  useEffect(() => {
    load();
  }, [load]);
  useEffect(() => {
    if (!auth || tab !== 'overview' || dialog || busy) return;
    let active = true,
      timer;
    const abort = new AbortController();
    const repeat = async () => {
      if (!document.hidden && active) {
        const version = ++requestVersion.current;
        try {
          const pulse = await api(
            '/staff/workspace?view=pulse',
            undefined,
            auth.token,
            abort.signal,
          );
          if (active && version === requestVersion.current) {
            setWs((w) => ({ ...w, ...pulse, refreshedAt: Date.now() }));
            setError('');
          }
        } catch (e) {
          if (active && version === requestVersion.current) setError(e.message);
        }
      }
      if (active) timer = setTimeout(repeat, 15000);
    };
    timer = setTimeout(repeat, 15000);
    return () => {
      active = false;
      abort.abort();
      clearTimeout(timer);
    };
  }, [auth, tab, dialog, busy]);
  const choose = (t) => {
    dialogVersion.current++;
    setTab(t);
    setPage(0);
    setAppliedTerm('');
    setTerm('');
    setFilter('All');
    setDialog(null);
    setError('');
  };
  function mutate(endpoint, body, message, close = true) {
    return perform(() => api('/staff' + endpoint, body, auth.token), message, close);
  }
  async function perform(action, message, close = true) {
    if (busy) return false;
    setBusy(true);
    setError('');
    try {
      await action();
      setRevision((n) => n + 1);
      await load();
      await refreshStore();
      if (close) setDialog(null);
      if (message) notify(message);
      return true;
    } catch (e) {
      if (e.status !== 401) setError(e.message);
      return false;
    } finally {
      setBusy(false);
    }
  }
  async function open(d) {
    const version = ++dialogVersion.current;
    setError('');
    if (d.type === 'product' && d.p) {
      try {
        const p = await productDetails(d.p.id, auth.token);
        if (version === dialogVersion.current) setDialog({ ...d, p });
      } catch (e) {
        if (version === dialogVersion.current) setError(e.message);
      }
    } else setDialog(d);
  }
  if (!auth)
    return (
      <SignIn
        vendorOnly={vendorOnly}
        store={store}
        error={error}
        login={(a) => {
          save(key, a, true);
          setAuth(a);
          setError('');
        }}
      />
    );
  if (!ws)
    return (
      <div className="page">
        <Blank
          icon={LayoutDashboard}
          title={error ? 'Workspace unavailable' : 'Opening your workspace…'}
          label="Try again"
          action={error ? load : undefined}
        >
          {error}
        </Blank>
      </div>
    );
  const admin = ws.role !== 'Vendor',
    shop = ws.vendors.find((v) => v.id === ws.vendorId);
  const activeOrder = ws.orders.find((o) => o.id === dialog?.id);
  let shownOrders = ws.orders.filter(
    (o) =>
      (filter === 'All' || o.status === filter) &&
      normalize(o.id + ' ' + o.customerName + ' ' + o.phone).includes(normalize(term)),
  );
  const head = (title, copy, button) => (
    <div className="workspace-title">
      <div>
        <Kicker>{admin ? 'STORE MANAGEMENT' : 'VENDOR WORKSPACE'}</Kicker>
        <h1>
          {title}
          <em>.</em>
        </h1>
        <p>{copy}</p>
      </div>
      {button}
    </div>
  );
  const tool = (placeholder, select) => (
    <div className="table-tools">
      <div className="table-search">
        <Search size={16} />
        <input
          aria-label={placeholder}
          placeholder={placeholder}
          value={term}
          maxLength={120}
          onChange={(e) => {
            setTerm(e.target.value);
            setPage(0);
          }}
        />
      </div>
      {select && (
        <select
          aria-label="Filter records"
          className="simple-select"
          value={filter}
          onChange={(e) => {
            setFilter(e.target.value);
            setPage(0);
          }}
        >
          {select.map((v) => (
            <option key={v}>{v}</option>
          ))}
        </select>
      )}
    </div>
  );
  const orderList = (list, empty = 'No orders yet') =>
    list.length ? (
      <div className="scroll-table">
        <table>
          <thead>
            <tr>
              <th>Order</th>
              <th>Customer</th>
              <th>Total</th>
              <th>Status</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {list.map((o) => (
              <tr key={o.id}>
                <td>
                  <b>{o.id}</b>
                  <small>{date(o.createdAt)}</small>
                </td>
                <td>{o.customerName}</td>
                <td>{money(o.total)}</td>
                <td>
                  <Status>{o.status}</Status>
                </td>
                <td>
                  <button
                    className="row-action"
                    onClick={() => open({ type: 'order', id: o.id })}
                    aria-label={'Manage ' + o.id}
                  >
                    <ArrowUpRight size={16} />
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    ) : (
      <Blank icon={Package} title={empty}>
        {ws.orders.length
          ? 'Try another search or status.'
          : 'New orders appear here as soon as a customer checks out.'}
      </Blank>
    );
  return (
    <div className="workspace">
      <aside className="workspace-nav">
        <div className="workspace-identity">
          <span>
            <Store size={20} />
          </span>
          <div>
            <b>{shop?.name || 'Market studio'}</b>
            <small>{ws.demo ? 'Demo workspace' : ws.role + ' workspace'}</small>
          </div>
        </div>
        <div className="workspace-tabs">
          {menu.map(([id, label, I]) => (
            <button key={id} className={tab === id ? 'on' : ''} onClick={() => choose(id)}>
              <I size={16} />
              {!admin && id === 'business' && can('poster')
                ? 'Poster designer'
                : !admin && id === 'vendors'
                  ? 'My shop'
                  : label}
            </button>
          ))}
        </div>
        <button
          className="log-out"
          onClick={async () => {
            const warning = await signOut(auth.token);
            logout();
            setError(warning);
          }}
        >
          <LogOut size={15} />
          Sign out
        </button>
      </aside>
      <section className="workspace-main">
        <ErrorNote message={!dialog && error} />
        {!tab && (
          <Blank title="No features assigned">
            Ask your administrator for access to a workspace feature.
          </Blank>
        )}
        {tab === 'access' && <Directory token={auth.token} role={ws.role} />}
        {tab === 'business' && (
          <Business
            ws={ws}
            token={auth.token}
            refresh={() => Promise.all([refreshStore(), load()])}
            notify={notify}
            initial={admin ? studioStart : 'poster'}
          />
        )}
        {tab === 'overview' && (
          <>
            {head(
              'Market overview',
              admin ? 'A fresh look at your marketplace.' : `Sales and stock for ${shop?.name}.`,
              <button className="button light small" onClick={load}>
                <RefreshCw size={14} />
                Refresh
              </button>,
            )}
            <SalesPulse days={ws.salesPulse} updated={ws.refreshedAt} />
            <div className="stat-grid">
              {[
                [ShoppingBag, 'Orders', ws.stats.orders, 'All-time orders'],
                [Wallet, 'Order value', money(ws.stats.orderValue), 'Excludes voids & unpaid'],
                [Boxes, 'Listed products', ws.stats.listed, 'Across your catalog'],
                [
                  Store,
                  admin ? 'Active shops' : 'Available units',
                  admin ? ws.stats.shops : ws.stats.units,
                  admin ? 'Open for business' : 'Current inventory',
                ],
              ].map(([I, label, value, note], i) => (
                <div className={'stat-card tone-' + i} key={label}>
                  <I size={19} />
                  <small>{label}</small>
                  <strong>{value}</strong>
                  <span>{note}</span>
                </div>
              ))}
            </div>
            {can('orders') && (
              <div className="work-panel">
                <div className="work-panel-head">
                  <h2>Recent orders</h2>
                  <button className="text-link" onClick={() => choose('orders')}>
                    View orders
                    <ArrowRight size={14} />
                  </button>
                </div>
                {orderList(ws.orders.slice(0, 5))}
              </div>
            )}
            {can('inventory') && (
              <div className="work-panel">
                <div className="work-panel-head">
                  <h2>Stock warnings</h2>
                  <button className="text-link" onClick={() => choose('inventory')}>
                    Manage inventory
                    <ArrowRight size={14} />
                  </button>
                </div>
                <div className="stock-watch">
                  {!ws.stockWarnings?.length && (
                    <p className="empty-row">
                      All stock levels are above their warning thresholds.
                    </p>
                  )}
                  {(ws.stockWarnings || []).map((p) => (
                    <button key={p.id} onClick={() => open({ type: 'product', p })}>
                      <span className="mini-photo" style={{ background: p.color }}>
                        <img src={photo(p.photo)} alt="" />
                      </span>
                      <span>
                        <b>{p.name}</b>
                        <small>
                          {p.stock} left · Warning at {p.warnAt}
                        </small>
                      </span>
                      <Pencil size={14} />
                    </button>
                  ))}
                </div>
              </div>
            )}
          </>
        )}
        {tab === 'orders' && (
          <>
            {head('Order desk', 'Confirm, pack and follow each customer’s delivery.')}
            <div className="work-panel">
              {tool('Search order, name or phone…', [
                'All',
                'Awaiting payment',
                'Placed',
                'Confirmed',
                'Packed',
                'Dispatched',
                'Delivered',
                'Cancelled',
              ])}
              {orderList(shownOrders, 'No matching orders')}
              <Pager total={ws.ordersTotal} page={page} setPage={setPage} />
            </div>
          </>
        )}
        {tab === 'customers' && (
          <>
            {head(
              'Customers',
              'Find a customer, issue a private coupon, or review their order history.',
            )}
            <div className="work-panel">
              {tool('Search name, mobile or area…')}
              {ws.customers.filter((c) =>
                normalize(c.name + ' ' + c.phone + ' ' + c.area).includes(normalize(term)),
              ).length ? (
                <div className="scroll-table">
                  <table>
                    <thead>
                      <tr>
                        <th>Customer</th>
                        <th>Delivery area</th>
                        <th>Orders</th>
                        <th>Order value</th>
                        <th />
                      </tr>
                    </thead>
                    <tbody>
                      {ws.customers
                        .filter((c) =>
                          normalize(c.name + ' ' + c.phone + ' ' + c.area).includes(
                            normalize(term),
                          ),
                        )
                        .map((c) => (
                          <tr key={c.phone}>
                            <td>
                              <b>{c.name}</b>
                              <small>{c.phone}</small>
                            </td>
                            <td>{c.area}</td>
                            <td>{c.orderCount}</td>
                            <td>{money(c.spent)}</td>
                            <td>
                              <button
                                className="row-action"
                                title="Customer coupons"
                                aria-label={'Coupons for ' + c.name}
                                onClick={() => open({ type: 'coupons', c })}
                              >
                                <TicketPercent size={15} />
                              </button>
                              <button
                                className="row-action"
                                aria-label={'Edit ' + c.name}
                                onClick={() => open({ type: 'customer', c })}
                              >
                                <Pencil size={14} />
                              </button>
                            </td>
                          </tr>
                        ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <Blank icon={Users} title={term ? 'No matching customers' : 'Your customer book'}>
                  Customer profiles are created when an order is placed.
                </Blank>
              )}
              <Pager total={ws.customersTotal} page={page} setPage={setPage} />
            </div>
          </>
        )}
        {tab === 'inventory' && (
          <>
            {head(
              'Product inventory',
              'Manage product listings, prices and available stock.',
              <button className="button dark small" onClick={() => open({ type: 'product' })}>
                <Plus size={15} />
                Add product
              </button>,
            )}
            <div className="work-panel">
              {tool('Search products or shops…', ['All', 'Listed', 'Hidden', 'Low stock'])}
              <div className="scroll-table">
                <table>
                  <thead>
                    <tr>
                      <th>Product</th>
                      {admin && <th>Vendor</th>}
                      <th>Price</th>
                      <th>Stock</th>
                      <th>Listing</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {(inventoryPage.items || []).map((p) => (
                      <tr key={p.id}>
                        <td>
                          <div className="table-product">
                            <span className="mini-photo" style={{ background: p.color }}>
                              <img src={photo(p.photo)} alt="" />
                            </span>
                            <span>
                              <b>{p.name}</b>
                              <small>{p.category}</small>
                            </span>
                          </div>
                        </td>
                        {admin && <td>{p.vendorName}</td>}
                        <td>
                          {money(p.price)}
                          <small>/ {p.unit}</small>
                        </td>
                        <td>
                          <b>{p.stock}</b>
                          {p.stock <= p.warnAt && (
                            <small className="low-stock">
                              <TriangleAlert size={12} /> Low stock
                            </small>
                          )}
                        </td>
                        <td>
                          <Status>{p.listed ? 'Active' : 'Archived'}</Status>
                        </td>
                        <td>
                          <button
                            className="row-action"
                            aria-label={'Edit ' + p.name}
                            onClick={() => open({ type: 'product', p })}
                          >
                            <Pencil size={14} />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <ErrorNote message={inventoryPage.error} />
              {inventoryPage.loading ? (
                <p className="empty-row" role="status">
                  Loading inventory…
                </p>
              ) : (
                inventoryPage.items?.length === 0 && (
                  <p className="empty-row">No matching products.</p>
                )
              )}
              <Pager total={inventoryPage.total || 0} page={page} setPage={setPage} />
            </div>
          </>
        )}
        {tab === 'vendors' && (
          <>
            {head(
              admin ? 'Vendor shops' : 'My shop',
              admin
                ? 'Manage the independent shops in your marketplace.'
                : 'Keep your shop story and location up to date.',
              admin && can('access') && (
                <button className="button dark small" onClick={() => open({ type: 'vendor' })}>
                  <Plus size={15} />
                  Add shop
                </button>
              ),
            )}
            <div className="shop-list">
              {tool('Search shops…')}
              {ws.vendors.length === 0 && <p className="empty-row">No matching shops.</p>}
              {ws.vendors.map((v) => (
                <div className="work-panel shop-row" key={v.id}>
                  <span className="shop-mark" style={{ background: v.color }}>
                    <Store size={24} />
                  </span>
                  <div>
                    <div className="row-title">
                      <h2>{v.name}</h2>
                      <Status>{v.active ? 'Active' : 'Paused'}</Status>
                    </div>
                    <small>
                      <MapPin size={12} />
                      {v.location}
                    </small>
                    <p>{v.bio}</p>
                  </div>
                  <button
                    className="row-action"
                    aria-label={'Edit ' + v.name}
                    onClick={() => open({ type: 'vendor', v })}
                  >
                    <Pencil size={15} />
                  </button>
                </div>
              ))}
            </div>
            <Pager page={page} total={ws.vendorsTotal} setPage={setPage} />
          </>
        )}
        {tab === 'integrations' && (
          <>
            {head('Integrations', 'Manage payments, couriers and connected services.')}
            <DeliveryActivity
              activity={ws.deliveryActivity}
              busy={busy}
              retry={(id) =>
                mutate(`/events/deliveries/${id}/retry`, {}, 'Notification queued', false)
              }
            />
            <div className="connection-note">
              <ShieldCheck size={19} />
              <span>
                <b>Demo by default.</b> Live connections require server-side credentials and
                explicit activation.
              </span>
            </div>
            <div className="integrations-grid">
              {ws.integrations.map((c) => {
                const I = {
                  Shipping: Truck,
                  Payment: CreditCard,
                  Analytics: ChartNoAxesColumn,
                  CRM: Contact,
                }[c.kind];
                return (
                  <div key={c.code} className="work-panel integration-card">
                    <div className="integration-top">
                      <span className={'provider-icon type-' + c.kind.toLowerCase()}>
                        <I size={20} />
                      </span>
                      <Status>{c.enabled ? (c.liveMode ? 'Live' : 'Demo') : 'Disabled'}</Status>
                    </div>
                    <small>{c.kind.toUpperCase()}</small>
                    <h2>{c.name}</h2>
                    <button
                      className="button light small"
                      onClick={() => open({ type: 'integration', code: c.code })}
                    >
                      Configure
                      <SlidersHorizontal size={14} />
                    </button>
                  </div>
                );
              })}
            </div>
            <div className="work-panel">
              <div className="work-panel-head">
                <h2>Integration activity</h2>
                <button
                  className="row-action"
                  onClick={load}
                  aria-label="Refresh integration activity"
                >
                  <RefreshCw size={15} />
                </button>
              </div>
              {ws.events.length ? (
                <div className="scroll-table">
                  <table>
                    <thead>
                      <tr>
                        <th>Event</th>
                        <th>Service</th>
                        <th>Order</th>
                        <th>Status</th>
                        <th />
                      </tr>
                    </thead>
                    <tbody>
                      {ws.events.slice(0, 12).map((e) => (
                        <tr key={e.id}>
                          <td>
                            <b>{e.eventName}</b>
                            <small>{date(e.createdAt)}</small>
                          </td>
                          <td>{e.provider}</td>
                          <td>{e.orderId}</td>
                          <td>
                            <Status>{e.status}</Status>
                          </td>
                          <td>
                            {e.status === 'Failed' && (
                              <button
                                className="text-link"
                                disabled={busy}
                                onClick={() =>
                                  mutate(`/events/${e.id}/retry`, {}, 'Event queued for retry')
                                }
                              >
                                Retry
                              </button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <Blank icon={Plug} title="No integration events yet">
                  Order and payment events will appear here.
                </Blank>
              )}
            </div>
          </>
        )}
        {tab === 'settings' && (
          <>
            {head('Site settings', 'Make this market your own and set delivery rules.')}
            <SettingsForm
              initial={ws.settings}
              vendors={ws.vendors}
              token={auth.token}
              templates={ws.templates}
              backup={
                can('backups') &&
                (() => {
                  studioTab('backups');
                  choose('business');
                })
              }
              busy={busy}
              onSave={(b) => mutate('/settings', b, 'Site settings saved')}
            />
          </>
        )}
        {tab === 'health' && (
          <>
            {head(
              'Store health',
              'Live service checks and maintenance controls.',
              <button className="button light small" onClick={load}>
                <RefreshCw size={14} />
                Run checks
              </button>,
            )}
            <div className="stat-grid health-stats">
              {[
                [Database, 'Database response', ws.health.databaseMs + ' ms', ws.health.database],
                [
                  Clock,
                  'Server uptime',
                  Math.floor(ws.health.uptimeSeconds / 60) + ' min',
                  'Spring Boot application',
                ],
                [Eye, 'Storefront visits', ws.health.todayViews, 'Browser sessions today'],
              ].map(([I, t, v, s]) => (
                <div className="stat-card" key={t}>
                  <I size={20} />
                  <small>{t}</small>
                  <strong>{v}</strong>
                  <span>{s}</span>
                </div>
              ))}
            </div>
            <div className="work-panel padded">
              <div className="row-title">
                <h2>Storefront availability</h2>
                <Status>{ws.settings.maintenance ? 'Paused' : 'Active'}</Status>
              </div>
              <p className="subtext">
                {ws.settings.maintenance
                  ? 'Checkout is temporarily paused. Customers can still browse and track existing orders.'
                  : 'Customers can browse products, check out and track their orders.'}
              </p>
              {can('settings') && (
                <button
                  className="button light small"
                  disabled={busy}
                  onClick={() => open({ type: 'maintenance' })}
                >
                  <Power size={14} />
                  {ws.settings.maintenance ? 'Reopen checkout' : 'Schedule maintenance now'}
                </button>
              )}
            </div>
            <div className="work-panel padded">
              <h2>Last health check</h2>
              <p className="subtext">
                {date(ws.health.checkedAt)} · Database query successful. Catalog images use
                optimized WebP files and off-screen images load on demand.
              </p>
            </div>
          </>
        )}
      </section>
      {dialog?.type === 'product' && (
        <ProductForm
          p={dialog.p}
          token={auth.token}
          ws={ws}
          busy={busy}
          error={error}
          close={() => setDialog(null)}
          submit={(b) => perform(() => saveProduct(b, auth.token), 'Product listing saved')}
          archive={() =>
            perform(() => archiveProduct(dialog.p.id, auth.token), 'Product listing archived')
          }
        />
      )}
      {dialog?.type === 'vendor' && (
        <VendorForm
          v={dialog.v}
          admin={admin}
          credentials={!admin || can('access')}
          busy={busy}
          error={error}
          close={() => setDialog(null)}
          submit={(b) => mutate('/vendors', b, 'Shop profile saved')}
        />
      )}
      {dialog?.type === 'order' && activeOrder && (
        <OrderEditor
          o={activeOrder}
          ws={ws}
          admin={admin}
          busy={busy}
          error={error}
          close={() => setDialog(null)}
          mutate={(e, b, msg) => mutate(e, b, msg, false)}
        />
      )}
      {dialog?.type === 'coupons' && admin && (
        <CustomerCoupons
          key={dialog.c.phone}
          customer={dialog.c}
          token={auth.token}
          close={() => setDialog(null)}
          notify={notify}
        />
      )}
      {dialog?.type === 'customer' && (
        <CustomerForm
          c={dialog.c}
          areas={store.areas}
          orders={ws.orders.filter((o) => o.phone === dialog.c.phone)}
          allOrders={
            can('orders') &&
            (() => {
              const phone = dialog.c.phone;
              choose('orders');
              setTerm(phone);
              setAppliedTerm(phone);
            })
          }
          busy={busy}
          error={error}
          submit={(b) => mutate('/customers', b, 'Customer profile updated')}
          close={() => setDialog(null)}
        />
      )}
      {dialog?.type === 'integration' && (
        <IntegrationForm
          c={ws.integrations.find((c) => c.code === dialog.code)}
          busy={busy}
          error={error}
          close={() => setDialog(null)}
          check={() =>
            mutate(`/integrations/${dialog.code}/check`, {}, 'Configuration checked', false)
          }
          submit={(b) => mutate(`/integrations/${dialog.code}`, b, 'Connection settings saved')}
        />
      )}
      {dialog?.type === 'maintenance' && (
        <Modal
          title={ws.settings.maintenance ? 'Reopen checkout?' : 'Pause checkout?'}
          kicker="STORE AVAILABILITY"
          onClose={() => setDialog(null)}
        >
          <p className="subtext">
            {ws.settings.maintenance
              ? 'Customers will be able to place orders again.'
              : 'Browsing and tracking will stay available. New orders and automatic dispatch will pause until you reopen checkout.'}
          </p>
          <ErrorNote message={error} />
          <button
            className="button dark block spaced"
            disabled={busy}
            onClick={() =>
              mutate(
                '/settings',
                { ...ws.settings, maintenance: !ws.settings.maintenance },
                'Store availability updated',
              )
            }
          >
            Confirm change
            <Check size={15} />
          </button>
        </Modal>
      )}
    </div>
  );
}
function SignIn({ vendorOnly, store, login, error: globalError }) {
  const [shops, shopsSet] = useState(store.vendors);
  useEffect(() => {
    if (vendorOnly)
      api('/vendor-directory')
        .then(shopsSet)
        .catch(() => {});
  }, [vendorOnly]);
  const [username, setUsername] = useState('manager');
  const [pw, setPw] = useState(''),
    [vendor, setVendor] = useState(store.vendors[0]?.id || ''),
    [error, setError] = useState(''),
    [busy, setBusy] = useState(false);
  async function go(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      login(await signIn(vendorOnly ? vendor : username, pw, vendorOnly));
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="signin-page">
      <div className="signin-art">
        <img src={photo(store.products[0]?.photo)} alt="Market selection" />
        <span>
          <Store size={15} />
          MARKET STUDIO
        </span>
      </div>
      <div className="signin-form">
        <Kicker>{vendorOnly ? 'SHOP OWNER PORTAL' : 'ADMIN & STAFF PORTAL'}</Kicker>
        <h1>{vendorOnly ? 'Your shop desk.' : 'The market studio.'}</h1>
        <p>
          {vendorOnly
            ? 'Manage your shop profile, inventory and incoming orders.'
            : 'Your workspace for orders, shops, inventory and store operations.'}
        </p>
        <form className="stack-form" onSubmit={go}>
          {vendorOnly && (
            <Field label="Choose your shop">
              <select value={vendor} onChange={(e) => setVendor(e.target.value)}>
                {shops.map((v) => (
                  <option key={v.id} value={v.id}>
                    {v.name}
                  </option>
                ))}
              </select>
            </Field>
          )}
          {!vendorOnly && (
            <Field label="Username">
              <input
                autoComplete="username"
                value={username}
                required
                maxLength={120}
                onChange={(e) => setUsername(e.target.value)}
              />
            </Field>
          )}
          <Field label="Workspace password">
            <input
              type="password"
              required
              value={pw}
              autoComplete="current-password"
              onChange={(e) => setPw(e.target.value)}
            />
          </Field>
          <ErrorNote message={error || globalError} />
          <button className="button dark" disabled={busy || (vendorOnly && !vendor)}>
            {busy ? 'Opening…' : 'Sign in'}
            <ArrowRight size={16} />
          </button>
        </form>
        {store.settings.vendorMode === 'Multi' && (
          <p className="portal-alternate">
            <a className="text-link" href={vendorOnly ? '#manage' : '#vendor-portal'}>
              {vendorOnly
                ? 'Admin or store staff? Use staff sign in'
                : 'Shop owner? Use the vendor portal'}{' '}
              <ArrowRight size={14} />
            </a>
          </p>
        )}
      </div>
    </div>
  );
}
function ProductForm({ p, ws, token, busy, error, close, submit, archive }) {
  const choices = useChoices('/staff/shop-options', token, ws.vendors);
  const [confirmArchive, setConfirmArchive] = useState(false);
  const [f, set] = useState(
    p
      ? { ...p, previousStock: p.stock }
      : {
          name: '',
          vendorId: ws.vendorId || ws.vendors[0]?.id,
          category: 'General',
          photo: 'product',
          price: 180,
          stock: 10,
          weightGrams: 1000,
          unit: 'piece',
          warnAt: 20,
          unitCost: 0,
          featured: false,
          badge: '',
          description: '',
          listed: true,
        },
  );
  const ch = (e) => set({ ...f, [e.target.name]: e.target.value });
  return (
    <Modal
      title={p ? 'Edit product' : 'Add a product'}
      kicker="PRODUCT INVENTORY"
      onClose={busy ? undefined : close}
    >
      <form
        className="editor"
        onSubmit={(e) => {
          e.preventDefault();
          submit(f);
        }}
      >
        <div className="form-grid">
          <Field label="Product name" full>
            <input name="name" value={f.name} onChange={ch} required minLength={2} maxLength={90} />
          </Field>
          <Field label="Vendor shop">
            <select name="vendorId" value={f.vendorId} onChange={ch} required>
              {p && !choices.rows.some((v) => v.id === p.vendorId) && (
                <option value={p.vendorId}>{p.vendorName}</option>
              )}
              {choices.rows.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.name}
                </option>
              ))}
            </select>
          </Field>
          <ChoicePages label="shops" choices={choices} />
          <Field label="Category">
            <input
              name="category"
              list="category-suggestions"
              required
              maxLength={24}
              value={f.category}
              onChange={ch}
            />
            <datalist id="category-suggestions">
              {categoriesOf(ws.products).map((c) => (
                <option key={c} value={c} />
              ))}
            </datalist>
          </Field>
          <Field label="Price (BDT)">
            <input
              type="number"
              name="price"
              required
              min="1"
              max="100000"
              value={f.price}
              onChange={ch}
            />
          </Field>
          <Field label="Sell by">
            <select name="unit" value={f.unit} onChange={ch}>
              {units.map((u) => (
                <option key={u}>{u}</option>
              ))}
            </select>
          </Field>
          <Field label="Stock quantity">
            <input
              name="stock"
              type="number"
              required
              min="0"
              max="1000000"
              value={f.stock}
              onChange={ch}
            />
          </Field>
          <Field label="Card badge">
            <select name="badge" value={f.badge} onChange={ch}>
              {['', 'Bestseller', 'In season', 'Farm pick', 'New'].map((v) => (
                <option key={v} value={v}>
                  {v || 'No badge'}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Shipping weight (grams per selling unit)" full>
            <input
              name="weightGrams"
              type="number"
              min="1"
              max="100000"
              required
              value={massUnits[f.unit] || f.weightGrams}
              disabled={!!massUnits[f.unit]}
              onChange={ch}
            />
          </Field>
          <Field label="Stock warning threshold">
            <input
              type="number"
              name="warnAt"
              min="0"
              max="1000000"
              required
              value={f.warnAt}
              onChange={ch}
            />
          </Field>
          <Field label="Unit cost (BDT)">
            <input
              type="number"
              name="unitCost"
              min="0"
              max="9999999999"
              step="0.01"
              required
              value={f.unitCost}
              onChange={ch}
            />
          </Field>
          {ws.role !== 'Vendor' && (
            <label className="check-inline">
              <input
                type="checkbox"
                checked={!!f.featured}
                onChange={(e) => set({ ...f, featured: e.target.checked })}
              />{' '}
              Featured market pick
            </label>
          )}
          <Field label="Description" full>
            <textarea
              name="description"
              rows="3"
              minLength={5}
              maxLength={700}
              required
              value={f.description}
              onChange={ch}
            />
          </Field>
          <div className="field full">
            <span>Product photograph</span>
            <div className="photo-picker">
              {pictures.map((i) => (
                <button
                  type="button"
                  key={i}
                  className={f.photo === i ? 'on' : ''}
                  aria-label={'Use ' + i + ' photograph'}
                  aria-pressed={f.photo === i}
                  onClick={() => set({ ...f, photo: i })}
                >
                  <img src={photo(i)} alt="" />
                </button>
              ))}
            </div>
          </div>
        </div>
        <label className="switch-check">
          <input
            type="checkbox"
            checked={!!f.listed}
            onChange={(e) => set({ ...f, listed: e.target.checked })}
          />
          <span>
            <b>Listed in the market</b>
            <small>Turn off to hide the product without deleting its order history.</small>
          </span>
        </label>
        {p?.listed && (
          <div className="studio-actions">
            {confirmArchive && (
              <span>Hide this product from shoppers? Existing orders are kept.</span>
            )}
            <button
              type="button"
              className="button light small"
              disabled={busy}
              onClick={() => (confirmArchive ? archive() : setConfirmArchive(true))}
            >
              {confirmArchive ? 'Confirm archive' : 'Archive listing'}
            </button>
            {confirmArchive && (
              <button type="button" className="text-link" onClick={() => setConfirmArchive(false)}>
                Keep listing
              </button>
            )}
          </div>
        )}
        <ErrorNote message={error} />
        <button className="button dark block" disabled={busy}>
          {busy ? 'Saving…' : 'Save product'}
          <Check size={15} />
        </button>
      </form>
    </Modal>
  );
}
function VendorForm({ v, admin, credentials, busy, error, close, submit }) {
  const [f, set] = useState({
    ...v,
    name: v?.name || '',
    location: v?.location || '',
    bio: v?.bio || '',
    active: v?.active ?? true,
    password: '',
  });
  const ch = (e) => set({ ...f, [e.target.name]: e.target.value });
  return (
    <Modal
      title={v ? 'Edit shop profile' : 'Create a vendor shop'}
      kicker="VENDOR MANAGEMENT"
      onClose={busy ? undefined : close}
    >
      <form
        className="stack-form"
        onSubmit={(e) => {
          e.preventDefault();
          submit(f);
        }}
      >
        <Field label="Shop name">
          <input required minLength={2} maxLength={90} name="name" value={f.name} onChange={ch} />
        </Field>
        <Field label="Location">
          <input
            required
            minLength={2}
            maxLength={100}
            name="location"
            value={f.location}
            onChange={ch}
          />
        </Field>
        <Field label="Shop story">
          <textarea
            required
            rows="3"
            minLength={8}
            maxLength={600}
            name="bio"
            value={f.bio}
            onChange={ch}
          />
        </Field>
        {credentials && (
          <Field label="Set vendor sign-in password (optional)">
            <input
              type="password"
              name="password"
              value={f.password}
              minLength={10}
              maxLength={180}
              onChange={ch}
              autoComplete="new-password"
              placeholder="Leave blank to keep current password"
            />
          </Field>
        )}
        {admin && credentials && (
          <label className="switch-check">
            <input
              type="checkbox"
              checked={!!f.active}
              onChange={(e) => set({ ...f, active: e.target.checked })}
            />
            <span>
              <b>Open for business</b>
              <small>Paused shops and their products are hidden from the marketplace.</small>
            </span>
          </label>
        )}
        <ErrorNote message={error} />
        <button className="button dark" disabled={busy}>
          {busy ? 'Saving…' : 'Save shop'}
          <Check size={15} />
        </button>
      </form>
    </Modal>
  );
}
function CustomerForm({ c, areas, orders, allOrders, busy, error, submit, close }) {
  const [f, set] = useState({ ...c });
  const ch = (e) => set({ ...f, [e.target.name]: e.target.value });
  return (
    <Modal title="Customer profile" kicker={c.phone} onClose={busy ? undefined : close}>
      <form
        className="stack-form"
        onSubmit={(e) => {
          e.preventDefault();
          submit(f);
        }}
      >
        <Field label="Customer name">
          <input name="name" value={f.name} minLength={2} maxLength={90} required onChange={ch} />
        </Field>
        <Field label="Delivery area">
          <select name="area" value={f.area} onChange={ch}>
            {areas.map((a) => (
              <option key={a}>{a}</option>
            ))}
          </select>
        </Field>
        <Field label="Default address">
          <textarea
            name="address"
            value={f.address}
            required
            minLength={8}
            maxLength={400}
            onChange={ch}
          />
        </Field>
        <p className="muted-mini">
          Profile changes do not alter completed orders or existing delivery addresses.
        </p>
        <ErrorNote message={error} />
        <button className="button dark" disabled={busy}>
          Save profile
          <Check size={15} />
        </button>
      </form>
      <div className="work-panel-head">
        <h3 className="small-head">Recent purchases</h3>
        <button className="text-link" disabled={!allOrders} onClick={allOrders || undefined}>
          All orders
          <ArrowRight size={14} />
        </button>
      </div>
      {orders.map((o) => (
        <div className="history-line" key={o.id}>
          <span>{o.id}</span>
          <Status>{o.status}</Status>
          <b>{money(o.total)}</b>
        </div>
      ))}
    </Modal>
  );
}
function OrderEditor({ o, ws, admin, busy, error, close, mutate }) {
  const [provider, setProvider] = useState(ws.settings.preferredCourier),
    [confirm, setConfirm] = useState(''),
    [ref, setRef] = useState('');
  const base = '/orders/' + o.id;
  const action = async (path, b, msg) => {
    if (await mutate(base + path, b, msg)) setConfirm('');
  };
  const status = (s) => action('/status', { status: s }, 'Order ' + s.toLowerCase());
  const couriers =
    ws.couriers || ws.integrations?.filter((c) => c.kind === 'Shipping' && c.enabled) || [];
  return (
    <Modal title={o.id} kicker="ORDER DETAILS" onClose={busy ? undefined : close}>
      <div className="order-editor-head">
        <Status>{o.status}</Status>
        <small>{date(o.createdAt)}</small>
      </div>
      <div className="address-box">
        <MapPin size={17} />
        <div>
          <b>{o.customerName}</b>
          <span>
            {o.address}, {o.area}
          </span>
          <small>{o.phone}</small>
          {o.note && <span>Note: {o.note}</span>}
        </div>
      </div>
      <div className="receipt-lines">
        {o.items.map((l) => (
          <div key={l.productId}>
            <img src={photo(l.photo)} alt="" />
            <span>
              <b>{l.name}</b>
              <small>
                {l.quantity} × {l.unit} · {l.vendorName}
                {l.packed ? ' · Packed' : ''}
              </small>
            </span>
            <strong>{money(l.price * l.quantity)}</strong>
          </div>
        ))}
      </div>
      {admin && o.discount > 0 && (
        <p className="info-note">
          Customer coupon: −{money(o.discount)} · Delivery: {money(o.delivery)}
        </p>
      )}
      <div className="order-cost">
        <span>{admin ? 'Order total' : 'Your shop subtotal'}</span>
        <b>{money(o.total)}</b>
      </div>
      <p className="muted-mini">
        {o.paymentMethod === 'COD' ? 'Cash on delivery' : `Online · ${o.paymentMode}`} ·{' '}
        {o.paymentStatus}
      </p>
      {o.shipment && (
        <div className="info-note spaced">
          <Truck size={16} />
          <div>
            <b>
              {courierName(o.shipment.provider)} · {o.shipment.modeName}
            </b>
            <div>{o.shipment.referenceNo || o.shipment.status}</div>
            {o.shipment.message}
          </div>
        </div>
      )}
      {admin ? (
        <div className="order-controls">
          {o.status === 'Placed' && (
            <button
              className="button dark block"
              disabled={busy}
              onClick={() => status('Confirmed')}
            >
              Confirm order
              <Check size={15} />
            </button>
          )}
          {o.status === 'Confirmed' && (
            <button className="button light block" disabled={busy} onClick={() => status('Packed')}>
              Mark items as packed
              <Package size={15} />
            </button>
          )}
          {['Confirmed', 'Packed'].includes(o.status) && !o.shipment && (
            <div className="dispatch-controls">
              <Field label="Dispatch with">
                <select value={provider} onChange={(e) => setProvider(e.target.value)}>
                  {!couriers.find((c) => c.code === provider) && (
                    <option value="">Select enabled courier</option>
                  )}
                  {couriers.map((c) => (
                    <option key={c.code} value={c.code}>
                      {c.name} · {c.liveMode ? 'live' : 'demo'}
                    </option>
                  ))}
                </select>
              </Field>
              <button
                className="button dark small"
                disabled={busy || !couriers.find((c) => c.code === provider)}
                onClick={() => setConfirm('dispatch')}
              >
                Book delivery
                <Truck size={15} />
              </button>
            </div>
          )}
          {o.status === 'Dispatched' && (
            <button
              className="button dark block"
              disabled={busy}
              onClick={() => setConfirm('delivered')}
            >
              Mark delivered
              <Check size={15} />
            </button>
          )}
          {['Placed', 'Confirmed', 'Packed', 'Awaiting payment'].includes(o.status) &&
            !o.shipment && (
              <button className="cancel-link" disabled={busy} onClick={() => setConfirm('cancel')}>
                Cancel this order
              </button>
            )}
          {o.shipment?.status === 'Needs review' && (
            <div className="stack-form">
              <Field label="Verified courier reference">
                <input
                  value={ref}
                  onChange={(e) => setRef(e.target.value)}
                  placeholder="Reference from the courier portal"
                />
              </Field>
              <button
                className="button light"
                disabled={busy || ref.trim().length < 2}
                onClick={() => action('/reconcile', { reference: ref }, 'Booking reconciled')}
              >
                Link verified booking
              </button>
              <button className="cancel-link" onClick={() => setConfirm('release')}>
                I verified no booking was made
              </button>
            </div>
          )}
          {confirm && (
            <div className="action-confirm">
              <p>
                {
                  {
                    dispatch: `Create a ${couriers.find((c) => c.code === provider)?.liveMode ? (couriers.find((c) => c.code === provider)?.target === 'sandbox' ? 'provider sandbox' : 'REAL production') : 'demo'} shipment with ${courierName(provider)}?`,
                    cancel: 'Cancel this order and return all reserved quantities to stock?',
                    delivered: 'Confirm the order has arrived and any cash due has been collected?',
                    release:
                      'Release this reservation only if the courier confirms no parcel exists.',
                  }[confirm]
                }
              </p>
              <button
                className="button dark small"
                disabled={busy}
                onClick={() =>
                  confirm === 'dispatch'
                    ? action('/dispatch', { provider }, 'Courier booking created')
                    : confirm === 'release'
                      ? action('/reconcile', { notBooked: true }, 'Reservation released')
                      : status(confirm === 'cancel' ? 'Cancelled' : 'Delivered')
                }
              >
                Confirm
              </button>
              <button className="button text small" onClick={() => setConfirm('')}>
                Go back
              </button>
            </div>
          )}
        </div>
      ) : (
        ['Placed', 'Confirmed', 'Packed'].includes(o.status) && (
          <button
            className="button dark block"
            disabled={busy || o.items.every((l) => l.packed)}
            onClick={() => action('/pack', {}, 'Your items are packed')}
          >
            Mark my items packed
            <Package size={15} />
          </button>
        )
      )}
      <ErrorNote message={error} />
    </Modal>
  );
}
function IntegrationForm({ c, busy, error, close, check, submit }) {
  const [enabled, setE] = useState(!!c.enabled),
    [live, setL] = useState(!!c.liveMode);
  return (
    <Modal
      title={c.name}
      kicker={c.kind.toUpperCase() + ' INTEGRATION'}
      onClose={busy ? undefined : close}
    >
      <div className="info-note">
        <ShieldCheck size={16} />
        Secrets stay on the server. Do not paste API keys into this workspace.
      </div>
      <label className="switch-check">
        <input type="checkbox" checked={enabled} onChange={(e) => setE(e.target.checked)} />
        <span>
          <b>Enable this connection</b>
          <small>Make the integration available to your store.</small>
        </span>
      </label>
      <Field label="Connection mode">
        <select value={live ? 'live' : 'demo'} onChange={(e) => setL(e.target.value === 'live')}>
          <option value="demo">Demo — no external requests</option>
          <option value="live" disabled={!c.configured}>
            External ({c.target}) —{' '}
            {c.configured ? 'credentials configured' : 'server setup required'}
          </option>
        </select>
      </Field>
      <h3 className="small-head">Server configuration</h3>
      <p className="muted-mini">
        Set these environment variables and ENABLE_LIVE_INTEGRATIONS=true on a non-demo deployment.
      </p>
      <div className="key-list">
        {c.requiredKeys.map((k) => (
          <code key={k}>{k}</code>
        ))}
      </div>
      {c.lastResult && (
        <div className="info-note spaced">
          <Check size={15} />
          {c.lastResult}
        </div>
      )}
      <ErrorNote message={error} />
      <div className="form-actions">
        <button className="button light small" disabled={busy} onClick={check}>
          Check saved config
        </button>
        <button
          className="button dark small"
          disabled={busy}
          onClick={() => submit({ enabled, liveMode: live })}
        >
          Save connection
          <Check size={14} />
        </button>
      </div>
    </Modal>
  );
}
function SettingsForm({ initial, vendors, token, templates, backup, busy, onSave }) {
  const choices = useChoices('/staff/shop-options', token, vendors);
  const [f, set] = useState({ ...initial });
  const ch = (e) => set({ ...f, [e.target.name]: e.target.value });
  return (
    <form
      className="work-panel padded settings-form"
      onSubmit={(e) => {
        e.preventDefault();
        onSave(f);
      }}
    >
      <div className="row-title">
        <h2>Store identity</h2>
        {backup && (
          <button type="button" className="text-link" onClick={backup}>
            Manual / automatic backup plan <ArrowUpRight size={14} />
          </button>
        )}
      </div>
      <div className="form-grid">
        <Field label="Store name">
          <input required minLength={2} maxLength={40} name="name" value={f.name} onChange={ch} />
        </Field>
        <Field label="Support email">
          <input
            required
            type="email"
            name="supportEmail"
            maxLength={120}
            value={f.supportEmail}
            onChange={ch}
          />
        </Field>
      </div>
      <h2>Market model & books</h2>
      <p className="muted-mini">
        Switching changes what can be purchased, not existing shops, orders or accounts. New sales
        use the terms selected here.
      </p>
      <div className="form-grid">
        <Field label="Vendor mode">
          <select name="vendorMode" value={f.vendorMode} onChange={ch}>
            <option value="Multi">Multi-vendor marketplace</option>
            <option value="Single">Single-vendor store</option>
          </select>
        </Field>
        <Field label="Single storefront">
          <select
            name="singleShop"
            required={f.vendorMode === 'Single'}
            value={f.singleShop}
            onChange={ch}
          >
            <option value="">Choose an active shop</option>
            {f.singleShop && !choices.rows.some((v) => v.id === f.singleShop) && (
              <option value={f.singleShop}>{f.singleShop}</option>
            )}
            {choices.rows
              .filter((v) => v.active)
              .map((v) => (
                <option key={v.id} value={v.id}>
                  {v.name}
                </option>
              ))}
          </select>
        </Field>
        <ChoicePages label="shops" choices={choices} />
        <Field label="Marketplace commission (%)">
          <input
            name="commissionPct"
            type="number"
            min="0"
            max="100"
            step="0.01"
            required
            value={f.commissionPct}
            onChange={ch}
          />
        </Field>
      </div>
      <h2>Theme & stationery</h2>
      <div className="form-grid">
        <Field label="Store theme">
          <select
            name="theme"
            value={f.theme}
            onChange={(e) => {
              const theme = e.target.value;
              set({
                ...f,
                theme,
                accent: { Orchard: '#245743', Berry: '#973b66', Citrus: '#9c5a14' }[theme],
              });
            }}
          >
            {['Orchard', 'Berry', 'Citrus'].map((t) => (
              <option key={t}>{t}</option>
            ))}
          </select>
        </Field>
        <Field label="Custom accent">
          <input name="accent" type="color" value={f.accent} onChange={ch} />
        </Field>
        <Field label="Default invoice template">
          <select name="invoiceStyle" value={f.invoiceStyle} onChange={ch}>
            {layouts.map((t) => (
              <option key={t}>{t}</option>
            ))}
          </select>
        </Field>
        <Field label="Custom template override">
          <select name="defaultTemplateId" value={f.defaultTemplateId || ''} onChange={ch}>
            <option value="">Use predefined template</option>
            {templates.map((t) => (
              <option key={t.id} value={t.id}>
                {t.title}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Invoice footer">
          <input name="invoiceFooter" maxLength={300} value={f.invoiceFooter} onChange={ch} />
        </Field>
      </div>
      <h2>Delivery & fulfillment</h2>
      <div className="form-grid">
        {[
          ['baseGrams', 'Included parcel weight (g)', 1, 1000000],
          ['stepGrams', 'Additional weight step (g)', 100, 1000000],
          ['stepFee', 'Fee per extra step (BDT)', 0, 10000],
        ].map(([k, l, min, max]) => (
          <Field key={k} label={l}>
            <input name={k} type="number" required min={min} max={max} value={f[k]} onChange={ch} />
          </Field>
        ))}
      </div>
      <div className="form-grid">
        <Field label="Delivery fee (BDT)">
          <input
            type="number"
            required
            min="0"
            max="10000"
            name="deliveryFee"
            value={f.deliveryFee}
            onChange={ch}
          />
        </Field>
        <Field label="Free delivery threshold (BDT)">
          <input
            type="number"
            required
            min="0"
            max="100000"
            name="freeShipping"
            value={f.freeShipping}
            onChange={ch}
          />
        </Field>
        <Field label="Preferred courier" full>
          <select name="preferredCourier" value={f.preferredCourier} onChange={ch}>
            {['steadfast', 'redx', 'pathao'].map((c) => (
              <option value={c} key={c}>
                {courierName(c)}
              </option>
            ))}
          </select>
        </Field>
      </div>
      <label className="switch-check">
        <input
          type="checkbox"
          checked={!!f.autoDispatch}
          onChange={(e) => set({ ...f, autoDispatch: e.target.checked })}
        />
        <span>
          <b>Automatic delivery booking</b>
          <small>
            Book the preferred courier when an order is confirmed. The courier’s saved mode applies.
          </small>
        </span>
      </label>
      <h2>Maintenance</h2>
      <label className="switch-check">
        <input
          type="checkbox"
          checked={!!f.maintenance}
          onChange={(e) => set({ ...f, maintenance: e.target.checked })}
        />
        <span>
          <b>Pause checkout and automatic dispatch</b>
          <small>Customers can still browse the market and track their orders.</small>
        </span>
      </label>
      <button className="button dark" disabled={busy}>
        {busy ? 'Saving…' : 'Save settings'}
        <Check size={15} />
      </button>
    </form>
  );
}

function Pager({ page, setPage, total }) {
  return total > 25 || page > 0 ? (
    <div className="pager">
      <span>
        {total} records · Page {page + 1} of {Math.max(1, Math.ceil(total / 25))}
      </span>
      <button
        className="row-action"
        disabled={!page}
        aria-label="Previous page"
        onClick={() => setPage(page - 1)}
      >
        <ArrowLeft size={14} />
      </button>
      <button
        className="row-action"
        disabled={(page + 1) * 25 >= total}
        aria-label="Next page"
        onClick={() => setPage(page + 1)}
      >
        <ArrowRight size={14} />
      </button>
    </div>
  ) : null;
}
