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
} from 'lucide-react';
import { categories, money, photo } from './lib';
import { Spark, Kicker, CategoryIcon, Blank, ProductBadge } from './ui';

const slides = [
  {
    top: 'Fresh picks.',
    bottom: 'Happy bites.',
    label: 'FARM-TO-DOOR GOODNESS',
    copy: 'Handpicked fruits from trusted local growers, delivered fresh to your doorstep.',
    action: 'Shop fruits',
    image: 'hero',
    alt: 'A cluster of ripe red strawberries with a freshly sliced half',
    class: 'berry',
    category: 'All fruits',
  },
  {
    top: 'Golden days.',
    bottom: 'Mango season.',
    label: 'AN ORCHARD FAVORITE',
    copy: 'Discover sun-ripened tropical favorites, carefully picked by our partner orchards.',
    action: 'Shop tropical',
    image: 'mango',
    alt: 'Ripe whole and cubed golden mangoes',
    class: 'gold',
    category: 'Tropical',
  },
  {
    top: 'Bright peels.',
    bottom: 'Juicy feels.',
    label: 'A LITTLE CITRUS JOY',
    copy: 'Fill your basket with sweet, zesty citrus from the rolling groves of Sylhet.',
    action: 'Shop citrus',
    image: 'oranges',
    alt: 'Fresh oranges with a juicy cut half',
    class: 'orange',
    category: 'Citrus',
  },
];
function FreshSeal() {
  const pts = Array.from({ length: 36 }, (_, i) => {
    let r = i % 2 ? 41 : 48,
      a = (i * Math.PI) / 18;
    return `${50 + r * Math.cos(a)},${50 + r * Math.sin(a)}`;
  }).join(' ');
  return (
    <div className="fresh-seal" aria-label="100 percent farm fresh">
      <svg viewBox="0 0 100 100" aria-hidden="true">
        <polygon points={pts} fill="#f6ee80" stroke="#26291f" strokeWidth="1.5" />
      </svg>
      <span>
        <Leaf size={15} />
        <b>100%</b>
        <strong>FRESH</strong>
      </span>
    </div>
  );
}
export function Hero({ shop }) {
  const [index, setIndex] = useState(0),
    s = slides[index];
  return (
    <section className={'hero ' + s.class} aria-label="Seasonal highlights">
      <div className="hero-rings" />
      <div className="hero-content">
        <div className="hero-label">
          <span className="live-dot" />
          {s.label}
        </div>
        <h1>
          {s.top}
          <br />
          <em>{s.bottom}</em>
        </h1>
        <p>{s.copy}</p>
        <button className="button dark hero-cta" onClick={() => shop(s.category)}>
          {s.action}
          <ArrowRight size={18} />
        </button>
      </div>
      <div className="hero-art" key={s.image}>
        <img
          className={s.image === 'hero' ? 'cutout' : 'studio'}
          src={photo(s.image)}
          alt={s.alt}
          fetchPriority="high"
        />
      </div>
      <FreshSeal />
      <Spark className="hero-star s1" />
      <Spark className="hero-star s2" />
      <svg className="hero-rays" viewBox="0 0 46 39" fill="none" aria-hidden="true">
        <path
          d="M2 21 11 31M18 5l4 17M37 2l-3 15"
          stroke="currentColor"
          strokeWidth="3.5"
          strokeLinecap="round"
        />
      </svg>
      <svg className="hero-curl" viewBox="0 0 124 66" aria-hidden="true">
        <path
          d="M3 42c18 13 47 19 63 5 17-17 6-36-7-29-12 7-4 32 19 25 16-5 24-17 37-32m-13 3 15-6 1 14"
          fill="none"
          stroke="currentColor"
          strokeWidth="2.1"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
      <div className="slide-dots" aria-label="Choose a highlight">
        {slides.map((x, i) => (
          <button
            key={x.class}
            className={i === index ? 'on' : ''}
            onClick={() => setIndex(i)}
            aria-pressed={i === index}
            aria-label={`Show highlight ${i + 1}: ${x.top} ${x.bottom}`}
          />
        ))}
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
  const [count, setCount] = useState(8);
  const selectedVendor = vendors.find((v) => v.id === vendor);
  let results = products.filter(
    (p) =>
      (!onlySaved || saved.includes(p.id)) &&
      (category === 'All fruits' || category === p.category) &&
      (!vendor || p.vendorId === vendor) &&
      (!query ||
        `${p.name} ${p.category} ${p.vendorName}`
          .toLowerCase()
          .includes(query.toLowerCase().trim())),
  );
  if (sort === 'low') results.sort((a, b) => a.price - b.price);
  if (sort === 'high') results.sort((a, b) => b.price - a.price);
  if (sort === 'name') results.sort((a, b) => a.name.localeCompare(b.name));
  const filtered = onlySaved || vendor || query || category !== 'All fruits';
  return (
    <section id="market" className={'catalog' + (onlySaved ? ' saved-page' : '')}>
      <div className="catalog-heading">
        <div>
          <Kicker>
            {onlySaved
              ? 'YOUR COLLECTION'
              : selectedVendor
                ? 'VENDOR STOREFRONT'
                : 'THE MARKETPLACE'}
          </Kicker>
          <h2>
            {onlySaved
              ? 'Saved fruits'
              : selectedVendor
                ? selectedVendor.name
                : 'Shop fresh fruits'}
            <span className="title-dot">.</span>
          </h2>
        </div>
        <span className="result-count">
          <i />
          {results.length} {results.length === 1 ? 'fruit' : 'fruits'}{' '}
          {onlySaved ? 'saved' : 'to explore'}
        </span>
      </div>
      {selectedVendor && <p className="subtext">{selectedVendor.bio}</p>}
      <div className="catalog-tools">
        <div className="chips" aria-label="Fruit categories">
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
              {c}
            </button>
          ))}
        </div>
        <label className="sort-control">
          <SlidersHorizontal size={15} />
          <span>Sort:</span>
          <select value={sort} onChange={(e) => setSort(e.target.value)} aria-label="Sort fruits">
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
                More fresh finds <Plus size={16} />
              </button>
              <span>
                Showing {Math.min(count, results.length)} of {results.length} fruits
              </span>
            </div>
          )}
        </>
      ) : (
        <Blank
          icon={onlySaved ? Heart : Search}
          title={onlySaved && !saved.length ? 'Save something sweet' : 'No fruits found'}
          action={onlySaved && !saved.length ? shopHome : clear}
          label={onlySaved && !saved.length ? 'Explore the market' : 'Clear filters'}
        >
          {onlySaved && !saved.length
            ? 'Tap the heart on a fruit to keep it here for later.'
            : filtered
              ? 'Try another category, vendor or search term.'
              : 'Our growers are preparing their next harvest. Check back soon.'}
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
        [Store, 'Local growers', 'A marketplace of trusted farms.'],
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
      <Kicker>OUR GROWER COLLECTIVE</Kicker>
      <h1>
        Meet the <em>vendors.</em>
      </h1>
      <p className="page-lead">
        Good fruit starts with good people. Get to know the independent shops behind your basket.
      </p>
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
        <Kicker>THE FRUITPOP STORY</Kicker>
        <h1>
          Rooted in <em>goodness.</em>
        </h1>
        <p className="page-lead">A little fruit market with a big love for local growers.</p>
        <p>
          FruitPop brings independent fruit shops together in one colorful marketplace. Pick a mango
          from Rajshahi, add a punnet of berries from Gazipur, and check out with a single basket.
        </p>
        <p>
          Every fruit has a shop behind it. Explore their stories, find your favorites, and follow
          your order from the market to your door in Dhaka.
        </p>
        <button className="button dark" onClick={onShop}>
          Meet our vendors
          <ArrowRight size={17} />
        </button>
      </div>
      <div className="story-art">
        <img src={photo('mango')} alt="Golden Himsagar mangoes" />
        <FreshSeal />
      </div>
    </div>
  );
}
