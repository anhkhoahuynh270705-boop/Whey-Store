// Visual smoke audit against built applications. All API requests are mocked;
// no requests or mutations reach a running backend. Requires Chrome/Edge.
import { createServer } from 'node:http';
import { readFile, writeFile, mkdir, mkdtemp } from 'node:fs/promises';
import { resolve, extname, join } from 'node:path';
import { tmpdir } from 'node:os';
import { spawn } from 'node:child_process';
const pause = ms => new Promise(r => setTimeout(r, ms));
const output = await mkdtemp(join(tmpdir(), 'gymstore-responsive-'));
const profile = join(output, 'browser');
await mkdir(profile);
const servers = [];
const apps = ['whey-store', 'admin', 'staff'];
const ports = [];
for (const app of apps) {
  const root = resolve('dist', app, 'browser');
  const server = createServer(async (req, res) => {
    try {
      let file = resolve(root, '.' + new URL(req.url, 'http://localhost').pathname);
      if (!file.startsWith(root + '\\') && !file.startsWith(root + '/') && file !== root) throw Error('path');
      let data;
      try { data = await readFile(file); } catch { file = join(root, 'index.html'); data = await readFile(file); }
      res.setHeader('Content-Type', ({ '.js': 'text/javascript', '.css': 'text/css', '.html': 'text/html', '.svg': 'image/svg+xml' })[extname(file)] || 'application/octet-stream');
      res.end(data);
    } catch { res.writeHead(404).end(); }
  });
  await new Promise(r => server.listen(0, '127.0.0.1', r));
  servers.push(server); ports.push(server.address().port);
}
const browser = spawn(process.env.BROWSER_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', [
  '--headless=new', '--no-first-run', '--no-default-browser-check', '--disable-background-networking',
  '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank',
], { windowsHide: true, stdio: 'ignore' });
let ws;
try {
  let port;
  for (let i = 0; i < 80; i++) {
    try { port = (await readFile(join(profile, 'DevToolsActivePort'), 'utf8')).split('\n')[0]; break; } catch { await pause(100); }
  }
  if (!port) throw Error('Browser did not start; set BROWSER_PATH to Chrome or Edge');
  const targets = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
  ws = new WebSocket(targets.find(t => t.type === 'page').webSocketDebuggerUrl);
  await new Promise(r => ws.addEventListener('open', r, { once: true }));
  let seq = 0, role = 'CUSTOMER';
  const pending = new Map();
  const errors = [];
  const command = (method, params = {}) => new Promise((resolve, reject) => {
    const id = ++seq; pending.set(id, { resolve, reject }); ws.send(JSON.stringify({ id, method, params }));
  });
  const product = { id: 1, name: 'Whey Protein Premium Chocolate 2kg', slug: 'whey-test', description: 'Sản phẩm kiểm tra responsive', brandId: 1, brandName: 'Gainova', categoryId: 1, categoryName: 'Whey Protein', price: 1250000, salePrice: null, status: 'ACTIVE', images: [], flavors: 'Chocolate', weights: '2000', weightGrams: 2000, createdAt: '2026-12-01T10:00:00' };
  const user = { id: 'test-user', userId: 'test-user', username: 'test', fullName: 'Nguyễn Văn Khách Hàng', email: 'customer.long.email@example.com', phone: '0901234567', address: '123 Đường Nguyễn Văn Linh, Thành phố Hồ Chí Minh', roles: ['CUSTOMER'], role: 'CUSTOMER', status: 'ACTIVE' };
  const order = { id: 1, orderNumber: 'GS-RESPONSIVE123', userId: user.id, userFullName: user.fullName, userEmail: user.email, paymentMethod: 'BANK_TRANSFER', status: 'PENDING', totalAmount: 2500000, shippingAddress: user.address, createdAt: '2026-12-01T10:00:00', items: [{ productId: 1, productName: product.name, quantity: 2, unitPrice: 1250000, subtotal: 2500000 }], statusHistory: [{ status: 'PENDING', note: 'Đã đặt hàng', createdAt: '2026-12-01T10:00:00' }] };
  const page = items => ({ content: items, totalElements: items.length, totalPages: 1, size: 20, page: 0, last: true });
  function fixture(path) {
    if (path.endsWith('/auth/session')) return { ...user, authenticated: true, roles: [role] };
    if (path.includes('/auth/profile')) return user;
    if (path.includes('membership')) return { tier: 'BRONZE', totalPoints: 0, discountPercent: 0 };
    if (path.includes('/admin/users')) return /\/users$/.test(path) ? [user] : user;
    if (path.includes('/branches')) {
      const branch = { id: 1, code: 'HCM', name: 'Chi nhánh Thành phố Hồ Chí Minh', address: user.address, phone: user.phone, email: user.email, managerName: user.fullName, active: true, createdAt: '2026-12-01T08:00:00', updatedAt: '2026-12-05T08:00:00' };
      return /\/branches\/\d+$/.test(path) ? branch : [branch];
    }
    if (path.includes('/categories') || path.includes('/brands')) return [{ id: 1, name: 'Gainova', slug: 'gainova' }];
    if (path.includes('/products')) return /\/products$/.test(path) ? page([product, { ...product, id: 2 }]) : product;
    if (path.includes('/inventory')) return path.endsWith('/availability') ? { availableQty: 20 } : [{ productId: 1, productName: product.name, availableQty: 20, reservedQty: 2, quantity: 22 }];
    if (path.includes('/orders')) {
      const orders = process.env.AUDIT_ORDER_STATUSES ? process.env.AUDIT_ORDER_STATUSES.split(',').map((status, index) => ({ ...order, id: index + 1, orderNumber: 'GAINOVA-' + (index + 1), status })) : [order];
      return /\/orders(?:\/all)?$/.test(path) ? page(orders) : order;
    }
    if (path.includes('/cart')) return { cartOwner: user.id, totalQuantity: 2, totalAmount: 2500000, items: [{ productId: 1, name: product.name, price: 1250000, quantity: 2, availableQty: 20 }] };
    if (path.includes('/bank-info')) return { bankName: 'Techcombank', accountNumber: '0123456789', accountHolder: 'NGUYEN VAN A', amount: 2500000, transferContent: 'GYMSTORE GS-RESPONSIVE123' };
    if (path.includes('unread')) return 0;
    if (path.includes('/notifications')) return [];
    return {};
  }
  ws.addEventListener('message', async event => {
    const msg = JSON.parse(event.data);
    if (msg.id) { const p = pending.get(msg.id); pending.delete(msg.id); msg.error ? p?.reject(msg.error) : p?.resolve(msg.result); }
    if (msg.method === 'Runtime.exceptionThrown') errors.push(msg.params.exceptionDetails.exception?.description || msg.params.exceptionDetails.text);
    if (msg.method === 'Fetch.requestPaused') {
      const { requestId, request } = msg.params;
      const url = new URL(request.url);
      if (url.pathname.startsWith('/api/')) {
        await command('Fetch.fulfillRequest', { requestId, responseCode: 200, responseHeaders: [
          { name: 'Content-Type', value: 'application/json' },
          { name: 'Access-Control-Allow-Origin', value: request.headers.Origin || '*' },
          { name: 'Access-Control-Allow-Credentials', value: 'true' },
          { name: 'Access-Control-Allow-Headers', value: 'content-type,x-cart-id' },
          { name: 'Access-Control-Allow-Methods', value: 'GET,POST,PUT,DELETE,OPTIONS' },
        ], body: Buffer.from(JSON.stringify(fixture(url.pathname))).toString('base64') });
      } else if (url.hostname === '127.0.0.1' || url.protocol === 'data:') {
        await command('Fetch.continueRequest', { requestId });
      } else await command('Fetch.failRequest', { requestId, errorReason: 'BlockedByClient' });
    }
  });
  await command('Page.enable'); await command('Runtime.enable');
  await command('Network.enable');
  await command('Network.setBlockedURLs', { urls: ['ws://*', 'wss://*'] });
  await command('Fetch.enable', { patterns: [{ urlPattern: '*' }] });
  const evaluate = async expression => (await command('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })).result.value;
  const paths = [
    ['/profile', '/home', '/products', '/products/whey-test', '/cart', '/checkout', '/orders', '/orders/1', '/orders/1/payment', '/login', '/unauthorized'],
    ['/dashboard', '/products', '/products/create', '/products/1/edit', '/products/1', '/orders', '/orders/1', '/inventory', '/branches', '/branches/1', '/branches/1/edit', '/reports', '/users', '/users/test-user', '/users/test-user/edit'],
    ['/dashboard', '/orders', '/orders/1', '/inventory', '/customers'],
  ];
  const results = [];
  const widths = (process.env.AUDIT_WIDTHS || '360,390,768,820,1024,1440').split(',').map(Number);
  for (let i = 0; i < apps.length; i++) {
    if (process.env.AUDIT_APP && !process.env.AUDIT_APP.split(',').includes(apps[i])) continue;
    role = ['CUSTOMER', 'ADMIN', 'STAFF'][i];
    for (const width of widths) {
      await command('Emulation.setDeviceMetricsOverride', { width, height: width < 600 ? 844 : 1024, deviceScaleFactor: 1, mobile: false });
      for (const path of paths[i]) {
        if (process.env.AUDIT_PATH_PREFIX && !path.startsWith(process.env.AUDIT_PATH_PREFIX)) continue;
        if (process.env.AUDIT_PATHS && !process.env.AUDIT_PATHS.split(',').includes(path)) continue;
        errors.length = 0;
        await command('Page.navigate', { url: `http://127.0.0.1:${ports[i]}${path}` });
        await pause(650);
        const data = await evaluate(`(() => {
          const roots = [document.documentElement, ...document.querySelectorAll('.admin-content,.staff-content,.main-content')];
          const overflow = roots.filter(e => e.scrollWidth > e.clientWidth + 2).map(e => ({node:e.className||e.tagName,width:e.clientWidth,scroll:e.scrollWidth}));
          const offenders = [...document.querySelectorAll('body *')].filter(e => { const r=e.getBoundingClientRect(); return r.width && r.right > innerWidth+2 && !e.closest('.table-scroll,.table-responsive,.table-wrap,.sidebar,.progress-card'); }).slice(0,8).map(e=>e.tagName+'.'+e.className);
          const alignmentIssues = [...document.querySelectorAll('.data-table th,.data-table td')].flatMap(cell => {
            const style = getComputedStyle(cell);
            const expected = cell.classList.contains('td-center') ? 'center' : cell.classList.contains('td-right') ? 'right' : null;
            const issues = expected && style.textAlign !== expected ? [cell.tagName + ': expected ' + expected + ', got ' + style.textAlign] : [];
            if (cell.classList.contains('technical-id-masked') && Math.abs(parseFloat(getComputedStyle(cell, '::after').left) - parseFloat(style.paddingLeft)) > 1) issues.push('ID mask does not align with cell padding');
            return issues;
          });
          const badges = [...document.querySelectorAll('.badge,.status-badge,.status-pill')].map(e => ({ label:e.textContent.trim(), color:getComputedStyle(e).color, background:getComputedStyle(e).backgroundColor }));
          return {overflow,offenders,alignmentIssues,badges,title:document.querySelector('h1')?.textContent, path:location.pathname};
        })()`);
        results.push({ app: apps[i], width, path, ...data, errors: [...errors] });
        if (data?.overflow.length) console.log('OVERFLOW', apps[i], width, path, JSON.stringify(data));
        if (path === '/dashboard' && width === 390) {
          await evaluate(`document.querySelector('[data-sidebar-toggle]')?.click()`); await pause(250);
          const opened = await evaluate(`document.querySelector('#portal-navigation')?.getBoundingClientRect().left === 0 && document.querySelector('[data-sidebar-toggle]')?.getAttribute('aria-expanded') === 'true'`);
          await command('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape' }); await pause(250);
          const closed = await evaluate(`document.querySelector('[data-sidebar-toggle]')?.getAttribute('aria-expanded') === 'false'`);
          if (!opened || !closed) throw Error('Drawer failed: '+apps[i]);
        }
        if ((width === 1440 && ['/profile','/orders','/inventory'].includes(path)) || (width === 390 && (['/profile','/home','/dashboard','/checkout'].includes(path) || path.startsWith('/branches')))) {
          const shot = await command('Page.captureScreenshot');
          await writeFile(join(output, apps[i]+'-'+path.slice(1).replaceAll('/', '-')+'.png'), Buffer.from(shot.data,'base64'));
        }
      }
      console.log('Checked', apps[i], width);
    }
  }
  await writeFile(join(output, 'report.json'), JSON.stringify(results, null, 2));
  console.log('REPORT', output, 'pages', results.length, 'overflow', results.filter(r=>r.overflow?.length).length, 'runtimeErrors', results.filter(r=>r.errors.length).length);
  if (results.some(r => r.overflow?.length || r.errors.length || r.alignmentIssues?.length)) process.exitCode = 1;
} finally {
  ws?.close(); browser.kill(); servers.forEach(s=>s.close());
}
