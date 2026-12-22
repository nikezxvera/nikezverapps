/* Browser test of the map page with a made-up route server and no internet: trips with stops, leaving navigation, a slow style server.
   Run: node tools/nav.e2e.js   (needs Playwright and Chromium) */
const http = require('http'), fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const ROOT = path.join(__dirname, '..');
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml', '.png': 'image/png', '.webp': 'image/webp', '.json': 'application/json', '.webmanifest': 'application/manifest+json' };
let bad = 0;
const check = (what, ok, extra = '') => { console.log((ok ? 'ok   ' : 'FAIL ') + what + (extra !== '' ? ' | ' + extra : '')); if (!ok) bad++; };

/* A straight road going east from A: metres along it <-> coordinates. */
const LAT = 3.07, LON = 101.5, M = 111320 * Math.cos(LAT * Math.PI / 180);
const at = (m, side = 0) => [LON + m / M, LAT + side / 110540];
const toM = lon => (lon - LON) * M;
/* The fake route server: one leg per pair of points, on the road, with a point every 20 m and one turn in the middle of each leg. */
function osrm(coords) {
  const xs = coords.map(c => toM(c[0])), legs = [], line = [];
  for (let i = 0; i + 1 < xs.length; i++) {
    const a = xs[i], b = xs[i + 1], mid = (a + b) / 2, d = Math.abs(b - a);
    for (let k = 0; k <= Math.ceil(d / 20); k++) line.push(at(a + (b - a) * Math.min(1, k * 20 / d)));
    const st = (type, x, dist, modifier) => ({ name: 'Jalan ' + type, distance: dist, duration: dist / 12, maneuver: { type, modifier, location: at(x) } });
    legs.push({ distance: d, duration: d / 12, steps: [st('depart', a, d / 2), st('turn', mid, d / 2, 'left'), st('arrive', b, 0)] });
  }
  const distance = legs.reduce((s, l) => s + l.distance, 0);
  return { code: 'Ok', routes: [{ distance, duration: distance / 12, legs, geometry: { type: 'LineString', coordinates: line } }] };
}
const STYLE = { version: 8, glyphs: 'https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf', sources: { openmaptiles: { type: 'vector', tiles: ['https://tiles.openfreemap.org/none/{z}/{x}/{y}.pbf'], maxzoom: 14 } }, layers: [{ id: 'background', type: 'background', paint: { 'background-color': '#111' } }] };

(async () => {
  const srv = http.createServer((q, r) => { const f = path.join(ROOT, decodeURIComponent(new URL(q.url, 'http://x').pathname).replace(/\/$/, '/index.html')); fs.readFile(f, (e, b) => { r.writeHead(e ? 404 : 200, { 'content-type': TYPES[path.extname(f)] || 'application/octet-stream' }); r.end(e ? '' : b); }); }).listen(0);
  const base = 'http://localhost:' + srv.address().port + '/index.html';
  const b = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-unsafe-swiftshader'] });
  async function open({ styleDelay = 0, styleFails = false } = {}) {
    const ctx = await b.newContext({ viewport: { width: 390, height: 844 }, geolocation: { latitude: LAT, longitude: LON }, permissions: ['geolocation'], serviceWorkers: 'block' });
    const p = await ctx.newPage(), asked = [], state = { online: true, styleFails };
    p.on('pageerror', e => { bad++; console.log('FAIL page error | ' + e.message); });
    await p.route(u => !u.href.startsWith('http://localhost') && !u.href.startsWith('blob:') && !u.href.startsWith('data:'), async rt => {
      const u = new URL(rt.request().url()), json = o => rt.fulfill({ status: 200, contentType: 'application/json', headers: { 'access-control-allow-origin': '*' }, body: JSON.stringify(o) });
      if (!state.online) return rt.abort();
      if (u.pathname.endsWith('.pbf')) return rt.fulfill({ status: 204, headers: { 'access-control-allow-origin': '*' } });
      if (u.host.includes('openfreemap')) { if (state.styleFails) return rt.abort(); await new Promise(z => setTimeout(z, styleDelay)); return json(STYLE).catch(() => {}); }
      if (u.pathname.includes('/route/v1/')) { const pts = u.pathname.split('/').pop().split(';').map(s => s.split(',').map(Number)); asked.push(pts); return json(osrm(pts)); }
      if (u.host.includes('open-meteo')) return json({ utc_offset_seconds: 0, hourly: { time: [new Date().toISOString().slice(0, 13) + ':00'], temperature_2m: [30], precipitation_probability: [10], precipitation: [0], weather_code: [1] } });
      if (u.host.includes('overpass')) return json({ elements: [] });
      return json({});
    });
    await p.addInitScript(() => { window.__said = []; const real = navigator.geolocation.watchPosition.bind(navigator.geolocation); navigator.geolocation.watchPosition = (...a) => { window.__geoAt = performance.now(); return real(...a); };
      window.AndroidTTS = { ready: () => true, stop() {}, speak: j => window.__said.push(JSON.parse(j).map(s => s.text).join('')) }; });
    await p.goto(base);
    return { p, ctx, asked, state };
  }
  const drive = (p, from, to, step, side = 0) => p.evaluate(async ([from, to, step, side, LAT, LON, M]) => {
    for (let m = from; m <= to; m += step) { window.__t = (window.__t || Date.now()) + 1000; window.__mac.onPos(LAT + side / 110540, LON + m / M, 8, window.__t, 12); await new Promise(r => setTimeout(r, 4)); if (!window.__mac.nav.active) return m; }
    return -1;
  }, [from, to, step, side, LAT, LON, M]);
  const start = async (p, stops, end) => {
    await p.waitForFunction(() => window.__mac && window.__mac.getMe());
    await p.evaluate(async ([stops, end]) => { const { nav, selectPlace } = window.__mac; const pt = (c, n) => ({ name: n, sub: '', lat: c[1], lon: c[0] });
      await selectPlace(pt(end, 'End')); nav.wps.push(...stops.map((s, i) => pt(s, 'Stop ' + (i + 1)))); document.querySelector('#modeSwitch [data-mode=car]').click(); }, [stops, end]);
    await p.waitForFunction(n => window.__mac.nav.routes[0] && window.__mac.nav.routes[0].legs.length === n, stops.length + 1);
    await p.click('#startNav');
  };
  const said = p => p.evaluate(() => window.__said.join(' | '));

  const runs = [];
  for (const step of [10, 50]) runs.push(async () => {
    const { p, ctx } = await open();
    await start(p, [at(1000)], at(2000));
    check(`fix every ${step} m: still driving after stop 1`, await drive(p, 0, 1100, step) === -1);
    check(`fix every ${step} m: stop 1 is announced once`, (await said(p)).split('Stop 1 reached').length === 2, (await said(p)).slice(-160));
    const end = await drive(p, 1100, 2100, step);
    check(`fix every ${step} m: ends at the destination`, end >= 1950 && end <= 2000, end);
    await ctx.close();
  });
  runs.push(async () => { const { p, ctx } = await open();   // the shop stands 30 m from the road: the route server puts the arrival on the road
    await start(p, [at(1000, 30)], at(2000));
    await drive(p, 0, 1100, 10);
    check('a stop 30 m off the road still counts', (await said(p)).includes('Stop 1 reached')); await ctx.close(); });
  runs.push(async () => { const { p, ctx, asked } = await open();
    await start(p, [at(1000)], at(3000));
    await drive(p, 0, 1200, 10); const before = asked.length;
    await drive(p, 1210, 1290, 10, 200); await p.waitForTimeout(400);
    check('a new route after stop 1 asks for two points', asked.length === before + 1 && asked[asked.length - 1].length === 2, JSON.stringify(asked.slice(before).map(a => a.length)));
    await drive(p, 1300, 1500, 10);
    check('still driving on the new route', await p.evaluate(() => window.__mac.nav.active)); await ctx.close(); });
  runs.push(async () => { const { p, ctx, state } = await open();
    await start(p, [at(1000)], at(2000)); state.online = false;
    const d1 = await p.textContent('#tripDist'); await drive(p, 0, 700, 10); const d2 = await p.textContent('#tripDist');
    check('without internet the guidance goes on', d1 !== d2 && await p.evaluate(() => window.__mac.nav.idx) === 1, d1 + ' -> ' + d2); await ctx.close(); });
  runs.push(async () => { const { p, ctx } = await open();
    await start(p, [], at(2000)); await drive(p, 0, 200, 10); await p.evaluate(() => { document.querySelector('#along').hidden = false; });
    const r = await p.evaluate(() => ({ took: window.__macBack(), hidden: ['#along', '#navBanner', '#tripBar'].map(s => document.querySelector(s).hidden), active: window.__mac.nav.active, dest: !!window.__mac.nav.dest }));
    check('back leaves navigation and hides every driving panel', r.took && r.hidden.every(Boolean) && !r.active, JSON.stringify(r));
    check('the route stays open after back', r.dest && await p.evaluate(() => window.__mac.nav.routes.length === 1)); await ctx.close(); });
  runs.push(async () => { const { p, ctx } = await open({ styleDelay: 3000 });
    await p.waitForFunction(() => window.__mac && window.__mac.map); const t = await p.evaluate(() => [performance.now(), window.__geoAt]);
    const boot = await p.evaluate(() => performance.getEntriesByType('navigation')[0].responseEnd);
    check('slow style server: map and location start at once', t[1] - boot < 1500 && t[0] - boot < 2500, t.map(x => Math.round(x - boot)).join(' / '));
    await start(p, [], at(2000)); await p.waitForFunction(() => window.__mac.map.getLayer('background'), null, { timeout: 8000 }); await p.waitForTimeout(300);
    const s = await p.evaluate(() => { const m = window.__mac.map; return { route: !!m.getLayer('route-main'), src: !!m.getSource('routes'), pins: document.querySelectorAll('.pin').length, active: window.__mac.nav.active }; });
    check('route and pins are still there when the style arrives', s.route && s.src && s.pins === 1 && s.active, JSON.stringify(s)); await ctx.close(); });
  runs.push(async () => { const { p, ctx, state } = await open({ styleFails: true });
    await p.waitForFunction(() => /offline/.test(document.querySelector('#toast').textContent)); check('no style: the page says the map is offline', true);
    state.styleFails = false; await p.evaluate(() => window.dispatchEvent(new Event('online')));
    await p.waitForFunction(() => window.__mac.map.getLayer('background'), null, { timeout: 5000 }).then(() => check('the map comes back with the network', true), () => check('the map comes back with the network', false)); await ctx.close(); });
  const next = async () => { while (runs.length) { const r = runs.shift(); try { await r(); } catch (e) { bad++; console.log('FAIL ' + e.message.split('\n')[0]); } } };
  await Promise.all([next(), next(), next(), next()]);
  await b.close(); srv.close();
  console.log(bad ? bad + ' FAILED' : 'ALL OK'); process.exit(bad ? 1 : 0);
})();
