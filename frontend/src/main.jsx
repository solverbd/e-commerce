import React, { useState, useEffect, useCallback, lazy, Suspense, useRef } from 'react';
import { createRoot } from 'react-dom/client';
import {
  UserRound,
  Layers,
  Truck,
  ArrowUpRight,
  Search,
  Heart,
  ShoppingBag,
  ArrowRight,
  Store,
  MapPin,
  CheckCircle2,
  X,
  Menu,
  Box,
  LoaderCircle,
  MessageCircle,
} from 'lucide-react';
import { api, read, save, money, delivery, categoriesOf } from './lib';
import { companyName, defaultSupportEmail, productName } from './brand.js';
import { Brand, Modal, Blank } from './ui';
import { Hero, Catalog, MarketPerks, Vendors, Story } from './Storefront';
import { Basket, Checkout, SearchPanel, Details, ReceiptView, Payment, Tracking } from './Shopping';
import { Chat, Newsletter, RepPortal, SubscriptionLink } from './Community';
import './styles.css';
import './harvest.css';
import { onSessionExpired } from './api/client.js';
import './commerce.css';
const CustomerAccount = lazy(() => import('./features/account/CustomerAccount'));
const Workspace = lazy(() => import('./Workspace'));
const route = () => location.hash.slice(1).replace(/^\//, '') || 'shop';
function Header({
  data,
  page,
  cartCount,
  savedCount,
  open,
  navigate,
  reset,
  browse,
  category,
  buyer,
}) {
  const [menu, setMenu] = useState(false);
  const links = [
    ['shop', 'Marketplace'],
    ['vendors', data?.settings.vendorMode === 'Single' ? 'Our shop' : 'Our shops'],
    ['story', 'Our story'],
    ['track', 'Track order'],
  ];
  function go(p) {
    setMenu(false);
    p === 'shop' ? reset() : navigate(p);
  }
  return (
    <header>
      <div className="announcement">
        <div className="announce-inner">
          <span className="location-ann">
            <MapPin size={12} /> Dhaka, Bangladesh
          </span>
          <span className="ship-ann">
            <Truck size={15} strokeWidth={1.8} />
            Free delivery on orders from <b>{money(data?.settings?.freeShipping ?? 1500)}</b>
          </span>
          <button onClick={() => go('manage')} className="manager-shortcut">
            Store manager
            <ArrowUpRight size={12} />
          </button>
        </div>
      </div>
      <div className="header-bar">
        <div className="shell navbar">
          <Brand
            name={data?.settings?.name}
            onClick={(e) => {
              e.preventDefault();
              go('shop');
            }}
          />
          <nav className={menu ? 'main-nav open' : 'main-nav'} aria-label="Main navigation">
            {links.map(([p, t]) => (
              <a
                className={page === p ? 'active' : ''}
                aria-current={page === p ? 'page' : undefined}
                key={p}
                href={'#' + p}
                onClick={(e) => {
                  e.preventDefault();
                  go(p);
                }}
              >
                {t}
              </a>
            ))}
          </nav>
          <div className="header-actions">
            <button
              className="icon-btn search-nav"
              onClick={() => open({ type: 'search' })}
              aria-label="Search products"
            >
              <Search size={21} />
            </button>
            <button
              className={'icon-btn saved-nav ' + (page === 'saved' ? 'pink-text' : '')}
              aria-label="View saved products"
              onClick={() => go('saved')}
            >
              <Heart size={21} />
              {savedCount > 0 && <i />}
            </button>
            <span className="nav-divider" />
            <button
              className="cart-nav"
              aria-label={`View cart, ${cartCount} items`}
              onClick={() => open({ type: 'cart' })}
            >
              <ShoppingBag size={17} />
              <span>Cart</span>
              <b>{cartCount}</b>
            </button>
            <button
              className="icon-btn mobile-nav"
              aria-label={menu ? 'Close navigation' : 'Open navigation'}
              aria-expanded={menu}
              onClick={() => setMenu(!menu)}
            >
              {menu ? <X size={21} /> : <Menu size={22} />}
            </button>
          </div>
        </div>
      </div>
      {data && !['manage', 'vendor-portal', 'desk'].includes(page) && (
        <div className="department-band">
          <div className="shell department-shell">
            <nav aria-label="Shop by category" className="department-nav">
              <span>
                <Layers size={15} /> Departments
              </span>
              {['', ...categoriesOf(data.products)].map((c) => (
                <a
                  href="#shop"
                  key={c}
                  aria-current={page === 'shop' && category === c ? 'true' : undefined}
                  aria-label={c ? 'Browse category ' + c : 'Browse all categories'}
                  onClick={(e) => {
                    e.preventDefault();
                    browse(c);
                  }}
                >
                  {c || 'All categories'}
                </a>
              ))}
            </nav>
            <a className="buyer-link" href="#account">
              <UserRound size={16} />
              {buyer ? 'My account' : 'Customer account'}
            </a>
          </div>
        </div>
      )}
    </header>
  );
}
function Footer({ data, nav, info }) {
  return (
    <footer>
      <div className="shell footer-inner">
        <div>
          <Brand name={data?.settings?.name} />
          <p>A fresh little market for everyday goodness.</p>
          <span className="footer-locale">
            <MapPin size={14} />
            Dhaka, Bangladesh · BDT ৳
          </span>
        </div>
        <div className="footer-links">
          <b>Explore</b>
          <button onClick={() => nav('shop')}>Marketplace</button>
          <button onClick={() => nav('vendors')}>Our vendors</button>
          <button onClick={() => nav('story')}>Our story</button>
        </div>
        <div className="footer-links">
          <b>Help & delivery</b>
          <button onClick={() => nav('track')}>Track an order</button>
          <button onClick={info}>Delivery information</button>
          <a href={`mailto:${data?.settings?.supportEmail || defaultSupportEmail}`}>
            Contact the store
            <ArrowUpRight size={12} />
          </a>
        </div>
        <div className="footer-links">
          <b>Workspaces</b>
          <button onClick={() => nav('manage')}>
            Store manager
            <ArrowUpRight size={12} />
          </button>
          {data?.settings?.vendorMode === 'Multi' && (
            <button onClick={() => nav('vendor-portal')}>
              Vendor portal
              <ArrowUpRight size={12} />
            </button>
          )}
          <button onClick={() => nav('desk')}>
            Representative desk <ArrowUpRight size={12} />
          </button>
        </div>
      </div>
      <div className="shell footer-bottom">
        © {new Date().getFullYear()} {data?.settings?.name || productName}
        <span>Powered by {companyName}</span>
      </div>
    </footer>
  );
}
function App() {
  const [path, setPath] = useState(route),
    page = path.split('/')[0];
  const [data, setData] = useState(null),
    [loadError, setLoadError] = useState(''),
    [overlay, setOverlay] = useState(null),
    [toast, setToast] = useState(null),
    [cart, setCart] = useState(() => read('cart', {})),
    [saved, setSaved] = useState(() => read('saved', [])),
    [recent, setRecent] = useState(() => read('receipts', []));
  const [accountTick, refreshAccount] = useState(0);
  const [buyer, setBuyer] = useState(() => read('buyer-session', null, true));
  const buyerSession = useCallback((value) => {
    save('buyer-session', value, true);
    setBuyer(value);
    setOverlay(null);
  }, []);
  useEffect(
    () =>
      onSessionExpired(buyer?.token, () => {
        buyerSession(null);
        setToast({ text: 'Your customer session ended. Please sign in again.', id: Date.now() });
      }),
    [buyer, buyerSession],
  );
  const [catalogEpoch, resetCatalog] = useState(0);
  const [category, setCategory] = useState(''),
    [sort, setSort] = useState('featured'),
    [query, setQuery] = useState(''),
    [vendor, setVendor] = useState('');
  const loaded = useRef(false);
  const refresh = useCallback(async () => {
    try {
      const d = await api('/store');
      setData(d);
      setLoadError('');
      if (!loaded.current) {
        loaded.current = true;
        if (!read('viewed', false, true)) {
          api('/visits', {}).catch(() => {});
          save('viewed', true, true);
        }
      }
      return d;
    } catch (e) {
      setLoadError(e.message);
      return null;
    }
  }, []);
  useEffect(() => {
    refresh();
    const h = () => {
      setPath(route());
      setOverlay(null);
      window.scrollTo({ top: 0, behavior: 'instant' });
    };
    window.addEventListener('hashchange', h);
    return () => window.removeEventListener('hashchange', h);
  }, [refresh]);
  useEffect(() => save('cart', cart), [cart]);
  useEffect(() => save('saved', saved), [saved]);
  useEffect(() => save('receipts', recent), [recent]);
  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 3700);
    return () => clearTimeout(t);
  }, [toast]);
  useEffect(() => {
    document.title = `${{ shop: 'Marketplace', account: 'Customer account', saved: 'Saved products', vendors: 'Our vendors', story: 'Our story', track: 'Track order', manage: 'Store workspace', 'vendor-portal': 'Vendor workspace' }[page] || 'Market'} · ${data?.settings?.name || productName}`;
  }, [page, data?.settings?.name]);
  useEffect(() => {
    const root = document.documentElement;
    root.dataset.theme = data?.settings.theme || 'Orchard';
    root.style.setProperty('--accent', data?.settings.accent || '#245743');
  }, [data?.settings.theme, data?.settings.accent]);
  const navigate = (p) => {
    setOverlay(null);
    if (route() === p) {
      setPath(p);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } else location.hash = p;
  };
  const clear = () => {
    setCategory('');
    setQuery('');
    setVendor('');
  };
  const reset = () => {
    resetCatalog((i) => i + 1);
    clear();
    setSort('featured');
    navigate('shop');
  };
  const market = () =>
    setTimeout(
      () =>
        document.getElementById('market')?.scrollIntoView({
          behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth',
          block: 'start',
        }),
      60,
    );
  function shop(c = '', v = '', q = '') {
    resetCatalog((i) => i + 1);
    clear();
    setCategory(c);
    setVendor(v);
    setQuery(q);
    navigate('shop');
    market();
  }
  function open(o) {
    if (!data) return;
    setOverlay(o);
  }
  const close = () => setOverlay(null);
  const notify = (text, action) => setToast({ text, action, id: Date.now() });
  function add(p, q) {
    if (!q || p.stock < (cart[p.id] || 0) + q || (cart[p.id] || 0) + q > 99) {
      notify('That quantity is not available.');
      return;
    }
    setCart((c) => ({ ...c, [p.id]: (c[p.id] || 0) + q }));
    notify(`${p.name} added to cart`, 'cart');
  }
  const toggle = (id) => {
    const exists = saved.includes(id);
    setSaved((v) => (exists ? v.filter((i) => i !== id) : [...v, id]));
    notify(exists ? 'Removed from saved products' : 'Saved for your next basket');
  };
  function quantity(id, q) {
    setCart((c) => {
      const n = { ...c };
      q > 0 ? (n[id] = q) : delete n[id];
      return n;
    });
  }
  const products = data?.products || [],
    lines = products.filter((p) => cart[p.id] > 0).map((p) => ({ p, q: cart[p.id] }));
  const subtotal = lines.reduce((a, { p, q }) => a + p.price * q, 0),
    n = lines.reduce((a, l) => a + l.q, 0),
    threshold = data?.settings.freeShipping ?? 1500,
    weight = lines.reduce((a, { p, q }) => a + p.weightGrams * q, 0),
    fee = data ? delivery(data.settings, subtotal, weight) : 0;
  async function placed(o) {
    if (buyer) refreshAccount((n) => n + 1);
    if (!buyer)
      setRecent((r) =>
        [{ id: o.id, token: o.receiptToken }, ...r.filter((x) => x.id !== o.id)].slice(0, 20),
      );
    setCart({});
    setOverlay(
      o.status === 'Awaiting payment'
        ? { type: 'payment', o, token: o.receiptToken }
        : { type: 'receipt', o },
    );
    refresh();
  }
  const props = {
    products,
    vendors: data?.vendors || [],
    category,
    setCategory,
    sort,
    setSort,
    query,
    setQuery,
    vendor,
    setVendor,
    saved,
    toggle,
    details: (p) => open({ type: 'details', p }),
    add,
    cart,
    clear,
    shopHome: () => shop(),
  };
  const catalogPage = page === 'shop' || page === 'saved';
  return (
    <>
      <a
        className="skip"
        href="#main-content"
        onClick={(e) => {
          e.preventDefault();
          document.querySelector('main')?.focus();
        }}
      >
        Skip to content
      </a>
      <Header
        data={data}
        page={page}
        cartCount={n}
        savedCount={saved.length}
        open={open}
        navigate={(p) => {
          if (p === 'saved') clear();
          navigate(p);
        }}
        buyer={buyer}
        browse={shop}
        category={category}
        reset={reset}
      />
      <main id="main-content" tabIndex="-1" className="shell">
        {data?.settings.maintenance && (
          <div className="maintenance-bar">
            <Box size={16} />
            The market is open for browsing. Checkout is paused for maintenance.
          </div>
        )}
        {!data ? (
          loadError ? (
            <Blank title="The market is taking a moment" action={refresh} label="Try again">
              {loadError}
            </Blank>
          ) : (
            <div className="initial-load">
              <LoaderCircle className="spin" />
              Opening the market…
            </div>
          )
        ) : catalogPage ? (
          <>
            {page === 'shop' && <Hero products={products} shop={(c) => shop(c)} />}
            <Catalog {...props} key={page + catalogEpoch} onlySaved={page === 'saved'} />
            {page === 'shop' && (
              <>
                <MarketPerks />
                <Newsletter />
              </>
            )}
          </>
        ) : page === 'account' ? (
          <Suspense fallback={<div className="initial-load">Opening account…</div>}>
            <CustomerAccount
              key={buyer?.token || 'guest'}
              buyer={buyer}
              signedIn={buyerSession}
              refreshKey={accountTick}
              signedOut={(message) => {
                buyerSession(null);
                notify(message);
              }}
              browse={() => shop()}
              chat={(thread) => open({ type: 'chat', thread })}
              payment={(o) => open({ type: 'payment', o, token: o.receiptToken })}
            />
          </Suspense>
        ) : page === 'desk' ? (
          <RepPortal />
        ) : page === 'newsletter' ? (
          <SubscriptionLink key={path} path={path} />
        ) : page === 'vendors' ? (
          <Vendors data={data} onShop={(id) => shop('', id)} />
        ) : page === 'story' ? (
          <Story onShop={() => navigate('vendors')} />
        ) : page === 'track' ? (
          <Tracking
            recent={recent}
            startId={path.split('/')[1]}
            onPay={(o, token) => open({ type: 'payment', o, token })}
          />
        ) : page === 'vendor-portal' && data.settings.vendorMode !== 'Multi' ? (
          <Blank title="Single-store marketplace" label="Back to market" action={reset}>
            Products are managed in the store admin workspace. The shop owner portal is available in
            multi-vendor mode.
          </Blank>
        ) : page === 'manage' || page === 'vendor-portal' ? (
          <Suspense fallback={<div className="initial-load">Opening workspace…</div>}>
            <Workspace
              key={page}
              vendorOnly={page === 'vendor-portal'}
              store={data}
              refreshStore={refresh}
              notify={notify}
            />
          </Suspense>
        ) : (
          <Blank title="Page not found" action={reset} label="Back to the market" />
        )}
      </main>
      <Footer
        data={data}
        nav={(p) => (p === 'shop' ? reset() : navigate(p))}
        info={() => open({ type: 'delivery' })}
      />
      {data && !overlay && !['manage', 'vendor-portal', 'desk'].includes(page) && (
        <button
          className="chat-launch"
          aria-label="Open market support"
          onClick={() => open({ type: 'chat' })}
        >
          <MessageCircle size={19} />
          <span>Market help</span>
        </button>
      )}
      {overlay?.type === 'chat' && (
        <Chat
          close={() => {
            close();
            if (buyer) refreshAccount((n) => n + 1);
          }}
          buyer={buyer}
          initialId={overlay.thread}
        />
      )}
      {data && overlay?.type === 'details' && (
        <Details
          key={overlay.p.id}
          p={products.find((p) => p.id === overlay.p.id) || overlay.p}
          cart={cart}
          saved={saved.includes(overlay.p.id)}
          toggle={toggle}
          add={add}
          onClose={close}
          shop={(v) => shop('', v)}
        />
      )}
      {overlay?.type === 'search' && (
        <SearchPanel
          products={products}
          onClose={close}
          results={(q) => shop('', '', q)}
          details={(p) => open({ type: 'details', p })}
        />
      )}
      {overlay?.type === 'cart' && (
        <Basket
          lines={lines}
          subtotal={subtotal}
          fee={fee}
          threshold={threshold}
          onClose={close}
          quantity={quantity}
          checkout={() => open({ type: 'checkout' })}
          browse={() => shop()}
          paused={data.settings.maintenance}
        />
      )}
      {overlay?.type === 'checkout' && (
        <Checkout
          key={buyer?.id || 'guest'}
          buyer={buyer}
          data={data}
          lines={lines}
          subtotal={subtotal}
          fee={fee}
          onClose={close}
          back={() => open({ type: 'cart' })}
          placed={placed}
          refresh={refresh}
        />
      )}
      {overlay?.type === 'payment' && (
        <Payment
          o={overlay.o}
          token={overlay.token}
          onClose={close}
          done={(o) => {
            open({ type: 'receipt', o });
            refreshAccount((n) => n + 1);
            refresh();
          }}
        />
      )}
      {overlay?.type === 'receipt' && (
        <Modal
          title={overlay.o.status === 'Cancelled' ? 'Reservation cancelled' : 'Order confirmed!'}
          kicker="YOUR MARKET RECEIPT"
          onClose={close}
        >
          <p className="subtext">
            {overlay.o.status === 'Cancelled'
              ? 'Your reserved items are back on the shelf.'
              : 'Your order is in. Save your order number to follow its progress.'}
          </p>
          <ReceiptView order={overlay.o} />
          <button
            className="button dark block"
            onClick={() => navigate(buyer ? 'account' : 'track/' + overlay.o.id)}
          >
            Track this order
            <ArrowRight size={16} />
          </button>
        </Modal>
      )}
      {overlay?.type === 'delivery' && (
        <Modal title="Fresh to your doorstep" kicker="DELIVERY INFORMATION" onClose={close}>
          <div className="delivery-info">
            <Truck size={34} />
            <h3>Delivery across Dhaka</h3>
            <p>
              Delivery is {money(data.settings.deliveryFee)} for the first {data.settings.baseGrams}{' '}
              g, plus {money(data.settings.stepFee)} per additional started{' '}
              {data.settings.stepGrams} g. Orders of {money(threshold)} or more ship free, even when
              you shop from multiple vendors.
            </p>
            <h4>Delivery areas</h4>
            <p>{data.areas.join(' · ')}</p>
            <h4>After checkout</h4>
            <p>
              Your shop confirms and packs your order. Follow its status and courier reference on
              the Track order page.
            </p>
            <button className="button dark" onClick={() => navigate('track')}>
              Track an order
              <ArrowRight size={15} />
            </button>
          </div>
        </Modal>
      )}
      {toast && (
        <div className="toast" role="status" key={toast.id}>
          <CheckCircle2 size={18} />
          {toast.text}
          {toast.action === 'cart' && (
            <button
              onClick={() => {
                setToast(null);
                open({ type: 'cart' });
              }}
            >
              View cart
            </button>
          )}
          <button
            className="toast-close"
            aria-label="Dismiss notification"
            onClick={() => setToast(null)}
          >
            <X size={14} />
          </button>
        </div>
      )}
    </>
  );
}
createRoot(document.getElementById('root')).render(<App />);
