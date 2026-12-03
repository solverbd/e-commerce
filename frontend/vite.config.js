import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { readdirSync } from 'node:fs';
// Only deployer-supplied, local assets enter the catalog. No user URLs or remote image requests.
const imageKeys = readdirSync(new URL('./public/images/', import.meta.url))
  .filter((name) => /^[a-z0-9][a-z0-9_-]{0,59}\.webp$/.test(name))
  .map((name) => name.slice(0, -5))
  .sort();
export default defineConfig({
  define: { __MARKET_IMAGES__: JSON.stringify(imageKeys) },
  plugins: [react()],
  server: {
    host: '0.0.0.0',
    port: 5173,
    allowedHosts: ['.e2b.app'],
    proxy: { '/api': { target: 'http://127.0.0.1:8080', changeOrigin: true } },
  },
  preview: {
    host: '0.0.0.0',
    allowedHosts: ['.e2b.app'],
    proxy: { '/api': 'http://127.0.0.1:8080' },
  },
});
