/* Turn-by-turn rules: trips with several stops, and distances as text. Run: node tools/navcore.test.js */
const { flattenSteps, isFinal, stopsPassed, pointsAhead, fmtDist } = require('../navcore.js');
let bad = 0;
const check = (what, ok) => { console.log((ok ? 'ok   ' : 'FAIL ') + what); if (!ok) bad++; };

const legs = [{ steps: [{ maneuver: { type: 'depart' } }, { maneuver: { type: 'arrive' } }] }, { steps: [{ maneuver: { type: 'depart' } }, { maneuver: { type: 'arrive' } }] }];
const s = flattenSteps(legs);
check('first arrive is stop 1', s[1].stop === 1);
check('first arrive is not the end', !isFinal(s, 1));
check('last arrive is the end', isFinal(s, 3) && s[3].stop === undefined);
check('no stop passed yet', stopsPassed(s, 0) === 0);
check('stop 1 passed', stopsPassed(s, 1) === 1);
check('stop 1 still counts later on', stopsPassed(s, 2) === 1);
check('the route itself is not changed', legs[0].steps[1].stop === undefined);
check('no legs, no steps', flattenSteps(undefined).length === 0 && !isFinal([], 0));
check('reroute skips passed stops', JSON.stringify(pointsAhead([1, 1], [{ lat: 2, lon: 2 }, { lat: 3, lon: 3 }], { lat: 4, lon: 4 }, 1)) === '[[1,1],[3,3],[4,4]]');
check('996 m', fmtDist(996) === '1.0 km');
check('994 m', fmtDist(994) === '990 m');
check('3 m', fmtDist(3) === '3 m');
check('9 960 m', fmtDist(9960) === '10 km');
check('12 400 m', fmtDist(12400) === '12 km');
process.exit(bad ? 1 : 0);
