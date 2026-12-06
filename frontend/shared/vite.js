import { defineConfig, normalizePath } from 'vite';
import react from '@vitejs/plugin-react';
import { fileURLToPath } from 'node:url';
import { readdirSync } from 'node:fs';

const path = (relative) => fileURLToPath(new URL(relative, import.meta.url));
// Only deployer-supplied, local assets enter either build.
const images = readdirSync(path('../public/images/'))
  .filter((name) => /^[a-z0-9][a-z0-9_-]{0,59}\.webp$/.test(name))
  .map((name) => name.slice(0, -5))
  .sort();

function canonicalAdminUrl(server) {
  server.middlewares.use((req, res, next) => {
    if (req.url?.split('?', 1)[0] !== '/admin') return next();
    res.writeHead(308, { Location: '/admin/' });
    res.end();
  });
}

export function webClient(app) {
  const admin = app === 'admin';
  const other = normalizePath(path(admin ? '../src/' : '../../admin/src/'));
  // Match the two-host production proxy. This narrows each UI's API surface;
  // authorization is still enforced by Spring, never by a browser or a path alone.
  const groups = admin
    ? 'auth|access|staff|desk|product|vendor-directory'
    : 'store|products|fruits|visits|orders|coupons|payments|support|newsletter|account|vendor-directory';
  const network = {
    host: '0.0.0.0',
    allowedHosts: ['.e2b.app'],
    proxy: {
      [`^/api/(?:v1/)?(?:${groups})(?:[/?]|$)`]: {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
    },
  };
  return defineConfig({
    appType: 'mpa', // Never serve the marketplace document as a fallback for a staff URL.
    base: admin ? '/admin/' : '/',
    publicDir: path('../public/'),
    cacheDir: path(`../../node_modules/.vite-${app}`),
    define: { __MARKET_IMAGES__: JSON.stringify(images) },
    plugins: [
      react(),
      {
        name: 'independent-client-entries',
        apply: 'build',
        moduleParsed({ id }) {
          if (normalizePath(id).startsWith(other))
            this.error(
              `${app} must not import the other app's source. Move shared components to frontend/shared.`,
            );
        },
      },
      admin && {
        name: 'canonical-admin-url',
        configureServer: canonicalAdminUrl,
        configurePreviewServer: canonicalAdminUrl,
      },
    ],
    server: { ...network, port: admin ? 5174 : 5173 },
    preview: { ...network, port: admin ? 4174 : 4173 },
  });
}
