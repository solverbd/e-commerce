import React, { useState } from 'react';
import {
  ArrowRight,
  ArrowUpRight,
  Heart,
  Store,
  Plus,
  ChevronDown,
  SlidersHorizontal,
  Search,
  X,
  Truck,
  Leaf,
  MapPin,
  Check,
  Star,
  ArrowLeft,
  Sun,
  Sprout,
} from 'lucide-react';
import { categoriesOf, money, photo } from '#shared/lib.js';
import { productName } from '#shared/brand.js';
import { Spark, Kicker, CategoryIcon, Blank, ProductBadge } from '#shared/ui.jsx';

export function Hero({ shop, products }) {
  const [idx, index] = useState(0);
  const choices = [
    ...products.filter((p) => p.featured),
    ...products.filter((p) => !p.featured),
  ].slice(0, 3);
  if (!choices.length)
    return (
      <section className="market-intro">
        <Kicker>THE MARKETPLACE</Kicker>
        <h1>Welcome to the market.</h1>
        <p>Explore today’s market selection below.</p>
      </section>
    );
  const n = idx % choices.length,
    s = choices[n];
  const move = (dir) => index((n + dir + choices.length) % choices.length);
  return (
    <section className="harvest-cover" aria-label="Market highlights">
      <div className="cover-copy">
        <div className="issue-label">
          <Sun size={14} /> MARKET SPOTLIGHT <span /> VOL. {String(n + 1).padStart(2, '0')}
        </div>
        <h1>
          Local shops,
          <br />
          <em>one market.</em>
        </h1>
        <p>
          Discover {s.name} from {s.vendorName}. Browse the selection and get your order delivered
          across Dhaka.
        </p>
        <button className="cover-cta" onClick={() => shop(s.category)}>
          Explore {s.category} <ArrowRight size={17} />
        </button>
        <svg className="orchard-lines" viewBox="0 0 340 200" fill="none" aria-hidden="true">
          {Array.from({ length: 8 }, (_, i) => (
            <path
              key={i}
              d={`M ${-60 + i * 8} ${220 + i * 8} C 160 ${155 + i * 5}, 280 ${150 + i * 8}, 325 ${-100 + i * 15}`}
              stroke="currentColor"
            />
          ))}
        </svg>
      </div>
      <div className={'cover-image issue-' + s.id}>
        <img
          src={photo(s.photo === 'mango' ? 'mango-editorial' : s.photo)}
          alt={s.name}
          fetchPriority="high"
        />
        <div className="cover-caption">
          <span>SHOP EDIT / {String(n + 1).padStart(2, '0')}</span>
          <b>{s.name}</b>
        </div>
        {choices.length > 1 && (
          <div className="cover-paging">
            <button onClick={() => move(-1)} aria-label="Previous market highlight">
              <ArrowLeft size={16} />
            </button>
            <i />
            {String(n + 1).padStart(2, '0')} / {String(choices.length).padStart(2, '0')}
            <i />
            <button onClick={() => move(1)} aria-label="Next market highlight">
              <ArrowRight size={16} />
            </button>
          </div>
        )}
      </div>
      <div className="grower-seal" aria-label="Independent marketplace">
        <svg viewBox="0 0 100 100" aria-hidden="true">
          <defs>
            <path id="seal-arc" d="M50,50m-35,0a35,35 0 1,1 70,0a35,35 0 1,1 -70,0" />
          </defs>
          <circle cx="50" cy="50" r="48" fill="none" stroke="currentColor" strokeDasharray="2 3" />
          <text fontSize="9.5" fontWeight="700" letterSpacing="2.35">
            <textPath href="#seal-arc" fill="currentColor">
              INDEPENDENT SHOPS • LOCAL •{' '}
            </textPath>
          </text>
        </svg>
        <Sprout size={34} />
      </div>
    </section>
  );
}
export function ProductCard({ p, saved, toggle, details, add, quantity }) {
  return (
    <article className="product-card">
      <div className="product-stage" style={{ backgroundColor: p.color }}>
        <button className="photo-link" onClick={() => details(p)} aria-label={'View ' + p.name}>
          <img src={photo(p.photo)} alt={p.name} loading="lazy" decoding="async" />
        </button>
        <ProductBadge badge={p.badge} />
        <button
          className={'save-btn' + (saved ? ' is-saved' : '')}
          onClick={() => toggle(p.id)}
          aria-pressed={saved}
          aria-label={`${saved ? 'Unsave' : 'Save'} ${p.name}`}
        >
          <Heart size={16} fill={saved ? 'currentColor' : 'none'} />
        </button>
      </div>
      <div className="product-info">
        <div className="vendor-caption">
          <Store size={13} />
          {p.vendorName}
          {!!p.reviews && (
            <span className="star-score">
              <Star size={11} fill="currentColor" />
              {Number(p.rating).toFixed(1)}
            </span>
          )}
        </div>
        <button className="name-link" onClick={() => details(p)}>
          {p.name}
        </button>
        <div className="product-bottom">
          <div className="product-price">
            {money(p.price)} <small>/ {p.unit}</small>
          </div>
          <button
            className="add-btn"
            onClick={() => add(p, 1)}
            disabled={p.stock <= quantity}
            aria-label={'Add ' + p.name + ' to cart'}
          >
            <Plus size={17} strokeWidth={2.3} />
          </button>
        </div>
        {p.stock > 0 && p.stock <= p.warnAt && (
          <small className="low-stock">Only {p.stock} left</small>
        )}
        {!p.stock && <small className="out-of-stock">Sold out</small>}
      </div>
    </article>
  );
}
export function Catalog({
  products,
  vendors,
  category,
  setCategory,
  sort,
  setSort,
  query,
  setQuery,
  vendor,
  setVendor,
  saved,
  onlySaved = false,
  toggle,
  details,
  add,
  cart,
  clear,
  shopHome,
}) {
  const [count, setCount] = useState(8),
    [shelf, setShelf] = useState('All picks'),
    [advanced, expand] = useState(false);
  const categories = ['', ...categoriesOf(products)];
  const empty = { min: '', max: '', unit: '', available: false, rating: '' };
  const [f, setF] = useState(empty);
  const ch = (k, v) => {
    setF({ ...f, [k]: v });
    setCount(8);
  };
  const resetAll = () => {
    clear();
    setF(empty);
    setShelf('All picks');
    setCount(8);
  };
  const extra = Object.values(f).filter(Boolean).length;
  const selectedVendor = vendors.find((v) => v.id === vendor);
  let results = products.filter(
    (p) =>
      (!onlySaved || saved.includes(p.id)) &&
      (shelf === 'All picks' ||
        (shelf === 'Featured' && p.featured) ||
        (shelf === 'Trending' && p.trending > 0) ||
        (shelf === 'Reviewed' && p.reviews > 0)) &&
      (!f.min || p.price >= Number(f.min)) &&
      (!f.max || p.price <= Number(f.max)) &&
      (!f.available || p.stock > 0) &&
      (!f.unit || p.unit === f.unit) &&
      (!f.rating || p.rating >= Number(f.rating)) &&
      (category === '' || category === p.category) &&
      (!vendor || p.vendorId === vendor) &&
      (!query ||
        `${p.name} ${p.category} ${p.vendorName}`
          .toLowerCase()
          .includes(query.toLowerCase().trim())),
  );
  if (sort === 'featured')
    results.sort((a, b) =>
      shelf === 'Trending'
        ? b.trending - a.trending
        : shelf === 'Reviewed'
          ? b.rating - a.rating || b.reviews - a.reviews
          : Number(b.featured) - Number(a.featured),
    );
  if (sort === 'low') results.sort((a, b) => a.price - b.price);
  if (sort === 'high') results.sort((a, b) => b.price - a.price);
  if (sort === 'name') results.sort((a, b) => a.name.localeCompare(b.name));
  const filtered = onlySaved || vendor || query || category !== '';
  return (
    <section id="market" className={'catalog' + (onlySaved ? ' saved-page' : '')}>
      <div className="catalog-heading">
        <div>
          <Kicker>
            {onlySaved
              ? 'YOUR COLLECTION'
              : selectedVendor
                ? 'VENDOR STOREFRONT'
                : 'BROWSE THE MARKET'}
          </Kicker>
          <h2>
            {onlySaved
              ? 'Saved products'
              : selectedVendor
                ? selectedVendor.name
                : 'Shop all products'}
            <span className="title-dot">.</span>
          </h2>
        </div>
        <span className="result-count">
          <i />
          {results.length} {results.length === 1 ? 'product' : 'products'}{' '}
          {onlySaved ? 'saved' : 'to explore'}
        </span>
      </div>
      {selectedVendor && <p className="subtext">{selectedVendor.bio}</p>}
      <div className="collection-bar">
        <div className="shelves" aria-label="Market collections">
          {['All picks', 'Featured', 'Trending', 'Reviewed'].map((v) => (
            <button
              key={v}
              className={shelf === v ? 'chosen' : ''}
              aria-pressed={shelf === v}
              onClick={() => {
                setShelf(v);
                setCount(8);
              }}
            >
              {v}
            </button>
          ))}
        </div>
        <div className="filter-actions">
          <label className="inline-search">
            <Search size={15} />
            <input
              aria-label="Search catalog"
              value={query}
              placeholder="Search the market…"
              onChange={(e) => setQuery(e.target.value)}
            />
          </label>
          <button className="filter-btn" aria-expanded={advanced} onClick={() => expand(!advanced)}>
            <SlidersHorizontal size={15} /> Filters{extra ? ' · ' + extra : ''}
          </button>
        </div>
      </div>
      {advanced && (
        <div className="advanced-filters form-grid">
          <label>
            Shop
            <select value={vendor} onChange={(e) => setVendor(e.target.value)}>
              <option value="">All shops</option>
              {vendors.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            Unit
            <select value={f.unit} onChange={(e) => ch('unit', e.target.value)}>
              <option value="">All units</option>
              {[...new Set(products.map((p) => p.unit))].map((u) => (
                <option key={u}>{u}</option>
              ))}
            </select>
          </label>
          {['min', 'max'].map((k) => (
            <label key={k}>
              {k === 'min' ? 'Minimum' : 'Maximum'} price (৳)
              <input type="number" min="0" value={f[k]} onChange={(e) => ch(k, e.target.value)} />
            </label>
          ))}
          <label>
            Rating
            <select value={f.rating} onChange={(e) => ch('rating', e.target.value)}>
              <option value="">Any rating</option>
              <option value="4">4 stars or more</option>
              <option value="5">5 stars</option>
            </select>
          </label>
          <label className="check-inline">
            <input
              type="checkbox"
              checked={f.available}
              onChange={(e) => ch('available', e.target.checked)}
            />{' '}
            In stock only
          </label>
          <button className="text-link" onClick={resetAll}>
            Clear all
          </button>
        </div>
      )}
      <div className="catalog-tools">
        <div className="chips" aria-label="Product categories">
          {categories.map((c) => (
            <button
              key={c}
              className={'chip' + (category === c ? ' active' : '')}
              onClick={() => {
                setCategory(c);
                setCount(8);
              }}
              aria-pressed={category === c}
            >
              <CategoryIcon name={c} />
              {c || 'All products'}
            </button>
          ))}
        </div>
        <label className="sort-control">
          <SlidersHorizontal size={15} />
          <span>Sort:</span>
          <select value={sort} onChange={(e) => setSort(e.target.value)} aria-label="Sort products">
            <option value="featured">Featured</option>
            <option value="low">Price: low to high</option>
            <option value="high">Price: high to low</option>
            <option value="name">Name: A to Z</option>
          </select>
          <ChevronDown size={14} />
        </label>
      </div>
      {(query || vendor) && (
        <div className="applied-filters">
          {query && (
            <button onClick={() => setQuery('')}>
              <Search size={13} />
              {query}
              <X size={13} />
            </button>
          )}
          {selectedVendor && (
            <button onClick={() => setVendor('')}>
              <Store size={13} />
              {selectedVendor.name}
              <X size={13} />
            </button>
          )}
        </div>
      )}
      {results.length > 0 ? (
        <>
          <div className="product-grid">
            {results.slice(0, count).map((p) => (
              <ProductCard
                key={p.id}
                p={p}
                saved={saved.includes(p.id)}
                toggle={toggle}
                details={details}
                add={add}
                quantity={cart[p.id] || 0}
              />
            ))}
          </div>
          {count < results.length && (
            <div className="load-more">
              <button className="button light" onClick={() => setCount((n) => n + 8)}>
                More products <Plus size={16} />
              </button>
              <span>
                Showing {Math.min(count, results.length)} of {results.length} products
              </span>
            </div>
          )}
        </>
      ) : (
        <Blank
          icon={onlySaved ? Heart : Search}
          title={onlySaved && !saved.length ? 'No saved products yet' : 'No products found'}
          action={onlySaved && !saved.length ? shopHome : resetAll}
          label={onlySaved && !saved.length ? 'Explore the market' : 'Clear filters'}
        >
          {onlySaved && !saved.length
            ? 'Tap the heart on a product to keep it here for later.'
            : filtered
              ? 'Try another category, vendor or search term.'
              : shelf === 'Trending'
                ? 'Trending picks are based on delivered sales in the last 30 days.'
                : 'Try another collection or filter to see more products.'}
        </Blank>
      )}
    </section>
  );
}
export function MarketPerks() {
  return (
    <div className="market-perks">
      {[
        [Leaf, 'Handpicked quality', 'Selected with care, every time.'],
        [Store, 'Independent shops', 'Meet the sellers behind each product.'],
        [Truck, 'Doorstep delivery', 'From our market to your home.'],
      ].map(([I, title, copy]) => (
        <div key={title}>
          <span>
            <I size={24} />
          </span>
          <div>
            <b>{title}</b>
            <small>{copy}</small>
          </div>
        </div>
      ))}
    </div>
  );
}
export function Vendors({ data, onShop }) {
  return (
    <div className="page vendors-page">
      <Kicker>OUR MARKETPLACE</Kicker>
      <h1>
        Meet the <em>vendors.</em>
      </h1>
      <p className="page-lead">Get to know the independent shops behind your basket.</p>
      <div className="vendor-grid">
        {data.vendors.map((v) => {
          const list = data.products.filter((p) => p.vendorId === v.id);
          return (
            <article className="vendor-card" key={v.id}>
              <div className="vendor-cover" style={{ background: v.color }}>
                {list[0] ? (
                  <img src={photo(list[0].photo)} alt={list[0].name} />
                ) : (
                  <Store size={64} />
                )}
                <span>
                  <MapPin size={13} />
                  {v.location}
                </span>
              </div>
              <div>
                <div className="vendor-caption">
                  <Store size={14} />
                  {list.length} market {list.length === 1 ? 'pick' : 'picks'}
                </div>
                <h2>{v.name}</h2>
                <p>{v.bio}</p>
                <button className="text-link" onClick={() => onShop(v.id)}>
                  Visit shop
                  <ArrowUpRight size={17} />
                </button>
              </div>
            </article>
          );
        })}
      </div>
    </div>
  );
}
export function Story({ onShop }) {
  return (
    <div className="page story-page">
      <div className="story-copy">
        <Kicker>THE {productName.toUpperCase()} STORY</Kicker>
        <h1>
          Rooted in <em>goodness.</em>
        </h1>
        <p className="page-lead">Independent shops, together in one place.</p>
        <p>Browse products from local shops, compare prices and check out with a single basket.</p>
        <p>
          Every product has a shop behind it. Explore their stories, find your favorites, and follow
          your order from the market to your door in Dhaka.
        </p>
        <button className="button dark" onClick={onShop}>
          Meet our vendors
          <ArrowRight size={17} />
        </button>
      </div>
      <div className="story-art">
        <img src={photo('product')} alt="An illustrated delivery parcel" />
      </div>
    </div>
  );
}
