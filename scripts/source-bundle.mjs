// Only redistributable project inputs. Never include working data, .env, .git, credentials or dependencies.
import fs from 'node:fs';
import path from 'node:path';
import { zipSync } from 'fflate';
const files = {};
function add(name, nested = false) {
  const base = path.posix.basename(name);
  if (
    nested &&
    (base.startsWith('.') ||
      ['__pycache__', 'node_modules', 'target', 'dist', 'build', 'coverage'].includes(base))
  )
    return;
  const s = fs.lstatSync(name);
  if (s.isSymbolicLink()) return;
  if (s.isDirectory())
    for (const child of fs.readdirSync(name).sort()) add(path.posix.join(name, child), true);
  else if (
    s.isFile() &&
    (!nested ||
      /\.(?:java|properties|sql|jsx?|mjs|ts|css|webp|svg|sh|py|md|ya?ml|html)$/.test(base) ||
      name === 'backend/src/main/resources/seed.json')
  )
    files[name] = new Uint8Array(fs.readFileSync(name));
}
for (const p of [
  'backend/src',
  'backend/pom.xml',
  'admin/index.html',
  'admin/vite.config.js',
  'admin/src',
  'frontend/shared',
  'frontend/src',
  'frontend/public',
  'frontend/index.html',
  'frontend/vite.config.js',
  'scripts',
  'tests',
  'docs',
  '.github/workflows',
  'Dockerfile',
  'compose.yaml',
  'compose.app.yaml',
  '.env.example',
  '.dockerignore',
  '.gitignore',
  'README.md',
  'playwright.config.js',
  'package.json',
  'package-lock.json',
])
  add(p);
const dir = 'backend/target/backup-resources/backup';
fs.mkdirSync(dir, { recursive: true });
fs.writeFileSync(dir + '/project.zip', zipSync(files, { level: 5 }));
