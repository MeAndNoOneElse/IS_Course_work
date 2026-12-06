#!/usr/bin/env node
/**
 * Enforced bundle-size gate for the Angular workspace.
 *
 * Rules (PLAYBOOK §3.4):
 *  - initial JS = <script src> + <link rel="modulepreload" href> entries that
 *    end with `.js` in dist/frontend/browser/index.html;
 *  - initial raw total > 750 kB  -> exit 1;
 *  - initial raw total > 700 kB  -> warning (exit 0);
 *  - every other `.js` file in dist/frontend/browser (maps excluded) is lazy;
 *  - any single lazy file > 250 kB -> exit 1;
 *  - otherwise prints a table and exits 0.
 */
import { existsSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { basename, join, relative } from 'node:path';

const LIMITS = {
  initial: 750 * 1000,
  initialWarning: 700 * 1000,
  lazy: 250 * 1000,
};

const projectRoot = process.cwd();
const browserDir = join(projectRoot, 'dist', 'frontend', 'browser');
const indexPath = join(browserDir, 'index.html');

function fail(message) {
  console.error(`\n[size-report] ERROR: ${message}`);
  process.exit(1);
}

function formatKb(bytes) {
  return `${(bytes / 1000).toFixed(1)} kB`;
}

function isLocalScriptPath(url) {
  if (!url || typeof url !== 'string') {
    return false;
  }
  const trimmed = url.trim();
  if (trimmed.startsWith('http://') || trimmed.startsWith('https://') || trimmed.startsWith('//')) {
    return false;
  }
  if (trimmed.startsWith('data:')) {
    return false;
  }
  const withoutQuery = trimmed.split(/[?#]/, 1)[0];
  return withoutQuery.toLowerCase().endsWith('.js');
}

function resolveAsset(url) {
  const cleaned = url.trim().split(/[?#]/, 1)[0].replace(/^\.?\//, '');
  return join(browserDir, cleaned);
}

function collectInitialEntries(html) {
  const entries = new Set();

  const scriptTag = /<script\b[^>]*>/gi;
  for (const match of html.matchAll(scriptTag)) {
    const src = match[0].match(/\bsrc\s*=\s*["']([^"']+)["']/i);
    if (src && isLocalScriptPath(src[1])) {
      entries.add(src[1]);
    }
  }

  const linkTag = /<link\b[^>]*>/gi;
  for (const match of html.matchAll(linkTag)) {
    const tag = match[0];
    const rel = tag.match(/\brel\s*=\s*["']([^"']+)["']/i);
    if (!rel || rel[1].trim().toLowerCase() !== 'modulepreload') {
      continue;
    }
    const href = tag.match(/\bhref\s*=\s*["']([^"']+)["']/i);
    if (href && isLocalScriptPath(href[1])) {
      entries.add(href[1]);
    }
  }

  return entries;
}

function walkJsFiles(dir) {
  const found = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = join(dir, entry.name);
    if (entry.isDirectory()) {
      found.push(...walkJsFiles(full));
    } else if (entry.isFile() && entry.name.toLowerCase().endsWith('.js')) {
      found.push(full);
    }
  }
  return found;
}

if (!existsSync(indexPath)) {
  fail(`missing ${relative(projectRoot, indexPath)}; run "npm run build" first`);
}

const html = readFileSync(indexPath, 'utf8');
const initialUrls = collectInitialEntries(html);

if (initialUrls.size === 0) {
  fail('no initial JS entries found in dist/frontend/browser/index.html');
}

const initialFiles = [];
for (const url of initialUrls) {
  const file = resolveAsset(url);
  if (!existsSync(file)) {
    fail(`index.html references a missing script: ${url}`);
  }
  initialFiles.push(file);
}

const initialSet = new Set(initialFiles);
const allJsFiles = walkJsFiles(browserDir);
const lazyFiles = allJsFiles.filter((file) => !initialSet.has(file));

const rows = [
  ...initialFiles.map((file) => ({
    file,
    kind: 'initial',
    bytes: statSync(file).size,
  })),
  ...lazyFiles.map((file) => ({
    file,
    kind: 'lazy',
    bytes: statSync(file).size,
  })),
];

rows.sort((a, b) => {
  if (a.kind !== b.kind) {
    return a.kind === 'initial' ? -1 : 1;
  }
  return b.bytes - a.bytes || a.file.localeCompare(b.file);
});

const initialTotal = initialFiles.reduce((sum, file) => sum + statSync(file).size, 0);
const lazyOversized = lazyFiles
  .map((file) => ({ file, bytes: statSync(file).size }))
  .filter((entry) => entry.bytes > LIMITS.lazy)
  .sort((a, b) => b.bytes - a.bytes);

const initialLabel = `initial total (${initialFiles.length} files)`;
const lazyLabel = `lazy files (${lazyFiles.length} files)`;
const nameWidth = Math.max(
  'file'.length,
  ...rows.map((row) => relative(browserDir, row.file).length),
  initialLabel.length,
  lazyLabel.length,
);
const kindWidth = 7;
const sizeWidth = 11;

const pad = (value, width) => String(value).padEnd(width, ' ');
const padStart = (value, width) => String(value).padStart(width, ' ');

console.log('');
console.log(pad('file', nameWidth) + '  ' + pad('type', kindWidth) + '  ' + padStart('size', sizeWidth));
console.log('-'.repeat(nameWidth) + '  ' + '-'.repeat(kindWidth) + '  ' + '-'.repeat(sizeWidth));
for (const row of rows) {
  console.log(
    pad(relative(browserDir, row.file), nameWidth) +
      '  ' +
      pad(row.kind, kindWidth) +
      '  ' +
      padStart(formatKb(row.bytes), sizeWidth),
  );
}
console.log('-'.repeat(nameWidth) + '  ' + '-'.repeat(kindWidth) + '  ' + '-'.repeat(sizeWidth));
console.log(
  pad(initialLabel, nameWidth) +
    '  ' +
    pad('initial', kindWidth) +
    '  ' +
    padStart(formatKb(initialTotal), sizeWidth),
);
console.log(
  pad(lazyLabel, nameWidth) +
    '  ' +
    pad('lazy', kindWidth) +
    '  ' +
    padStart(formatKb(lazyFiles.reduce((sum, file) => sum + statSync(file).size, 0)), sizeWidth),
);
console.log('');

let failed = false;

if (initialTotal > LIMITS.initial) {
  console.error(
    `[size-report] FAIL initial JS ${formatKb(initialTotal)} exceeds ${formatKb(LIMITS.initial)}`,
  );
  failed = true;
} else if (initialTotal > LIMITS.initialWarning) {
  console.warn(
    `[size-report] WARN initial JS ${formatKb(initialTotal)} exceeds warning threshold ${formatKb(LIMITS.initialWarning)} (hard limit ${formatKb(LIMITS.initial)})`,
  );
} else {
  console.log(`[size-report] OK initial JS ${formatKb(initialTotal)} <= ${formatKb(LIMITS.initial)}`);
}

if (lazyOversized.length > 0) {
  for (const entry of lazyOversized) {
    console.error(
      `[size-report] FAIL lazy chunk ${basename(entry.file)} ${formatKb(entry.bytes)} exceeds ${formatKb(LIMITS.lazy)}`,
    );
  }
  failed = true;
} else {
  const largestLazy = lazyFiles.reduce((max, file) => Math.max(max, statSync(file).size), 0);
  console.log(
    `[size-report] OK largest lazy chunk ${formatKb(largestLazy)} <= ${formatKb(LIMITS.lazy)}`,
  );
}

process.exit(failed ? 1 : 0);