import React, { useEffect, useId, useRef } from 'react';
import {
  X,
  ArrowRight,
  ShoppingBag,
  Flower2,
  Grid2X2,
  Cherry,
  Citrus,
  Apple,
  Leaf,
  Layers,
  Star,
  Check,
  Minus,
  Plus,
} from 'lucide-react';
import { money } from './lib';
import { productName } from './brand.js';

export function Brand({ name = productName, onClick }) {
  return (
    <a className="brand" href="#shop" onClick={onClick} aria-label={`${name} home`}>
      <img src="/zcommerce.svg" alt="" />
      <span>{name}</span>
      <i aria-hidden="true">.</i>
    </a>
  );
}
export function Spark({ className = '', fill = 'currentColor' }) {
  return (
    <svg viewBox="0 0 30 36" fill="none" className={className} aria-hidden="true">
      <path
        d="M15 1c1.8 10 4.8 13.8 13.5 16.5C19.9 21 17.3 25.6 15 35 13.3 25 9.4 21.2 1.6 18 9.5 14.5 13.1 11 15 1Z"
        fill={fill}
      />
    </svg>
  );
}
export function Kicker({ children }) {
  return (
    <div className="kicker">
      <Flower2 size={15} strokeWidth={2.5} />
      {children}
    </div>
  );
}
export function CategoryIcon({ name, size = 17 }) {
  const icons = {
    '': Grid2X2,
    Tropical: Leaf,
    Berries: Cherry,
    Citrus,
    Orchard: Apple,
    Exotic: Flower2,
  };
  const I = Object.hasOwn(icons, name) ? icons[name] : Layers;
  return <I size={size} strokeWidth={1.7} />;
}
export function Modal({ title, children, onClose, drawer = false, wide = false, kicker, footer }) {
  const id = useId(),
    ref = useRef(null),
    close = useRef(onClose);
  close.current = onClose;
  useEffect(() => {
    const previous = document.activeElement,
      overflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    ref.current?.focus();
    const key = (e) => {
      if (e.key === 'Escape') close.current?.();
      if (e.key === 'Tab') {
        const els = [
          ...ref.current.querySelectorAll(
            'a[href],button:not([disabled]),input:not([disabled]),textarea,select:not([disabled]),[tabindex="0"]',
          ),
        ].filter((x) => x.offsetParent !== null);
        const first = els[0],
          last = els.at(-1);
        if (
          e.shiftKey &&
          (document.activeElement === first || document.activeElement === ref.current)
        ) {
          e.preventDefault();
          last?.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first?.focus();
        }
      }
    };
    document.addEventListener('keydown', key);
    return () => {
      document.body.style.overflow = overflow;
      document.removeEventListener('keydown', key);
      previous?.focus?.({ preventScroll: true });
    };
  }, []);
  return (
    <div
      className={'scrim' + (drawer ? ' drawer-scrim' : '')}
      onMouseDown={(e) => e.target === e.currentTarget && onClose?.()}
    >
      <section
        ref={ref}
        role="dialog"
        aria-modal="true"
        aria-labelledby={id}
        tabIndex={-1}
        className={'modal' + (drawer ? ' drawer' : '') + (wide ? ' wide' : '')}
      >
        <div className="modal-head">
          <div>
            {kicker && <Kicker>{kicker}</Kicker>}
            <h2 id={id}>{title}</h2>
          </div>
          <button className="icon-btn close-btn" onClick={onClose} aria-label="Close dialog">
            <X size={20} />
          </button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-footer">{footer}</div>}
      </section>
    </div>
  );
}
export function Blank({ icon: Icon = ShoppingBag, title, children, action, label }) {
  return (
    <div className="blank">
      <div className="blank-icon">
        <Icon size={27} />
      </div>
      <h3>{title}</h3>
      {children && <p>{children}</p>}
      {action && (
        <button className="button dark" onClick={action}>
          {label}
          <ArrowRight size={16} />
        </button>
      )}
    </div>
  );
}
export function Qty({ value, onChange, max = 99, min = 1, label = 'quantity' }) {
  return (
    <div className="qty">
      <button
        type="button"
        onClick={() => onChange(value - 1)}
        disabled={value <= min}
        aria-label={'Decrease ' + label}
      >
        <Minus size={14} />
      </button>
      <span>{value}</span>
      <button
        type="button"
        onClick={() => onChange(value + 1)}
        disabled={value >= max}
        aria-label={'Increase ' + label}
      >
        <Plus size={14} />
      </button>
    </div>
  );
}
export function Field({ label, children, full = false }) {
  return (
    <label className={'field' + (full ? ' full' : '')}>
      <span>{label}</span>
      {children}
    </label>
  );
}
export function ErrorNote({ message }) {
  return message ? (
    <p className="error-note" role="alert">
      {message}
    </p>
  ) : null;
}
export function Totals({ subtotal, delivery, discount = 0, total }) {
  return (
    <div className="totals">
      <div>
        <span>Subtotal</span>
        <b>{money(subtotal)}</b>
      </div>
      {discount > 0 && (
        <div className="coupon-saving">
          <span>Customer discount</span>
          <b>−{money(discount)}</b>
        </div>
      )}
      <div>
        <span>Delivery</span>
        <b>{delivery ? money(delivery) : <em>Free</em>}</b>
      </div>
      <div className="grand">
        <span>Total</span>
        <b>{money(total)}</b>
      </div>
    </div>
  );
}
export function Status({ children }) {
  const good = ['Paid', 'Collected', 'Delivered', 'Booked', 'Sent', 'Active', 'Live'];
  const bad = ['Cancelled', 'Failed', 'Voided', 'Archived', 'Needs review'];
  return (
    <span
      className={
        'status ' + (good.includes(children) ? 'green' : bad.includes(children) ? 'red' : 'amber')
      }
    >
      <i />
      {children}
    </span>
  );
}
export function ProductBadge({ badge }) {
  return badge ? (
    <span
      className={
        'product-badge ' +
        (badge === 'Bestseller' ? 'best' : badge === 'In season' ? 'season' : 'farm')
      }
    >
      {badge === 'Bestseller' ? <Star size={10} fill="currentColor" /> : <Leaf size={11} />} {badge}
    </span>
  ) : null;
}
export function CheckLine({ children }) {
  return (
    <span className="check-line">
      <Check size={15} />
      {children}
    </span>
  );
}
