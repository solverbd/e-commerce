import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { CheckCircle2, ShieldCheck, X } from 'lucide-react';
import { productName } from '#shared/brand.js';
import { Blank } from '#shared/ui.jsx';
import Workspace from './Workspace';
import { RepPortal } from './SupportDesk';
import '#shared/controls.css';
import './workspace.css';
import './admin.css';

const portals = {
  staff: 'Administration',
  vendor: 'Shop owner portal',
  desk: 'Representative desk',
};
const route = () => location.hash.slice(1) || 'staff';

function AdminApp() {
  const [portal, setPortal] = useState(route);
  const [toast, setToast] = useState(null);
  const title = Object.hasOwn(portals, portal) ? portals[portal] : 'Workspace not found';
  useEffect(() => {
    const navigate = () => {
      setPortal(route());
      setToast(null);
      window.scrollTo(0, 0);
    };
    // Returning from history must revalidate the staff session, not restore an old workspace.
    const resume = (e) => {
      if (e.persisted) location.reload();
    };
    window.addEventListener('pageshow', resume);
    window.addEventListener('hashchange', navigate);
    return () => {
      window.removeEventListener('pageshow', resume);
      window.removeEventListener('hashchange', navigate);
    };
  }, []);
  useEffect(() => {
    document.title = `${title} · ${productName}`;
  }, [title]);
  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), 3700);
    return () => clearTimeout(timer);
  }, [toast]);
  return (
    <>
      <a
        className="skip"
        href="#admin-main"
        onClick={(e) => {
          e.preventDefault();
          document.getElementById('admin-main')?.focus();
        }}
      >
        Skip to workspace
      </a>
      <header className="admin-bar">
        <div className="shell admin-bar-inner">
          <span className="admin-wordmark">{productName}</span>
          <span className="admin-context">
            <ShieldCheck size={17} />
            {title}
          </span>
        </div>
      </header>
      <main className="shell" id="admin-main" tabIndex="-1">
        {portal === 'staff' || portal === 'vendor' ? (
          <Workspace
            key={portal}
            vendorOnly={portal === 'vendor'}
            notify={(text) => setToast({ text })}
          />
        ) : portal === 'desk' ? (
          <RepPortal />
        ) : (
          <Blank title="Workspace not found">
            Open the workspace address your administrator provided.
          </Blank>
        )}
      </main>
      {toast && (
        <div className="toast" role="status">
          <CheckCircle2 size={18} />
          {toast.text}
          <button aria-label="Dismiss notification" onClick={() => setToast(null)}>
            <X size={16} />
          </button>
        </div>
      )}
    </>
  );
}

createRoot(document.getElementById('root')).render(<AdminApp />);
