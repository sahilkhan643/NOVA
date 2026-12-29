import { spawnSync } from 'node:child_process';
import { existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const apiRoot = JSON.stringify(process.env.NOVA_API_ROOT ?? 'http://localhost:8081/api/v1');
const r2BaseUrl = (process.env.NOVA_R2_PUBLIC_BASE_URL
  || process.env.R2_PUBLIC_BASE_URL
  || process.env.R2_PUBLIC_URL
  || '').replace(/\/+$/, '');
const assetMapPath = join(process.cwd(), 'r2-asset-map.json');
const distPath = join(process.cwd(), 'dist');
const assetMap = existsSync(assetMapPath) ? JSON.parse(readFileSync(assetMapPath, 'utf8')) : {};
const mapDefine = JSON.stringify(assetMap);
const baseDefine = JSON.stringify(r2BaseUrl);

// The storefront also builds some asset URLs dynamically (category slugs and
// contact-sheet crops), so expose only verified R2 paths as compile-time data.
const angularResult = spawnSync(process.execPath, [
  'node_modules/@angular/cli/bin/ng.js',
  'build',
  '--output-path',
  'dist',
  '--define',
  `NOVA_API_ROOT=${apiRoot}`,
  '--define',
  `NOVA_R2_ASSET_MAP=${mapDefine}`,
  '--define',
  `NOVA_R2_PUBLIC_BASE_URL=${baseDefine}`,
], { stdio: 'inherit' });

if (angularResult.error) throw angularResult.error;
if (angularResult.status !== 0) process.exit(angularResult.status ?? 1);

if (r2BaseUrl.startsWith('https://') && Object.keys(assetMap).length && existsSync(distPath)) {
  const encodeKey = (key) => key.split('/').map(encodeURIComponent).join('/');
  const replacements = Object.entries(assetMap).map(([localPath, objectKey]) => [
    `/assets/${localPath}`,
    `${r2BaseUrl}/${encodeKey(objectKey)}`,
  ]);
  const rewriteFiles = (directory) => {
    for (const entry of readdirSync(directory, { withFileTypes: true })) {
      const path = join(directory, entry.name);
      if (entry.isDirectory()) {
        rewriteFiles(path);
      } else if (/\.(?:html|js|mjs|css|json)$/i.test(entry.name)) {
        let content = readFileSync(path, 'utf8');
        for (const [localUrl, r2Url] of replacements) {
          content = content.split(localUrl).join(r2Url);
          content = content.split(localUrl.slice(1)).join(r2Url);
        }
        writeFileSync(path, content);
      }
    }
  };
  rewriteFiles(distPath);
  console.log(`Rewrote verified static asset references to R2 (${replacements.length} local paths).`);
}
