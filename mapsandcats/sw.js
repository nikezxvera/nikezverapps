/* Maps and Cats service worker — offline shell + over-the-air updates.
   Bump VERSION (and APP_VERSION in app.js, version.json) to ship an update. */
const VERSION = '2.11.0';
const CACHE = 'mapsandcats-' + VERSION;
const SHELL = [
  './', 'index.html', 'app.css', 'app.js', 'icons.js', 'placenames.js', 'streak.js', 'festive.js', 'commute.js', 'navcore.js', 'savecode.js', 'progress.js', 'manifest.webmanifest',
  'favicon-32.png', 'favicon-48.png', 'icon-192.png', 'icon-512.png', 'icon-maskable-512.png', 'icon-monochrome-512.png', 'assets/logo/logo-96.png', 'assets/profile.png',
  'vendor/maplibre/maplibre-gl.js', 'vendor/maplibre/maplibre-gl.css',
  ...['smile','grin','smirk','confident','angry','shocked','sad','scared','loaf'].flatMap(n => [0, 1, 2, 3, 4, 5, 6, 7].map(v => `assets/hero/hero-${n}-${v}.svg`)), 'assets/hero/hero-locked.svg',
  'assets/cats/crying-cat.png',
  // Purrcast's weather cats (reaction set): 23 states in 4 looks (n normal, s season, d Doomsday Week, x Christmas Week)
  ...['perfect','sunpatch','cozy','night','fair','partly','sunny','sunset','rainbow','overcast','foggy','breezy','chilly','angry','sad','rainy','storm','hot','haze','snowy','windy','disaster','sleepy'].flatMap(n => ['n','s','d','x'].map(l => `assets/reactions/rx-${n}-${l}.png`)),
  // Festive 2026 Christmas Week art: Santa, the Santa cat per mood, and the pair and trio shown on the Cat Club card
  'assets/santa/santa.png', ...['smile','grin','smirk','kiss','plain','pout','cry','weary','love','joy','black','day'].map(n => `assets/santa/santacat-${n}.png`),
  ...['trio','pair'].flatMap(k => ['day','plain'].map(n => `assets/santa/${k}-${n}.png`)),
  ...['cat-face','cat','grin-cat','grin-smile-cat','smirk-cat','black-cat','kissing-cat','heart-eyes-cat','paws'].map(n => `assets/cats/${n}.svg`),
];

self.addEventListener('install', e => {
  // No skipWaiting here: the page offers "Install & restart" so users aren't interrupted mid-walk.
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => (k.startsWith('mapsandcats-') || k.startsWith('pawmap-')) && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('message', e => { if (e.data === 'SKIP_WAITING') self.skipWaiting(); });

self.addEventListener('fetch', e => {
  const req = e.request, url = new URL(req.url);
  if (req.method !== 'GET' || url.origin !== location.origin) return; // map tiles & APIs go straight to network
  if (url.pathname.endsWith('/version.json')) return;                  // always fresh
  e.respondWith(caches.match(req, { ignoreSearch: true }).then(hit => hit || fetch(req)));
});
