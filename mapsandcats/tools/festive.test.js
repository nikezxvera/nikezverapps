// Festive rules after 2 Jan 2027 (the owner: "Doom Claus should not be returning"). The shared vectors in docs/festive-vectors.json
// still check the retired 2026 windows (phase2026); the live phase is always none, and no copy, look or rare cat is Doom Claus.
// Usage: node mapsandcats/tools/festive.test.js
const fs = require('fs'), path = require('path');
const F = require('../festive.js');
const cases = JSON.parse(fs.readFileSync(path.join(__dirname, '../../docs/festive-vectors.json'), 'utf8')).cases;
let fail = 0, n = 0;
const check = (name, what, got, want) => { n++; if (String(got) !== String(want)) { console.log(`FAIL ${name}: ${what} got ${got} want ${want}`); fail++; } };
for (const c of cases) {
  const [y, m, d] = c.date.split('-').map(Number);
  for (const [how, input] of [['string', c.date], ['noon', new Date(y, m - 1, d, 12)], ['00:00:01', new Date(y, m - 1, d, 0, 0, 1)], ['23:59', new Date(y, m - 1, d, 23, 59, 59)]]) {
    const p = F.phase2026(input);
    check(c.date + ' ' + how, 'phase2026', p.phase, c.phase); check(c.date + ' ' + how, 'event', p.event, c.event);
    check(c.date + ' ' + how, 'daysTo', p.daysTo, c.daysTo); check(c.date + ' ' + how, 'stage', p.stage, c.stage);
    check(c.date + ' ' + how, 'live phase is retired', F.phase(input).phase, 'none');
  }
}
// the live app: nothing festive, no snow, no card, no rare cat, the everyday look
for (const ds of ['2026-12-18', '2026-12-25', '2027-01-02', '2027-01-03', '2027-02-06', '2027-12-18', '2027-12-25']) {
  const ph = F.effective(F.phase(ds), {});
  check(ds, 'phase', ph.phase, 'none'); check(ds, 'snow', F.snowing(ph, {}, false), false);
  check(ds, 'card', F.card(ph, ds), null); check(ds, 'rare', F.rareCat(ph), null);
  const look = F.heroLook(ph, 0.99); check(ds, 'everyday look', look >= 0 && look < F.BASE_LOOKS, true);
}
// even fed a retired 2026 phase: no Doom Claus copy, look or cat anywhere
const doomy = t => /doom/i.test(t);
for (const c of cases) {
  const ph = F.phase2026(c.date), k = F.card(ph, c.date);
  if (k) for (const t of [k.label, k.head, k.line, k.sub]) check(c.date, 'no Doom in the card', doomy(t), false);
  const r = F.rareCat(ph); if (r) check(c.date, 'no Doom cat', doomy(r.kind + r.notice + r.caught), false);
  check(c.date, 'never look 6', F.heroLook(ph, 0.5) === 6, false);
  check(c.date, 'festive off', F.effective(ph, { festive: false }).phase, 'none');
}
check('rare', 'santa on Christmas Day', F.rareCat(F.phase2026('2026-12-25')).kind, 'santa');
check('look', 'LOOKS', F.LOOKS, 8);
const T = [{ id: 'a', w: 3 }, { id: 'b', w: 1 }];
check('pick', 'low', F.pickType(T, 0).id, 'a'); check('pick', 'edge a', F.pickType(T, 0.74).id, 'a'); check('pick', 'edge b', F.pickType(T, 0.75).id, 'b'); check('pick', 'top', F.pickType(T, 0.9999).id, 'b');
if (fail) { console.log(fail + ' failures of ' + n); process.exit(1); }
console.log('OK ' + cases.length + ' vector cases, ' + n + ' checks');
