import { readFileSync } from 'node:fs';
import { chromium } from '@playwright/test';

const base = (process.env.NOVA_AUDIT_R2_BASE_URL || '').replace(/\/+$/, '');
if (!base.startsWith('https://')) throw new Error('An HTTPS public R2 base URL is required');
const map = JSON.parse(readFileSync(new URL('../r2-asset-map.json', import.meta.url), 'utf8'));
const entries = Object.entries(map).map(([name, key]) => ({
  name, url: base + '/' + key.split('/').map(encodeURIComponent).join('/'), group: 'r2',
}));
if (process.argv.includes('--external-swiss')) {
  const source = readFileSync(new URL('../src/app/swiss-beauty-collection.ts', import.meta.url), 'utf8');
  const paths = [...source.matchAll(/imageUrl:\s*\`\$\{cdn\}([^\`]+)\`/g)].map(match => match[1]);
  for (const [index, path] of paths.entries()) {
    entries.push({ name: 'swiss-cdn-' + (index + 1), url: 'https://swissbeauty.in/cdn/shop' + path, group: 'swiss' });
  }
}

const browser = await chromium.launch({
  executablePath: process.env.NOVA_E2E_BROWSER_EXECUTABLE || undefined,
  headless: true,
});
const results = [];
try {
  const page = await browser.newPage();
  const status = new Map();
  page.on('response', response => status.set(response.url(), response.status()));
  for (let i = 0; i < entries.length; i += 12) {
    const batch = entries.slice(i, i + 12);
    const loaded = await page.evaluate(async urls => Promise.all(urls.map(url => new Promise(resolve => {
      const image = new Image();
      const timer = setTimeout(() => resolve(false), 20000);
      image.onload = () => { clearTimeout(timer); resolve(image.naturalWidth > 0); };
      image.onerror = () => { clearTimeout(timer); resolve(false); };
      image.src = url;
    }))), batch.map(item => item.url));
    batch.forEach((item, index) => results.push({
      name: item.name, group: item.group, loaded: loaded[index], status: status.get(item.url) || null,
    }));
  }
} finally {
  await browser.close();
}
const groups = {};
for (const group of ['r2', 'swiss']) {
  const items = results.filter(item => item.group === group);
  if (items.length) groups[group] = { tested: items.length, loaded: items.filter(item => item.loaded).length,
    failed: items.filter(item => !item.loaded) };
}
console.log(JSON.stringify(groups, null, 2));
process.exitCode = results.some(item => !item.loaded) ? 1 : 0;
