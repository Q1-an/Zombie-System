import { animation, model } from './gecko-model.mjs';

const { bone, cube, save } = model('charger', 128, {
  skin: [119, 93, 86], shoulder: [132, 105, 95], bruised: [98, 68, 65],
  canvas: [125, 86, 47], pocket: [143, 103, 59], strap: [152, 115, 68],
  seam: [95, 68, 39], iron: [105, 86, 64], boot: [52, 47, 44], mouth: [49, 33, 33],
}, 1778);

const blood = [86, 47, 43];
const bruise = [103, 68, 64];
const fray = [161, 117, 70];
const dark = [60, 43, 42];
const eye = [162, 151, 129];
const tooth = [140, 125, 106];

bone('root', [0, 0, 0]);
const hips = bone('hips', [0, 12, 0], 'root');
const chest = bone('chest', [0, 14, 0], 'hips');
const head = bone('head', [0.5, 25, -3], 'chest');
const jaw = bone('jaw', [0.5, 26, -3.5], 'head');
const rightArm = bone('right_arm', [-8, 27, 0], 'chest');
const rightForearm = bone('right_forearm', [-10, 16, -0.5], rightArm.name);
const rightHand = bone('right_hand', [-10.5, 8, -1], rightForearm.name);
const leftArm = bone('left_arm', [7.5, 24, 0], 'chest');
const leftForearm = bone('left_forearm', [8, 19, 0], leftArm.name);

cube(hips, [-5, 10, -3.3], [10, 6, 7], 'canvas');
cube(hips, [-5.3, 13, -3.6], [11, 2, 8], 'seam');
cube(chest, [-6, 14, -3], [12, 8, 7], 'bruised');
cube(chest, [-7, 20, -4], [14, 7, 9], 'skin');
cube(chest, [-7, 25, -3], [5, 5, 7], 'shoulder');
cube(chest, [5, 21, -2.8], [4, 5, 6], 'bruised');
cube(chest, [-5, 14, -4.5], [10, 9, 2], 'canvas', [[1, 7, fray], [8, 5, blood], [8, 6, blood]]);
cube(chest, [-3.5, 16, -5], [7, 5, 1], 'pocket', [[1, 1, fray], [3, 1, fray], [4, 4, blood], [5, 4, blood]]);
cube(chest, [-4, 20.5, -5.3], [8, 1, 1], 'seam');
cube(chest, [-5.5, 22, -4.8], [2, 7, 1], 'strap');
cube(chest, [-6, 28, -4.2], [3, 3, 2], 'strap');
cube(chest, [-5.9, 23, -5.1], [3, 2, 1], 'iron', [[1, 1, dark]]);
cube(chest, [3.4, 22, -4.5], [1, 5, 1], 'strap');
cube(chest, [3.1, 22.3, -4.8], [2, 2, 1], 'iron');
cube(chest, [-4, 20, 4.5], [2, 9, 1], 'strap');
cube(chest, [3, 19, 4.5], [1, 8, 1], 'strap');

cube(head, [-2, 26, -6.5], [6, 5, 6], 'skin', [
  [1, 1, eye], [4, 1, eye], [2, 1, dark], [3, 1, dark],
  [1, 3, tooth], [2, 3, dark], [3, 3, dark], [4, 3, tooth], [2, 4, dark], [3, 4, dark],
]);
cube(head, [-2.2, 29, -7], [6, 1, 1], 'shoulder');
cube(jaw, [-1.5, 24.7, -6.7], [5, 2, 4], 'mouth', [[1, 0, tooth], [3, 0, tooth]]);

// Bedrock coordinates are mirrored on X by GeckoLib. Negative authored X is the character's right.
cube(rightArm, [-12.5, 22, -4], [9, 10, 9], 'shoulder', [[3, 4, bruise], [4, 6, blood], [5, 6, blood]]);
cube(rightArm, [-13.2, 24, -4.9], [7, 5, 2], 'bruised');
cube(rightArm, [-13, 15, -3.5], [8, 10, 8], 'skin');
cube(rightForearm, [-15, 7, -4.5], [10, 11, 9], 'bruised');
cube(rightForearm, [-15.5, 9, -5.6], [6, 7, 3], 'shoulder', [[2, 3, blood], [3, 4, blood], [4, 4, bruise]]);
cube(rightHand, [-15.5, 2, -5], [10, 7, 9], 'skin', [[2, 3, blood], [5, 4, blood], [6, 5, bruise]]);
for (const x of [-15.1, -11.9, -8.7]) {
  cube(rightHand, [x, 1, -5.7], [3, 4, 3], 'shoulder', [[0, 3, bruise]]);
}
cube(rightHand, [-6.7, 3, -1.8], [3, 5, 4], 'bruised');
cube(leftArm, [6.3, 18, -1.4], [3, 8, 3], 'skin');
cube(leftForearm, [7.1, 13, -1], [2, 7, 2], 'bruised');
cube(leftForearm, [6.8, 11, -1.8], [2, 3, 3], 'skin');

for (const [side, x] of [['right', -3], ['left', 3]]) {
  const thigh = bone(`${side}_thigh`, [x, 12, 0], 'hips');
  const shin = bone(`${side}_shin`, [x, 6, 0], thigh.name);
  cube(thigh, [x - 2.8, 5, -3], [6, 8, 6], 'canvas', [[1, 5, blood], [2, 6, blood], [2, 7, fray]]);
  cube(thigh, [x - 2.1, 5.5, -3.5], [4, 3, 1], 'pocket');
  cube(shin, [x - 2.7, 2, -2.8], [5, 5, 6], 'canvas');
  cube(shin, [x - 2.8, 2.3, -3], [6, 2, 6], 'seam');
  cube(shin, [x - 2.9, 0, -4], [6, 3, 7], 'boot');
}

const rest = { chest: [-5, 0, 2], head: [6], right_arm: [2, 0, 1], left_arm: [8, 0, -8], left_forearm: [11] };
const leftStep = { ...rest, chest: [-7, 3, 2], right_arm: [2], left_arm: [-13, 0, -8],
  left_thigh: [22], right_thigh: [-19], left_shin: [-10], right_shin: [-13] };
const rightStep = { ...rest, chest: [-8, -3, 2], right_arm: [13], left_arm: [23, 0, -8],
  left_thigh: [-18], right_thigh: [23], left_shin: [-15], right_shin: [-12] };
const roar = { ...rest, chest: [-1, 0, 3], head: [19], jaw: [-44], right_arm: [14, 0, 4], left_arm: [22, 0, -15] };
const ready = { ...rest, root: [0, -1.3, 0], chest: [-31, -13, -7], head: [28, 10], jaw: [-21],
  right_arm: [49, 0, -2], right_forearm: [42], right_hand: [-13], left_arm: [-35, 0, -7],
  left_forearm: [42], right_thigh: [9], left_thigh: [22], right_shin: [-26], left_shin: [-27] };
const charge = { ...ready, root: [0, -0.8, 0], chest: [-36, -11, -8], head: [28, 9], jaw: [-27],
  right_arm: [73, 0, 1], right_forearm: [16], right_hand: [-9] };
const strideA = { ...charge, right_thigh: [40], left_thigh: [-40], right_shin: [-24], left_shin: [-29], left_arm: [-28, 0, -10] };
const strideB = { ...charge, right_thigh: [-38], left_thigh: [41], right_shin: [-30], left_shin: [-21], left_arm: [16, 0, -12] };
const stridePass = { ...charge, chest: [-32, -9, -8], left_arm: [-12, 0, -9],
  right_thigh: [6], left_thigh: [10], right_shin: [-24], left_shin: [-27] };
const skid = { ...charge, root: [0, -1.4, 0], chest: [-30, -8, -5], right_arm: [62], right_forearm: [19],
  right_thigh: [15], right_shin: [-29], left_thigh: [25], left_shin: [-30] };

save({
  'animation.charger.idle': animation(2.5, [[0, rest], [1.25, { ...rest, chest: [-2, 0, 2], head: [8] }], [2.5, rest]], true),
  'animation.charger.walk': animation(1.16, [[0, leftStep], [0.29, rest], [0.58, rightStep], [0.87, rest], [1.16, leftStep]], true),
  'animation.charger.windup': animation(0.7, [[0, rest], [0.18, roar], [0.32, roar], [0.55, ready], [0.7, ready]]),
  'animation.charger.charge': animation(0.48, [[0, strideA], [0.12, stridePass], [0.24, strideB],
    [0.36, { ...stridePass, right_shin: [-29], left_shin: [-22] }], [0.48, strideA]], true),
  'animation.charger.recover': animation(0.6, [[0, skid], [0.17, skid], [0.4, { ...rest, chest: [-10, 0, 2] }], [0.6, rest]]),
}, { visible_bounds_width: 5, visible_bounds_height: 4, visible_bounds_offset: [0, 1, 0] });
