const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '../frontend/dist/frontend/browser');
const types = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8', '.json': 'application/json',
  '.svg': 'image/svg+xml', '.png': 'image/png', '.webp': 'image/webp',
  '.ico': 'image/x-icon', '.woff2': 'font/woff2'
};
if (!fs.existsSync(path.join(root, 'index.html'))) {
  throw new Error('Compiler Angular avant de démarrer la démonstration.');
}

const server = http.createServer((request, response) => {
  let url;
  try { url = new URL(request.url, 'http://localhost:4200'); }
  catch { response.writeHead(400).end(); return; }
  if (url.pathname === '/api' || url.pathname.startsWith('/api/')) {
    const upstream = http.request({
      hostname: '127.0.0.1', port: 8080, path: request.url, method: request.method,
      headers: { ...request.headers, host: 'localhost:8080' }
    }, result => {
      response.writeHead(result.statusCode, result.headers);
      result.on('error', () => response.destroy());
      result.pipe(response);
    });
    upstream.on('error', () => {
      if (!response.headersSent) response.writeHead(502, { 'Content-Type': 'application/json' });
      response.end(JSON.stringify({ message: 'Backend de démonstration indisponible.' }));
    });
    upstream.setTimeout(30000, () => upstream.destroy());
    request.on('aborted', () => upstream.destroy());
    request.pipe(upstream);
    return;
  }
  if (!['GET', 'HEAD'].includes(request.method)) {
    response.writeHead(405).end();
    return;
  }
  let pathname;
  try { pathname = decodeURIComponent(url.pathname); }
  catch { response.writeHead(400).end(); return; }
  let file = path.resolve(root, '.' + pathname);
  if (file !== root && !file.startsWith(root + path.sep)) {
    response.writeHead(403).end();
    return;
  }
  if (!path.extname(pathname)) file = path.join(root, 'index.html');
  fs.stat(file, (error, stat) => {
    if (error || !stat.isFile()) { response.writeHead(404).end(); return; }
    response.writeHead(200, {
      'Content-Type': types[path.extname(file)] || 'application/octet-stream',
      'Cache-Control': 'no-store',
      'X-Content-Type-Options': 'nosniff'
    });
    if (request.method === 'HEAD') { response.end(); return; }
    const stream = fs.createReadStream(file);
    stream.on('error', () => response.destroy());
    stream.pipe(response);
  });
});
server.on('error', error => { console.error(error.code); process.exitCode = 1; });
server.listen(4200, '127.0.0.1', () => console.log('Démonstration Angular sur http://localhost:4200'));
