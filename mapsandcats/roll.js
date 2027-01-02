/* Numbers that roll (the speedometer, XP and level). When a number changes, only the digits that changed move: the old one
   slides out and the new one slides in, upwards when the number grows and downwards when it shrinks. Only transform and
   opacity move, in the app's sheet time and curve (app.css), and with reduced motion on the text just changes.
   Pure parts are tested in tools/roll.test.js. */
(function (root) {
  /* The two texts lined up from the right, one [old, new] pair per place ('' where a text is shorter). */
  function pairs(a, b) {
    const n = Math.max(a.length, b.length), out = [];
    for (let i = 0; i < n; i++) {
      const x = a.length - n + i, y = b.length - n + i;
      out.push([x >= 0 ? a[x] : '', y >= 0 ? b[y] : '']);
    }
    return out;
  }
  /* 1 when the number grows (or either text has no number), -1 when it shrinks. */
  function direction(a, b) {
    const num = s => parseFloat(String(s).replace(/[^\d.\u2212-]/g, '').replace('\u2212', '-'));
    const x = num(a), y = num(b);
    return Number.isFinite(x) && Number.isFinite(y) && y < x ? -1 : 1;
  }
  const calm = () => !!(root.matchMedia && root.matchMedia('(prefers-reduced-motion: reduce)').matches);

  /* Puts text into el, rolling the digits that changed. */
  function set(el, text) {
    if (!el) return;
    text = String(text);
    const was = el.dataset.roll !== undefined ? el.dataset.roll : el.textContent;
    if (was === text) return;
    el.dataset.roll = text;
    if (!was || calm() || !el.isConnected || el.offsetParent === null) { el.textContent = text; return; }
    const dir = direction(was, text) > 0 ? 'up' : 'down', doc = el.ownerDocument;
    el.textContent = '';
    for (const [o, n] of pairs(was, text)) {
      if (o === n) { el.appendChild(doc.createTextNode(n)); continue; }
      const cell = doc.createElement('span'); cell.className = 'rd';
      if (n) { const i = doc.createElement('span'); i.className = 'rd-in ' + dir; i.textContent = n; cell.appendChild(i); }
      if (o) {
        const g = doc.createElement('span'); g.className = 'rd-out ' + dir + (n ? '' : ' alone'); g.textContent = o; g.setAttribute('aria-hidden', 'true');
        g.addEventListener('animationend', () => { g.remove(); if (!cell.firstChild) cell.remove(); }, { once: true });
        cell.appendChild(g);
      }
      el.appendChild(cell);
    }
  }

  const api = { pairs, direction, set };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.Roll = api;
})(typeof window !== 'undefined' ? window : globalThis);
