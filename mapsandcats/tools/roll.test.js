/* Rolling numbers: which digits move and which way. Run: node tools/roll.test.js */
const { pairs, direction } = require('../roll.js');
let bad = 0;
const check = (what, ok, x = '') => { console.log((ok ? 'ok   ' : 'FAIL ') + what + (x !== '' ? ' | ' + x : '')); if (!ok) bad++; };
const j = p => JSON.stringify(p);
check('same length lines up place by place', j(pairs('48', '52')) === j([['4', '5'], ['8', '2']]), j(pairs('48', '52')));
check('a new leading digit has nothing to replace', j(pairs('99', '100')) === j([['', '1'], ['9', '0'], ['9', '0']]), j(pairs('99', '100')));
check('a lost leading digit leaves nothing behind', j(pairs('100', '99')) === j([['1', ''], ['0', '9'], ['0', '9']]));
check('a shared suffix stays put', pairs('95 XP', '120 XP').slice(-3).every(([o, n]) => o === n));
check('growing rolls up', direction('48', '52') === 1);
check('shrinking rolls down', direction('52', '48') === -1);
check('units are ignored', direction('120 XP', '95 XP') === -1);
check('the minus sign counts', direction('\u22122', '1') === 1 && direction('3', '\u22121') === -1);
check('no number rolls up', direction('', '5') === 1 && direction('--', '7') === 1);
process.exit(bad ? 1 : 0);
