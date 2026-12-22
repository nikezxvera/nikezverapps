/* The gliding arrow and the search for your place on the road. Run: node tools/glide.test.js */
const { nearest, at, prepare, pointAt } = require('../glide.js');
let bad = 0;
const check = (what, ok, x = '') => { console.log((ok ? 'ok   ' : 'FAIL ') + what + (x !== '' ? ' | ' + x : '')); if (!ok) bad++; };
// a winding 2,000 point road, about 20 km
const line = []; let lon = 101.5, lat = 3.05, h = 0; for (let i = 0; i < 2000; i++) { line.push([lon, lat]); h += Math.sin(i / 23) * .12; lon += Math.cos(h) * 9e-5; lat += Math.sin(h) * 9e-5; }
let same = true, idx = 0;
for (let i = 5; i < 1990; i += 7) { const p = [(line[i][0] + line[i + 1][0]) / 2 + 2e-5, (line[i][1] + line[i + 1][1]) / 2]; const a = nearest(line, p, idx, 40), b = nearest(line, p, 0, 1e9); if (a.dist > b.dist + 1e-6 && a.dist > 20) same = false; idx = a.index; }
check('the windowed search finds the same place as the full one', same);
const far = nearest(line, line[1700], 40, 40); check('a jump of kilometres still finds the right piece of road', Math.abs(far.index - 1700) <= 1 && far.dist < 1, far.index);
const cum = prepare(line); check('distances along the road only grow', cum.every((v, i) => !i || v >= cum[i - 1]) && cum.length === line.length);
const m = nearest(line, [(line[10][0] + line[11][0]) / 2, (line[10][1] + line[11][1]) / 2], 0, 40, cum); check('along is half way between the two points', Math.abs(m.along - (cum[10] + cum[11]) / 2) < .5);
check('350 to 10 degrees passes through 0', at({ along: 0, bearing: 350 }, { along: 100, bearing: 10 }, .5).bearing % 360 === 0);
check('10 to 350 degrees passes through 0', at({ along: 0, bearing: 10 }, { along: 100, bearing: 350 }, .5).bearing % 360 === 0);
check('half the time, half the way', at({ along: 40, bearing: 0 }, { along: 60, bearing: 0 }, .5).along === 50);
const q = pointAt(line, cum, (cum[10] + cum[11]) / 2, 9); check('a distance becomes a point on the road', Math.abs(q.lon - (line[10][0] + line[11][0]) / 2) < 1e-7 && q.index === 10);
process.exit(bad ? 1 : 0);
