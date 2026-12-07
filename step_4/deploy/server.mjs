#!/usr/bin/env node
/**
 * Раздача собранного SPA (step_4/frontend/dist/frontend) со SPA-fallback:
 * любые некорневые пути отдают index.html, чтобы работали прямые ссылки
 * (/search, /app/...). Запуск: node server.mjs --port 8080 [--root ../frontend/dist/frontend]
 */
import { createServer } from 'node:http';
import { createReadStream, existsSync, statSync } from 'node:fs';
import { extname, join, normalize, resolve } from 'node:path';
import process from 'node:process';

const args = process.argv.slice(2);
function argValue(name, fallback) {
  const index = args.indexOf(name);
  return index >= 0 && args[index + 1] ? args[index + 1] : fallback;
}

const port = Number(argValue('--port', '8080'));
const root = resolve(argValue('--root', '../frontend/dist/frontend'));

if (!existsSync(join(root, 'index.html'))) {
  console.error(`[gp] index.html не найден в ${root}; соберите фронт (ng build) и укажите --root`);
  process.exit(1);
}

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.gif': 'image/gif',
  '.ico': 'image/x-icon',
  '.woff': 'font/woff',
  '.woff2': 'font/woff2',
  '.ttf': 'font/ttf',
  '.map': 'application/json',
};

createServer((request, response) => {
  try {
    const url = new URL(request.url ?? '/', `http://localhost:${port}`);
    let pathname = decodeURIComponent(url.pathname);
    if (pathname.includes('..')) {
      response.writeHead(400).end('Bad request');
      return;
    }
    let file = normalize(join(root, pathname === '/' ? 'index.html' : pathname));
    if (!file.startsWith(root)) {
      response.writeHead(403).end('Forbidden');
      return;
    }
    if (!existsSync(file) || statSync(file).isDirectory()) {
      // SPA fallback: несуществующие пути отдают index.html.
      file = join(root, 'index.html');
    }
    response.writeHead(200, {
      'Content-Type': MIME[extname(file).toLowerCase()] ?? 'application/octet-stream',
      'Cache-Control': extname(file) === '.html' ? 'no-cache' : 'max-age=86400',
    });
    createReadStream(file).pipe(response);
  } catch (error) {
    response.writeHead(500).end('Internal error');
    console.error('[gp] ошибка раздачи:', error);
  }
}).listen(port, '0.0.0.0', () => {
  console.log(`[gp] фронт раздаётся на http://0.0.0.0:${port} из ${root}`);
});
