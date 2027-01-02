/* Maps and Cats — maps with no sign-up. MapLibre + OpenFreeMap, Photon/Nominatim search, OSRM routing.
   Search is fully open source: it only asks the internet for an address, coordinates and routes. */
(() => {
'use strict';

const APP_VERSION = '3.1.0';
/* The log catcher: lines go to the shell's diagnostic log (shared only when you tap Share in About). No places, no searches. */
const diag = (tag, msg) => { try { const t = window.AndroidTrio; if (t && t.diagLog) t.diagLog(tag, String(msg)); } catch {} };
window.addEventListener('error', e => diag('js-error', (e.message || '') + ' @' + (e.filename || '').split('/').pop() + ':' + e.lineno));
window.addEventListener('unhandledrejection', e => diag('js-reject', e.reason && e.reason.message ? e.reason.message : e.reason));
(() => { const f = window.fetch; if (!f) return; window.fetch = function (u) {
  const host = (() => { try { return new URL(String(u && u.url || u), location.href).host; } catch { return '?'; } })();
  return f.apply(this, arguments).then(r => { if (!r.ok) diag('net', host + ' HTTP ' + r.status); return r; }, e => { diag('net', host + ' ' + e); throw e; });
}; })();
/* This project moved house: ask the new address first, the old one if it does not answer. */
const REPOS = ['nikezxvera/nikezverapps', 'VK-VfX/nikezverapps'];
diag('start', 'page ' + APP_VERSION + ' ' + navigator.userAgent.replace(/^.*?\(/, '(').slice(0, 80));
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const KL = [3.139, 101.687]; // [lat, lon] fallback view until we get a fix

/* ================= state ================= */
const KEY = 'mapsandcats.v1', RKEY = 'mapsandcats.routes';
const S = Object.assign({
  theme: 'dark', speedo: true, meowAt: 80, catVoice: true, limitSign: true, weight: 65, sim: false, xp: 0, caught: 0, avoidHw: false,
  voice: { on: true, name: '' },
  servers: { photon: '', nominatim: '', osrm: '' },
  saved: { home: null, work: null, favs: [] }, recents: [], trips: [], country: null, streak: null,
  commute: { on: false, out: '08:00', back: '18:00', trip: 40, weekdays: true, seen: {} },
  festive: true, festiveDoom: true, festiveSnow: true,   // Festive 2026 switches (docs/FESTIVE.md); old saves without them read as on
}, (() => { try { return JSON.parse(localStorage.getItem(KEY)) || {}; } catch { return {}; } })());
S.voice = Object.assign({ on: true, name: '' }, S.voice);
S.servers = Object.assign({ photon: '', nominatim: '', osrm: '' }, S.servers); delete S.servers.traffic; delete S.traffic; delete S.trafficKey; delete S.trafficProv;
S.saved = Object.assign({ home: null, work: null, favs: [] }, S.saved);
S.streak = Object.assign(newStreak(), S.streak);
S.commute = Object.assign({ on: false, out: '08:00', back: '18:00', trip: 40, weekdays: true, seen: {} }, S.commute);
const save = () => { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch {} clearTimeout(window.__cT); window.__cT = setTimeout(() => { try { syncNativeCommute(); } catch {} try { pushNativeEnv(); } catch {} }, 1500); };

let me = null;           // {lat, lon, acc, ts}
let following = false;
/* The map keeps you in view until you move it yourself. */
function follow(on) { following = on; document.body.classList.toggle('following', on); $('#locateBtn').setAttribute('aria-pressed', String(on)); }
const session = { dist: 0, cats: 0, xpRem: 0, lastSlow: 0, anchor: null };

/* ================= helpers ================= */
const R = 6371000, rad = d => d * Math.PI / 180, deg = r => r * 180 / Math.PI;
function dist(a, b) { // haversine, a/b = [lat, lon]
  const dLat = rad(b[0] - a[0]), dLon = rad(b[1] - a[1]);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a[0])) * Math.cos(rad(b[0])) * Math.sin(dLon / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}
function offset(p, meters, bearingRad) {
  const d = meters / R, lat1 = rad(p[0]), lon1 = rad(p[1]);
  const lat2 = Math.asin(Math.sin(lat1) * Math.cos(d) + Math.cos(lat1) * Math.sin(d) * Math.cos(bearingRad));
  const lon2 = lon1 + Math.atan2(Math.sin(bearingRad) * Math.sin(d) * Math.cos(lat1), Math.cos(d) - Math.sin(lat1) * Math.sin(lat2));
  return [deg(lat2), deg(lon2)];
}
// distance from point to segment, in metres (local equirectangular projection — fine at street scale)
function distToSeg(p, a, b) {
  const k = Math.cos(rad(p[0])) * 111320, m = 110540;
  const px = (p[1] - a[1]) * k, py = (p[0] - a[0]) * m, bx = (b[1] - a[1]) * k, by = (b[0] - a[0]) * m;
  const L = bx * bx + by * by, t = L ? Math.max(0, Math.min(1, (px * bx + py * by) / L)) : 0;
  return Math.hypot(px - t * bx, py - t * by);
}
const { fmtDist } = NavCore;
/* The route engine knows distances and typical speeds, not live traffic. For driving we say so and show a range. */
const fmtEst = (s, mode) => mode === 'foot' ? fmtTime(s) : (() => {
  const lo = Math.max(1, Math.round(s / 60)), hi = Math.max(lo + 1, Math.round(s * 1.3 / 60));
  return hi < 60 ? `${lo}\u2013${hi} min` : `${fmtTime(s)}+`;
})();
const fmtTime = s => { const m = Math.max(1, Math.round(s / 60)); return m < 60 ? `${m} min` : `${Math.floor(m / 60)} h ${m % 60} min`; };
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const pick = a => a[Math.floor(Math.random() * a.length)];
const pretty = s => String(s || '').replace(/_/g, ' ').replace(/^./, c => c.toUpperCase());
const cssVar = n => getComputedStyle(document.body).getPropertyValue(n).trim();
const getAccent = () => cssVar('--accent') || '#3df5d0';
const calm = () => Sheet.calm();
/* Every list in the app is made of these rows. */
const rowBody = o => `<span class="disc">${o.icon}</span><span class="grow"><span class="t">${esc(o.title)}</span>${o.sub ? `<span class="s">${esc(o.sub)}</span>` : ''}</span>${o.right ? `<span class="m">${esc(o.right)}</span>` : ''}`;
const rowLi = (attr, o) => `<li ${attr}><button class="rw">${rowBody(o)}</button>${o.after || ''}</li>`;

let toastT;
function toast(msg, ms = 1900) {
  const t = $('#toast'); t.textContent = msg; t.classList.add('show');
  clearTimeout(toastT); toastT = setTimeout(() => t.classList.remove('show'), ms);
}
// Haptics: Capacitor plugin when wrapped by Capacitor, else the Vibration API; silently no-ops otherwise.
function haptic(ms = 25) {
  try {
    const h = window.Capacitor?.Plugins?.Haptics;
    if (h?.vibrate) h.vibrate({ duration: ms }); else navigator.vibrate?.(ms);
  } catch {}
}

/* ================= map (MapLibre + OpenFreeMap) ================= */
const styleCache = {};
/* The map opens at once on this plain ground; the real style replaces it when it is here (the last one used is kept on the phone). */
const BOOT_STYLE = () => ({ version: 8, sources: {}, layers: [{ id: 'bg', type: 'background', paint: { 'background-color': MAP_THEME[S.theme === 'light' ? 'light' : 'dark'].bg } }] });
const STYLE_KEY = 'mapsandcats.style.';
const POI_GROUPS = {
  food: ['restaurant', 'fast_food', 'food_court', 'bar', 'pub', 'ice_cream', 'biergarten'],
  coffee: ['cafe', 'bakery'],
  park: ['park', 'garden', 'playground', 'nature_reserve', 'dog_park'],
  sight: ['attraction', 'museum', 'zoo', 'art_gallery', 'gallery', 'place_of_worship', 'castle', 'monument', 'viewpoint', 'theatre', 'cinema', 'library', 'aquarium', 'theme_park'],
  shop: ['shop', 'grocery', 'supermarket', 'convenience', 'clothing_store', 'department_store', 'mall', 'bookstore', 'florist', 'butcher'],
};
const catOfClass = c => Object.keys(POI_GROUPS).find(k => POI_GROUPS[k].includes(c)) || null;

/* Map colours. Dark is true AMOLED: land, water and buildings are pure black and only roads, outlines and labels glow.
   Light is a warm paper tone. Both add 3D buildings that rise when the camera is tilted. */
const MAP_THEME = {
  dark: {
    bg: '#000', text: '#b4b4bc', halo: '#000', road: '#8c8c96', water: '#5b8db5', boundary: '#3a3a42',
    layers: {
      water: { 'fill-color': 'rgb(9,31,54)', 'fill-outline-color': 'rgb(22,58,94)' }, waterway: { 'line-color': 'rgb(18,50,82)' },
      landcover_ice_shelf: { 'fill-color': '#000' }, landcover_glacier: { 'fill-color': '#000' }, landuse_residential: { 'fill-color': '#000' },
      landcover_wood: { 'fill-color': 'rgb(3,20,12)', 'fill-outline-color': 'rgb(8,38,24)' }, landuse_park: { 'fill-color': 'rgb(3,20,12)', 'fill-outline-color': 'rgb(8,38,24)' },
      building: { 'fill-color': '#000', 'fill-outline-color': 'rgb(44,44,52)' },
      'aeroway-area': { 'fill-color': '#000' }, 'aeroway-taxiway': { 'line-color': '#2a2a30' }, 'aeroway-runway-casing': { 'line-color': '#000' }, 'aeroway-runway': { 'line-color': '#3a3a42' },
      road_area_pier: { 'fill-color': '#000' }, road_pier: { 'line-color': '#000' },
      highway_path: { 'line-color': '#26262c' }, highway_minor: { 'line-color': '#36363e' }, highway_major_casing: { 'line-color': '#000' },
      highway_major_inner: { 'line-color': '#5a5a66' }, highway_major_subtle: { 'line-color': '#3a3a42' },
      highway_motorway_casing: { 'line-color': '#000' }, highway_motorway_inner: { 'line-color': '#8f8f9e' }, highway_motorway_subtle: { 'line-color': '#3a3a42' },
      railway_transit: { 'line-color': '#2a2a30' }, railway_transit_dashline: { 'line-color': '#000' }, railway_minor: { 'line-color': '#2a2a30' }, railway_minor_dashline: { 'line-color': '#000' },
      railway: { 'line-color': '#2a2a30' }, railway_dashline: { 'line-color': '#000' },
    },
    extrusion: '#2c2c36', extrusionLow: '#1c1c22', extrusionOpacity: .98, light: { anchor: 'viewport', color: '#ffffff', intensity: .6, position: [1.2, 210, 40] },
  },
  light: {
    bg: '#ffffff', text: '#4a4a52', halo: '#ffffff', road: '#5a5a66', water: '#1d5a85', boundary: '#b9b9c6',
    layers: {
      water: { 'fill-color': '#c4dff2' }, waterway: { 'line-color': '#a9cfe8' },
      park: { 'fill-color': '#d9f0df' }, landcover_ice_shelf: { 'fill-color': '#fff' }, landcover_glacier: { 'fill-color': '#fff' },
      landuse_residential: { 'fill-color': '#fafafc' }, landcover_wood: { 'fill-color': '#d3ecda' },
      building: { 'fill-color': '#f0f0f4', 'fill-outline-color': '#d6d6de' },
      'aeroway-area': { 'fill-color': '#f4f4f8' }, 'aeroway-taxiway': { 'line-color': '#dcdce4' }, 'aeroway-runway-casing': { 'line-color': '#dcdce4' }, 'aeroway-runway': { 'line-color': '#fff' },
      road_area_pier: { 'fill-color': '#fff' }, road_pier: { 'line-color': '#fff' },
      highway_path: { 'line-color': '#e4e4ea' }, highway_minor: { 'line-color': '#dcdce4' }, highway_major_casing: { 'line-color': '#fff' },
      highway_major_inner: { 'line-color': '#c2c2ce' }, highway_major_subtle: { 'line-color': '#d4d4dc' },
      highway_motorway_casing: { 'line-color': '#fff' }, highway_motorway_inner: { 'line-color': '#9e9eae' }, highway_motorway_subtle: { 'line-color': '#d4d4dc' },
      tunnel_motorway_casing: { 'line-color': '#fff' }, tunnel_motorway_inner: { 'line-color': '#d4d4dc' },
      highway_motorway_bridge_casing: { 'line-color': '#fff' }, highway_motorway_bridge_inner: { 'line-color': '#9e9eae' },
      railway_transit: { 'line-color': '#d4d4dc' }, railway_transit_dashline: { 'line-color': '#fff' }, railway_service: { 'line-color': '#d4d4dc' }, railway_service_dashline: { 'line-color': '#fff' },
      railway: { 'line-color': '#d4d4dc' }, railway_dashline: { 'line-color': '#fff' },
    },
    extrusion: '#d4d4de', extrusionLow: '#ececf2', extrusionOpacity: .9, light: { anchor: 'viewport', color: '#ffffff', intensity: .35, position: [1.2, 200, 50] },
  },
};
function restyle(s, dark) {
  const T = MAP_THEME[dark ? 'dark' : 'light'];
  for (const l of s.layers) {
    l.paint = l.paint || {};
    if (l.type === 'background') l.paint['background-color'] = T.bg;
    else if (T.layers[l.id]) Object.assign(l.paint, T.layers[l.id]);
    else if (l.type === 'line' && /^boundary/.test(l.id)) l.paint['line-color'] = T.boundary;
    else if (l.type === 'symbol' && 'text-color' in l.paint) {
      const road = /^highway[-_]name|^road/.test(l.id), water = /water/.test(l.id);
      l.paint['text-color'] = water ? T.water : road ? T.road : T.text;
      l.paint['text-halo-color'] = T.halo;
    }
  }
  // flat footprints below z15, real 3D buildings from z15 up
  const flat = s.layers.find(l => l.id === 'building'); if (flat) flat.maxzoom = 15;
  const at = s.layers.findIndex(l => l.type === 'symbol');
  s.layers.splice(at < 0 ? s.layers.length : at, 0, {
    id: 'building-3d', type: 'fill-extrusion', source: 'openmaptiles', 'source-layer': 'building', minzoom: 15,
    paint: {
      'fill-extrusion-color': ['interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 6], 0, T.extrusionLow, 70, T.extrusion], 'fill-extrusion-opacity': T.extrusionOpacity,
      'fill-extrusion-height': ['coalesce', ['get', 'render_height'], 6], 'fill-extrusion-base': ['coalesce', ['get', 'render_min_height'], 0],
    },
  });
  s.light = T.light;
  return s;
}
/* Place pins: round, with our own icons. The map itself hides the ones that would overlap. */
function addPoiLayers(s, dark) {
  const font = s.layers.find(l => l.layout?.['text-font'])?.layout['text-font'] || ['Noto Sans Regular'], T = MAP_THEME[dark ? 'dark' : 'light'];
  const icon = ['match', ['get', 'class']];
  for (const g of Object.keys(POI_GROUPS)) icon.push(POI_GROUPS[g], `pin-${g}-${dark ? 'dark' : 'light'}`);
  icon.push('');
  s.layers.push({ id: 'pois', type: 'symbol', source: 'openmaptiles', 'source-layer': 'poi', minzoom: 14.5, filter: poiFilter(),
    layout: { 'icon-image': icon, 'icon-padding': 3, 'symbol-sort-key': ['coalesce', ['get', 'rank'], 99], visibility: poisShown() ? 'visible' : 'none',
      'text-field': ['step', ['zoom'], '', 16.5, ['get', 'name']], 'text-font': font, 'text-size': 13, 'text-offset': [0, 1.5], 'text-anchor': 'top', 'text-optional': true, 'text-max-width': 8 },
    paint: { 'text-color': T.text, 'text-halo-color': T.halo, 'text-halo-width': 1.4 } });
  return s;
}
const poiFilter = () => ['all', ['has', 'name'], ['in', ['get', 'class'], ['literal', nearbyFilter === 'all' ? Object.values(POI_GROUPS).flat() : POI_GROUPS[nearbyFilter] || []]]];
const poisShown = () => !nav.active && !quest.on;
function syncPois() { try { if (!map || !map.getLayer('pois')) return; map.setFilter('pois', poiFilter()); map.setLayoutProperty('pois', 'visibility', poisShown() ? 'visible' : 'none'); } catch {} }
function paintPin(id) {
  const m = /^pin-(\w+)-(dark|light)$/.exec(id); if (!m || map.hasImage(id)) return;
  const x = 3, d = 32 * x, c = document.createElement('canvas'); c.width = c.height = d; const g = c.getContext('2d'), dark = m[2] === 'dark';
  g.scale(x, x); g.beginPath(); g.arc(16, 16, 15, 0, 7); g.fillStyle = dark ? '#16312c' : '#005c4b'; g.fill(); g.lineWidth = 2; g.strokeStyle = dark ? '#000' : '#fff'; g.stroke();
  g.translate(7.5, 7.5); g.scale(17 / 24, 17 / 24); g.strokeStyle = '#3df5d0'; g.lineWidth = 2.4; g.lineCap = g.lineJoin = 'round';
  for (const q of icShape(m[1]).matchAll(/ d="([^"]+)"/g)) g.stroke(new Path2D(q[1]));
  map.addImage(id, g.getImageData(0, 0, d, d), { pixelRatio: x });
}
async function buildStyle() {
  const dark = S.theme !== 'light', name = dark ? 'dark' : 'positron';
  if (!styleCache[name]) { const r = await fetch(`https://tiles.openfreemap.org/styles/${name}`); if (!r.ok) throw new Error('style ' + r.status); styleCache[name] = await r.json(); try { localStorage.setItem(STYLE_KEY + name, JSON.stringify(styleCache[name])); } catch {} }
  return addPoiLayers(restyle(JSON.parse(JSON.stringify(styleCache[name])), dark), dark);
}
/* The style saved last time, if any: the map then starts with its roads even before the network answers. */
function savedStyle() {
  const dark = S.theme !== 'light';
  try { const s = JSON.parse(localStorage.getItem(STYLE_KEY + (dark ? 'dark' : 'positron'))); return s && s.version === 8 && Array.isArray(s.layers) ? addPoiLayers(restyle(s, dark), dark) : null; } catch { return null; }
}
let styleRun = 0, styleMissing = false;
/* Puts the right style on the map. A newer request wins; when the network fails the map stays as it is and tries again on its own. */
async function loadStyle(hadOne) {
  const run = ++styleRun;
  try { const s = await buildStyle(); if (run !== styleRun) return; styleMissing = false; if (!hadOne) map.setStyle(s, { diff: false }); }
  catch (e) { if (run !== styleRun || hadOne) return; styleMissing = true; diag('map', 'style ' + (e && e.message)); toast('Map is offline. Your places and saved routes still work.', 3200); }
}
window.addEventListener('online', () => { if (map && styleMissing) loadStyle(false); });

let map = null, mapStyleKind = null;
const emptyFC = { type: 'FeatureCollection', features: [] };
const lineOf = coords => ({ type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: coords } });
const pickedLine = () => { const r = nav.routes[nav.sel]; return r ? lineOf(r.geometry.coordinates) : emptyFC; };
function onStyleLoad() {
  if (map.getSource('routes')) return;   // safe to run twice: the plain ground and the real style both end up here
  map.addSource('routes', { type: 'geojson', data: nav.fc || emptyFC });
  map.addSource('route', { type: 'geojson', data: pickedLine(), lineMetrics: true });   // the chosen route, on its own: progress only repaints it
  const before = map.getLayer('pois') ? 'pois' : undefined, round = { 'line-cap': 'round', 'line-join': 'round' }, w = (a, b, c) => ['interpolate', ['linear'], ['zoom'], 10, a, 16, b, 19, c];
  map.addLayer({ id: 'route-alt', type: 'line', source: 'routes', filter: ['==', ['get', 'sel'], 0], layout: round, paint: { 'line-color': cssVar('--past'), 'line-width': w(3, 6, 10) } }, before);
  map.addLayer({ id: 'route-casing', type: 'line', source: 'route', layout: round, paint: { 'line-color': S.theme === 'light' ? '#ffffff' : '#000000', 'line-width': w(8, 13, 20) } }, before);
  map.addLayer({ id: 'route-main', type: 'line', source: 'route', layout: round, paint: { 'line-width': w(4.5, 8, 13), 'line-gradient': lineProgress(0) } }, before);
  drawnAt = 0;
  festiveRouteLayers();
  if (nav.active) navDeclutter(true);
}
/* The part behind you in a quiet colour, the part ahead in the accent. */
let drawnAt = 0;
const lineProgress = f => ['step', ['line-progress'], cssVar('--past'), Math.max(0, Math.min(1, f)), getAccent()];
function paintProgress(along, force) {
  if (!force && Math.abs(along - drawnAt) < 2) return; drawnAt = along;
  try { if (map.getLayer('route-main')) map.setPaintProperty('route-main', 'line-gradient', lineProgress(along / (nav.routeLen || 1))); } catch {}
}
/* Vehicles for navigation: each is a few extruded shapes in a 1-unit-long box (x = right, y = forward, heights in units).
   Colours: a = your accent, w white, k near-black, g glass, r red, y amber, o orange, d dark orange, p pink. */
const rect = (x0, x1, y0, y1) => [[x0, y0], [x1, y0], [x1, y1], [x0, y1]];
const oval = (cx, cy, rx, ry, n = 14) => Array.from({ length: n }, (_, i) => [cx + rx * Math.cos(i / n * 2 * Math.PI), cy + ry * Math.sin(i / n * 2 * Math.PI)]);
const mirror = pts => pts.map(([x, y]) => [-x, y]);
const wheels = (xo, yf, yb, w = .07, l = .16) => [[-xo - w, -xo, yf], [xo, xo + w, yf], [-xo - w, -xo, yb], [xo, xo + w, yb]]
  .map(([x0, x1, y]) => ({ p: rect(x0, x1, y - l / 2, y + l / 2), b: 0, t: .09, c: 'k' }));
const ARROW = [[0, .5], [.36, -.5], [0, -.24], [-.36, -.5], [0, .5]];
const VEHICLES = {
  arrow: { name: 'Arrow', px: 40, parts: [{ p: ARROW.map(([x, y]) => [x * 1.22, y * 1.22]), b: 0, t: .12, c: 'w' }, { p: ARROW, b: .12, t: .34, c: 'a' }] },
  hatch: { name: 'Hatchback', px: 52, parts: [
    { p: [[-.2, -.5], [.2, -.5], [.22, -.42], [.22, .3], [.17, .5], [-.17, .5], [-.22, .3], [-.22, -.42]], b: .03, t: .15, c: 'a' },
    { p: rect(-.17, .17, -.3, .14), b: .15, t: .27, c: 'g' }, { p: rect(-.15, .15, -.22, .08), b: .27, t: .29, c: 'a' },
    { p: rect(-.17, -.09, .47, .5), b: .08, t: .12, c: 'y' }, { p: rect(.09, .17, .47, .5), b: .08, t: .12, c: 'y' },
    { p: rect(-.19, -.1, -.51, -.48), b: .08, t: .12, c: 'r' }, { p: rect(.1, .19, -.51, -.48), b: .08, t: .12, c: 'r' },
    ...wheels(.19, .3, -.3)] },
  sport: { name: 'Sports car', px: 56, parts: [
    { p: [[-.22, -.5], [.22, -.5], [.24, -.1], [.18, .3], [.08, .5], [-.08, .5], [-.18, .3], [-.24, -.1]], b: .02, t: .11, c: 'a' },
    { p: rect(-.14, .14, -.24, .1), b: .11, t: .2, c: 'g' }, { p: rect(-.12, .12, -.18, .02), b: .2, t: .22, c: 'a' },
    { p: rect(-.23, .23, -.5, -.43), b: .11, t: .17, c: 'k' },
    { p: rect(-.14, -.06, .47, .5), b: .06, t: .1, c: 'w' }, { p: rect(.06, .14, .47, .5), b: .06, t: .1, c: 'w' },
    ...wheels(.2, .32, -.3, .07, .17)] },
  plane: { name: 'Plane', px: 62, parts: [
    { p: [[0, .5], [.07, .35], [.07, -.3], [.03, -.5], [-.03, -.5], [-.07, -.3], [-.07, .35]], b: .04, t: .16, c: 'w' },
    { p: [[0, .15], [.5, -.12], [.5, -.2], [0, -.1], [-.5, -.2], [-.5, -.12]], b: .08, t: .1, c: 'a' },
    { p: [[0, -.36], [.2, -.5], [.2, -.54], [0, -.46], [-.2, -.54], [-.2, -.5]], b: .08, t: .1, c: 'a' },
    { p: rect(-.012, .012, -.5, -.28), b: .16, t: .3, c: 'a' },
    { p: oval(.22, -.06, .03, .06, 8), b: .04, t: .1, c: 'k' }, { p: oval(-.22, -.06, .03, .06, 8), b: .04, t: .1, c: 'k' }] },
  cat: { name: 'Cat', px: 48, parts: [
    { p: oval(0, -.12, .2, .3), b: .04, t: .22, c: 'o' }, { p: rect(-.04, .04, -.32, .1), b: .22, t: .235, c: 'd' },
    { p: oval(0, .27, .17, .15), b: .04, t: .28, c: 'o' },
    { p: [[-.16, .3], [-.11, .47], [-.03, .35]], b: .2, t: .38, c: 'o' }, { p: mirror([[-.16, .3], [-.11, .47], [-.03, .35]]), b: .2, t: .38, c: 'o' },
    { p: rect(-.025, .025, .38, .42), b: .22, t: .3, c: 'p' },
    { p: [[.06, -.38], [.26, -.6], [.32, -.55], [.13, -.33]], b: .04, t: .1, c: 'd' }] },
};
const VCOLOR = { w: '#ffffff', k: '#15151a', g: '#24323d', r: '#ff3b4d', y: '#ffd54f', o: '#f4a340', d: '#c9701a', p: '#ff7a9a' };
/* The vehicle as a picture seen from above, front up. */
function vehicleSvg(kind) {
  const v = VEHICLES[kind]; if (!v || kind === 'arrow') return '<svg viewBox="0 0 48 48" aria-hidden="true"><circle class="plate" cx="24" cy="24" r="17"/><path class="tip" d="M24 10l10 25-10-5.5L14 35z"/></svg>';
  const pts = q => q.map(([x, y]) => (x * 100).toFixed(1) + ',' + (-y * 100).toFixed(1)).join(' ');
  return `<svg viewBox="-60 -60 120 120" aria-hidden="true">${[...v.parts].sort((a, b) => a.t - b.t).map(q => `<polygon points="${pts(q.p)}" fill="${q.c === 'a' ? 'var(--accent)' : VCOLOR[q.c]}" stroke="#000" stroke-width="1.6" stroke-linejoin="round"/>`).join('')}</svg>`;
}
let meLook = '';
function syncMeLook() {
  if (!meMarker) return; const k = nav.active && S.vehicle ? S.vehicle : 'arrow'; if (k === meLook) return; meLook = k;
  const el = meMarker.getElement(); el.classList.toggle('car', k !== 'arrow'); el.innerHTML = '<div class="halo"></div>' + vehicleSvg(k);
}
async function reloadStyle() {
  const kind = S.theme === 'light' ? 'light' : 'dark';
  if (kind === mapStyleKind) { recolorRoute(); return; }
  mapStyleKind = kind; const s = savedStyle(); if (s) map.setStyle(s, { diff: false }); else map.setStyle(BOOT_STYLE(), { diff: false });
  await loadStyle(!!s);
}
function recolorRoute() {
  try { if (map.getLayer('route-main')) { paintProgress(drawnAt, true); map.setPaintProperty('route-alt', 'line-color', cssVar('--past')); } } catch {}
  syncPois(); festiveRouteLayers();
}
function initMap() {
  mapStyleKind = S.theme === 'light' ? 'light' : 'dark';
  const saved = savedStyle();
  map = new maplibregl.Map({ container: 'map', style: saved || BOOT_STYLE(), center: [KL[1], KL[0]], zoom: 13, attributionControl: false, dragRotate: true, pitchWithRotate: true, maxPitch: 72, fadeDuration: 100 });
  map.touchZoomRotate.disableRotation();
  /* One curve for every camera move that doesn't bring its own: the app's ease, cubic-bezier(.2,.8,.2,1) (docs/DESIGN.md).
     A move that passes its own easing (the linear follow camera, drag inertia) keeps it. */
  const MAP_EASE = BezierEasing(.2, .8, .2, 1), easeToBase = map.easeTo;
  map.easeTo = function (o, e) { return easeToBase.call(this, o && !o.easing ? { ...o, easing: MAP_EASE } : o, e); };
  map.addControl(new maplibregl.AttributionControl({ compact: true }), 'bottom-right');
  /* the map credits stay one tap away on the round i; they open by themselves only for the first moments */
  setTimeout(() => $('.maplibregl-ctrl-attrib')?.classList.remove('maplibregl-compact-show'), 4000);
  map.on('style.load', onStyleLoad);
  map.on('styleimagemissing', e => paintPin(e.id));
  map.on('rotate', syncCompass); map.on('pitch', syncCompass);
  map.on('error', e => diag('map', (e && e.error && e.error.message) || 'map error'));
  /* your own fingers on the map stop the following; it comes back by itself while you move */
  const mine = e => { if (!e.originalEvent) return; follow(false); if (nav.active || quest.walking) scheduleRecenter(); };
  map.on('dragstart', mine); map.on('zoomstart', mine);
  const box = map.getCanvasContainer(), hold = on => () => { glide.held = on; if (!on) wakeGlide(); };
  for (const n of ['touchstart', 'mousedown']) box.addEventListener(n, hold(true), { passive: true });
  for (const n of ['touchend', 'touchcancel', 'mouseup']) window.addEventListener(n, hold(false), { passive: true });
  map.on('move', () => { if (!scaleFrame) scaleFrame = requestAnimationFrame(() => { scaleFrame = 0; updateScale(); }); });
  map.on('idle', () => { updateClusters(); maybeNearbyFromTiles(); });
  map.on('click', onMapClick);
  setupLongPress();
  updateScale();
  loadStyle(!!saved);
}

let scaleFrame = 0;
/* --- scale bar: meters-per-pixel from Web Mercator at current zoom/latitude --- */
function updateScale() {
  const z = map.getZoom(), lat = map.getCenter().lat;
  const mpp = 78271.516964 * Math.cos(rad(lat)) / 2 ** z; // MapLibre uses 512px tiles
  const target = 90 * mpp, nice = [1, 2, 5, 10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000, 200000, 500000, 1e6, 2e6];
  let len = nice[0]; for (const n of nice) if (n <= target) len = n;
  const text = len >= 1000 ? `${len / 1000} km` : `${len} m`, el = $('#scale span');
  $('#scale i').style.transform = `scaleX(${Math.max(.1, len / mpp / 100).toFixed(3)})`;
  if (el.textContent !== text) el.textContent = text;
}

/* ================= Festive 2026 (docs/FESTIVE.md; the rules live in festive.js) ================= */
const reduceMotionMQ = window.matchMedia ? matchMedia('(prefers-reduced-motion: reduce)') : null;
const festivePrefs = () => ({ festive: S.festive !== false, doomsday: S.festiveDoom !== false, snow: S.festiveSnow !== false });
const festiveRaw = () => Festive.phase(new Date());
const festiveNow = () => Festive.effective(festiveRaw(), festivePrefs());
const SNOW_MAX = 24;
function renderSnow(ph) {
  const box = $('#snow'); if (!box) return;
  const on = Festive.snowing(ph, festivePrefs(), !!(reduceMotionMQ && reduceMotionMQ.matches));
  if (!on) { box.textContent = ''; return; }
  if (box.childElementCount) return;
  const f = [];
  for (let i = 0; i < SNOW_MAX; i++) f.push(`<i style="--x:${((i * 37 + 11) % 97) + 1}%;--s:${[4, 5, 6, 4, 7][i % 5]}px;--d:${9 + (i * 7) % 8}s;--dl:${-((i * 5) % 17)}s"></i>`);
  box.innerHTML = f.join('');
}
function renderFestiveCard(ph) {
  const box = $('#festiveCard'); if (!box) return;
  const c = Festive.card(ph, new Date());
  if (!c) { box.hidden = true; box.textContent = ''; return; }
  const art = ph.phase === 'christmas'
    ? `<picture><source media="(max-width: 340px)" srcset="assets/santa/pair-${ph.stage === 'peak' ? 'day' : 'plain'}.png"><img class="fc-art" src="assets/santa/trio-${ph.stage === 'peak' ? 'day' : 'plain'}.png" alt="A cat, a Santa cat and Santa" width="680" height="256"></picture>` : '';
  box.innerHTML = `<div class="fc-label">${esc(c.label)}</div><div class="fc-head">${esc(c.head)}</div><div class="fc-line">${esc(c.line)}</div>${c.sub ? `<div class="fc-sub">${esc(c.sub)}</div>` : ''}${art}`;
  box.hidden = false;
}
/* Route dots: flat red and gold (iron on the teal line in Doomsday Week) laid over the route line; hidden outside the festive windows. */
function festiveRouteLayers() {
  if (!map || !map.getLayer || !map.getLayer('route-main')) return;
  const ph = festiveNow(), on = ph.phase !== 'none', doom = ph.phase === 'doomsday', css = cssVar;
  if (!map.getSource('dots')) { if (!on) return; map.addSource('dots', { type: 'geojson', data: pickedLine() }); }
  const w = ['interpolate', ['linear'], ['zoom'], 10, 2.2, 16, 4.6, 19, 7];
  const wDoom = ['interpolate', ['linear'], ['zoom'], 10, 3.4, 16, 6.6, 19, 10];
  const dots = (id, dash, color, vis, width) => {
    if (!map.getLayer(id)) map.addLayer({ id, type: 'line', source: 'dots', layout: { 'line-cap': 'round', 'line-join': 'round', visibility: vis }, paint: { 'line-color': color, 'line-width': width, 'line-dasharray': dash } }, map.getLayer('pois') ? 'pois' : undefined);
    else { map.setLayoutProperty(id, 'visibility', vis); map.setPaintProperty(id, 'line-color', color); map.setPaintProperty(id, 'line-width', width); map.setPaintProperty(id, 'line-dasharray', dash); }
  };
  /* gold every 2.6 widths with a red dot every 5.2 on top; in Doomsday Week only iron dots, a little bigger so they read on the teal line */
  dots('route-festive-a', [0, 2.6], css('--festive-gold'), on && !doom ? 'visible' : 'none', w);
  dots('route-festive-b', [0, doom ? 3.6 : 5.2], doom ? css('--festive-iron') : css('--festive-red'), on ? 'visible' : 'none', doom ? wDoom : w);
}
/* The dots leave the travelled road too, but only every few hundred metres. */
let dotsAt = 0;
function trimDots(sn) { if (Math.abs(sn.along - dotsAt) < 250 || !map.getSource('dots')) return; dotsAt = sn.along; map.getSource('dots').setData(lineOf([[sn.lon, sn.lat], ...nav.routes[nav.sel].geometry.coordinates.slice(sn.index + 1)])); }
function applyFestive() {
  const ph = festiveNow(), raw = festiveRaw();
  if (ph.phase === 'none') delete document.body.dataset.festive; else document.body.dataset.festive = ph.phase;
  renderSnow(ph); renderFestiveCard(ph);
  const g = $('#festiveGroup'); if (g) {
    g.hidden = raw.phase === 'none';
    $('#festiveToggle').checked = S.festive !== false; $('#doomToggle').checked = S.festiveDoom !== false; $('#snowToggle').checked = S.festiveSnow !== false;
  }
  try { festiveRouteLayers(); } catch {}
}
for (const [id, key] of [['festiveToggle', 'festive'], ['doomToggle', 'festiveDoom'], ['snowToggle', 'festiveSnow']]) $('#' + id).addEventListener('change', e => { S[key] = e.target.checked; save(); applyFestive(); refreshTrio(); });
if (reduceMotionMQ) { const f = () => applyFestive(); reduceMotionMQ.addEventListener ? reduceMotionMQ.addEventListener('change', f) : reduceMotionMQ.addListener(f); }

/* --- the trio: Cat Club numbers, and hand-offs to Purrcast and Zamoled (docs/TRIO.md) --- */
const TRIO = window.AndroidTrio || null;
/* Keep the screen on while navigating or on a Quest walk (native flag in the app, Screen Wake Lock in a browser). */
let wakeLock = null;
async function keepAwake(on) {
  try { if (TRIO && TRIO.keepAwake) TRIO.keepAwake(!!on); } catch {}
  try {
    if ('wakeLock' in navigator) {
      if (on && !wakeLock) { wakeLock = await navigator.wakeLock.request('screen'); wakeLock.addEventListener('release', () => { wakeLock = null; }); }
      else if (!on && wakeLock) { const w = wakeLock; wakeLock = null; await w.release(); }
    }
  } catch {}
}
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible' && (nav.active || quest.on)) keepAwake(true); });
function syncCats() { try { TRIO && TRIO.setCats(S.caught | 0); } catch {} }
/* The day streak (same rules as Purrcast and Zamoled, see streak.js). The shield works while all three apps are installed. */
function allThreeInstalled() { try { return !!TRIO && TRIO.installed('app.skypix.weather') && TRIO.installed('com.nikopick.zamoled'); } catch { return false; } }
function streakText() { const on = allThreeInstalled(), sh = streakLabel(S.streak, on); return 'day streak' + (sh ? ' \u00b7 ' + sh : ''); }
function touchStreak() {
  const today = streakDay(Date.now(), -new Date().getTimezoneOffset() * 60000);
  let n = streakStep(S.streak, today, allThreeInstalled());
  /* The trio shares one streak: take the highest from the other two apps. */
  try {
    const sib = TRIO ? JSON.parse(TRIO.siblings()) : {};
    for (const k of ['purrcast', 'zamoled']) if (sib[k] && sib[k].streak) n = streakAdopt(n, today, sib[k].streak);
  } catch {}
  if (n !== S.streak) { S.streak = n; save(); }
  try { TRIO && TRIO.setStreak(S.streak.count, S.streak.best, S.streak.last, streakText()); } catch {}
}
touchStreak();
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') { touchStreak(); applyFestive(); refreshTrio(); } });
/* ---- progress: save a code, restore a code (docs/superpowers/specs/2026-11-17-progress-save-code-design.md) ---- */
const progModal = $('#progModal');
function progClose() { progModal.hidden = true; progModal.innerHTML = ''; }
function progOpen(html) { progModal.innerHTML = '<div class="card">' + html + '</div>'; progModal.hidden = false; }
progModal.addEventListener('click', e => { if (e.target === progModal) progClose(); });
const progDay = () => new Date().toISOString().slice(0, 10);
const progBridge = () => { try { return window.AndroidTrio && window.AndroidTrio.shareText ? window.AndroidTrio : null; } catch { return null; } };
function progDownload(name, mime, body) { const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([body], { type: mime })); a.download = name; a.click(); setTimeout(() => URL.revokeObjectURL(a.href), 4000); }
function progCard(code) {
  const c = document.createElement('canvas'); c.width = 1080; c.height = 1350; const g = c.getContext('2d');
  g.fillStyle = '#000'; g.fillRect(0, 0, 1080, 1350);
  g.fillStyle = '#3df5d0'; g.font = 'bold 64px sans-serif'; g.fillText('Maps and Cats progress', 80, 190);
  g.fillStyle = '#aeaeb8'; g.font = '36px monospace'; g.fillText('Saved ' + progDay(), 80, 250);
  g.fillStyle = '#f4f4f6'; g.font = '58px monospace'; let line = '', y = 520;
  for (const part of code.split('-')) { const next = line ? line + '-' + part : part; if (g.measureText(next).width > 920 && line) { g.fillText(line, 80, y); y += 92; line = part; } else line = next; }
  if (line) g.fillText(line, 80, y);
  g.fillStyle = '#aeaeb8'; g.font = '38px sans-serif'; g.fillText('Keep this safe. Paste it into', 80, 1120); g.fillText('Restore progress to get your streak back.', 80, 1172);
  return c.toDataURL('image/png');
}
function progIcs(code) { const d = progDay().replace(/-/g, ''); return ['BEGIN:VCALENDAR', 'VERSION:2.0', 'BEGIN:VEVENT', 'UID:mac-progress-' + d + '@mapsandcats', 'DTSTAMP:' + d + 'T000000Z', 'DTSTART;VALUE=DATE:' + d, 'SUMMARY:Maps and Cats progress code', 'DESCRIPTION:' + code, 'END:VEVENT', 'END:VCALENDAR'].join('\r\n'); }
function showSave() {
  const code = saveCodeEncode('MAC1', progressPayload(S)), B = progBridge();
  const acts = [
    ['Share to notes or chat', () => B ? B.shareText('Maps and Cats progress code:\n' + code) : navigator.share ? navigator.share({ text: code }).catch(() => {}) : progCopy(code)],
    ['Save a screenshot card', () => { const url = progCard(code); if (B) B.saveImage('mapsandcats-progress-' + progDay() + '.png', url); else { const a = document.createElement('a'); a.href = url; a.download = 'mapsandcats-progress.png'; a.click(); } }],
    ['Add to calendar', () => B ? B.addCalendar('Maps and Cats progress code', code) : progDownload('mapsandcats-progress.ics', 'text/calendar', progIcs(code))],
    ['Save as a text file', () => B ? B.saveFile('mapsandcats-progress-' + progDay() + '.txt', 'text/plain', 'Maps and Cats progress code\n' + code + '\n') : progDownload('mapsandcats-progress.txt', 'text/plain', code + '\n')],
    ['Full backup file (places and settings)', () => B ? B.saveFile('mapsandcats-backup-' + progDay() + '.json', 'application/json', progressBackup(S)) : progDownload('mapsandcats-backup.json', 'application/json', progressBackup(S))],
    ['Copy', () => progCopy(code)],
  ];
  progOpen('<h3>Keep your streak safe</h3><div class="code" id="progCode"></div>' + acts.map((a, i) => `<button class="btn" data-i="${i}" type="button">${esc(a[0])}</button>`).join('') + '<button class="btn" data-close type="button">Close</button>');
  $('#progCode').textContent = code;
  progModal.querySelectorAll('button[data-i]').forEach(b => b.addEventListener('click', () => { progClose(); try { acts[+b.dataset.i][1](); } catch { toast('No app found for that. Try Copy.'); } }));
  progModal.querySelector('[data-close]').addEventListener('click', progClose);
}
function progCopy(code) { (navigator.clipboard ? navigator.clipboard.writeText(code) : Promise.reject()).then(() => toast('Copied. Paste it somewhere safe.'), () => toast('Copy is blocked here. Select the code and copy it.')); }
function showRestore() {
  const B = progBridge(); let pre = ''; try { const t = B && B.clipboardText ? B.clipboardText() : ''; if (t && t.length < 5000 && saveCodeDecode(t, 'MAC1').kind === 'ok') pre = t; } catch {}
  progOpen('<h3>Restore progress</h3><textarea id="progText" placeholder="MAC1-XXXX-XXXX-..." aria-label="Progress code"></textarea><div class="err" id="progErr" role="alert"></div><label class="chk"><input type="checkbox" id="progSettings"> Also restore my settings (backup files only)</label><button class="btn acc" id="progGo" type="button">Restore</button><button class="btn" id="progFile" type="button">Open file</button><button class="btn" data-close type="button">Cancel</button>');
  $('#progText').value = pre;
  const done = msg => { progClose(); toast(msg, 4000); refreshTrio(); };
  $('#progGo').addEventListener('click', () => { try { const m = progressRestoreText(S, $('#progText').value); save(); done(m); } catch (e) { $('#progErr').textContent = e.message; } });
  $('#progFile').addEventListener('click', () => {
    const withSettings = $('#progSettings').checked, got = text => { try { const m = text.trim().startsWith('{') ? progressRestoreBackup(S, text, withSettings) : progressRestoreText(S, text); save(); done(m); } catch (e) { toast(e.message, 4000); } };
    if (B && B.pickFile) { window.__macFilePicked = got; B.pickFile(); progClose(); }
    else { const i = document.createElement('input'); i.type = 'file'; i.onchange = () => i.files[0] && i.files[0].text().then(got); i.click(); progClose(); }
  });
  progModal.querySelector('[data-close]').addEventListener('click', progClose);
}
$('#progSave').addEventListener('click', showSave);
$('#progRestore').addEventListener('click', showRestore);
const REPO_URL = 'https://github.com/' + REPOS[0];
/* A violet ring toward the next 10-day reward, with the day count inside. */
function streakRing(count) {
  const r = 22, c = 2 * Math.PI * r, f = count % 10 / 10, shown = count > 0 && f === 0 ? 1 : f;
  return `<svg class="ring" viewBox="0 0 56 56" role="img" aria-label="${count} day streak, ${10 - count % 10} days to the next reward"><circle cx="28" cy="28" r="${r}" fill="none" stroke="var(--line)" stroke-width="5"/><circle cx="28" cy="28" r="${r}" fill="none" stroke="var(--violet)" stroke-width="5" stroke-linecap="round" stroke-dasharray="${(c * shown).toFixed(1)} ${c.toFixed(1)}" transform="rotate(-90 28 28)"/><text x="28" y="33" text-anchor="middle" font-size="16" font-weight="700" fill="var(--text)">${count}</text></svg>`;
}
const HERO_MOODS = ['smile', 'grin', 'smirk', 'confident', 'angry', 'shocked', 'sad', 'scared', 'loaf'];
/* The hero cat: Purrcast's mood when all three apps are installed, otherwise the locked silhouette. */
function renderClubHero(sib) {
  const box = $('#clubHero'); if (!box) return;
  const st = S.streak, phase = heroPhase(st.count, st.ready, st.charge), all = allThreeInstalled();
  const open = all && S.heroOn !== false && phase === 'HERO';
  const mood = heroEmotion(open && sib.purrcast && HERO_MOODS.includes(sib.purrcast.mood) ? sib.purrcast.mood : 'smile', st.count);
  /* the supercat from day 10; before that (or after the shield is spent) the plain Noto cat: sad for 2 days, confident from the 3rd */
  const src = !all || S.heroOn === false ? 'assets/hero/hero-locked.svg' : open ? `assets/hero/hero-${mood}-${Festive.heroLook(festiveNow())}.svg`
    : phase === 'SAD' ? 'assets/cats/crying-cat.png' : 'assets/cats/smirk-cat.svg';
  const note = !all ? 'Install all three apps to meet the hero cat' : S.heroOn === false ? 'The hero cat is hidden'
    : open ? 'Supercat feeling ' + mood : phase === 'SAD' ? 'The supercat comes back at a 10 day streak. Keep visiting!' : 'Looking confident. The supercat arrives at a 10 day streak.';
  box.innerHTML = streakRing(st.count) + `<img class="hero-cat" src="${src}" alt="${open ? 'The supercat feeling ' + mood : 'A cat'}" width="64" height="64">` + `<span class="hero-note">${note}</span>`;
  renderParade(open, mood);
  renderWeatherCat(box, sib);
  /* power-up: the supercat pops in with a ring of light the first time each 10-day step is reached */
  const step = Math.floor(st.count / 10);
  if (open && S.burstStep !== step) { S.burstStep = step; save(); box.classList.remove('power'); void box.offsetWidth; box.classList.add('power'); }
  const row = $('#heroRow'); if (row) { row.hidden = !allThreeInstalled(); $('#heroToggle').checked = S.heroOn !== false; }
}
/* The weather cat: Purrcast's reaction cat for the weather it last saw, in the festive look of the day (Purrcast 2.8.0 and newer; older versions send nothing). */
const RX_TEXT = { perfect: 'Purr-fect weather', sunpatch: 'A sunny spot to lie in', cozy: 'Cosy rain, stay in', night: 'A quiet night', fair: 'Fair weather', partly: 'Sun and cloud', sunny: 'Bright, shades on', sunset: 'Golden hour', rainbow: 'A rainbow after rain', overcast: 'Grey and cloudy', foggy: 'Foggy out', breezy: 'A breezy day', chilly: 'Chilly, wrap up', angry: 'Weather alert', sad: 'Drizzle', rainy: 'Rain, no walkies', storm: 'Stormy', hot: 'Hot, drink water', haze: 'Hazy air, mask up', snowy: 'Snowing', windy: 'Very windy', disaster: 'Severe weather', sleepy: 'Sleepy skies' };
function rxLook(ph) { const l = Festive.heroLook(ph); return l === 5 ? 's' : l === 6 ? 'd' : l === 7 ? 'x' : 'n'; }
function renderWeatherCat(box, sib) {
  const a = sib.purrcast && sib.purrcast.react; if (!a || !RX_TEXT[a]) return;
  const el = document.createElement('div'); el.className = 'wx-cat';
  el.innerHTML = `<img src="assets/reactions/rx-${a}-${rxLook(festiveNow())}.png" alt="" width="48" height="48"><span>${RX_TEXT[a]} <em>(Purrcast)</em></span>`;
  box.appendChild(el);
}
/* A little walking parade of hero cats: the weather's mood leads, the rest come from the calm set (angry and sad belong to bad weather only). */
const CALM_MOODS = ['smile', 'grin', 'smirk', 'confident', 'shocked', 'loaf'];
function renderParade(open, mood) {
  const box = $('#parade'); if (!box) return;
  if (!open) { box.innerHTML = ''; return; }
  const cats = [mood, ...CALM_MOODS.filter(m => m !== mood).sort((a, b) => (a < b ? -1 : 1)).slice(0, 4)];
  box.style.setProperty('--pw', Math.max(160, box.clientWidth || 300) + 'px');
  const ph = festiveNow(), fest = ph.phase !== 'none';
  const off = Math.floor(Math.random() * Festive.BASE_LOOKS);   // a different mask on every cat, and a different set each time; in a festive window the whole parade wears that window's look
  box.innerHTML = cats.map((m, i) => `<div class="walker" style="--i:${i}"><img src="assets/hero/hero-${m}-${fest ? Festive.heroLook(ph) : (i + off) % Festive.BASE_LOOKS}.svg" alt="" width="44" height="44"></div>`).join('');
}
/* What the newest versions of the other two are: kept for 30 minutes, asked again after that. */
const TRIO_KEY = 'mapsandcats.trio';
async function trioLatest() {
  const was = (() => { try { return JSON.parse(localStorage.getItem(TRIO_KEY)) || {}; } catch { return {}; } })();
  if (Date.now() - (was.t || 0) < 30 * 60000) return null;
  const now = { t: Date.now(), purrcast: was.purrcast, zamoled: was.zamoled };
  try { const z = await newestRelease('zamoled-v'); if (z) now.zamoled = z.tag_name.replace('zamoled-v', ''); } catch {}
  for (const r of REPOS) try { now.purrcast = (await (await fetch(`https://raw.githubusercontent.com/${r}/main/purrcast/dist/update.json`)).json()).versionName || now.purrcast; break; } catch {}
  try { localStorage.setItem(TRIO_KEY, JSON.stringify(now)); } catch {}
  return now;
}
function refreshTrio() {
  if (!TRIO) return;
  syncCats(); let was = {}; try { was = JSON.parse(localStorage.getItem(TRIO_KEY)) || {}; } catch {}
  drawTrio(was); trioLatest().then(n => { if (n) drawTrio(n); }).catch(() => {});
}
function drawTrio(latest) {
  let sib = {}; try { sib = JSON.parse(TRIO.siblings()); } catch {}
  const line = (k, el) => {
    const s = sib[k] || {}; let t = '';
    if (s.installed) { t = s.version ? 'v' + s.version : ''; if (s.version && latest[k] && vNewer(latest[k], s.version)) t += ` → v${latest[k]} is out, open to update`; }
    $(el).textContent = t ? '· ' + t : '';
  };
  line('purrcast', '#purrStat'); line('zamoled', '#zamStat');
  const parts = [`${S.streak.count} ${streakText()}`, `${S.caught | 0} cats caught`]; if (sib.purrcast && sib.purrcast.stat) parts.push(sib.purrcast.stat); if (sib.zamoled && sib.zamoled.stat) parts.push(sib.zamoled.stat);
  renderClubHero(sib);
  const club = $('#catClub'); club.textContent = 'Cat Club: ';
  parts.forEach((t, i) => { if (i) club.append(' · '); const s = document.createElement('span'); if (i === 0) s.className = 'streak-v'; s.textContent = t; club.append(s); });
}
$('#weatherHere').addEventListener('click', () => {
  const d = nav.dest; if (!d || !TRIO) return;
  TRIO.openUri(`purrcast://weather?lat=${d.lat}&lon=${d.lon}&name=${encodeURIComponent(d.name || '')}`, REPO_URL + '/releases');
});
if (TRIO) $('#weatherHere').hidden = false;
window.__macOpenPlace = (lat, lon, name) => selectPlace({ name: name || 'Shared place', sub: `${(+lat).toFixed(5)}, ${(+lon).toFixed(5)}`, lat: +lat, lon: +lon }, { quiet: true });
window.__macCheckPending = () => { try { const j = TRIO && TRIO.takePlace(); if (j) { const p = JSON.parse(j); window.__macOpenPlace(p.lat, p.lon, p.name); } } catch {} };

/* --- long-press to drop a pin (MapLibre has no native touch long-press) --- */
let lpFired = 0;
function setupLongPress() {
  const el = map.getCanvasContainer(); let t = null, sx = 0, sy = 0; const down = new Set();
  const cancel = () => { clearTimeout(t); t = null; };
  el.addEventListener('pointerdown', e => {
    down.add(e.pointerId); if (down.size > 1) return cancel();
    sx = e.clientX; sy = e.clientY;
    t = setTimeout(() => {
      t = null; lpFired = Date.now(); haptic(35);
      const r = el.getBoundingClientRect(), ll = map.unproject([sx - r.left, sy - r.top]);
      dropPin(ll.lat, ll.lng);
    }, 550);
  });
  el.addEventListener('pointermove', e => { if (t && Math.hypot(e.clientX - sx, e.clientY - sy) > 10) cancel(); });
  for (const ev of ['pointerup', 'pointercancel']) el.addEventListener(ev, e => { down.delete(e.pointerId); cancel(); });
}
async function dropPin(lat, lon) {
  const place = { name: 'Dropped pin', sub: `${lat.toFixed(5)}, ${lon.toFixed(5)}`, lat, lon };
  selectPlace(place, { quiet: true });
  try {
    const r = await fetch(`${SV().nominatim}/reverse?format=jsonv2&lat=${lat}&lon=${lon}&zoom=18`);
    const j = await r.json(); if (j.display_name && nav.dest === place) {
      const parts = j.display_name.split(', '); place.name = j.name || parts[0]; place.sub = parts.slice(1, 4).join(', ');
      showDest(place);
    }
  } catch {}
}

/* --- map taps: POIs, alternative routes --- */
function onMapClick(e) {
  if (Date.now() - lpFired < 600) return;
  $('#results').hidden = true;
  if (map.getLayer('route-alt')) {
    const f = map.queryRenderedFeatures([[e.point.x - 8, e.point.y - 8], [e.point.x + 8, e.point.y + 8]], { layers: ['route-alt'] })[0];
    if (f) return selectAlt(f.properties.i);
  }
  if (map.getLayer('pois') && poisShown()) {
    const f = map.queryRenderedFeatures([[e.point.x - 10, e.point.y - 10], [e.point.x + 10, e.point.y + 10]], { layers: ['pois'] })[0];
    if (f && f.properties.name) { const [lon, lat] = f.geometry.coordinates; return selectPlace({ name: f.properties.name, sub: pretty(f.properties.subclass || f.properties.class), lat, lon }, { quiet: true }); }
  }
  if (!nav.active) sheet.to(9);
}

/* --- POI clustering: below z14.5, bin viewport POIs into count bubbles --- */
const clusters = new Map();
function updateClusters() {
  const z = map.getZoom(), keep = new Map();
  if (!nav.dest && !quest.on && z < 14.5 && z >= 11.5 && map.getSource('openmaptiles') && map.isStyleLoaded()) {
    let feats = []; try { feats = map.querySourceFeatures('openmaptiles', { sourceLayer: 'poi', filter: ['has', 'name'] }); } catch {}
    /* cells are fixed to the ground, so a bubble keeps its place and its marker while you pan */
    const lv = Math.round(z), cells = 2 ** lv * 512 / 96, b = map.getBounds(), seen = new Set(), CAP = 4000;
    for (let i = 0; i < feats.length && i < CAP; i++) {
      const g = feats[i].geometry; if (g.type !== 'Point') continue;
      const [lon, lat] = g.coordinates; if (!b.contains([lon, lat])) continue;
      const k = `${feats[i].properties.name}|${lon.toFixed(5)}|${lat.toFixed(5)}`; if (seen.has(k)) continue; seen.add(k);
      const m = maplibregl.MercatorCoordinate.fromLngLat([lon, lat]), id = `${lv}/${Math.floor(m.x * cells)}/${Math.floor(m.y * cells)}`, c = keep.get(id) || { n: 0, lat: 0, lon: 0 };
      c.n++; c.lat += lat; c.lon += lon; keep.set(id, c);
      if (keep.size > 60) { keep.delete(id); break; }
    }
  }
  for (const [id, c] of keep) if (c.n < 2) keep.delete(id);   // one place is not a group
  for (const [id, m] of clusters) if (!keep.has(id)) { m.remove(); clusters.delete(id); }
  for (const [id, c] of keep) {
    const ll = [c.lon / c.n, c.lat / c.n], text = c.n > 99 ? '99+' : String(c.n); let m = clusters.get(id);
    if (!m) {
      const el = document.createElement('button'); el.className = 'cluster'; el.innerHTML = '<i></i>';
      el.addEventListener('click', ev => { ev.stopPropagation(); map.easeTo({ center: m.getLngLat(), zoom: Math.min(16, map.getZoom() + 2.5) }); });
      m = new maplibregl.Marker({ element: el }).setLngLat(ll).addTo(map); clusters.set(id, m);
    } else m.setLngLat(ll);
    const el = m.getElement(); if (el.firstChild.textContent !== text) { el.firstChild.textContent = text; el.setAttribute('aria-label', text + ' places here, zoom in'); }
  }
}

/* ================= servers ================= */
const trim = u => (u || '').trim().replace(/\/+$/, '');
const SV = () => ({
  photon: trim(S.servers.photon) || 'https://photon.komoot.io',
  nominatim: trim(S.servers.nominatim) || 'https://nominatim.openstreetmap.org',
  osrm: trim(S.servers.osrm),
});
function osrmBase(mode) {
  const o = SV().osrm;
  if (o) return `${o}/route/v1/${mode === 'foot' ? 'foot' : 'driving'}`;
  return mode === 'foot' ? 'https://routing.openstreetmap.de/routed-foot/route/v1/driving' : 'https://router.project-osrm.org/route/v1/driving';
}

/* ================= location ================= */
let meMarker = null, simTimer = null, simHeading = Math.random() * 6.28, watchId = null;
const firstFix = { done: false };

/* ================= driving extras: stops along the route, speed limit, cat co-pilot voice, rain at the destination ================= */
const OVERPASS = ['https://overpass-api.de/api/interpreter', 'https://overpass.kumi.systems/api/interpreter'];
async function overpass(q) {
  for (const url of OVERPASS) {
    const ac = new AbortController(), t = setTimeout(() => ac.abort(), 14000);
    try {
      const r = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: 'data=' + encodeURIComponent(q), signal: ac.signal });
      if (r.ok) return await r.json();
    } catch {} finally { clearTimeout(t); }
  }
  throw new Error('overpass unavailable');
}

/* Stops along the way: fuel, coffee and rest areas near the part of the route still ahead of you. One tap adds one as a stop. */
const STOP_KINDS = {
  fuel: { icon: ic('fuel'), label: 'Fuel', sel: ['[amenity=fuel]'] },
  coffee: { icon: ic('coffee'), label: 'Coffee', sel: ['[amenity=cafe]'] },
  rest: { icon: ic('rest'), label: 'Rest', sel: ['[highway=rest_area]', '[amenity=toilets]', '[highway=services]'] },
};
function routeAhead(maxPts = 45) {
  const line = nav.routes[nav.sel]?.geometry.coordinates || []; if (line.length < 2) return [];
  let start = 0;
  if (nav.active && me) { let best = Infinity; line.forEach((c, i) => { const d = dist([me.lat, me.lon], [c[1], c[0]]); if (d < best) { best = d; start = i; } }); }
  const rest = line.slice(start), step = Math.max(1, Math.ceil(rest.length / maxPts)), pts = [];
  for (let i = 0; i < rest.length; i += step) pts.push([rest[i][1], rest[i][0]]);
  const last = rest[rest.length - 1]; if (last) pts.push([last[1], last[0]]);
  let acc = 0; return pts.map((p, i) => { if (i) acc += dist(pts[i - 1], p); return { lat: p[0], lon: p[1], at: acc }; });
}
/* All three kinds in one question. A detour is guessed from how far off the road the place is. */
async function findStops() {
  const pts = routeAhead(); if (pts.length < 2) return {};
  const poly = pts.map(p => p.lat.toFixed(5) + ',' + p.lon.toFixed(5)).join(','), sel = Object.values(STOP_KINDS).flatMap(k => k.sel);
  const j = await overpass(`[out:json][timeout:20];(${sel.map(x => `nwr(around:600,${poly})${x};`).join('')});out center 160;`), out = { coffee: [], fuel: [], rest: [] }, seen = [];
  for (const e of j.elements || []) {
    const lat = e.lat ?? e.center?.lat, lon = e.lon ?? e.center?.lon, t = e.tags || {}; if (lat == null || lon == null) continue;
    const kind = t.amenity === 'fuel' ? 'fuel' : t.amenity === 'cafe' ? 'coffee' : 'rest'; if (seen.some(s => s[2] === kind && dist(s, [lat, lon]) < 60)) continue; seen.push([lat, lon, kind]);
    let bi = 0, bd = Infinity; pts.forEach((p, i) => { const d = dist([lat, lon], [p.lat, p.lon]); if (d < bd) { bd = d; bi = i; } });
    out[kind].push({ name: t.name || t.brand || t.operator || STOP_KINDS[kind].label, sub: t['addr:street'] || '', lat, lon, ahead: pts[bi].at, off: bd, mins: Math.max(1, Math.round((bd * 2.8 / 8 + 60) / 60)) });
  }
  for (const k in out) out[k] = out[k].sort((a, b) => a.ahead - b.ahead).slice(0, 12);
  return out;
}
const along = { open: '', hits: null, state: '', at: 0, key: '' };
function drawAlong(still) {
  const right = k => along.state === 'busy' ? 'Looking…' : along.state === 'fail' ? 'Try again' : !along.hits ? 'Find' : along.hits[k].length ? `Adds ${Math.min(...along.hits[k].map(h => h.mins))} min` : 'None nearby';
  $('#alongList').classList.toggle('still', !!still);
  $('#alongList').innerHTML = ['coffee', 'fuel', 'rest'].map(k => { const has = along.hits && along.hits[k].length;
    return `<button class="rw kind" data-along="${k}" aria-expanded="${along.open === k}">${STOP_KINDS[k].icon}<span class="grow t">${STOP_KINDS[k].label}</span><span class="w${along.hits && !has ? ' none' : ''}">${right(k)}</span></button>`
      + (along.open === k && has ? '<ul class="rows small">' + along.hits[k].map((p, i) => `<li><span class="rw"><span class="grow"><span class="t">${esc(p.name)}</span><span class="s">${esc([fmtDist(p.ahead) + ' ahead', p.sub].filter(Boolean).join(', '))}</span></span></span><button class="chip" data-add="${i}" aria-label="Add ${esc(p.name)} as a stop">Add</button></li>`).join('') + '</ul>' : ''); }).join('');
}
async function loadAlong() {
  const key = nav.dest ? nav.dest.lat + ',' + nav.dest.lon + nav.wps.length : '';
  if (along.state === 'busy' || (along.hits && along.key === key && Date.now() - along.at < 5 * 60000)) return;
  along.state = 'busy'; along.hits = null; along.key = key; drawAlong(true);
  try { along.hits = await findStops(); if (!along.hits.fuel) along.hits = { coffee: [], fuel: [], rest: [] }; along.state = ''; along.at = Date.now(); } catch { along.hits = null; along.state = 'fail'; }
  drawAlong(true);
}
$('#along').addEventListener('click', e => {
  const add = e.target.closest('[data-add]'), kind = e.target.closest('[data-along]');
  if (add) return addAlongStop(along.hits[along.open][+add.dataset.add]);
  if (kind) { along.open = along.open === kind.dataset.along ? '' : kind.dataset.along; drawAlong(true); loadAlong(); if (nav.active) sheet.to(0); }
});
function addAlongStop(p) {
  nav.wps.push({ name: p.name, sub: p.sub || '', lat: p.lat, lon: p.lon }); renderStops(); drawMarkers(); haptic(20);
  along.open = ''; drawAlong(true); toast(`${p.name} added as a stop`, 2200);
  if (nav.active) { nav.lastReroute = 0; reroute(); sheet.to(1); } else fetchRoute();
}

/* Speed limit on a road sign, read from OpenStreetMap's maxspeed tags (the free routing service has no limits). Not every road is tagged. */
const limit = { v: null, at: 0, lat: 0, lon: 0 };
function parseLimit(s) { const m = /^(\d{2,3})\s*(mph)?$/i.exec(String(s || '').trim()); if (!m) return null; const v = m[2] ? Math.round(+m[1] * 1.609) : +m[1]; return v >= 5 && v <= 140 ? v : null; }
async function refreshLimit() {
  if (S.limitSign === false || !nav.active || !me || nav.mode === 'foot') return;
  if (Date.now() - limit.at < 20000 && dist([me.lat, me.lon], [limit.lat, limit.lon]) < 200) return;
  limit.at = Date.now(); limit.lat = me.lat; limit.lon = me.lon;
  try {
    const j = await overpass(`[out:json][timeout:10];way(around:25,${me.lat},${me.lon})[highway][maxspeed];out tags 6;`);
    limit.v = (j.elements || []).map(e => parseLimit(e.tags?.maxspeed)).find(Boolean) || null;
  } catch { limit.v = null; }
  renderSpeedo();
}

/* Cat co-pilot: the same directions with a little purr. */
let catN = 0;
const CAT_FAR = ['Purr… ', 'Meow! ', 'Mrrp… ', 'Nya! ', ''], CAT_NOW = [' Meow!', ' Purr-fect.', '', ' Mrrp!', ''];
function catSay(kind, text) {
  if (S.catVoice === false) return text; catN++;
  if (kind === 'far') return CAT_FAR[catN % CAT_FAR.length] + text;
  if (kind === 'start') return `Purr… let's go! ${text}`;
  if (kind === 'arrive') return 'Purr-fect! You have arrived. Meow!';
  return text + CAT_NOW[catN % CAT_NOW.length];
}

/* Weather where you are going, for the time you will get there (the same free forecast Purrcast uses). */
const wxCache = {};
/* The free Open-Meteo hourly forecast for a point, cached for 15 minutes (shared by the arrival line, the chips and the commute check). */
async function fetchWx(lat, lon) {
  const key = (+lat).toFixed(2) + ',' + (+lon).toFixed(2);
  if (wxCache[key] && Date.now() - wxCache[key].t < 15 * 60000) return wxCache[key].j;
  const j = await (await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lon}&hourly=temperature_2m,precipitation_probability,precipitation,weather_code&timezone=auto&forecast_days=2`)).json();
  if (!j || !j.hourly) throw new Error('no forecast');
  wxCache[key] = { t: Date.now(), j };
  return j;
}
const chipText = c => c.rain ? `${c.pop}% rain, ${c.t}°` : `${c.t}°, dry`;
const wetHour = (p, c) => p >= 50 || (c >= 51 && c <= 67) || (c >= 80 && c <= 99);
/* One line about rain: when it starts in the next hours, or what the sky does when you arrive. */
function rainLine(j, now, arrive) {
  const off = (j.utc_offset_seconds || 0) * 1000, h = j.hourly, ms = h.time.map(t => Date.parse(t + 'Z') - off); if (!ms.length) return null;
  let best = 0; ms.forEach((t, i) => { if (Math.abs(t - arrive) < Math.abs(ms[best] - arrive)) best = i; });
  const wet = i => wetHour(h.precipitation_probability[i] ?? 0, h.weather_code[i]), pop = Math.round(h.precipitation_probability[best] ?? 0), t = Math.round(h.temperature_2m[best]);
  if (wet(best)) return { rain: true, pop, t, cat: 'rainy', text: `Rain likely when you arrive, ${t}°` };
  const next = ms.findIndex((x, i) => x > now && x < now + 8 * 3600000 && wet(i));
  if (next >= 0) return { rain: false, soon: true, pop, t, cat: 'rainy', text: `Rain around ${new Date(ms[next]).toLocaleTimeString([], { hour: 'numeric' })}, go before that` };
  return { rain: false, pop, t, cat: h.weather_code[best] <= 1 ? 'fair' : 'overcast', text: `${t}° and dry when you arrive` };
}
async function destWeather() {
  const r = nav.routes[nav.sel], d = nav.dest, el = $('#destWx'), trip = $('#tripRain'); nav.wx = null; trip.hidden = true;
  if (!r || !d) { el.hidden = true; return; }
  try {
    const j = await fetchWx(d.lat, d.lon), w = rainLine(j, Date.now(), Date.now() + (r.duration || 0) * 1000); if (nav.dest !== d || !w) return;
    nav.wx = w; const html = `<img src="assets/reactions/rx-${w.cat}-${rxLook(festiveNow())}.png" alt="" width="40" height="40"><span>${esc(w.text)}</span>`;
    el.innerHTML = html; el.hidden = false; trip.innerHTML = html; trip.hidden = !w.rain;
  } catch { el.hidden = true; }
}

/* ================= navigation that behaves like Waze / Google Maps =================
   Your position is snapped to the route line (so the arrow rides the road, not the GPS noise), the arrow moves smoothly between fixes,
   the heading follows the road, distances are measured along the route, the travelled part of the line disappears, voice prompts
   come earlier the faster you drive, the camera zooms in for turns, and it re-centres by itself after you look around. */
function prepRoute() {
  const r = nav.routes[nav.sel]; if (!r) return false; if (nav._prep === r && nav.cum) return true;
  const line = r.geometry.coordinates, cum = Glide.prepare(line);
  nav.cum = cum; nav._prep = r; nav.snap = null; nav.routeLen = cum[cum.length - 1] || r.distance || 1;
  const sum = nav.steps.reduce((a, st) => a + (st.distance || 0), 0) || nav.routeLen, k = nav.routeLen / sum; let a = 0;
  nav.stepAt = nav.steps.map(st => { const v = a * k; a += st.distance || 0; return v; }); // metres along the route where each step begins
  return true;
}
function snapToRoute() {
  if (!me || !prepRoute()) return null;
  const line = nav.routes[nav.sel].geometry.coordinates; if (line.length < 2) return null;
  const b = Glide.nearest(line, [me.lon, me.lat], nav.lastIdx || 0, 40, nav.cum); nav.offBy = b ? b.dist : Infinity;
  if (!b || b.dist > Math.max(30, (me.acc || 0) * 1.3)) { nav.snap = null; return null; } // off the road: raw position, rerouting takes over
  if (nav.snap && b.along < nav.snap.along) return nav.snap; // never slide backwards along the route
  nav.lastIdx = b.index; nav.snap = b; return b;
}
function roadHeading(sn) { // the direction of the road a few metres ahead, so the arrow does not wobble with GPS
  const line = nav.routes[nav.sel].geometry.coordinates; let j = sn.index + 1;
  while (j < line.length - 1 && nav.cum[j] < sn.along + 14) j++;
  return bearingDeg({ lat: sn.lat, lon: sn.lon }, { lat: line[j][1], lon: line[j][0] });
}
/* The arrow glides from where it is to the newest fix, as long as the phone took between the two. The camera follows in the same frame.
   One animation frame loop; it stops by itself when everything stands still. */
const glide = { from: null, to: null, t0: 0, ms: 1000, h: 0, held: false, raf: 0, last: 0, since: 0, lastFix: 0, cam: null };
function here(t) {
  const { from: a, to: b } = glide; if (!b) return null; if (!a || t >= 1) return b;
  if (nav.active && a.along != null && b.along != null && nav.cum) { const s = a.along + (b.along - a.along) * t, p = Glide.pointAt(nav.routes[nav.sel].geometry.coordinates, nav.cum, s, b.index); return { lat: p.lat, lon: p.lon, along: s, index: p.index, h: roadHeading({ ...p, along: s }) }; }
  return { lat: a.lat + (b.lat - a.lat) * t, lon: a.lon + (b.lon - a.lon) * t, h: b.h };
}
function moveMe(to, ts) {
  const now = performance.now(), cur = here(Math.min(1, (now - glide.t0) / glide.ms)), gap = glide.lastFix ? ts - glide.lastFix : 1000;
  glide.from = cur && dist([cur.lat, cur.lon], [to.lat, to.lon]) < 400 ? cur : null; glide.to = to; glide.t0 = now; glide.ms = Math.max(400, Math.min(2500, gap)); glide.lastFix = ts;
  if (!glide.from) glide.h = to.h; wakeGlide();
}
function wakeGlide() { if (!glide.raf && glide.to && meMarker) { glide.last = 0; glide.raf = requestAnimationFrame(glideFrame); } }
function glideFrame(now) {
  glide.raf = 0; const dt = glide.last ? Math.min(.05, (now - glide.last) / 1000) : .016; glide.last = now;
  const t = calm() ? 1 : Math.min(1, (now - glide.t0) / glide.ms), p = here(t), turn = angDiff(glide.h, p.h); if (!p) return;
  glide.h = calm() ? p.h : (glide.h + turn * (1 - Math.exp(-dt * 4)) + 360) % 360;
  meMarker.setLngLat([p.lon, p.lat]); meMarker.setRotation(nav.active || quest.walking ? glide.h : heading);
  if (nav.active && p.along != null) paintProgress(p.along, t >= 1);
  let busy = t < 1 || Math.abs(turn) > .4;
  if (nav.active && following && !glide.held) busy = driveCamera(p, dt) || busy;
  if (busy) glide.raf = requestAnimationFrame(glideFrame);
}
/* Leans the camera towards you: quickly at the start of a trip, tightly after that. Returns whether it is still moving. */
function driveCamera(p, dt) {
  const want = view3d ? { lon: p.lon, lat: p.lat, z: navZoom(), p: nav.dNext < 140 ? 50 : 60, b: glide.h } : { lon: p.lon, lat: p.lat, z: 17, p: 0, b: 0 };
  const c = glide.cam || (glide.cam = (() => { const m = map.getCenter(); glide.since = 0; return { lon: m.lng, lat: m.lat, z: map.getZoom(), p: map.getPitch(), b: map.getBearing(), pad: map.getPadding() }; })());
  glide.since += dt; const q = calm() ? 1 : 1 - Math.exp(-dt * (glide.since < 1 ? 5 : 14)), slow = calm() ? 1 : 1 - Math.exp(-dt * 3);
  c.lon += (want.lon - c.lon) * q; c.lat += (want.lat - c.lat) * q; c.z += (want.z - c.z) * slow; c.p += (want.p - c.p) * slow; c.b = (c.b + angDiff(c.b, want.b) * q + 360) % 360;
  const pad = drivePad(); for (const k of ['top', 'bottom', 'left', 'right']) c.pad[k] = (c.pad[k] || 0) + (pad[k] - (c.pad[k] || 0)) * slow;
  map.jumpTo({ center: [c.lon, c.lat], zoom: c.z, pitch: c.p, bearing: c.b, padding: { ...c.pad } });
  return Math.abs(want.z - c.z) > .005 || Math.abs(want.p - c.p) > .1 || Math.abs(angDiff(c.b, want.b)) > .2 || Math.abs(c.pad.top - pad.top) > .5 || dist([want.lat, want.lon], [c.lat, c.lon]) > .3;
}
let recenterT = null;
function scheduleRecenter(ms = 8000) {
  clearTimeout(recenterT);
  recenterT = setTimeout(() => { if (!nav.active && !quest.walking) return; follow(true); nav.active ? navCamera() : walkCamera(700); }, ms);
}
function routeOverview() {
  if (!nav.active || !nav.routes[nav.sel]) return; follow(false);
  const b = new maplibregl.LngLatBounds(); nav.routes[nav.sel].geometry.coordinates.slice(nav.snap?.index || 0).forEach(c => b.extend(c));
  sheet.to(9); map.fitBounds(b, { padding: { top: 190, bottom: 170, left: 50, right: 50 }, pitch: 0, bearing: 0, maxZoom: 17, duration: calm() ? 0 : 600 });
  scheduleRecenter(9000);
}

/* Speedometer, and a meow when you reach your chosen speed (80 km/h unless you change it in settings). */
let speedMs = 0, meowArmed = true;
function updateSpeed(prev, cur, spd) {
  let v = Number.isFinite(spd) && spd >= 0 ? spd : null;
  if (v === null && prev) { const dt = (cur.ts - prev.ts) / 1000; if (dt > 0.3 && dt < 10) v = dist([prev.lat, prev.lon], [cur.lat, cur.lon]) / dt; }
  if (v === null) return;
  speedMs = v < 0.6 ? 0 : speedMs + (v - speedMs) * 0.6; // stand still = 0, light smoothing otherwise
  renderSpeedo(); meowCheck();
}
function renderSpeedo() {
  const el = $('#speedo'); if (!el) return;
  const k = speedMs * 3.6, at = +S.meowAt;
  el.hidden = !(S.speedo !== false && (nav.active || k >= 3));
  Roll.set($('#speedoNum'), Math.round(k));
  el.classList.toggle('fast', at > 0 && k >= at);
  const lim = $('#limit'); if (lim) { const show = nav.active && S.limitSign !== false && limit.v; lim.hidden = !show; if (show) { $('#limitNum').textContent = limit.v; el.classList.toggle('over', k > limit.v + 3); } else el.classList.remove('over'); }
}
function meowCheck() {
  const k = speedMs * 3.6, at = +S.meowAt; if (!(at > 0)) return;
  if (k >= at && meowArmed) { meowArmed = false; meow(); } else if (k < at - 5) meowArmed = true;
}
function meow() {
  try {
    const ac = purr.ac || (purr.ac = new (window.AudioContext || window.webkitAudioContext)()); if (ac.state === 'suspended') ac.resume();
    const t = ac.currentTime, o = ac.createOscillator(), f = ac.createBiquadFilter(), g = ac.createGain();
    o.type = 'sawtooth';
    o.frequency.setValueAtTime(420, t); o.frequency.linearRampToValueAtTime(760, t + .16); o.frequency.linearRampToValueAtTime(980, t + .26); o.frequency.exponentialRampToValueAtTime(380, t + .7);
    f.type = 'bandpass'; f.Q.value = 4; f.frequency.setValueAtTime(700, t); f.frequency.linearRampToValueAtTime(1800, t + .22); f.frequency.exponentialRampToValueAtTime(900, t + .7);
    g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(.35, t + .06); g.gain.setValueAtTime(.35, t + .3); g.gain.exponentialRampToValueAtTime(.001, t + .75);
    o.connect(f).connect(g).connect(ac.destination); o.start(t); o.stop(t + .8);
  } catch {}
  haptic(40); toast(`Meow! ${Math.round(+S.meowAt)} km/h`, 2200);
}
setInterval(() => { if (me && Date.now() - me.ts > 6000 && speedMs) { speedMs = 0; renderSpeedo(); } }, 2000);

/* 3D navigation: the camera tilts, turns to face where you are heading and keeps you in the lower part of the screen. */
let view3d = S.view3d !== false, heading = 0;
const angDiff = (a, b) => ((b - a + 540) % 360) - 180;
function bearingDeg(a, b) {
  const y = Math.sin(rad(b.lon - a.lon)) * Math.cos(rad(b.lat));
  const x = Math.cos(rad(a.lat)) * Math.sin(rad(b.lat)) - Math.sin(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.cos(rad(b.lon - a.lon));
  return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360;
}
let hdAnchor = null;
function updateHeading(prev, cur) { // measured from a point a few metres back, so a slow walk still turns the map
  if (!hdAnchor) { hdAnchor = cur; return; }
  if (dist([hdAnchor.lat, hdAnchor.lon], [cur.lat, cur.lon]) >= 5) { heading = (heading + angDiff(heading, bearingDeg(hdAnchor, cur)) * 0.5 + 360) % 360; hdAnchor = cur; }
}
/* Where "the middle" of the map is: above the panel, or low on the screen while driving. */
const wide = () => innerWidth >= 700;
const listPad = () => wide() ? { top: 0, bottom: 0, left: 412, right: 0 } : { top: 0, bottom: Math.round(sheet.height * .218), left: 0, right: 0 };
const drivePad = () => ({ top: Math.round(sheet.height * .327), bottom: 0, left: wide() ? 412 : 0, right: 0 });
// the faster you go, the further the camera pulls back so you see the road ahead
const navZoom = () => Math.min(18.2, 17.4 - Math.min(1.6, speedMs * 3.6 / 70) + (nav.dNext < 200 ? (1 - nav.dNext / 200) * 0.8 : 0));
// while navigating, hide the shop dots and names so the road, the route and the next turn stand out
function navDeclutter(on) {
  syncPois();
  // buildings step back so the route and the next turn read clearly
  try { if (map.getLayer('building-3d')) map.setPaintProperty('building-3d', 'fill-extrusion-opacity', on ? 0.5 : MAP_THEME[S.theme === 'light' ? 'light' : 'dark'].extrusionOpacity); } catch {}
}
function navCamera() { glide.cam = null; map.stop(); wakeGlide(); }
/* Quest walking mode: as soon as the GPS sees you walking, the map tilts, turns to face where you are heading and follows you. */
function walkCamera(duration = 900) {
  if (!map || !me) return;
  map.easeTo({ center: [me.lon, me.lat], bearing: heading, pitch: 55, zoom: 18, padding: { top: Math.round(sheet.height * .2), bottom: 0, left: wide() ? 412 : 0, right: 0 }, duration, easing: t => t });
}
function setWalking(on) {
  if (quest.walking === on) return; quest.walking = on; document.body.classList.toggle('walking', on);
  wakeGlide();
  if (on) { toast('Walking mode', 1800); follow(true); walkCamera(700); }
  else if (!nav.active) { map.easeTo({ bearing: 0, pitch: 0, padding: listPad(), duration: 700 }); }
}
function walkWatch(cur) { // is the phone really walking? ~10 m at a walking pace within 20 s
  const w = quest.wAnchor || (quest.wAnchor = { lat: cur.lat, lon: cur.lon, ts: cur.ts });
  const d = dist([w.lat, w.lon], [cur.lat, cur.lon]), dt = (cur.ts - w.ts) / 1000;
  if (dt > 20) { quest.wAnchor = { lat: cur.lat, lon: cur.lon, ts: cur.ts }; if (d < 4 && quest.walking && Date.now() - (quest.lastMove || 0) > 30000) setWalking(false); return; }
  if (cur.acc <= 50 && d >= 10 && d / Math.max(1, dt) <= 3.2) { quest.lastMove = Date.now(); quest.wAnchor = { lat: cur.lat, lon: cur.lon, ts: cur.ts }; if (!quest.walking && quest.on) setWalking(true); }
  else if (quest.walking && d >= 4) quest.lastMove = Date.now();
}
function resetCamera() { map.easeTo({ pitch: 0, bearing: 0, padding: listPad(), duration: 600 }); }
function onPos(lat, lon, acc, ts = Date.now(), spd) {
  const prev = me; me = { lat, lon, acc, ts };
  updateHeading(prev, me); updateSpeed(prev, me, spd);
  if (!map) return;
  const sn = nav.active ? snapToRoute() : null; if (sn) heading = roadHeading(sn);
  if (!meMarker) { const el = document.createElement('div'); el.className = 'me'; meMarker = new maplibregl.Marker({ element: el, rotationAlignment: 'map', pitchAlignment: 'map' }).setLngLat([lon, lat]).addTo(map); }
  syncMeLook(); if (sn) trimDots(sn);
  moveMe(sn ? { lat: sn.lat, lon: sn.lon, h: heading, along: sn.along, index: sn.index } : { lat, lon, h: heading }, ts);

  if (!firstFix.done) {
    firstFix.done = true; follow(true);
    map.jumpTo({ center: [lon, lat], zoom: quest.on ? 17 : 16, padding: listPad() }); renderListHead();
    resolveCountry(); resolveHere(); renderNearby();
    if (quest.on) topUpCats();
  } else if (following && !nav.active && !glide.held) { if (quest.walking) walkCamera(900); else map.easeTo(quest.on ? { center: [lon, lat], pitch: 0, bearing: 0, padding: listPad(), duration: 600 } : { center: [lon, lat], duration: 600 }); }

  if (quest.on) { walkWatch(me); questTick(prev, me); }
  if (nav.active) navTick();
}
function startLocation() {
  if (!('geolocation' in navigator)) { $('#locLabel').textContent = 'Location not supported'; return; }
  if (watchId != null) navigator.geolocation.clearWatch(watchId);
  watchId = navigator.geolocation.watchPosition(
    p => { if (!S.sim) onPos(p.coords.latitude, p.coords.longitude, p.coords.accuracy || 20, p.timestamp, p.coords.speed); },
    err => { diag('geo', 'error code ' + err.code); $('#locLabel').textContent = err.code === 1 ? 'Location is off, tap the target to retry' : 'Can’t find you yet…'; if (!me) renderNearby(); },
    { enableHighAccuracy: true, maximumAge: 2000, timeout: 25000 });
}
function setSim(on) {
  S.sim = on; save(); clearInterval(simTimer); simTimer = null; if (!on) return;
  if (!me) onPos(KL[0], KL[1], 8);
  simTimer = setInterval(() => {
    simHeading += (Math.random() - .5) * .6;
    const p = offset([me.lat, me.lon], 3.1, simHeading); // brisk march, just under the walking cap
    onPos(p[0], p[1], 8);
  }, 1000);
}

/* ================= nearby (vector-tile POIs: no extra service) ================= */
const CATS_UI = [{ id: 'all', label: 'All' }, { id: 'food', label: 'Food' }, { id: 'coffee', label: 'Coffee' }, { id: 'sight', label: 'Sights' }, { id: 'shop', label: 'Shops' }, { id: 'park', label: 'Parks' }];
const ICON = { coffee: ic('coffee'), food: ic('food'), park: ic('park'), sight: ic('sight'), shop: ic('shop') };
let nearby = [], nearbyFilter = 'all', nearbyAt = null, nearbyTries = 0;

function maybeNearbyFromTiles() {
  if (!me || !map.isStyleLoaded() || !map.getSource('openmaptiles')) return;
  if (nearbyAt && dist([me.lat, me.lon], nearbyAt) < 300 && nearby.length) return;
  if (nearbyTries > 6 && nearby.length) return;
  const feats = map.querySourceFeatures('openmaptiles', { sourceLayer: 'poi', filter: ['has', 'name'] });
  const here = [me.lat, me.lon], seen = new Set(), out = [];
  for (const f of feats.slice(0, 6000)) {
    if (f.geometry.type !== 'Point') continue; const cat = catOfClass(f.properties.class); if (!cat) continue;
    const [lon, lat] = f.geometry.coordinates, d = dist(here, [lat, lon]); if (d > 1500) continue;
    const k = f.properties.name + cat; if (seen.has(k)) continue; seen.add(k);
    out.push({ id: `${lat},${lon}`, name: f.properties.name, lat, lon, cat, kind: pretty(f.properties.subclass || f.properties.class), d });
  }
  nearbyTries++;
  if (!out.length) return;
  nearby = out.sort((a, b) => a.d - b.d); nearbyAt = here; renderNearby();
}
const metres = p => Math.round(dist([me.lat, me.lon], [p.lat, p.lon]));
function renderListHead(n) {
  if (quest.on) { $('#listTitle').textContent = 'Cats are nearby'; $('#locLabel').textContent = 'Walk, or tap one to say hi'; $('#guide').src = 'assets/cats/grin-cat.svg'; return; }
  $('#listTitle').textContent = 'Near you'; $('#guide').src = guideCat();
  if (!me) return; const at = (S.here && dist([S.here.lat, S.here.lon], [me.lat, me.lon]) < 5000 && S.here.label || '').split(',')[0]; if (n === undefined) n = nearList().length;
  $('#locLabel').textContent = n ? `${n} places around ${at || 'you'}` : at ? 'Around ' + at : 'Around your location';
}
/* The cat in the corner: the supercat when it is with you, otherwise the smiling Noto cat. */
function guideCat() { const s = S.streak, open = allThreeInstalled() && S.heroOn !== false && heroPhase(s.count, s.ready, s.charge) === 'HERO'; return open ? `assets/hero/hero-smile-${Festive.heroLook(festiveNow())}.svg` : 'assets/cats/grin-smile-cat.svg'; }
const nearList = () => nearby.filter(p => nearbyFilter === 'all' || p.cat === nearbyFilter).slice(0, 40);
function renderNearby(still) {
  const savedChips = [S.saved.home && ['home', 'Home'], S.saved.work && ['work', 'Work']].filter(Boolean);
  $('#chips').hidden = quest.on;
  $('#chips').innerHTML = savedChips.map(([k, l]) => `<button class="chip" data-saved="${k}">${l}</button>`).join('') + CATS_UI.map(c => `<button class="chip" aria-pressed="${c.id === nearbyFilter}" data-c="${c.id}">${c.label}</button>`).join('');
  const list = me ? nearList() : []; let html;
  if (!me) html = '<li class="empty"><img src="assets/cats/black-cat.svg" alt="" width="44" height="44"><span>Allow location to see places near you. You can still search above.</span></li>';
  else if (!nearby.length) html = '<li class="empty"><img src="assets/cats/cat-face.svg" alt="" width="44" height="44"><span>Sniffing out places nearby…</span></li>';
  else html = list.length ? list.map(p => { const m = metres(p); return rowLi(`data-id="${esc(p.id)}"`, { icon: ICON[p.cat], title: p.name, sub: p.kind, right: m < 1000 ? m + ' m' : fmtDist(m) }); }).join('') : '<li class="empty"><span>Nothing here. Try another category.</span></li>';
  const ul = $('#places'); ul.classList.toggle('still', !!still); ul.innerHTML = html; renderListHead(list.length);
}
$('#chips').addEventListener('click', e => {
  const b = e.target.closest('.chip'); if (!b) return;
  if (b.dataset.saved) return choose(S.saved[b.dataset.saved]);
  const x = $('#chips').scrollLeft; nearbyFilter = b.dataset.c; renderNearby(); $('#chips').scrollLeft = x; syncPois(); if (sheet.index === 2) sheet.to(1);
});
$('#places').addEventListener('click', e => {
  const li = e.target.closest('li[data-id]'); if (!li) return;
  const p = nearby.find(x => x.id === li.dataset.id); if (p) choose({ name: p.name, lat: p.lat, lon: p.lon, sub: p.kind, cat: p.cat });
});

/* ================= search: Photon + Nominatim (open source), blended ================= */
const dedupeKey = (lat, lon) => `${Math.round(lat * 1000)},${Math.round(lon * 1000)}`; // ~111 m grid
async function resolveCountry() {
  if (!me) return;
  const c = S.country; if (c && dist([c.lat, c.lon], [me.lat, me.lon]) < 300000) return;
  try {
    const j = await (await fetch(`${SV().nominatim}/reverse?format=jsonv2&lat=${me.lat}&lon=${me.lon}&zoom=3&addressdetails=1`)).json();
    const cc = j.address?.country_code; if (cc) { S.country = { cc, lat: me.lat, lon: me.lon }; save(); }
  } catch {}
}
/* "Near you" names where you are the way Purrcast does: the town (never a council) and the state, e.g. Shah Alam, Selangor. */
async function resolveHere() {
  if (!me) return;
  const h = S.here; if (h && dist([h.lat, h.lon], [me.lat, me.lon]) < 3000) return showHere();
  try {
    const j = await (await fetch(`${SV().nominatim}/reverse?format=jsonv2&lat=${me.lat}&lon=${me.lon}&zoom=14&addressdetails=1&accept-language=${encodeURIComponent(UI_LANG + ',en')}`)).json();
    const label = resultSub({ address: Object.assign({}, j.address, { cc: j.address?.country_code }), userCc: j.address?.country_code, name: '' }); if (!label) return;
    S.here = { label, lat: me.lat, lon: me.lon }; save(); showHere();
  } catch {}
}
function showHere() { if (!nav.active) renderListHead(); }
function searchOrigin() { if (me) return [me.lat, me.lon]; const c = map.getCenter(); return [c.lat, c.lng]; }

const UI_LANG = (navigator.language || 'en').toLowerCase();
const PHOTON_LANG = ['en', 'de', 'fr', 'it'].includes(UI_LANG.slice(0, 2)) ? UI_LANG.slice(0, 2) : 'en'; // Photon only localises these
async function photonSearch(q, o, signal) {
  const r = await fetch(`${SV().photon}/api/?q=${encodeURIComponent(q)}&limit=8&lat=${o[0]}&lon=${o[1]}&lang=${PHOTON_LANG}`, { signal });
  if (!r.ok) throw new Error(r.status);
  return (await r.json()).features.map(f => {
    const p = f.properties, name = p.name || [p.street, p.housenumber].filter(Boolean).join(' ');
    const cc = (p.countrycode || '').toLowerCase();
    // the line under the result points at the town, the city or the state: never a council, never a county on its own
    return { name, sub: resultSub({ name, street: p.name ? p.street : null, address: { city: p.city, suburb: p.locality || p.district, state: p.state, country: p.country, cc }, userCc: S.country?.cc }),
      lat: f.geometry.coordinates[1], lon: f.geometry.coordinates[0], cc: (p.countrycode || '').toLowerCase() || null, src: 'photon', kind: `${p.osm_key}:${p.osm_value}` };
  }).filter(x => x.name);
}
async function nominatimSearch(q, o, signal) {
  const vb = `${o[1] - .5},${o[0] + .5},${o[1] + .5},${o[0] - .5}`;
  const r = await fetch(`${SV().nominatim}/search?format=jsonv2&limit=8&addressdetails=1&accept-language=${encodeURIComponent(UI_LANG + ',en')}&q=${encodeURIComponent(q)}&viewbox=${vb}`, { signal });
  if (!r.ok) throw new Error(r.status);
  return (await r.json()).map(x => { const parts = x.display_name.split(', '), nm = x.name || parts[0];
    return { name: nm, sub: resultSub({ name: nm, address: Object.assign({}, x.address, { cc: x.address?.country_code }), userCc: S.country?.cc }) || parts.slice(1, 4).join(', '), lat: +x.lat, lon: +x.lon, cc: x.address?.country_code || null, src: 'nominatim', kind: `${x.category}:${x.type}`, imp: +x.importance || 0 }; });
}
/* --- ranking: text relevance + distance + provider agreement + prominence (not distance alone) --- */
const norm = t => String(t || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[^\p{L}\p{N}\s]/gu, ' ').replace(/\s+/g, ' ').trim();
function relevance(q, r) {
  const nq = norm(q), nn = norm(r.name); if (!nq || !nn) return 0;
  if (nn === nq) return 1;
  if (nn.startsWith(nq)) return .88;
  const toks = nq.split(' '), words = nn.split(' ');
  if (toks.every(t => words.some(w => w.startsWith(t)))) return .75;
  if (nn.includes(nq)) return .6;
  const hay = nn + ' ' + norm(r.sub);
  return .15 + .35 * toks.filter(t => hay.includes(t)).length / toks.length;
}
const LANDMARK = /^(tourism:(attraction|museum|viewpoint|gallery|zoo|theme_park)|aeroway:|railway:(station|halt)|shop:mall|amenity:(place_of_worship|university|hospital|marketplace)|leisure:(park|stadium)|building:(mosque|church|temple))/;
const MINOR = /^(highway:|place:(house|house_number)|building:(yes|house|residential))/;
function mergeRank(q, o, lists) {
  const keys = new Map(), out = [], hasDigit = /\d/.test(q);
  for (const list of lists) for (const r of list || []) {
    const k = dedupeKey(r.lat, r.lon), ex = keys.get(k);
    if (ex) { ex.agree++; continue; }           // same place from another provider (~111 m grid) → confidence, not a duplicate row
    r.agree = 1; keys.set(k, r); out.push(r);
  }
  for (const r of out) {
    r.d = dist(o, [r.lat, r.lon]); r.rel = relevance(q, r);
    const boost = (LANDMARK.test(r.kind || '') ? .12 : 0) - (!hasDigit && MINOR.test(r.kind || '') ? .08 : 0) + (r.imp || 0) * .15;
    r.score = .55 * r.rel + .25 / (1 + r.d / 8000) + (r.agree > 1 ? .08 : 0) + boost;
  }
  // country scope: if anything matches your country, drop the rest; otherwise keep the global list (Eiffel Tower from Malaysia still works)
  const cc = S.country?.cc; let res = out;
  if (cc && out.some(r => r.cc === cc)) res = out.filter(r => r.cc === cc || (r.cc == null && r.d < 200000));
  return res.sort((a, b) => b.score - a.score).slice(0, 8);
}

/* --- paste coordinates or a map link and it just goes there (no internet needed for this part) --- */
function parseCoords(q) {
  q = q.trim(); let m;
  m = q.match(/(?:@|[?&]q=|[?&]ll=|[?&]query=|geo:|#map=\d+\/|!3d|mlat=)(-?\d{1,2}(?:\.\d+)?)[,/&\s]+(?:mlon=|!4d)?(-?\d{1,3}(?:\.\d+)?)/);
  if (!m) m = q.match(/^\(?\s*(-?\d{1,2}(?:\.\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:\.\d+)?)\s*\)?$/);
  if (!m) return null;
  const lat = +m[1], lon = +m[2]; if (Math.abs(lat) > 90 || Math.abs(lon) > 180) return null;
  return { name: `${lat.toFixed(5)}, ${lon.toFixed(5)}`, sub: 'Coordinates', lat, lon, cc: null, src: 'coords', icon: ic('pin') };
}
async function withRetry(fn) { try { return await fn(); } catch (e) { if (e?.name === 'AbortError') throw e; await new Promise(r => setTimeout(r, 400)); return fn(); } }
/* Typing asks Photon only; Nominatim (whose usage policy forbids search-as-you-type) is asked when the person presses Enter. */
async function blendSearch(q, signal, explicit = true) {
  q = holisticQuery(q);   // a council typed as a place ("Majlis Perbandaran Petaling Jaya Selatan") is searched as the place it governs
  const o = searchOrigin(), pin = parseCoords(q);
  if (pin) return [pin];
  const [ph, nm] = (await Promise.allSettled([withRetry(() => photonSearch(q, o, signal)), explicit ? withRetry(() => nominatimSearch(q, o, signal)) : Promise.resolve(null)])).map(r => r.status === 'fulfilled' ? r.value : null);
  if (!ph && !nm) throw new Error('search providers failed');
  return mergeRank(q, o, [ph, nm]);
}

/* ================= web search: asks Wikipedia for places that have an article, with coordinates ================= */
const webCbs = {}; let webSeq = 0;
window.__webGot = (id, status, url, body) => { const f = webCbs[id]; if (f) { delete webCbs[id]; f({ status, url, body }); } };
function webGet(url, ms = 9000, signal) {
  return new Promise((res, rej) => {
    if (signal) { if (signal.aborted) return rej(new DOMException('stopped', 'AbortError')); signal.addEventListener('abort', () => rej(new DOMException('stopped', 'AbortError')), { once: true }); }
    if (window.AndroidWeb) {
      const id = 'w' + (++webSeq), t = setTimeout(() => { delete webCbs[id]; rej(new Error('timeout')); }, ms);
      webCbs[id] = r => { clearTimeout(t); r.status >= 200 && r.status < 400 ? res(r) : rej(new Error(r.status)); };
      AndroidWeb.get(url, id);
    } else {
      const ac = new AbortController(), t = setTimeout(() => ac.abort(), ms);
      fetch(url, { signal: ac.signal }).then(async r => { clearTimeout(t); r.ok ? res({ status: r.status, url: r.url, body: await r.text() }) : rej(new Error(r.status)); }, e => { clearTimeout(t); rej(e); });
    }
  });
}
const SKIP_HOST = /(^|\.)(facebook|instagram|tiktok|twitter|youtube|pinterest|linkedin|reddit|tripadvisor)\.[a-z.]+$|(^|\.)x\.com$|duckduckgo\.com|bing\.com|google\./;
function hostOf(u) { try { return new URL(u).hostname.replace(/^www\./, ''); } catch { return ''; } }
const okLL = (a, b) => isFinite(a) && isFinite(b) && Math.abs(a) <= 90 && Math.abs(b) <= 180 && !(a === 0 && b === 0);
const cleanTitle = t => String(t || '').split(/\s[-–—|·•:]\s/)[0].trim().slice(0, 80);
function pageCoords(html) { // structured data first, then map links, then meta tags
  const doc = new DOMParser().parseFromString(html, 'text/html'); let addr = null;
  const title = cleanTitle(doc.querySelector('meta[property="og:title"]')?.content || doc.title);
  for (const sc of doc.querySelectorAll('script[type="application/ld+json"]')) {
    let j; try { j = JSON.parse(sc.textContent); } catch { continue; }
    const stack = [j];
    while (stack.length) {
      const o = stack.pop(); if (!o || typeof o !== 'object') continue;
      if (Array.isArray(o)) { stack.push(...o); continue; }
      const g = o.geo && typeof o.geo === 'object' ? o.geo : o, la = +g.latitude, lo = +g.longitude;
      if (okLL(la, lo)) return { lat: la, lon: lo, name: typeof o.name === 'string' && o.name ? o.name.slice(0, 80) : title };
      if (!addr && o.address) {
        const a = o.address; const t = typeof a === 'string' ? a : [a.streetAddress, a.addressLocality, a.postalCode, a.addressRegion, typeof a.addressCountry === 'string' ? a.addressCountry : a.addressCountry?.name].filter(x => typeof x === 'string' && x).join(', ');
        if (t.length > 8) addr = { text: t, name: typeof o.name === 'string' ? o.name : title };
      }
      for (const k in o) if (o[k] && typeof o[k] === 'object') stack.push(o[k]);
    }
  }
  const N = '(-?\\d{1,3}\\.\\d{3,})', RES = [
    /"wgCoordinates":\{"lat":(-?[\d.]+),"lon":(-?[\d.]+)/, new RegExp(`!3d${N}!4d${N}`), new RegExp(`google\\.[a-z.]+/maps[^"'\\s<]*?@${N},${N}`),
    new RegExp(`(?:maps\\.google\\.[a-z.]+|google\\.[a-z.]+/maps)[^"'\\s<]*?[?&;](?:q|ll|center|daddr)=${N}(?:,|%2C)${N}`), new RegExp(`openstreetmap\\.org[^"'\\s<]*?mlat=${N}(?:&amp;|&)mlon=${N}`),
    new RegExp(`openstreetmap\\.org[^"'\\s<]*?#map=\\d+/${N}/${N}`), new RegExp(`geo:${N},${N}`), new RegExp(`maps\\.apple\\.com[^"'\\s<]*?[?&;](?:ll|q|coordinate)=${N},${N}`)];
  for (const re of RES) { const m = html.match(re); if (m && okLL(+m[1], +m[2])) return { lat: +m[1], lon: +m[2], name: title }; }
  const meta = n => doc.querySelector(`meta[name="${n}"],meta[property="${n}"]`)?.content;
  const pos = meta('geo.position') || meta('ICBM');
  if (pos) { const [la, lo] = pos.split(/[;,]/).map(Number); if (okLL(la, lo)) return { lat: la, lon: lo, name: title }; }
  const la = +(meta('place:location:latitude') || meta('og:latitude') || meta('business:contact_data:latitude')), lo = +(meta('place:location:longitude') || meta('og:longitude') || meta('business:contact_data:longitude'));
  if (okLL(la, lo)) return { lat: la, lon: lo, name: title };
  return addr ? { addr } : null;
}
async function geocodeAddress(text, signal) {
  const r = await fetch(`${SV().nominatim}/search?format=jsonv2&limit=1&q=${encodeURIComponent(text)}`, { signal });
  const j = r.ok ? await r.json() : []; return j[0] ? { lat: +j[0].lat, lon: +j[0].lon } : null;
}
async function wikiSearch(q, signal) {
  const lang = UI_LANG.slice(0, 2).replace(/[^a-z]/g, '') || 'en';
  const r = await webGet(`https://${lang}.wikipedia.org/w/api.php?action=query&format=json&origin=*&generator=search&gsrsearch=${encodeURIComponent(q)}&gsrlimit=6&prop=coordinates|description&colimit=6`, 9000, signal);
  const pages = Object.values(JSON.parse(r.body).query?.pages || {});
  return pages.filter(p => p.coordinates?.[0]).sort((a, b) => a.index - b.index).map(p => ({ name: p.title, sub: p.description || 'Wikipedia', lat: p.coordinates[0].lat, lon: p.coordinates[0].lon, src: 'web', icon: ic('globe'), host: 'wikipedia.org' }));
}
async function webSearch(q, signal) {
  const o = searchOrigin();
  const wk = await wikiSearch(q, signal).catch(() => null);
  if (!wk) throw new Error('web search failed');
  const pg = null;
  const keys = new Map(), out = [];
  for (const r of [...(pg || []), ...(wk || [])]) {
    const k = dedupeKey(r.lat, r.lon), ex = keys.get(k); if (ex) { ex.agree++; continue; }
    r.agree = 1; r.d = dist(o, [r.lat, r.lon]); r.rel = relevance(q, r); keys.set(k, r); out.push(r);
  }
  for (const r of out) r.score = r.agree * .5 + r.rel + .25 / (1 + r.d / 15000);
  return out.sort((a, b) => b.score - a.score).slice(0, 8);
}

let searchT, searchAbort, addingStop = false;
const qEl = $('#q'), resEl = $('#results');
function kindLabel(r) { // "Fuel · address" — helps tell apart ten places with the same name
  const v = (r.kind || '').split(':')[1]; if (!v || ['yes', 'house', 'house_number', 'residential', 'undefined', 'null'].includes(v)) return '';
  return pretty(v) + ' · ';
}
function showEmpty(msg) {
  resEl.hidden = false; resEl._data = []; resEl.classList.remove('still');
  resEl.innerHTML = `<li class="empty"><img src="assets/cats/black-cat.svg" alt="" width="44" height="44"><span>${esc(msg)}</span></li>`;
}
function showList(items, emptyMsg) {
  const was = resEl._data || []; resEl.classList.toggle('still', !resEl.hidden && was.length > 0); resEl.hidden = false; resEl._data = items;   // rows already on screen do not fly in again
  resEl.innerHTML = items.length ? items.map((r, i) => rowLi(`data-i="${i}"`, { icon: r.icon || ic('pin'), title: r.name, sub: kindLabel(r) + (r.sub || ''), right: r.d != null ? fmtDist(r.d) : '' })).join('') : `<li class="empty"><span>${esc(emptyMsg)}</span></li>`;
}
/* Matches from this phone, at once: saved places, recent searches and what is near you. */
function localMatches(q) {
  const o = searchOrigin(), all = [S.saved.home && { ...S.saved.home, icon: ic('home') }, S.saved.work && { ...S.saved.work, icon: ic('work') }, ...S.saved.favs.map(f => ({ ...f, icon: ic('star') })), ...S.recents.map(r => ({ ...r, icon: ic('clock') })), ...nearby.map(p => ({ name: p.name, sub: p.kind, lat: p.lat, lon: p.lon, icon: ICON[p.cat] }))].filter(Boolean), seen = new Set();
  return all.map(r => ({ ...r, d: dist(o, [r.lat, r.lon]), rel: relevance(q, r) })).filter(r => { const k = dedupeKey(r.lat, r.lon); if (r.rel < .6 || seen.has(k)) return false; seen.add(k); return true; }).sort((a, b) => b.rel - a.rel).slice(0, 4);
}
const withLocal = (items, q) => { const own = localMatches(q), k = new Set(own.map(r => dedupeKey(r.lat, r.lon))); return [...own, ...items.filter(r => !k.has(dedupeKey(r.lat, r.lon)))]; };
function showQuick() {
  const items = [];
  if (S.saved.home) items.push({ ...S.saved.home, icon: ic('home'), sub: 'Home' });
  if (S.saved.work) items.push({ ...S.saved.work, icon: ic('work'), sub: 'Work' });
  S.saved.favs.forEach(f => items.push({ ...f, icon: ic('star') }));
  S.recents.forEach(r => items.push({ ...r, icon: ic('clock') }));
  if (items.length) { showList(items, ''); items.forEach((it, i) => { if (it.sub === 'Home' || it.sub === 'Work') addListChip(resEl.children[i], it); }); } else resEl.hidden = true;
}
async function addListChip(li, p) {
  if (!li) return;
  try { const c = Commute.chip(await fetchWx(p.lat, p.lon), Date.now()); if (c && li.isConnected) { const s = document.createElement('span'); s.className = 's' + (c.rain ? ' wet' : ''); s.textContent = chipText(c); li.querySelector('.grow').append(s); } } catch {}
}
qEl.addEventListener('focus', () => { if (!qEl.value.trim()) showQuick(); });
qEl.addEventListener('input', () => {
  $('#clearQ').hidden = !qEl.value; clearTimeout(searchT); clearResultsMap();
  const v = qEl.value.trim(); if (!v) return showQuick();
  const own = localMatches(v); if (own.length) showList(own, ''); else if (v.length < 3) { resEl.hidden = true; return; }
  if (v.length >= 3) searchT = setTimeout(doSearch, 250);
});
qEl.addEventListener('keydown', e => { if (e.key === 'Enter') { clearTimeout(searchT); doSearch(true); qEl.blur(); } });
$('#clearQ').addEventListener('click', () => { clearResultsMap(); qEl.value = ''; $('#clearQ').hidden = true; qEl.focus(); showQuick(); });
const webRow = text => ({ name: `Search the web for “${text}”`, sub: 'Wikipedia, places that have an article', icon: ic('globe'), webAction: true });
async function doSearch(explicit = false) {
  const text = qEl.value.trim(); if (text.length < 2) return;
  searchAbort?.abort(); const ac = searchAbort = new AbortController();
  clearResultsMap(); if (resEl.hidden || !(resEl._data || []).length) { showList([], 'Searching…'); }
  let items = null; try { items = await blendSearch(text, ac.signal, explicit); } catch {}
  if (ac.signal.aborted) return;
  const weak = !items || !items.length || (items[0].rel < .5 && items[0].agree < 2);
  if (explicit && !weak) { showOnMap(items, text); return; }          // Enter: show where they all are
  if (!weak) { showList([...withLocal(items, text), webRow(text)], ''); return; }      // typing: suggestions
  await runWeb(text, withLocal(items || [], text), ac, true, explicit);
}
async function runWeb(text, base, ac, webFirst, toMap = false) {
  showList([...base, { name: 'Searching the web…', sub: 'Reading coordinates from the pages it finds', icon: ic('globe'), busy: true }], '');
  let web = []; try { web = await webSearch(text, ac.signal); } catch {}
  if (ac.signal.aborted) return;
  const seen = new Set(), all = [];
  for (const r of webFirst ? [...web, ...base] : [...base, ...web]) { const k = dedupeKey(r.lat, r.lon); if (seen.has(k)) continue; seen.add(k); all.push(r); }
  if (toMap && all.length) showOnMap(all, text, true); else showList(all.slice(0, 10), 'Nothing found on the web either. Try more of the name, or the area.');
}

/* --- search results as pins on the map: zoom out to see where they all are, tap a pin or card, then Go --- */
let resMarks = [], resSel = -1, resList = [];
function clearResultsMap() { resMarks.forEach(m => m.remove()); resMarks = []; resList = []; resSel = -1; $('#resultStrip').hidden = true; document.body.classList.remove('has-results'); }
function pickResult(r) {
  clearResultsMap(); resEl.hidden = true; qEl.value = ''; $('#clearQ').hidden = true;
  if (r.icon == null || r.src === 'web') { S.recents = [{ name: r.name, sub: r.sub, lat: r.lat, lon: r.lon }, ...S.recents.filter(x => dedupeKey(x.lat, x.lon) !== dedupeKey(r.lat, r.lon))].slice(0, 8); save(); renderSaved(); }
  qEl.blur(); choose({ name: r.name, sub: r.sub, lat: r.lat, lon: r.lon });
}
function selectResult(i, fly) {
  resSel = i; const strip = $('#resultStrip');
  resMarks.forEach((m, j) => m.getElement().classList.toggle('on', j === i));
  strip.querySelectorAll('.rcard[data-i]').forEach(c => c.classList.toggle('on', +c.dataset.i === i));
  strip.querySelector(`.rcard[data-i="${i}"]`)?.scrollIntoView({ behavior: calm() ? 'auto' : 'smooth', inline: 'center', block: 'nearest' });
  if (fly) map.easeTo({ center: [resList[i].lon, resList[i].lat], zoom: Math.max(map.getZoom(), 15.5), duration: 600 });
}
function showOnMap(items, text, fromWeb) {
  clearResultsMap(); resEl.hidden = true;
  resList = items.filter(r => isFinite(r.lat) && isFinite(r.lon)).slice(0, 10);
  if (!resList.length) { showEmpty('No results. Try a different spelling.'); return; }
  const strip = $('#resultStrip'), o = searchOrigin();
  strip.innerHTML = resList.map((r, i) => `<div class="rcard" data-i="${i}"><div class="rtop"><span class="rnum">${i + 1}</span><b>${esc(r.name)}</b></div><small>${esc(kindLabel(r))}${esc(r.sub)}</small><div class="rbot"><span>${fmtDist(r.d != null ? r.d : dist(o, [r.lat, r.lon]))}</span><button class="go" data-i="${i}">Go</button></div></div>`).join('')
    + (fromWeb ? '' : '<div class="rcard web"><div class="rtop"><b>Search the web</b></div><small>Not here? Look it up on the internet</small></div>');
  strip._q = text; strip.hidden = false; document.body.classList.add('has-results'); strip.scrollLeft = 0;
  resList.forEach((r, i) => {
    const el = document.createElement('button'); el.className = 'result-pin'; el.innerHTML = `<i>${i + 1}</i>`; el.setAttribute('aria-label', r.name);
    el.addEventListener('click', ev => { ev.stopPropagation(); selectResult(i, false); });
    resMarks.push(new maplibregl.Marker({ element: el }).setLngLat([r.lon, r.lat]).addTo(map));
  });
  const b = new maplibregl.LngLatBounds(); resList.forEach(r => b.extend([r.lon, r.lat])); if (me) b.extend([me.lon, me.lat]);
  follow(false); sheet.to(9);
  setTimeout(() => { if (!resList.length) return; map.fitBounds(b, { padding: { top: 130, bottom: 280, left: 50, right: 50 }, maxZoom: 16, pitch: 0, bearing: 0, duration: 900 }); }, 300);
  selectResult(0, false);
}
$('#resultStrip').addEventListener('click', e => {
  const strip = e.currentTarget, go = e.target.closest('.go'), card = e.target.closest('.rcard');
  if (go) { pickResult(resList[+go.dataset.i]); return; }
  if (!card) return;
  if (card.classList.contains('web')) { const text = strip._q, base = resList.slice(); searchAbort?.abort(); const ac = searchAbort = new AbortController(); clearResultsMap(); runWeb(text, base, ac, false, true); return; }
  selectResult(+card.dataset.i, true);
});
resEl.addEventListener('click', e => {
  const li = e.target.closest('li[data-i]'); if (!li) return;
  const r = resEl._data[+li.dataset.i]; if (!r || r.busy) return;
  if (r.webAction) { const text = qEl.value.trim(); searchAbort?.abort(); const ac = searchAbort = new AbortController(); runWeb(text, resEl._data.filter(x => !x.webAction), ac, false, false); return; }
  pickResult(r);
});
document.addEventListener('pointerdown', e => { if (!e.target.closest('#results, #topbar')) resEl.hidden = true; });

/* ================= routing (OSRM) ================= */
const nav = { dest: null, wps: [], mode: 'car', routes: [], sel: 0, fc: null, active: false, idx: 0, off: 0, abort: null, steps: [], marks: [], said: new Set(), tripAt: 0, passed: 0, told: 0 };

function choose(place) { if (addingStop && nav.dest) { addingStop = false; $('#addStop').setAttribute('aria-pressed', 'false'); addWaypoint(place); } else selectPlace(place); }

async function selectPlace(place, opts = {}) {
  if (!me && !firstFix.done) { toast('Waiting for your location…'); startLocation(); }
  nav.dest = place; nav.wps = []; nav.routes = []; nav.sel = 0;
  nav.mode = quest.on ? 'foot' : (nav.mode || 'car');
  showDest(place); $('#destWx').hidden = true; $('#saveMenu').hidden = true; $('#savePlace').setAttribute('aria-expanded', 'false'); nav.other = null; nav.stepsFor = null; $('#steps').innerHTML = '';
  $('#altsBox').hidden = true; $('#estNote').textContent = ''; along.open = ''; along.hits = null; $('#along').hidden = true; $('#alongChip').setAttribute('aria-expanded', 'false'); renderStops(); clearRouteChips(); clusters.forEach(m => m.remove()); clusters.clear();
  drawMarkers(); syncModeSeg(); syncPanels(); syncSaveStar();
  $('#sheetBody').scrollTop = 0; sheet.to(1);
  map.easeTo({ center: [place.lon, place.lat], zoom: Math.max(15.5, map.getZoom()), padding: listPad(), duration: calm() ? 0 : 320 });
  if (me) await fetchRoute();
}
function showDest(p) { $('#destName').textContent = p.name; const from = S.here?.label ? S.here.label.split(',')[0] : 'your location'; $('#destSub').textContent = `From ${from}` + (p.sub ? ` · ${p.sub}` : ''); }
function drawMarkers() {
  nav.marks.forEach(m => m.remove()); nav.marks = [];
  if (!nav.dest) return;
  nav.wps.forEach((w, i) => { const el = document.createElement('div'); el.className = 'stop-pin'; el.textContent = i + 1; nav.marks.push(new maplibregl.Marker({ element: el }).setLngLat([w.lon, w.lat]).addTo(map)); });
  const el = document.createElement('div'); el.className = 'pin'; el.innerHTML = '<i>' + (ICON[nav.dest.cat] || ic('pin')) + '</i>';
  nav.marks.push(new maplibregl.Marker({ element: el }).setLngLat([nav.dest.lon, nav.dest.lat]).addTo(map));
}
/* Drive and Walk, each with its time as soon as it is known. */
function syncModeSeg() {
  const car = nav.mode === 'car', r = nav.routes[nav.sel], other = nav.other && nav.other.dest === nav.dest ? nav.other.secs : null;
  $('#modeSwitch > i').style.transform = `translateX(${car ? 0 : 100}%)`;
  $$('#modeSwitch button').forEach(b => { const mine = b.dataset.mode === nav.mode, secs = mine ? r && r.duration : other; b.setAttribute('aria-pressed', String(mine)); b.disabled = quest.on && b.dataset.mode === 'car'; b.textContent = (b.dataset.mode === 'car' ? 'Drive' : 'Walk') + (secs ? ', ' + fmtEst(secs, b.dataset.mode) : ''); });
  $('#avoidHw').setAttribute('aria-pressed', String(!!S.avoidHw)); $('#avoidHw').hidden = !car;
}
/* The time of the other way to travel, asked once per place. Very long walks are not worth asking for. */
async function otherTime() {
  const dest = nav.dest, r = nav.routes[nav.sel]; if (!dest || !me || !r || nav.other?.dest === dest || quest.on || nav.active) return;
  const mode = nav.mode === 'car' ? 'foot' : 'car'; if (mode === 'foot' && r.distance > 40000) return;
  try { const j = await (await fetch(`${osrmBase(mode)}/${routeCoords().map(c => `${c[1]},${c[0]}`).join(';')}?overview=false`)).json(); if (j.code === 'Ok' && nav.dest === dest) { nav.other = { dest, secs: j.routes[0].duration }; syncModeSeg(); } } catch {}
}
$('#modeSwitch').addEventListener('click', e => { const b = e.target.closest('button'); if (!b || b.disabled) return; if (b.dataset.mode === nav.mode) return; const r = nav.routes[nav.sel], was = r && r.duration, to = nav.other?.dest === nav.dest ? nav.other.secs : null;
  nav.mode = b.dataset.mode; nav.other = was ? { dest: nav.dest, secs: was } : null; nav.routes = []; syncModeSeg(); if (to) b.textContent += ', ' + fmtEst(to, nav.mode); fetchRoute(); });
$('#avoidHw').addEventListener('click', () => { S.avoidHw = !S.avoidHw; save(); syncModeSeg(); fetchRoute(); });

/* waypoints */
$('#addStop').addEventListener('click', () => { addingStop = !addingStop; $('#addStop').setAttribute('aria-pressed', String(addingStop)); if (addingStop) { toast('Search for a stop to add'); qEl.focus(); } });
function addWaypoint(p) { nav.wps.push(p); syncPanels(); renderStops(); drawMarkers(); fetchRoute(); }
function renderStops() {
  const ol = $('#stops'); ol.hidden = !nav.wps.length;
  ol.innerHTML = nav.wps.map((w, i) => `<li><span class="n">${i + 1}</span><span class="grow">${esc(w.name)}</span><button class="x" data-rm="${i}" aria-label="Remove ${esc(w.name)}">${ic('close')}</button></li>`).join('');
  $('#optimizeStops').hidden = nav.wps.length < 1;
}
$('#stops').addEventListener('click', e => { const b = e.target.closest('[data-rm]'); if (!b) return; nav.wps.splice(+b.dataset.rm, 1); renderStops(); drawMarkers(); fetchRoute(); });
// Nearest-neighbour ordering from your location. Not a TSP solver — good enough for a handful of stops.
$('#optimizeStops').addEventListener('click', () => {
  if (!me || !nav.dest) return toast('Need your location first');
  const pool = [...nav.wps, nav.dest]; let cur = [me.lat, me.lon]; const order = [];
  while (pool.length) { let bi = 0, bd = Infinity; pool.forEach((p, i) => { const d = dist(cur, [p.lat, p.lon]); if (d < bd) { bd = d; bi = i; } }); const p = pool.splice(bi, 1)[0]; order.push(p); cur = [p.lat, p.lon]; }
  nav.dest = order.pop(); nav.wps = order;
  showDest(nav.dest); renderStops(); drawMarkers(); fetchRoute(); toast('Stops reordered');
});

/* fetch + cache */
const routeKey = () => [nav.mode, S.avoidHw && nav.mode === 'car' ? 'nhw' : '', ...nav.wps, nav.dest].map(p => typeof p === 'string' ? p : `${p.lat.toFixed(4)},${p.lon.toFixed(4)}`).join('|');
const rcache = { get() { try { return JSON.parse(localStorage.getItem(RKEY)) || {}; } catch { return {}; } }, put(k, routes) {
  try { const c = this.get(); c[k] = { t: Date.now(), routes }; const ks = Object.keys(c).sort((a, b) => c[b].t - c[a].t).slice(0, 8); const o = {}; ks.forEach(x => o[x] = c[x]); localStorage.setItem(RKEY, JSON.stringify(o)); } catch {} } };
const slim = r => ({ ...r, geometry: { type: 'LineString', coordinates: r.geometry.coordinates.map(c => [+c[0].toFixed(5), +c[1].toFixed(5)]) } });

async function osrmFetch(mode, coords, { exclude, signal }) {
  const path = coords.map(c => `${c[1]},${c[0]}`).join(';');
  const url = `${osrmBase(mode)}/${path}?overview=full&geometries=geojson&steps=true&alternatives=true${exclude ? '&exclude=' + exclude : ''}`;
  const r = await fetch(url, { signal }); let j = null; try { j = await r.json(); } catch {}
  if (!r.ok || j?.code !== 'Ok') throw Object.assign(new Error(j?.code || r.status), { code: j?.code, status: r.status });
  return j.routes;
}
// Avoid-highways and walking-server fallbacks live here so first-time routing and re-routing behave the same.
async function routesWithFallback(coords, signal) {
  let routes = null, approx = false;
  if (S.avoidHw && nav.mode === 'car') {
    try { routes = await osrmFetch('car', coords, { exclude: 'motorway', signal }); }
    catch (e) { if (signal.aborted) throw e; if (e.code === 'InvalidValue' || e.status === 400) toast('This routing server can’t avoid highways, showing the normal route', 3200); else throw e; }
  }
  if (!routes) {
    try { routes = await osrmFetch(nav.mode, coords, { signal }); }
    catch (e) { // walking server unreachable: approximate from the car network at walking speed rather than leave you stranded
      if (signal.aborted || nav.mode !== 'foot') throw e;
      routes = (await osrmFetch('car', coords, { signal })).map(r => ({ ...r, duration: r.distance / 1.35 })); approx = true;
    }
  }
  return { routes, approx };
}
/* Stops behind you: the ones from routes before the last reroute (nav.passed) and the ones on this route. */
const passedNow = () => nav.passed + (nav.active ? NavCore.stopsPassed(nav.steps, nav.idx) : 0);
const routeCoords = () => NavCore.pointsAhead([me.lat, me.lon], nav.wps, nav.dest, passedNow());
async function fetchRoute(silent) {
  if (!me || !nav.dest) return;
  nav.abort?.abort(); const ac = nav.abort = new AbortController();
  const coords = routeCoords(), key = routeKey();
  if (!silent) $('#startNav').textContent = 'Finding the best route…';
  let routes = null, approx = false;
  try {
    ({ routes, approx } = await routesWithFallback(coords, ac.signal));
    rcache.put(key, routes.map(slim));
  } catch (e) {
    if (ac.signal.aborted) return;
    const hit = rcache.get()[key];
    if (hit) { routes = hit.routes; toast('Offline, showing your last route to this place', 3200); }
    else { $('#startNav').textContent = 'No route found'; nav.routes = []; drawRoutes(false); toast('No route found. Try the other mode or another place.', 3200); return; }
  }
  if (approx) toast('Walking server unavailable, walking time estimated', 3000);
  nav.routes = routes.slice(0, 3); nav.sel = 0; nav.idx = 0; nav.off = 0; nav.said.clear();
  drawRoutes(true); selectAlt(0, true); otherTime();
}
// Re-route while navigating: one request at a time, never cancelled by the next GPS fix, at most one attempt every 20 s.
async function reroute() {
  if (nav.rerouting || !me || !nav.dest || Date.now() - (nav.lastReroute || 0) < 20000) return;
  nav.rerouting = true; nav.lastReroute = Date.now(); const passed = passedNow();
  $('#navText').textContent = 'Rerouting…';
  const ac = new AbortController(), t = setTimeout(() => ac.abort(), 20000);
  try {
    const { routes } = await routesWithFallback(routeCoords(), ac.signal);
    if (!nav.active || !routes?.length) return;
    nav.passed = passed; nav.routes = routes.slice(0, 1); nav.sel = 0; nav.idx = 0; nav.off = 0; nav.said.clear(); nav._prep = null; nav.snap = null; nav.lastIdx = 0; nav.t0 = null; glide.from = null; if (glide.to) glide.to = { lat: glide.to.lat, lon: glide.to.lon, h: glide.to.h };
    drawRoutes(false); nav.steps = NavCore.flattenSteps(nav.routes[0].legs); haptic(30); speak('Rerouting.');
  } catch {} finally { clearTimeout(t); nav.rerouting = false; }
}
function ensureRouteLayers() { try { if (map.getStyle() && !map.getLayer('route-main')) { if (map.getSource('routes')) map.removeSource('routes'); onStyleLoad(); } } catch {} }
function clearRouteChips() { (nav.chips || []).forEach(m => m.remove()); nav.chips = []; }
/* A time chip on each route (tap to choose it); only while planning, never while navigating. */
function drawRouteChips() {
  clearRouteChips();
  if (nav.active || nav.routes.length < 2) return;
  nav.routes.forEach((r, i) => {
    const pts = r.geometry.coordinates, at = pts[Math.min(pts.length - 1, Math.floor(pts.length * (.38 + .12 * i)))];
    const el = document.createElement('button'); el.type = 'button'; el.className = 'route-chip' + (i === nav.sel ? ' on' : ''); el.innerHTML = `<i>${fmtEst(r.duration, nav.mode)}</i>`;
    el.setAttribute('aria-label', 'Route ' + (i + 1) + ': ' + fmtEst(r.duration, nav.mode));
    el.addEventListener('click', ev => { ev.stopPropagation(); selectAlt(i); });
    nav.chips.push(new maplibregl.Marker({ element: el }).setLngLat(at).addTo(map));
  });
}
function drawRoutes(fit) {
  ensureRouteLayers();
  nav.fc = { type: 'FeatureCollection', features: nav.routes.map((r, i) => ({ type: 'Feature', properties: { i, sel: i === nav.sel ? 1 : 0 }, geometry: r.geometry })) };
  map.getSource('routes')?.setData(nav.fc); map.getSource('route')?.setData(pickedLine()); map.getSource('dots')?.setData(pickedLine()); dotsAt = 0; paintProgress(0, true);
  drawRouteChips();
  if (fit && !nav.active && nav.routes.length) {
    const b = new maplibregl.LngLatBounds(); nav.routes[0].geometry.coordinates.forEach(c => b.extend(c));
    follow(false);
    map.setPadding({ top: 0, bottom: 0, left: 0, right: 0 });
    map.fitBounds(b, { padding: { top: 100, bottom: wide() ? 60 : Math.round(sheet.height - sheet.stops[1]) + 30, left: wide() ? 460 : 40, right: 40 }, maxZoom: 17, duration: calm() ? 0 : 420 });
  }
}
function routeVia(r) {
  const s = r.legs.flatMap(l => l.steps).filter(x => x.name).sort((a, b) => b.distance - a.distance)[0]; return s ? `via ${s.name}` : '';
}
function renderAlts() {
  $('#altsBox').hidden = nav.routes.length < 2;
  $('#alts').innerHTML = nav.routes.length < 2 ? '' : nav.routes.map((r, i) => `<button class="rw" data-i="${i}" aria-pressed="${i === nav.sel}"><span class="grow"><span class="t">${fmtEst(r.duration, nav.mode)}${i === 0 ? ', fastest' : ''}</span><span class="s">${esc(routeVia(r))}</span></span><span class="m">${fmtDist(r.distance)}</span></button>`).join('');
}
$('#alts').addEventListener('click', e => { const b = e.target.closest('[data-i]'); if (b) selectAlt(+b.dataset.i); });
function selectAlt(i, silent) {
  if (!nav.routes[i]) return; nav.sel = i; const r = nav.routes[i];
  if (!silent) { drawRoutes(false); haptic(10); }
  nav.steps = NavCore.flattenSteps(r.legs);
  renderAlts(); syncModeSeg(); $('#startNav').textContent = 'Start'; nav.stepsFor = null; if (sheet.index === 0 && nav.dest && !nav.active) renderSteps();
  $('#estNote').textContent = nav.mode === 'foot' ? '' : 'No live traffic in this estimate. Allow extra time in the rush hour.';
  destWeather();
}
/* Built the first time the panel is pulled up. */
function renderSteps() {
  if (nav.stepsFor === nav.steps) return; nav.stepsFor = nav.steps;
  $('#steps').innerHTML = nav.steps.map(s => `<li>${arrow(s)}<span class="grow">${esc(instr(s))}</span><span class="m">${s.distance ? fmtDist(s.distance) : ''}</span></li>`).join('');
}

function instr(s) {
  const m = s.maneuver || {}, mod = m.modifier || '', road = s.name ? ` onto ${s.name}` : '';
  switch (m.type) {
    case 'depart': return `Head out${s.name ? ' on ' + s.name : ''}`;
    case 'arrive': return s.stop ? `Arrive at stop ${nav.passed + s.stop}` : 'Arrive at your destination';
    case 'roundabout': case 'rotary': return `Take the roundabout${m.exit ? ', exit ' + m.exit : ''}${road}`;
    default:
      if (mod === 'straight' || !mod) return `Continue${s.name ? ' on ' + s.name : ' straight'}`;
      if (mod === 'uturn') return `Make a U-turn${road}`;
      if (mod.startsWith('slight')) return `Bear ${mod.replace('slight ', '')}${road}`;
      return `Turn ${mod}${road}`;
  }
}
function arrow(s) {
  const m = s.maneuver || {}, mod = m.modifier || '';
  if (m.type === 'arrive') return ic('t-flag'); if (m.type === 'roundabout' || m.type === 'rotary') return ic('t-round');
  return ic({ left: 't-left', 'sharp left': 't-sharp-left', 'slight left': 't-slight-left', right: 't-right', 'sharp right': 't-sharp-right', 'slight right': 't-slight-right', uturn: 't-uturn' }[mod] || 't-straight');
}
$('#closeRoute').addEventListener('click', clearRoute);
function clearRoute() {
  nav.abort?.abort(); stopNav(true); addingStop = false; $('#addStop').setAttribute('aria-pressed', 'false');
  nav.routes = []; nav.fc = null; map.getSource('routes')?.setData(emptyFC); map.getSource('route')?.setData(emptyFC); map.getSource('dots')?.setData(emptyFC); clearRouteChips();
  nav.marks.forEach(m => m.remove()); nav.marks = []; nav.dest = null; nav.wps = []; renderStops();
  syncPanels(); renderNearby(true); if (me) { follow(true); map.easeTo({ center: [me.lon, me.lat], zoom: quest.on ? 17 : 16, pitch: 0, bearing: 0, padding: listPad(), duration: calm() ? 0 : 420 }); }
}

/* ---- turn-by-turn ---- */
$('#startNav').addEventListener('click', () => {
  if (!nav.routes[nav.sel] || !me) return toast('Waiting for a route…');
  try { (purr.ac || (purr.ac = new (window.AudioContext || window.webkitAudioContext)())).resume(); } catch {}
  nav.active = true; clearRouteChips(); nav.snap = null; nav.lastIdx = 0; nav._prep = null; glide.from = null; nav.t0 = null; nav.a0 = null; nav.dNext = Infinity; nav.passed = 0; nav.told = 0; keepAwake(true); renderSpeedo(); navDeclutter(true); syncMeLook(); nav.idx = 0; nav.off = 0; nav.said.clear(); follow(true); haptic(40);
  resEl.hidden = true; clearResultsMap(); along.open = ''; along.hits = null; $('#along').hidden = false; drawAlong(true); syncPanels(); syncMute(); { const sn = snapToRoute(); if (sn) { heading = roadHeading(sn); moveMe({ lat: sn.lat, lon: sn.lon, h: heading, along: sn.along, index: sn.index }, me.ts); } }
  S.trips = [{ name: nav.dest.name, ts: Date.now(), mode: nav.mode, dist: nav.routes[nav.sel].distance }, ...S.trips].slice(0, 20); save(); renderSaved();
  navCamera();
  speak(catSay('start', `Starting navigation. ${instr(nav.steps[0])}.`));
  if (nav.wx?.rain) setTimeout(() => speak(catSay('far', 'Heads up, rain is likely when you arrive. Bring an umbrella.')), 6000);
  navTick();
});
// End = leave navigation and return to the map. Hide the UI first so a failure elsewhere can never leave you stuck.
function endNavigation() {
  stopNav(true);
  try { clearRoute(); } catch (e) { try { syncPanels(); } catch {} }
  toast('Navigation ended');
}
$('#navStop').addEventListener('click', endNavigation);
/* The only way out of navigation: End, the back button, arriving and closing the route all come through here. */
function stopNav(silent) {
  if (!nav.active) return;
  const passed = passedNow(); nav.active = false; nav.passed = 0; limit.v = null; clearTimeout(recenterT); $('#along').hidden = true;
  const safe = f => { try { f(); } catch {} };
  safe(() => keepAwake(quest.on)); safe(renderSpeedo); safe(() => navDeclutter(false)); safe(syncMeLook); safe(() => { if (glide.to) { glide.from = null; glide.to = { lat: me.lat, lon: me.lon, h: heading }; wakeGlide(); } });
  safe(resetCamera); safe(stopSpeech); safe(syncPanels);
  /* the route stays open (back button): stops already visited drop out, and the travelled part of the line comes back */
  if (nav.dest && passed) { nav.wps.splice(0, passed); renderStops(); drawMarkers(); if (silent) return; fetchRoute(true); }
  else if (nav.dest && nav.routes.length) safe(() => drawRoutes(false));
  if (!silent) toast('Navigation ended');
}
/* Writes only what changed, so a quiet second costs nothing. */
const shown = {};
function put(id, html) { if (shown[id] !== html) { shown[id] = html; $(id).innerHTML = html; } }
const fmtNear = m => m >= 950 ? fmtDist(m) : Math.round(m / 10) * 10 + ' m';
function navTick() {
  const steps = nav.steps; if (!steps.length || !me) return; const here = [me.lat, me.lon];
  const sn = nav.snap && prepRoute() ? nav.snap : null; let dNext, rest;
  if (sn) { // measured along the route itself
    while (nav.idx + 1 < steps.length && sn.along >= nav.stepAt[nav.idx + 1] - 12) nav.idx++;
    dNext = Math.max(0, nav.stepAt[Math.min(nav.idx + 1, steps.length - 1)] - sn.along); rest = Math.max(0, nav.routeLen - sn.along);
  } else {
    while (nav.idx + 1 < steps.length) { const m = steps[nav.idx + 1].maneuver.location; if (dist(here, [m[1], m[0]]) < 25) nav.idx++; else break; }
    const nl0 = steps[Math.min(nav.idx + 1, steps.length - 1)].maneuver.location; dNext = dist(here, [nl0[1], nl0[0]]);
    rest = steps.slice(nav.idx + 2).reduce((a, s) => a + s.distance, 0) + dNext;
  }
  const passed = passedNow(); if (passed > nav.told) { nav.told = passed; haptic(60); toast(`Stop ${passed} reached`, 2600); speak(catSay('now', `Stop ${passed} reached.`)); }
  nav.dNext = dNext;
  const next = steps[Math.min(nav.idx + 1, steps.length - 1)], nl = next.maneuver.location;
  if (NavCore.isFinal(steps, nav.idx + 1 < steps.length ? nav.idx + 1 : steps.length - 1) && dNext < 25) {
    haptic(80); setTimeout(() => haptic(80), 200); speak(catSay('arrive')); toast('You made it!', 3500); clearRoute(); return;
  }
  put('#navArrow', arrow(next)); put('#navDist', esc(fmtNear(dNext))); put('#navText', esc(instr(next)));
  // "then ..." preview of the turn after this one, when it is close
  const after = steps[nav.idx + 2], dThen = after ? (sn ? nav.stepAt[nav.idx + 2] - nav.stepAt[nav.idx + 1] : dist([nl[1], nl[0]], [after.maneuver.location[1], after.maneuver.location[0]])) : Infinity;
  put('#navThen', after && after.maneuver.type !== 'arrive' && dThen < 400 ? `<span>Then</span>${arrow(after)}<span class="one">${esc(after.name || instr(after))}</span>` : '');
  // trip bar: arrival time from the route, nudged by how fast you have really been going
  const r = nav.routes[nav.sel], routeAvg = (r.distance || 1) / Math.max(1, r.duration || 1); let secs = rest / routeAvg;
  if (sn) {
    if (nav.t0 == null) { nav.t0 = Date.now(); nav.a0 = sn.along; }
    const el = (Date.now() - nav.t0) / 1000, done = sn.along - nav.a0;
    if (el > 90 && done > 300) { const ratio = Math.max(0.6, Math.min(1.4, (done / el) / routeAvg)); secs = secs / (0.6 * ratio + 0.4); }
  }
  put('#tripLeft', fmtTime(secs)); put('#tripTogo', `${fmtDist(rest)}, arrive ${new Date(Date.now() + secs * 1000).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}`);
  refreshLimit();
  // voice: one heads-up, one "now"
  const foot = nav.mode === 'foot', v = speedMs;
  const far = foot ? 80 : Math.max(200, Math.min(1000, v * 20)), near = foot ? 25 : Math.max(50, Math.min(140, v * 5)), early = !foot && v > 20 ? 2000 : 0;
  const kf = `${nav.idx}f`, kn = `${nav.idx}n`, ke = `${nav.idx}e`;
  if (early && dNext < early && dNext > far + 300 && !nav.said.has(ke)) { nav.said.add(ke); speak(catSay('far', `In ${fmtDist(dNext).replace(' m', ' metres').replace(' km', ' kilometres')}, ${instr(next)}`)); }
  if (dNext < near && !nav.said.has(kn)) { nav.said.add(kn); nav.said.add(kf); speak(catSay('now', instr(next))); haptic(30); }
  else if (dNext < far && !nav.said.has(kf)) { nav.said.add(kf); speak(catSay('far', `In ${fmtDist(dNext).replace(' m', ' metres').replace(' km', ' kilometres')}, ${instr(next)}`)); }
  // off-route: farther than max(60 m, 1.5× GPS accuracy) from the line for 3 consecutive good fixes (jitter and bad fixes are ignored)
  const min = nav.offBy;
  const lim = Math.max(60, (me.acc || 0) * 1.5);
  nav.off = (min > lim && (me.acc || 0) <= 100) ? nav.off + 1 : 0;
  if (nav.off >= 3) { nav.off = 0; reroute(); }
}

/* ================= voice guidance ================= */
const SCRIPTS = [ // per-character script → TTS language. Latin/other = default voice (lang deliberately left unset).
  [/\p{Script=Hiragana}|\p{Script=Katakana}/u, 'ja-JP'], [/\p{Script=Hangul}/u, 'ko-KR'], [/\p{Script=Han}/u, 'zh-CN'],
  [/\p{Script=Devanagari}/u, 'hi-IN'], [/\p{Script=Thai}/u, 'th-TH'], [/\p{Script=Arabic}/u, 'ar-SA'], [/\p{Script=Cyrillic}/u, 'ru-RU'],
  [/\p{Script=Hebrew}/u, 'he-IL'], [/\p{Script=Tamil}/u, 'ta-IN'], [/\p{Script=Greek}/u, 'el-GR'], [/\p{Script=Bengali}/u, 'bn-IN'],
];
function charLang(ch) {
  if (/[\s\p{P}\p{S}\p{N}]/u.test(ch)) return undefined; // neutral: stays with whatever came before
  for (const [re, l] of SCRIPTS) if (re.test(ch)) return l;
  return null; // Latin etc → default voice
}
function segmentByScript(text) {
  const segs = []; let cur = null;
  for (const ch of text) { const l = charLang(ch);
    if (l === undefined && cur) { cur.text += ch; continue; }
    if (!cur || (l !== undefined && cur.lang !== l)) { cur = { lang: l === undefined ? null : l, text: '' }; segs.push(cur); }
    cur.text += ch; }
  return segs.filter(s => s.text.trim());
}
const TTS = ('speechSynthesis' in window) ? window.speechSynthesis : null; // never touch the bare global: it may not exist
let voices = [], ttsUnlocked = false;
const NATIVE_TTS = (typeof window.AndroidTTS === 'object' && window.AndroidTTS) ? window.AndroidTTS : null; // set by the Android app
function stopSpeech() { try { if (NATIVE_TTS) NATIVE_TTS.stop(); else if (TTS && (TTS.speaking || TTS.pending)) TTS.cancel(); } catch {} }
function loadVoices() {
  voices = (!NATIVE_TTS && TTS && TTS.getVoices && TTS.getVoices()) || [];
  const sel = $('#voiceSel'); sel.textContent = '';
  if (NATIVE_TTS) { // voice is chosen in Android settings → Text-to-speech output
    const o = document.createElement('option'); o.value = ''; o.textContent = 'Phone’s text-to-speech voice'; sel.appendChild(o); sel.disabled = true; return;
  }
  const def = document.createElement('option'); def.value = ''; def.textContent = TTS ? 'System default voice' : 'Voice not supported here'; sel.appendChild(def);
  for (const v of voices) { const o = document.createElement('option'); o.value = v.name; o.textContent = `${v.name} (${v.lang})`; sel.appendChild(o); }
  sel.value = voices.some(v => v.name === S.voice.name) ? S.voice.name : ''; sel.selectedIndex = Math.max(0, sel.selectedIndex);
}
// iOS Safari only allows speech after one has been started from a tap: play a silent utterance on the first touch.
function unlockTts() {
  if (!TTS || ttsUnlocked) return; ttsUnlocked = true;
  try { const u = new SpeechSynthesisUtterance(' '); u.volume = 0; TTS.speak(u); } catch {}
}
for (const ev of ['pointerdown', 'touchend', 'click']) document.addEventListener(ev, unlockTts, { passive: true });
function speak(text, force) {
  if (!S.voice.on && !force) return false;
  if (NATIVE_TTS) { // Android app: real TTS, each script segment in its own language
    try { if (!NATIVE_TTS.ready()) { if (force) toast('Phone voice is still starting, try again'); return false; }
      NATIVE_TTS.speak(JSON.stringify(segmentByScript(text).map(g => ({ text: g.text, lang: g.lang || '' })))); return true; } catch { return false; }
  }
  if (!TTS) { if (force) toast('This browser has no speech engine'); return false; }
  try {
    if (!voices.length) loadVoices();
    const busy = TTS.speaking || TTS.pending;
    if (busy) TTS.cancel();                 // cancel() immediately followed by speak() is dropped on iOS → wait a beat after cancelling
    try { TTS.resume(); } catch {}
    const run = () => {
      const chosen = voices.find(v => v.name === S.voice.name);
      for (const seg of segmentByScript(text)) {
        const u = new SpeechSynthesisUtterance(seg.text);
        if (seg.lang) { u.lang = seg.lang; const v = voices.find(x => x.lang.toLowerCase().startsWith(seg.lang.slice(0, 2).toLowerCase())); if (v) u.voice = v; }
        else if (chosen) u.voice = chosen; // default segment: never assert a lang — some engines drop the whole utterance if the locale has no voice
        TTS.speak(u);
      }
    };
    busy ? setTimeout(run, 80) : run();
    return true;
  } catch { return false; }
}
if (TTS) { loadVoices(); TTS.addEventListener?.('voiceschanged', loadVoices); setTimeout(loadVoices, 800); } else loadVoices();
$('#voiceSel').addEventListener('change', e => { S.voice.name = e.target.value; save(); }); // selecting never speaks; use Test voice
$('#testVoice').addEventListener('click', () => {
  unlockTts(); if (speak('In 200 metres, turn left onto Jalan Ampang. 你好 東京 서울 Москва', true)) toast(voices.length ? 'Playing… (check volume and the silent switch)' : 'Playing with the system voice… (check volume and the silent switch)', 3200);
});
$('#voiceToggle').addEventListener('change', e => { S.voice.on = e.target.checked; save(); syncMute(); });
$('#navMute').addEventListener('click', () => { S.voice.on = !S.voice.on; save(); syncMute(); if (!S.voice.on) stopSpeech(); });
function syncMute() { $('#navMute').innerHTML = S.voice.on ? ic('speaker') : ic('mute'); $('#navMute').setAttribute('aria-pressed', String(!!S.voice.on)); $('#voiceToggle').checked = S.voice.on; }

/* ================= personalization (localStorage only) ================= */
function syncSaveStar() {
  const d = nav.dest; if (!d) return;
  const k = dedupeKey(d.lat, d.lon), is = [S.saved.home, S.saved.work, ...S.saved.favs].some(p => p && dedupeKey(p.lat, p.lon) === k);
  $('#savePlace').innerHTML = is ? ic('star-fill') : ic('star');
}
$('#savePlace').addEventListener('click', () => { const m = $('#saveMenu'); m.hidden = !m.hidden; $('#savePlace').setAttribute('aria-expanded', String(!m.hidden)); });
$('#saveMenu').addEventListener('click', e => {
  const b = e.target.closest('[data-save]'); if (!b || !nav.dest) return;
  const p = { name: nav.dest.name, sub: nav.dest.sub, lat: nav.dest.lat, lon: nav.dest.lon };
  if (b.dataset.save === 'fav') {
    if (S.saved.favs.some(f => dedupeKey(f.lat, f.lon) === dedupeKey(p.lat, p.lon))) return toast('Already in favorites');
    if (S.saved.favs.length >= 5) return toast('Favorites are full (5). Remove one in Settings.', 2600);
    S.saved.favs.push(p);
  } else S.saved[b.dataset.save] = p;
  save(); haptic(20); $('#saveMenu').hidden = true; $('#savePlace').setAttribute('aria-expanded', 'false'); syncSaveStar(); renderSaved(); renderNearby(true); toast('Saved');
});
function renderSaved() {
  const rows = [];
  if (S.saved.home) rows.push(['home', ic('home'), 'Home', S.saved.home.name]); if (S.saved.work) rows.push(['work', ic('work'), 'Work', S.saved.work.name]);
  S.saved.favs.forEach((f, i) => rows.push([`fav${i}`, ic('star'), f.name, f.sub || '']));
  const none = t => `<li class="empty"><span>${t}</span></li>`;
  $('#savedList').innerHTML = rows.length ? rows.map(r => rowLi(`data-go="${r[0]}"`, { icon: r[1], title: r[2], sub: r[3], after: `<button class="x" data-del="${r[0]}" aria-label="Remove ${esc(r[2])}">${ic('close')}</button>` })).join('') : none('Nothing saved yet. Open a place and tap the star.');
  $('#recentList').innerHTML = S.recents.length ? S.recents.map((r, i) => rowLi(`data-rec="${i}"`, { icon: ic('clock'), title: r.name, sub: r.sub })).join('') : none('No recent searches.');
  $('#tripList').innerHTML = S.trips.length ? S.trips.map(t => `<li><span class="rw">${rowBody({ icon: t.mode === 'foot' ? ic('walk') : ic('car'), title: t.name, sub: `${new Date(t.ts).toLocaleDateString()}, ${fmtDist(t.dist)}` })}</span></li>`).join('') : none('No trips yet.');
}
const savedBy = id => id === 'home' ? S.saved.home : id === 'work' ? S.saved.work : S.saved.favs[+id.slice(3)];
$('#savedList').addEventListener('click', e => {
  const del = e.target.closest('[data-del]'), id = del?.dataset.del || e.target.closest('[data-go]')?.dataset.go; if (!id) return;
  if (del) { if (id === 'home' || id === 'work') S.saved[id] = null; else S.saved.favs.splice(+id.slice(3), 1); save(); renderSaved(); renderNearby(); return; }
  openDrawer(false); choose(savedBy(id));
});
$('#recentList').addEventListener('click', e => { const li = e.target.closest('[data-rec]'); if (li) { openDrawer(false); choose(S.recents[+li.dataset.rec]); } });
$('#clearRecents').addEventListener('click', () => { S.recents = []; save(); renderSaved(); });
$('#clearTrips').addEventListener('click', () => { S.trips = []; save(); renderSaved(); });

/* ================= Quest mode ================= */
// Artwork: Google Noto emoji (the Gboard set), bundled in assets/cats so it looks the same on every device.
const CAT_TYPES = [
  { img: 'cat-face', xp: 10, w: 34, r: 0, names: ['Ginger', 'Biscuit', 'Milo'] }, { img: 'cat', xp: 12, w: 20, r: 0, names: ['Zoomie', 'Teh Tarik', 'Pepper'] }, { img: 'grin-cat', xp: 18, w: 14, r: 1, names: ['Sunny', 'Mochi'] },
  { img: 'grin-smile-cat', xp: 20, w: 10, r: 1, names: ['Giggles', 'Kuih'] }, { img: 'smirk-cat', xp: 25, w: 8, r: 1, names: ['Smirks', 'Sly'] }, { img: 'black-cat', xp: 40, w: 8, r: 2, names: ['Midnight', 'Kopi O'] },
  { img: 'kissing-cat', xp: 60, w: 4, r: 2, names: ['Smooches'] }, { img: 'heart-eyes-cat', xp: 90, w: 2, r: 3, names: ['Lovebug'] },
];
const quest = { on: false, cats: [], timer: null };
const levelOf = xp => 1 + Math.floor(Math.sqrt(xp / 60));

function renderHud() {
  const lv = levelOf(S.xp), lo = 60 * (lv - 1) ** 2, hi = 60 * lv ** 2;
  Roll.set($('#hudLvl'), lv); Roll.set($('#hudXp'), `${S.xp} XP`);
  $('#hudXpFill').style.transform = `scaleX(${Math.min(1, (S.xp - lo) / (hi - lo)).toFixed(3)})`;
  $('#hudDist').textContent = (session.dist / 1000).toFixed(session.dist < 10000 ? 2 : 1);
  $('#hudKcal').textContent = Math.round(session.dist / 1000 * S.weight * 0.53);
  $('#hudCats').textContent = session.cats;
}
function addXp(n) {
  const before = levelOf(S.xp); S.xp += n; save();
  if (levelOf(S.xp) > before) { setTimeout(() => toast(`Level ${levelOf(S.xp)}! The cats are impressed.`, 2800), 1700); haptic(60); }
  renderHud();
}
function purr() {
  try {
    const ac = purr.ac || (purr.ac = new (window.AudioContext || window.webkitAudioContext)());
    const o = ac.createOscillator(), g = ac.createGain(), t = ac.currentTime;
    o.type = 'triangle'; o.frequency.setValueAtTime(520, t); o.frequency.exponentialRampToValueAtTime(880, t + .12); o.frequency.exponentialRampToValueAtTime(420, t + .38);
    g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(.12, t + .05); g.gain.exponentialRampToValueAtTime(.001, t + .4);
    o.connect(g).connect(ac.destination); o.start(t); o.stop(t + .42);
  } catch {}
}
/* A short teal-and-violet puff where a cat was caught (hidden by the system "remove animations" setting). */
function burst(pos) {
  const el = document.createElement('div'); el.className = 'burst';
  if (Festive.flakePuff(festiveNow())) {   // snowy windows: six-armed flakes instead of the teal and violet specks
    el.classList.add('flakes');
    for (let i = 0; i < 8; i++) { const a = i / 8 * Math.PI * 2, f = document.createElement('span'); f.innerHTML = '<svg viewBox="0 0 12 12"><path d="M6 1v10M1.7 3.5l8.6 5M1.7 8.5l8.6-5"/></svg>'; const g = f.firstChild; g.style.setProperty('--dx', Math.round(Math.cos(a) * 34) + 'px'); g.style.setProperty('--dy', Math.round(Math.sin(a) * 34) + 'px'); el.append(g); }
  } else
  for (let i = 0; i < 8; i++) { const p = document.createElement('i'); const a = i / 8 * Math.PI * 2; p.style.setProperty('--dx', Math.round(Math.cos(a) * 34) + 'px'); p.style.setProperty('--dy', Math.round(Math.sin(a) * 34) + 'px'); if (i % 2) p.className = 'v'; el.append(p); }
  const m = new maplibregl.Marker({ element: el }).setLngLat([pos[1], pos[0]]).addTo(map); setTimeout(() => m.remove(), 700);
}

/* On the two peak Fridays one rare festive cat joins the spawn table (festive.js rareCat): Fri 18 Dec Doom Claus cats (hero look 6 art), Fri 25 Dec the Santa cat. +90 XP a catch. */
const DOOM_MOODS = ['smirk', 'confident', 'grin', 'angry'];
function festiveRareType() {
  const r = Festive.rareCat(festiveNow()); if (!r) return null;
  const src = r.kind === 'doom' ? `assets/hero/hero-${pick(DOOM_MOODS)}-6.svg` : 'assets/santa/santacat-day.png';
  return { img: '', src, xp: r.xp, w: r.w, r: 0, rf: true, rare: r };
}
function spawnCat(roll) {
  if (!me) return;
  const rare = festiveRareType(), table = rare ? CAT_TYPES.concat(rare) : CAT_TYPES;
  const type = Festive.pickType(table, roll === undefined ? Math.random() : roll);
  const pos = offset([me.lat, me.lon], 40 + Math.random() * 260, Math.random() * Math.PI * 2);
  const name = type.names ? pick(type.names) : 'A rare cat', el = document.createElement('button'); el.className = 'cat ' + (type.rf ? 'rf' : 'r' + type.r); el.setAttribute('aria-label', 'Catch ' + name); el.innerHTML = `<img src="${type.src || `assets/cats/${type.img}.svg`}" alt="" draggable="false">`;
  const cat = { type, pos, el, name };
  el.addEventListener('click', ev => { ev.stopPropagation(); catchCat(cat, true); });
  cat.marker = new maplibregl.Marker({ element: el }).setLngLat([pos[1], pos[0]]).addTo(map);
  quest.cats.push(cat);
}
function topUpCats() {
  if (!quest.on || !me) return;
  quest.cats = quest.cats.filter(c => { if (dist([me.lat, me.lon], c.pos) > 600) { c.marker.remove(); return false; } return true; });
  while (quest.cats.length < 7) spawnCat();
}
function catchCat(cat, tapped) {
  if (cat.gone) return; cat.gone = true; quest.cats = quest.cats.filter(c => c !== cat);
  cat.el.classList.add('caught'); setTimeout(() => cat.marker.remove(), calm() ? 0 : 320);
  session.cats++; S.caught++; syncCats(); addXp(cat.type.xp); burst(cat.pos);
  toast(cat.type.rare ? `${cat.type.rare.caught} +${cat.type.xp} XP` : `${cat.name} joined you, +${cat.type.xp} XP`, 1700); purr(); haptic(30); setTimeout(topUpCats, 1500);
}
function questTick(prev, cur) {
  const a = session.anchor || (session.anchor = cur), d = dist([a.lat, a.lon], [cur.lat, cur.lon]);
  if (cur.acc <= 50 && d >= 5) {
    const v = d / Math.max(.5, (cur.ts - a.ts) / 1000); session.anchor = cur;
    if (v <= 3.2) { session.dist += d; session.xpRem += d; if (session.xpRem >= 25) { const n = Math.floor(session.xpRem / 25); session.xpRem -= n * 25; addXp(n); } }
    else if (Date.now() - session.lastSlow > 20000) { session.lastSlow = Date.now(); toast('Whoa, speedy! Quest counts walking only'); }
  }
  for (const c of [...quest.cats]) if (dist([cur.lat, cur.lon], c.pos) < 20) catchCat(c, false);
  renderHud();
}
function setQuest(on) {
  quest.on = on; keepAwake(on || nav.active); clearInterval(quest.timer); syncPois(); updateClusters();
  if (on) {
    Object.assign(session, { dist: 0, cats: 0, xpRem: 0, anchor: null }); renderHud();
    if (nav.dest && nav.mode === 'car') { nav.mode = 'foot'; syncModeSeg(); fetchRoute(); }
    if (me && !nav.dest) { map.easeTo({ center: [me.lon, me.lat], zoom: 17, padding: listPad() }); follow(true); topUpCats(); }
    quest.timer = setInterval(topUpCats, 8000);
    toast('Quest is on. Go find some cats!', 2600);
    const rare = Festive.rareCat(festiveNow()); if (rare) setTimeout(() => { if (quest.on) toast(rare.notice, 3200); }, 2900);
  } else { quest.cats.forEach(c => c.marker.remove()); quest.cats = []; setWalking(false); quest.wAnchor = null; }
  syncModeSeg(); renderNearby(true); syncPanels(true);
}
/* ================= the panel and its three views ================= */
const sheetEl = $('#sheet'), fabs = $('#fabs'), leftCol = $('#gauges'), scaleEl = $('#scale');
const sheet = (() => {
  let H = 0, W = 0, view = 'list', full = 0, box = null;
  const inset = n => parseFloat(getComputedStyle(probe).getPropertyValue(n)) || 0, probe = document.createElement('i');
  probe.style.cssText = 'position:fixed;visibility:hidden;padding-top:var(--sat);padding-bottom:var(--sab)'; document.body.append(probe);
  /* highest first. The sizes are the approved ones: a peek, a middle and full height under the search bar */
  const stops = v => { const b = inset('padding-bottom'), t = inset('padding-top') + 126, y = px => Math.max(t, H - px - b); return v === 'drive' ? [y(404), y(120)] : v === 'route' ? [t, y(344), y(120)] : [t, y(284), y(88)]; };
  const place = y => {   // what rides on top of the panel
    const o = wide() ? 1 : Math.max(0, Math.min(1, (y - full - 130) / 90)), vis = o ? 'visible' : 'hidden', low = wide() ? H - 8 : y, drive = view === 'drive';
    fabs.style.transform = `translate3d(0,${(low - 16).toFixed(1)}px,0) translateY(-100%)`; fabs.style.opacity = o; fabs.style.visibility = vis;
    leftCol.style.transform = `translate3d(0,${(low - 56).toFixed(1)}px,0) translateY(-100%)`; leftCol.style.opacity = drive ? 1 : o;
    scaleEl.style.transform = `translate3d(0,${(low - 38).toFixed(1)}px,0)`; scaleEl.style.opacity = o;
    if (view === 'route' && y < low - 4 || view === 'route' && box && y < box.s[1] - 6) renderSteps();
  };
  const settle = at => { document.documentElement.style.setProperty('--rest', Math.round(box ? box.s[at] : 560) + 'px'); if (at === 0 && view === 'route') renderSteps(); if (at === 0 && view === 'drive') loadAlong(); };
  const measure = () => { H = innerHeight; W = innerWidth; document.documentElement.style.setProperty('--full-h', H + 'px'); full = inset('padding-top') + 126; sheetEl.style.height = Math.max(200, H - full) + 'px'; };
  measure(); box = { s: stops('list') };
  const panel = Sheet.attach(sheetEl, $('#sheetHandle'), { stops: box.s, body: $('#sheetBody'), onMove: y => place(y), onStop: i => { if (box) settle(i); } });
  const api = {
    get index() { return panel.index; }, get height() { return H; }, get stops() { return box.s; },
    to(i) { panel.to(Math.min(i, box.s.length - 1)); },
    view(v, i) { view = v; box = { s: stops(v) }; $('#sheetBody').scrollTop = 0; panel.setStops(box.s, i); },
    again() { measure(); box = { s: stops(view) }; panel.setStops(box.s, undefined, true); },
  };
  addEventListener('resize', () => { const typing = /^(INPUT|TEXTAREA)$/.test(document.activeElement?.tagName); if (typing && innerWidth === W) return; api.again(); });   // the keyboard does not push the map around
  document.addEventListener('focusout', () => setTimeout(() => { if (innerHeight !== H && !/^(INPUT|TEXTAREA)$/.test(document.activeElement?.tagName)) api.again(); }, 250));
  return api;
})();
/* Shows the view that fits: driving, a chosen place, or what is near you. */
let viewNow = '';
function syncPanels(quietly) {
  const v = nav.active ? 'drive' : nav.dest && !addingStop ? 'route' : 'list', key = v + (quest.on ? 'q' : '');
  $('#hud').hidden = !quest.on || v !== 'list';
  if (key === viewNow && !quietly) return; const same = key === viewNow; viewNow = key;
  document.body.dataset.view = v; $('#nearbyView').hidden = v !== 'list'; $('#navView').hidden = v !== 'route'; $('#driveView').hidden = v !== 'drive';
  $('#navBanner').setAttribute('aria-hidden', String(v !== 'drive')); $('#navBanner').inert = v !== 'drive'; $('#top').inert = v === 'drive';
  $(v === 'drive' ? '#alongDrive' : '#alongRoute').append($('#along'));
  if (!same) sheet.view(v, v === 'drive' ? 1 : v === 'list' && quest.on ? 2 : 1);
  try { TRIO && TRIO.setScreen && TRIO.setScreen(v === 'list' ? (quest.on ? 'quest' : 'home') : v); } catch {}
}

/* ================= theme & settings ================= */
function applyTheme(t) {
  S.theme = t; save(); document.body.dataset.theme = t;
  $('meta[name=theme-color]').content = t === 'light' ? '#ffffff' : '#000000'; try { TRIO && TRIO.setLightBars && TRIO.setLightBars(t === 'light'); } catch {}
  if (map) reloadStyle();
  if ((t === 'quest') !== quest.on) setQuest(t === 'quest');
  syncUI();
}
function syncUI() {
  $$('#themeSeg button').forEach((b, i) => { const on = b.dataset.theme === S.theme; b.setAttribute('aria-pressed', String(on)); if (on) $('#themeSeg > i').style.transform = `translateX(${i * 100}%)`; });
  $('#themeHint').textContent = { dark: 'Pitch black, easy on your battery.', light: 'Bright and clean for daylight.', quest: 'Walking only. Cats show up on the map.' }[S.theme];
  $('#weight').value = S.weight; $('#simToggle').checked = S.sim; $('#speedoToggle').checked = S.speedo !== false; $('#vehicleSel').value = S.vehicle || 'arrow'; $('#catVoiceToggle').checked = S.catVoice !== false; $('#limitToggle').checked = S.limitSign !== false; $('#meowAt').value = S.meowAt; $('#verLabel').textContent = 'v' + APP_VERSION; $('#aboutVer').textContent = 'Version ' + APP_VERSION;
  $('#srvPhoton').value = S.servers.photon; $('#srvNominatim').value = S.servers.nominatim; $('#srvOsrm').value = S.servers.osrm;
  syncMute(); syncCommuteUI();
}
/* The menu slides with your finger. */
const drawer = $('#drawer'), scrim = $('#scrim'); let drawerOpen = false, drawerFrom = null, drawerX = 0;
const drawerW = () => drawer.offsetWidth || 318;
const drawerMove = Sheet.mover(px => { const x = Math.max(0, Math.min(1, px / drawerW())), vis = x > .001 ? 'visible' : 'hidden'; drawer.style.transform = `translate3d(${((x - 1) * 100).toFixed(2)}%,0,0)`; drawer.style.visibility = vis; scrim.style.visibility = vis; scrim.style.opacity = x * .6; }, 0);
function openDrawer(o, v) {
  if (o !== drawerOpen) { drawerOpen = o; drawer.setAttribute('aria-hidden', String(!o)); drawer.inert = !o; if (o) { drawerFrom = document.activeElement; drawer.scrollTop = 0; } }
  drawerMove.to(o ? drawerW() : 0, v || 0, () => { if (o) $('#themeSeg [aria-pressed="true"]')?.focus({ preventScroll: true }); else if (drawerFrom) { drawerFrom.focus({ preventScroll: true }); drawerFrom = null; } });
}
Sheet.track(drawer, { start: () => { drawerX = drawerMove.value; }, lock: axis => axis === 'x', grab: () => { drawerMove.stop(); drawerX = drawerMove.value; }, move: dx => drawerMove.set(Math.max(0, Math.min(drawerW(), drawerX + dx))),
  end: v => openDrawer(!(v < -350 || (v < 350 && drawerMove.value < drawerW() * .6)), v) });
$('#menuBtn').addEventListener('click', () => { renderSaved(); openDrawer(true); refreshTrio(); });
// The trio: open the sibling apps (Android shell only; the website falls back to their pages)
$('#logShare').addEventListener('click', () => { try { window.AndroidTrio.shareLog(APP_VERSION); } catch { toast('The log is only kept in the Android app'); } });
$('#logClear').addEventListener('click', () => { try { window.AndroidTrio.clearLog(); toast('Log cleared'); } catch {} });
for (const b of document.querySelectorAll('[data-pkg]')) {
  b.addEventListener('click', () => {
    if (window.AndroidApps) window.AndroidApps.open(b.dataset.pkg, b.dataset.url);
    else window.open(b.dataset.url, '_blank', 'noopener');
  });
}
$('#scrim').addEventListener('click', () => openDrawer(false));
document.addEventListener('keydown', e => { if (e.key !== 'Escape') return; if (!progModal.hidden) progClose(); else if (drawerOpen) openDrawer(false); else if (!resEl.hidden) { resEl.hidden = true; qEl.blur(); } });
$('#themeSeg').addEventListener('click', e => { const b = e.target.closest('button'); if (b) applyTheme(b.dataset.theme); });
$('#srvToggle').addEventListener('click', () => { const b = $('#srvBox'); b.hidden = !b.hidden; $('#srvToggle').setAttribute('aria-expanded', String(!b.hidden)); });
$('#srvSave').addEventListener('click', () => {
  S.servers = { photon: trim($('#srvPhoton').value), nominatim: trim($('#srvNominatim').value), osrm: trim($('#srvOsrm').value) };
  save(); syncUI(); toast('Servers saved');
});
$('#srvReset').addEventListener('click', () => { S.servers = { photon: '', nominatim: '', osrm: '' }; save(); syncUI(); toast('Using public servers'); });
$('#weight').addEventListener('change', e => { S.weight = Math.min(250, Math.max(30, +e.target.value || 65)); e.target.value = S.weight; save(); renderHud(); });
$('#vehicleSel').addEventListener('change', e => {
  S.vehicle = e.target.value; save(); syncMeLook();
  toast(`${(VEHICLES[S.vehicle] || VEHICLES.arrow).name} chosen. You will see it when you start navigating.`, 2800);
});
$('#overviewBtn').addEventListener('click', routeOverview);
$('#alongChip').addEventListener('click', () => { const a = $('#along'); a.hidden = !a.hidden; $('#alongChip').setAttribute('aria-expanded', String(!a.hidden)); if (!a.hidden) { drawAlong(true); loadAlong(); sheet.to(0); } });
$('#destWx').addEventListener('click', () => { const d = nav.dest; if (d && TRIO) TRIO.openUri(`purrcast://weather?lat=${d.lat}&lon=${d.lon}&name=${encodeURIComponent(d.name || '')}`, REPO_URL + '/releases'); });
$('#catVoiceToggle').addEventListener('change', e => { S.catVoice = e.target.checked; save(); if (e.target.checked) speak(catSay('far', 'In 200 metres, turn left.'), true); });
$('#limitToggle').addEventListener('change', e => { S.limitSign = e.target.checked; save(); limit.at = 0; renderSpeedo(); });
$('#heroToggle').addEventListener('change', e => { S.heroOn = e.target.checked; save(); refreshTrio(); });
$('#speedoToggle').addEventListener('change', e => { S.speedo = e.target.checked; save(); renderSpeedo(); });

/* ================= commute rain check =================
   "Rain at 5:30, leave early" before you leave Home or Work, from the same free forecast as the chips. The rules live in commute.js.
   The Android app also gets the settings (window.AndroidCommute) so it can alert you while the app is closed. */
const hasNativeCommute = () => { try { return !!window.AndroidCommute; } catch { return false; } };
const fmtClock = ms => new Date(ms).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
function syncCommuteUI() {
  const c = S.commute; $('#commuteToggle').checked = c.on; $('#commuteBox').hidden = !c.on;
  $('#commuteOut').value = c.out; $('#commuteBack').value = c.back; $('#commuteTrip').value = c.trip; $('#commuteWeekdays').checked = c.weekdays !== false;
  $('#commuteState').textContent = !c.on ? '' : (!S.saved.home || !S.saved.work) ? 'Set both Home and Work first (the star on any place), then this starts working.'
    : hasNativeCommute() ? 'Heads-ups also arrive while the app is closed.' : 'Heads-ups show while this page is open.';
}
function syncNativeCommute() {
  if (!hasNativeCommute()) return;
  const c = S.commute, h = S.saved.home, w = S.saved.work, pt = p => p && { lat: p.lat, lon: p.lon, name: p.name };
  window.AndroidCommute.configure(JSON.stringify({ on: !!(c.on && h && w), home: pt(h), work: pt(w), out: Commute.minutesOf(c.out), back: Commute.minutesOf(c.back), trip: c.trip, weekdays: c.weekdays !== false }));
}
function showCommuteBanner(adv, label, leave) {
  const b = $('#commuteBanner');
  b.innerHTML = `<img src="assets/reactions/rx-rainy-${rxLook(festiveNow())}.png" alt="" width="40" height="40"><div><b>${esc(adv.title)}</b><span>${esc(adv.text)} Heading ${label === 'work' ? 'to work' : 'home'} at ${esc(fmtClock(leave))}.</span></div><button aria-label="Close">${ic('close')}</button>`;
  b.querySelector('button').onclick = () => { b.hidden = true; };
  b.hidden = false; haptic(40);
}
async function checkCommute() {
  const c = S.commute, h = S.saved.home, w = S.saved.work; if (!c.on || !h || !w) return;
  const now = Date.now();
  for (const [k, label, from, to] of [['out', 'work', h, w], ['back', 'home', w, h]]) {
    const min = Commute.minutesOf(c[k]); if (min < 0) continue;
    const leave = Commute.nextLeave(min, now, c.weekdays !== false); if (!leave || leave - now > 2 * 3600000) continue;
    const day = new Date(leave).toDateString() + k; if (c.seen[day]) continue;
    try {
      const [a, b] = await Promise.all([fetchWx(from.lat, from.lon), fetchWx(to.lat, to.lon)]);
      const adv = Commute.advice([a, b], leave, c.trip, fmtClock); if (adv.state === 'dry') continue;
      showCommuteBanner(adv, label, leave); c.seen[day] = 1;
      Object.keys(c.seen).slice(0, Math.max(0, Object.keys(c.seen).length - 30)).forEach(x => delete c.seen[x]); save(); break;
    } catch {}
  }
}
function commuteChanged() { S.commute.out = $('#commuteOut').value || S.commute.out; S.commute.back = $('#commuteBack').value || S.commute.back; S.commute.trip = Math.min(180, Math.max(10, +$('#commuteTrip').value || 40)); S.commute.weekdays = $('#commuteWeekdays').checked; save(); syncCommuteUI(); checkCommute(); }
$('#commuteToggle').addEventListener('change', e => {
  S.commute.on = e.target.checked; save(); syncCommuteUI(); syncNativeCommute();
  if (e.target.checked) { try { window.AndroidCommute && window.AndroidCommute.requestNotifications(); } catch {} if (!S.saved.home || !S.saved.work) toast('Set Home and Work first'); else checkCommute(); }
});
['#commuteOut', '#commuteBack', '#commuteTrip', '#commuteWeekdays'].forEach(id => $(id).addEventListener('change', commuteChanged));
setTimeout(checkCommute, 4000); setInterval(checkCommute, 10 * 60 * 1000);
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') checkCommute(); });
$('#meowAt').addEventListener('change', e => { const v = Math.min(300, Math.max(0, Math.round(+e.target.value || 0))); S.meowAt = v; e.target.value = v; meowArmed = true; save(); renderSpeedo(); toast(v ? `Meow at ${v} km/h` : 'Meow off'); });
$('#simToggle').addEventListener('change', e => { setSim(e.target.checked); toast(e.target.checked ? 'Simulating a stroll' : 'Simulation off'); });

function sync3dBtn() { $('#view3dToggle').checked = view3d; }
$('#view3dToggle').addEventListener('change', e => {
  view3d = e.target.checked;
  if (nav.active) navCamera();
  else map.easeTo({ pitch: view3d ? 58 : 0, zoom: view3d ? Math.max(map.getZoom(), 16.5) : map.getZoom(), duration: 700 });
  S.view3d = view3d; save(); toast(view3d ? '3D map on' : 'Flat map');
});
sync3dBtn();
/* Compass: shows only when the map is turned or tilted. One tap faces north and flattens it. */
function syncCompass() {
  const b = $('#compassBtn'), off = Math.abs(map.getBearing()) > 2 || map.getPitch() > 4;
  b.hidden = !off; $('#compassNeedle').style.transform = `rotate(${-map.getBearing()}deg)`;
}
$('#compassBtn').addEventListener('click', () => { follow(false); resetCamera(); });
$('#locateBtn').addEventListener('click', () => {
  if (!me) { startLocation(); return toast('Looking for you…'); }
  follow(true); if (nav.active) navCamera(); else { map.easeTo({ center: [me.lon, me.lat], zoom: Math.max(map.getZoom(), 16), padding: listPad(), duration: calm() ? 0 : 420 }); if (nav.dest) follow(false); }
});
/* ================= updates =================
   In the Android app: new APKs come from this project's GitHub releases and install in-app (Android asks to confirm).
   In a browser: the service worker + version.json route. */
const NATIVE_UPD = !!window.AndroidUpdater;
/* The newest release of one app. All three share a release list, so its page 2 is read too when page 1 has only the others. */
const relCache = {};
async function newestRelease(tag) {
  for (const repo of REPOS) {
    try {
      for (const page of [1, 2]) {
        const k = repo + page, hit = relCache[k]; let rs = hit && Date.now() - hit.t < 5 * 60000 ? hit.rs : null;
        if (!rs) { const r = await fetch(`https://api.github.com/repos/${repo}/releases?per_page=30&page=${page}`, { headers: { Accept: 'application/vnd.github+json' } }); if (!r.ok) throw new Error('releases ' + r.status); rs = await r.json(); relCache[k] = { t: Date.now(), rs }; }
        const x = rs.find(q => q.tag_name.startsWith(tag) && !q.draft && !q.prerelease); if (x) return x; if (rs.length < 30) break;
      }
      return null;
    } catch {}
  }
  throw new Error('no release list');
}
const updStatus = t => $('#updStatus').textContent = t;
const vNewer = (a, b) => { const x = a.split('.').map(n => +n || 0), y = b.split('.').map(n => +n || 0); for (let i = 0; i < Math.max(x.length, y.length); i++) { if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0); } return false; };
let pendingApk = null, installing = false;
window.__updProgress = t => { updStatus(t); if (/^Update failed|^Install/.test(t)) installing = false; };

async function checkNative(manual) {
  if (manual) updStatus('Checking…');
  try {
    if (manual) for (const k in relCache) delete relCache[k];
    const r = await newestRelease('mapsandcats-v');
    const v = r ? r.tag_name.replace('mapsandcats-v', '') : '';
    const a = r && r.assets.find(x => x.name.endsWith('.apk'));
    if (r && a && vNewer(v, APP_VERSION)) {
      pendingApk = { url: a.browser_download_url, sha: (a.digest || '').replace('sha256:', ''), version: v };
      $('#updateDot').hidden = false; $('#installUpd').hidden = false; $('#installUpd').textContent = 'Install v' + v;
      updStatus(`v${v} is ready. Install updates the app in place; your places stay.`);
    } else if (manual) updStatus(`You’re up to date (v${APP_VERSION}).`);
  } catch { if (manual) updStatus('Couldn’t check. Are you offline?'); }
}
function installNative() {
  if (!pendingApk || installing) return;
  if (!window.AndroidUpdater.canInstall()) { updStatus('Allow Maps and Cats to install apps, then tap Install again.'); window.AndroidUpdater.openPermission(); return; }
  installing = true; updStatus('Downloading…');
  window.AndroidUpdater.install(pendingApk.url, pendingApk.sha);
}

let swReg = null, waitingSW = null;
function showUpdateReady() { $('#updateDot').hidden = false; $('#installUpd').hidden = false; updStatus('A new version is ready to install.'); }
async function checkUpdates(manual) {
  if (NATIVE_UPD) return checkNative(manual);
  if (manual) updStatus('Checking…');
  try {
    if (swReg) await swReg.update();
    if (swReg?.waiting) { waitingSW = swReg.waiting; showUpdateReady(); return; }
    const j = await (await fetch('version.json?_=' + Date.now(), { cache: 'no-store' })).json();
    if (j.version !== APP_VERSION) { if (!swReg) { $('#installUpd').hidden = false; $('#updateDot').hidden = false; updStatus(`v${j.version} is available, reload to update.`); } else updStatus('Downloading update…'); }
    else if (manual) updStatus(`You’re up to date (v${APP_VERSION}).`);
  } catch { if (manual) updStatus('Couldn’t check. Are you offline?'); }
}
$('#checkUpd').addEventListener('click', () => checkUpdates(true));
$('#installUpd').addEventListener('click', () => { if (NATIVE_UPD) return installNative(); updStatus('Installing…'); if (waitingSW) waitingSW.postMessage('SKIP_WAITING'); else location.reload(); });
if (NATIVE_UPD) {
  checkUpdates(false); setInterval(() => checkUpdates(false), 6 * 60 * 60 * 1000);
} else if ('serviceWorker' in navigator) {
  let reloading = false;
  navigator.serviceWorker.addEventListener('controllerchange', () => { if (reloading) return; reloading = true; location.reload(); });
  navigator.serviceWorker.register('sw.js').then(reg => {
    swReg = reg;
    const watch = w => w && w.addEventListener('statechange', () => { if (w.state === 'installed' && navigator.serviceWorker.controller) { waitingSW = reg.waiting; showUpdateReady(); } });
    if (reg.waiting && navigator.serviceWorker.controller) { waitingSW = reg.waiting; showUpdateReady(); }
    reg.addEventListener('updatefound', () => watch(reg.installing));
    checkUpdates(false); setInterval(() => checkUpdates(false), 30 * 60 * 1000);
  }).catch(() => {});
} else checkUpdates(false);

/* ================= native side (Android) =================
   The native car screen (Android Auto) has its own map and guidance. It only needs to know the places saved here
   and a few settings, so the page hands them over whenever it saves. */
function pushNativeEnv() {
  try {
    const T = window.AndroidTrio; if (!T || !T.setEnv) return;
    const out = [], seen = new Set();
    const add = (label, p) => { if (!p || !isFinite(p.lat) || !isFinite(p.lon)) return; const k = p.lat.toFixed(4) + p.lon.toFixed(4); if (seen.has(k)) return; seen.add(k); out.push({ label, name: p.name || label, sub: p.sub || '', lat: p.lat, lon: p.lon }); };
    add('Home', S.saved.home); add('Work', S.saved.work);
    S.saved.favs.forEach(p => add('', p)); S.recents.forEach(p => add('', p));
    T.setEnv(JSON.stringify({ places: out.slice(0, 12), osrm: S.servers.osrm || '', avoidHw: !!S.avoidHw, voice: !!S.voice.on }));
  } catch {}
}

/* ================= boot ================= */
// Android back button hook: close drawer / stop nav / close route first, otherwise let the app exit.
window.__macBack = () => {
  if (!progModal.hidden) { progClose(); return true; }
  if (drawerOpen) { openDrawer(false); return true; }
  if (!resEl.hidden) { resEl.hidden = true; qEl.blur(); return true; }
  if (nav.active) { stopNav(false); return true; }
  if (addingStop) { addingStop = false; $('#addStop').setAttribute('aria-pressed', 'false'); syncPanels(); return true; }
  if (nav.dest) { clearRoute(); return true; }
  if (resList.length) { clearResultsMap(); return true; }
  return false;
};
/* The Android shell draws behind the system bars and says how tall they are. */
window.__macInsets = t => { const [top, , bottom] = String(t).split(',').map(Number), r = document.documentElement.style; r.setProperty('--nt', (top || 0) + 'px'); r.setProperty('--nb', (bottom || 0) + 'px'); sheet.again(); };
try { if (TRIO && TRIO.insets) window.__macInsets(TRIO.insets()); if (TRIO && TRIO.setLightBars) TRIO.setLightBars(S.theme === 'light'); } catch {}
document.body.dataset.theme = S.theme; hydrateIcons(); syncPanels();
syncUI(); renderSaved(); renderNearby(); applyFestive(); refreshTrio();
initMap();
startLocation(); if (S.sim) setSim(true);
{
  if (S.theme === 'quest') setQuest(true);
  window.__macCheckPending();
  pushNativeEnv();
  window.__mac = { drawRoutes, fetchRoute, burst, showEmpty, sheet, glide, along, rainLine, localMatches, openDrawer, map, S, nav, quest, onPos, selectPlace, catSay, limit, parseLimit, startNavTest: () => $('#startNav').click(), spawnCat, catchCat, festiveNow, applyFestive, segmentByScript, blendSearch, webSearch, pageCoords, relevance, mergeRank, getMe: () => me };
}
})();
