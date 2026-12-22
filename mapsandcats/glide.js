/* Where you are on the road, and how the arrow glides from one GPS fix to the next. Points are [lon, lat]. Tested in tools/glide.test.js. */
(function (root) {
  const R = 6371000, rad = Math.PI / 180;
  function metres(a, b) { const u = Math.sin((b[1] - a[1]) * rad / 2), v = Math.sin((b[0] - a[0]) * rad / 2), h = u * u + Math.cos(a[1] * rad) * Math.cos(b[1] * rad) * v * v; return 2 * R * Math.asin(Math.sqrt(h)); }
  /* Metres from the start of the line to each of its points. */
  function prepare(line) { const c = [0]; for (let i = 1; i < line.length; i++) c.push(c[i - 1] + metres(line[i - 1], line[i])); return c; }
  function scan(line, p, from, to) {
    const k = Math.cos(p[1] * rad) * 111320, m = 110540; let best = null;
    for (let i = from; i <= to; i++) {
      const a = line[i], b = line[i + 1], px = (p[0] - a[0]) * k, py = (p[1] - a[1]) * m, bx = (b[0] - a[0]) * k, by = (b[1] - a[1]) * m, L = bx * bx + by * by;
      const t = L ? Math.max(0, Math.min(1, (px * bx + py * by) / L)) : 0, d = Math.hypot(px - t * bx, py - t * by);
      if (!best || d < best.dist) best = { index: i, t, dist: d, lon: a[0] + (b[0] - a[0]) * t, lat: a[1] + (b[1] - a[1]) * t };
    }
    return best;
  }
  /* The nearest place on the line: first in the pieces around the last one, on the whole line only when that is over 60 m away. */
  function nearest(line, p, fromIndex, win, cum) {
    const n = line.length - 2; if (n < 0) return null;
    let b = scan(line, p, Math.max(0, fromIndex - win), Math.min(n, fromIndex + win));
    if (!b || b.dist > 60) b = scan(line, p, 0, n);
    b.along = cum ? cum[b.index] + (cum[b.index + 1] - cum[b.index]) * b.t : 0;
    return b;
  }
  /* Between two states, bearings the short way round. */
  function at(a, b, t) { const d = ((b.bearing - a.bearing + 540) % 360) - 180; return { along: a.along + (b.along - a.along) * t, bearing: (a.bearing + d * t + 360) % 360 }; }
  /* The point a number of metres along the line. hint is an index near it. */
  function pointAt(line, cum, along, hint) {
    let i = Math.max(0, Math.min(line.length - 2, hint || 0)); while (i > 0 && cum[i] > along) i--; while (i < line.length - 2 && cum[i + 1] < along) i++;
    const L = cum[i + 1] - cum[i] || 1, t = Math.max(0, Math.min(1, (along - cum[i]) / L)), a = line[i], b = line[i + 1];
    return { index: i, lon: a[0] + (b[0] - a[0]) * t, lat: a[1] + (b[1] - a[1]) * t };
  }
  const api = { nearest, at, prepare, pointAt, metres };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.Glide = api;
})(typeof window !== 'undefined' ? window : globalThis);
