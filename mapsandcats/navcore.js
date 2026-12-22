/* Turn-by-turn rules, pure and testable (tools/navcore.test.js): trips with several stops, and distances as text.
   A route comes as legs, one per stop. Every leg ends in an "arrive" step, but only the last one is the end of the trip. */
(function (root) {
  /* All steps in order. An arrive that is not in the last leg gets stop: 1, 2, 3... */
  function flattenSteps(legs) {
    const all = legs || [], out = [];
    all.forEach((leg, li) => (leg.steps || []).forEach(st => {
      const mid = st.maneuver && st.maneuver.type === 'arrive' && li < all.length - 1;
      out.push(mid ? Object.assign({}, st, { stop: li + 1 }) : st);
    }));
    return out;
  }
  const isFinal = (steps, i) => i >= 0 && i === steps.length - 1 && !!steps[i].maneuver && steps[i].maneuver.type === 'arrive';
  /* How many stops lie behind you when you are on step idx. */
  function stopsPassed(steps, idx) { let n = 0; for (let i = 0; i <= idx && i < steps.length; i++) if (steps[i].stop > n) n = steps[i].stop; return n; }
  /* Where a new route has to go: from you, through the stops still ahead, to the destination. */
  const pointsAhead = (me, wps, dest, passed) => [me].concat(wps.slice(passed || 0).map(w => [w.lat, w.lon]), [[dest.lat, dest.lon]]);
  function fmtDist(m) {
    const r = Math.round(m / 10) * 10;
    if (r < 1000) return (r || Math.round(m)) + ' m';
    const km = m / 1000; return (km < 9.95 ? km.toFixed(1) : km.toFixed(0)) + ' km';
  }
  const api = { flattenSteps, isFinal, stopsPassed, pointsAhead, fmtDist };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.NavCore = api;
})(typeof window !== 'undefined' ? window : globalThis);
