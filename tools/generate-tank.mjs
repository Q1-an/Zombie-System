import { animation, model } from './gecko-model.mjs';

const { bone, cube, save } = model('tank', 128, {
  skin: [112, 87, 73], shoulder: [121, 94, 78], bruised: [89, 68, 67],
  cloth: [57, 63, 52], hem: [74, 77, 61], bone: [150, 137, 112],
  boneShadow: [119, 103, 88], mouth: [50, 37, 34], shoe: [54, 46, 41],
}, 1907);

const scab = [79, 46, 42];
const scar = [151, 111, 91];
const socket = [52, 43, 40];
const eye = [176, 169, 143];
const tooth = [141, 129, 105];

bone('root', [0, 0, 0]);
const hips = bone('hips', [0, 11, 0], 'root');
const chest = bone('chest', [0, 13, 0], 'hips');
const head = bone('head', [0, 26, -3], 'chest');
const jaw = bone('jaw', [0, 27, -2], 'head');

cube(hips, [-5, 9, -3], [10, 5, 7], 'cloth');
cube(hips, [-4, 12, -3.6], [8, 2, 1], 'hem', [[1, 1, socket], [6, 0, socket]]);
cube(chest, [-6, 13, -3], [12, 7, 7], 'skin');
cube(chest, [-10, 18, -4], [20, 9, 9], 'skin', [
  [5, 2, scar], [6, 3, scab], [7, 4, scab], [7, 5, scab], [8, 5, scar],
  [12, 2, scab], [13, 3, scab], [14, 4, scar], [11, 7, scab], [12, 7, scab],
]);
cube(chest, [-9, 21, -4.8], [7, 4, 1], 'shoulder');
cube(chest, [2, 20, -4.7], [7, 5, 1], 'bruised');
cube(chest, [-8, 25, -1], [6, 4, 5], 'shoulder');
cube(chest, [3, 25, 0], [6, 5, 5], 'shoulder');
cube(chest, [4, 29, 1], [4, 2, 4], 'boneShadow');
cube(chest, [0, 21, 4.4], [3, 7, 2], 'bruised');

cube(head, [-3, 27, -6], [6, 4, 6], 'bruised', [
  [0, 1, socket], [1, 1, eye], [2, 1, socket], [3, 1, socket], [4, 1, eye], [5, 1, socket],
  [2, 2, socket], [3, 2, socket],
]);
cube(head, [-3, 30, -6.6], [6, 2, 6], 'bone');
cube(head, [-3.6, 27, -6.4], [1, 3, 4], 'boneShadow');
cube(head, [2.6, 28, -6.35], [1, 3, 3], 'bone');
cube(jaw, [-2, 25.5, -5.9], [4, 2, 4], 'mouth', [[0, 0, tooth], [2, 0, tooth], [3, 0, tooth]]);
cube(jaw, [-2.6, 25, -5.3], [5, 1, 4], 'boneShadow');

for (const [side, sign] of [['right', -1], ['left', 1]]) {
  const right = sign < 0;
  const shoulder = sign * 11;
  const elbow = sign * (right ? 13 : 12);
  const hip = sign * 3;
  const arm = bone(side + '_arm', [shoulder, 25, 0], 'chest');
  const forearm = bone(side + '_forearm', [elbow, 16, 0], arm.name);
  const thigh = bone(side + '_thigh', [hip, 11, 0], 'hips');
  const shin = bone(side + '_shin', [hip, 6, 0], thigh.name);

  cube(arm, [shoulder - 4, 16, -3.5], [8, 13, 7], 'shoulder', [[3, 5, scab], [4, 6, scar]]);
  cube(arm, [shoulder + sign * 2 - 2, 24, -4], [4, right ? 5 : 6, 7], right ? 'bruised' : 'boneShadow');
  cube(forearm, [elbow - 4, 7, -4], [8, 11, 8], 'skin', [[2, 5, scab], [3, 6, scar], [3, 7, scab]]);
  cube(forearm, [elbow + sign * 3 - 1.5, 8, -4.65], [3, 7, 3], right ? 'boneShadow' : 'bruised');
  cube(forearm, [elbow - 3.5, right ? 3 : 4, -4.6], [7, 5, 8], 'bruised');
  cube(forearm, [elbow - 3, right ? 3.8 : 4.8, -5.15], [6, 2, 1], 'boneShadow', [[2, 1, scab], [4, 1, socket]]);
  cube(thigh, [hip - 2.5, 5, -2.5], [5, 7, 5], 'cloth', [[right ? 3 : 0, 5, scar]]);
  cube(shin, [hip - 2.4, 2, -2.3], [5, 5, 5], right ? 'hem' : 'bruised');
  cube(shin, [hip - 2.65, 0, -4.1], [5, 3, 7], right ? 'shoe' : 'skin');
}

const rest = {
  chest: [-6], head: [5], right_arm: [2, 0, -7], left_arm: [3, 0, 8],
  right_forearm: [6], left_forearm: [9],
};
const leftStep = {
  ...rest, chest: [-9, 4, -3], head: [7, -3, 2],
  right_arm: [-13, 0, -9], left_arm: [13, 0, 10], right_forearm: [13], left_forearm: [8],
  left_thigh: [25], right_thigh: [-19], left_shin: [-13], right_shin: [-19],
};
const rightStep = {
  ...rest, chest: [-9, -4, 3], head: [7, 3, -2],
  right_arm: [15, 0, -8], left_arm: [-13, 0, 10], right_forearm: [8], left_forearm: [13],
  left_thigh: [-19], right_thigh: [25], left_shin: [-19], right_shin: [-13],
};
const roarWindup = {
  ...rest, root: [0, -0.75, 0], chest: [-15], head: [-3],
  right_arm: [4, 0, -24], left_arm: [6, 0, 22], right_forearm: [20], left_forearm: [22],
};
const roar = {
  ...rest, chest: [3], head: [20], jaw: [-43],
  right_arm: [-8, 0, -30], left_arm: [-5, 0, 29], right_forearm: [10], left_forearm: [14],
};
const windup = {
  ...rest, root: [0, -0.8, 0], hips: [0, 9], chest: [-10, 29, -5], head: [7, -25, 3],
  right_arm: [17, 0, -59], right_forearm: [35], left_arm: [22, 0, 17], left_forearm: [25],
  right_thigh: [9], left_thigh: [12], right_shin: [-18], left_shin: [-22],
};
const hit = {
  ...rest, root: [0, -0.7, 0], hips: [0, -10], chest: [-15, -37, 2], head: [10, 29], jaw: [-12],
  right_arm: [78, 12, -23], right_forearm: [12], left_arm: [-16, 0, 23], left_forearm: [19],
  right_thigh: [4], left_thigh: [16], right_shin: [-12], left_shin: [-22],
};
const followThrough = {
  ...rest, root: [0, -0.6, 0], chest: [-16, -47, 4], head: [11, 35],
  right_arm: [70, 32, 4], right_forearm: [28], left_arm: [-16, 0, 18],
  right_thigh: [5], left_thigh: [12], right_shin: [-13], left_shin: [-19],
};

const animations = {
  'animation.tank.idle': animation(2.4, [[0, rest], [1.2, { ...rest, chest: [-3], head: [3, 0, 2] }], [2.4, rest]], true),
  'animation.tank.walk': animation(1.4, [
    [0, leftStep],
    [0.35, { ...rest, root: [0, -0.6, 0], chest: [-12], left_thigh: [-2], right_thigh: [5], right_shin: [-36] }],
    [0.7, rightStep],
    [1.05, { ...rest, root: [0, -0.6, 0], chest: [-12], right_thigh: [-2], left_thigh: [5], left_shin: [-36] }],
    [1.4, leftStep],
  ], true),
  'animation.tank.roar': animation(1.2, [[0, rest], [0.22, roarWindup], [0.43, roar], [0.82, roar], [1.2, rest]]),
  'animation.tank.sweep': animation(1.2, [[0, rest], [0.35, windup], [0.5, hit], [0.69, followThrough], [1.2, rest]]),
};

save(animations, { visible_bounds_width: 5, visible_bounds_height: 4, visible_bounds_offset: [0, 1, 0] });
