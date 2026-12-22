/* The draggable panel. It follows the finger, keeps the finger's speed when you let go and settles without bouncing.
   Only transform changes while it moves. Pure parts are tested in tools/sheet.test.js. */
(function (root) {
  const RATE = 26;            // how quickly it settles, per second (critically damped: it never passes its target)
  /* The stop the panel is heading for: the nearest one to where the finger's speed would carry it. y grows downwards. */
  function target(y, velocity, stops) {
    const g = y + velocity * 0.16; let k = 0;
    stops.forEach((s, i) => { if (Math.abs(s - g) < Math.abs(stops[k] - g)) k = i; });
    return k;
  }
  /* A critically damped spring as a function of time. velocity is in px per second. */
  function spring(from, to, velocity) {
    const x0 = from - to, b = (velocity || 0) + RATE * x0;
    return tMs => { const t = tMs / 1000, x = (x0 + b * t) * Math.exp(-RATE * t), done = tMs > 60 && Math.abs(x) < 0.4; return { y: done ? to : to + x, done }; };
  }
  const calm = () => !!(root.matchMedia && root.matchMedia('(prefers-reduced-motion: reduce)').matches);

  /* Moves a number with the spring and calls draw(value) once per frame. Grab it any time: stop() leaves it where it is. */
  function mover(draw, start) {
    let v = start, raf = 0;
    const m = {
      get value() { return v; }, get moving() { return !!raf; },
      set(x) { m.stop(); v = x; draw(v); },
      stop() { cancelAnimationFrame(raf); raf = 0; },
      to(x, velocity, then) {
        m.stop(); if (calm() || Math.abs(v - x) < 0.5) { v = x; draw(v); if (then) then(); return; }
        const f = spring(v, x, velocity || 0); let t0 = 0;
        const tick = n => { if (!t0) t0 = n - 8; const r = f(n - t0); v = r.y; draw(v); if (r.done) { raf = 0; if (then) then(); } else raf = requestAnimationFrame(tick); };
        raf = requestAnimationFrame(tick);
      },
    };
    return m;
  }

  /* One finger (or the mouse) on an element. on.start(x, y, target) may return false to ignore it; on.lock(axis, dx, dy, target) returns whether the
     drag is ours: if not, the browser scrolls as usual. move(dx, dy) and end(vx, vy) follow; tap() when nothing moved. */
  function track(el, on) {
    let id = null, x0 = 0, y0 = 0, lx = 0, ly = 0, lt = 0, vx = 0, vy = 0, own = null, from = null;
    const begin = (x, y, t, trg) => { x0 = lx = x; y0 = ly = y; lt = t; vx = vy = 0; own = null; from = trg; return !on.start || on.start(x, y, trg) !== false; };
    const go = (x, y, t) => {   // returns true when the drag is ours
      const d = Math.max(4, t - lt) / 1000; vx = .6 * vx + .4 * (x - lx) / d; vy = .6 * vy + .4 * (y - ly) / d; lx = x; ly = y; lt = t;
      const dx = x - x0, dy = y - y0;
      if (own === null) { if (Math.hypot(dx, dy) < 6) return null; own = on.lock(Math.abs(dx) > Math.abs(dy) ? 'x' : 'y', dx, dy, from) !== false; x0 = x; y0 = y; if (own && on.grab) on.grab(); return own; }
      if (own) on.move(dx, dy); return own;
    };
    const finish = t => { if (own) { if (t - lt > 90) vx = vy = 0; on.end(vx, vy); swallow(); } else if (own === null && on.tap) on.tap(from); id = null; };
    /* the click that follows a drag must not press what is under the finger */
    const swallow = () => { const s = e => { e.stopPropagation(); e.preventDefault(); }; el.addEventListener('click', s, true); setTimeout(() => el.removeEventListener('click', s, true), 40); };
    el.addEventListener('touchstart', e => { if (id !== null || e.touches.length > 1) return; const t = e.changedTouches[0]; if (begin(t.clientX, t.clientY, e.timeStamp, e.target)) id = t.identifier; }, { passive: true });
    el.addEventListener('touchmove', e => { const t = [...e.changedTouches].find(q => q.identifier === id); if (!t) return; if (go(t.clientX, t.clientY, e.timeStamp) && e.cancelable) e.preventDefault(); }, { passive: false });
    for (const n of ['touchend', 'touchcancel']) el.addEventListener(n, e => { if (id !== null && [...e.changedTouches].some(q => q.identifier === id)) finish(e.timeStamp); });
    el.addEventListener('mousedown', e => {
      if (e.button || id !== null || /^(INPUT|SELECT|TEXTAREA)$/.test(e.target.tagName)) return; if (!begin(e.clientX, e.clientY, e.timeStamp, e.target)) return; id = 'mouse';
      const mv = q => { if (go(q.clientX, q.clientY, q.timeStamp)) q.preventDefault(); }, up = q => { window.removeEventListener('mousemove', mv); window.removeEventListener('mouseup', up); finish(q.timeStamp); };
      window.addEventListener('mousemove', mv); window.addEventListener('mouseup', up);
    });
    el.addEventListener('dragstart', e => e.preventDefault());
  }

  /* The bottom panel. stops = y positions, highest panel first. body scrolls only when the panel is fully open;
     pulling down from the top of the list moves the panel instead. */
  function attach(el, handle, { stops, body, onStop, onMove }) {
    let S = stops, at = S.length - 2, base = 0;
    const full = () => at === 0 && !m.moving && Math.abs(m.value - S[0]) < 1;
    const m = mover(y => { el.style.transform = 'translate3d(0,' + y.toFixed(1) + 'px,0)'; if (onMove) onMove(y); }, S[at]);
    const mark = () => { body.style.overflowY = at === 0 ? 'auto' : 'hidden'; if (at !== 0) body.scrollTop = 0; el.dataset.stop = at; handle.setAttribute('aria-expanded', String(at === 0)); if (onStop) onStop(at); };
    const api = {
      get index() { return at; }, get y() { return m.value; },
      to(i, v) { at = Math.max(0, Math.min(S.length - 1, i)); mark(); m.to(S[at], v || 0); },
      setStops(next, i, jump) { S = next; if (i !== undefined) at = i; at = Math.min(at, S.length - 1); mark(); jump ? m.set(S[at]) : m.to(S[at], 0); },
    };
    track(el, {
      start() { m.stop(); base = m.value; },
      lock(axis, dx, dy, t) {
        if (axis === 'x') { settle(); return false; }
        if (at === 0 && Math.abs(base - S[0]) < 1 && body.contains(t) && (dy < 0 || body.scrollTop > 0)) return false;   // the list scrolls
        return true;
      },
      grab() { base = m.value; el.classList.add('held'); },
      move(dx, dy) { m.set(Math.max(S[0] - 12, Math.min(S[S.length - 1] + 12, base + dy))); },
      end(vx, vy) { el.classList.remove('held'); at = target(m.value, vy, S); mark(); m.to(S[at], vy); },
      tap() { settle(); },
    });
    function settle() { if (Math.abs(m.value - S[at]) > 0.5) m.to(S[at], 0); }
    /* closed or full goes to the middle, the middle goes all the way up */
    handle.addEventListener('click', () => api.to(at === 0 ? 1 : at === 1 && S.length > 2 && S[1] !== S[2] ? 0 : at === 1 ? 0 : 1));
    handle.addEventListener('keydown', e => { if (e.key === 'ArrowUp') { api.to(at - 1); e.preventDefault(); } else if (e.key === 'ArrowDown') { api.to(at + 1); e.preventDefault(); } });
    mark(); m.set(S[at]);
    return api;
  }

  const api = { target, spring, mover, track, attach, calm };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.Sheet = api;
})(typeof window !== 'undefined' ? window : globalThis);
