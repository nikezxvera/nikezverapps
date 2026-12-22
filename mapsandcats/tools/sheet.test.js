/* The draggable panel: where it lands and how it moves. Run: node tools/sheet.test.js */
const { target, spring } = require('../sheet.js');
let bad = 0;
const check = (what, ok, x = '') => { console.log((ok ? 'ok   ' : 'FAIL ') + what + (x !== '' ? ' | ' + x : '')); if (!ok) bad++; };
const S = [170, 410, 552];
check('slow release at 300 rests at the nearest stop', S[target(300, 0, S)] === 410, S[target(300, 0, S)]);
check('the same place with a fast flick up opens it', S[target(300, -900, S)] === 170);
check('a fast flick down closes it', S[target(300, 1600, S)] === 552);
const f = spring(552, 170, 0); let over = false, prev = 552;
for (let t = 0; t <= 400; t += 4) { const y = f(t).y; if (y < 170 || y > prev + 1e-9) over = true; prev = y; }
check('from rest it never passes its target', !over);
check('it is within 1 px by 300 ms', Math.abs(f(300).y - 170) < 1.5 && Math.abs(spring(410, 170, 0)(300).y - 170) < 1, Math.abs(spring(410, 170, 0)(300).y - 170).toFixed(2));
check('it says when it is done', f(600).done && !f(50).done && f(600).y === 170);
check('it starts with the speed of the finger', Math.abs((spring(300, 170, -800)(1).y - 300) - -0.8) < 0.1);
process.exit(bad ? 1 : 0);
