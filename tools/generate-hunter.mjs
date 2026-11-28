import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { encodeRgbaPng } from './rgba-png.mjs';

const assets = new URL('../src/main/resources/assets/mod_starter/', import.meta.url);
const size = 128;
const pixels = Buffer.alloc(size * size * 4);
const palette = {
  cotton: [41, 43, 47], rim: [49, 50, 54], shadow: [26, 27, 30], skin: [106, 102, 98],
  pants: [58, 56, 55], wraps: [87, 79, 69], boot: [43, 40, 39], eye: [150, 151, 143],
};
const bones = [];
let u = 1, v = 1, row = 0, seed = 327;

function bone(name, pivot, parent) {
  const entry = { name, pivot, ...(parent ? { parent } : {}), cubes: [] };
  bones.push(entry);
  return entry;
}

function cube(owner, origin, dimensions, material, detail) {
  const [w, h, d] = dimensions;
  const span = 2 * (w + d);
  if (u + span >= size) { u = 1; v += row + 1; row = 0; }
  if (v + h + d >= size) throw new Error('Hunter texture atlas exceeds 128 pixels');
  owner.cubes.push({ origin, size: dimensions, uv: [u, v] });
  function pixel(x, y, rgb) {
    pixels.set([...rgb, 255], ((v + y) * size + u + x) * 4);
  }
  for (let y = 0; y < h + d; y++) for (let x = 0; x < span; x++) {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    const noise = ((seed >>> 28) - 8) * 0.73 - (y > h + d - 3 ? 3 : 0);
    pixel(x, y, palette[material].map(channel => Math.round(channel + noise)));
  }
  if (detail === 'face') {
    for (const x of [1, 2, w - 3, w - 2]) pixel(d + x, d + 2, palette.eye);
    for (const x of [2, 3, 4]) pixel(d + x, d + h - 2, [61, 49, 48]);
  }
  if (detail === 'wrap') {
    for (let y = 0; y < h; y += 2) for (let x = 0; x < w; x++) {
      pixel(d + x, d + y, [67, 61, 54]);
    }
  }
  if (detail === 'hand') {
    for (const x of [0, w - 1]) pixel(d + x, h + d - 1, [64, 44, 43]);
  }
  u += span + 1;
  row = Math.max(row, h + d);
}

bone('root', [0, 0, 0]);
const hips = bone('hips', [0, 16, 0], 'root');
const chest = bone('chest', [0, 16, 0], 'hips');
const head = bone('head', [0, 25, 0], 'chest');
cube(hips, [-4, 14, -2], [8, 3, 4], 'pants');
cube(chest, [-4, 16, -2], [8, 9, 5], 'cotton');
cube(chest, [-3, 16, -2.5], [6, 3, 1], 'rim');
for (const x of [-1.5, 0.5]) cube(chest, [x, 21, -2.4], [1, 3, 1], 'rim');
cube(head, [-3, 25, -2.5], [6, 6, 5], 'shadow', 'face');
cube(head, [-4, 30, -3.3], [8, 1, 7], 'rim');
cube(head, [-3, 31, -2.4], [6, 1, 6], 'cotton');
cube(head, [-4, 25, -3.25], [1, 5, 6], 'cotton');
cube(head, [3, 25, -3.25], [1, 5, 6], 'cotton');
cube(head, [-3, 25, 2.1], [6, 5, 2], 'cotton');

for (const [side, sign] of [['right', -1], ['left', 1]]) {
  const shoulder = sign * 4.8, hip = sign * 2.1;
  const arm = bone(side + '_arm', [shoulder, 23, 0], 'chest');
  const forearm = bone(side + '_forearm', [shoulder, 17, 0], side + '_arm');
  const thigh = bone(side + '_thigh', [hip, 16, 0], 'hips');
  const shin = bone(side + '_shin', [hip, 8, 0], side + '_thigh');
  cube(arm, [shoulder - 1.5, 17, -1.5], [3, 7, 3], 'cotton');
  cube(forearm, [shoulder - 1.5, 14, -1.45], [3, 3, 3], 'cotton');
  cube(forearm, [shoulder - 1, 9, -1], [2, 6, 2], 'skin', 'hand');
  cube(thigh, [hip - 1.6, 8, -1.55], [3, 8, 3], 'pants');
  cube(shin, [hip - 1.55, 2, -1.52], [3, 6, 3], 'wraps', 'wrap');
  cube(shin, [hip - 1.6, 0, -2.6], [3, 3, 4], 'boot');
}

const angles = (x, y = 0, z = 0) => [x, y, z];
const standing = {};
const crouch = {
  root: { position: [0, -6, 1] }, chest: angles(-52), head: angles(27),
  right_arm: angles(33, 0, -9), left_arm: angles(28, 0, 11),
  right_forearm: angles(31), left_forearm: angles(19),
  right_thigh: angles(65), left_thigh: angles(57), right_shin: angles(-112), left_shin: angles(-103),
};
const push = { chest: angles(-62), head: angles(24), right_arm: angles(-18), left_arm: angles(25),
  right_forearm: angles(-8), left_forearm: angles(12), right_thigh: angles(-18),
  left_thigh: angles(45), right_shin: angles(-10), left_shin: angles(-67) };
const airborne = { hips: angles(-54), chest: angles(-23), head: angles(15),
  right_arm: angles(155, 0, -8), left_arm: angles(148, 0, 8), right_forearm: angles(5),
  left_forearm: angles(14), right_thigh: angles(-11), left_thigh: angles(10),
  right_shin: angles(-12), left_shin: angles(-24) };
const impact = { ...crouch, root: { position: [0, -5.5, 0] }, chest: angles(-62),
  right_arm: angles(71, 0, -9), left_arm: angles(22, 0, 15),
  right_thigh: angles(68), left_thigh: angles(28), left_shin: angles(-50) };

function animation(length, poses, loop = false) {
  const animated = {};
  for (const name of new Set(poses.flatMap(([, pose]) => Object.keys(pose)))) {
    const channel = name === 'root' ? 'position' : 'rotation';
    const keys = Object.fromEntries(poses.map(([time, pose]) => {
      if (channel === 'position') {
        return [String(time), pose[name]?.position ?? [0, 0, 0]];
      }
      // Poses are authored in render space, with Y up and -Z forward.
      // GeckoLib 4 negates animation X/Y rotations when baking the JSON.
      const [x, y, z] = pose[name] ?? [0, 0, 0];
      return [String(time), [-x, -y, z]];
    }));
    animated[name] = { [channel]: keys };
  }
  return { loop, animation_length: length, bones: animated };
}
const runA = { chest: angles(-14), head: angles(7), right_thigh: angles(36), left_thigh: angles(-37),
  right_shin: angles(-23), left_shin: angles(-31), right_arm: angles(-38), left_arm: angles(38) };
const runB = { ...runA, right_thigh: angles(-37), left_thigh: angles(36), right_shin: angles(-31),
  left_shin: angles(-23), right_arm: angles(38), left_arm: angles(-38) };
const wallReachRight = {
  root: { position: [0, 0, 1] }, chest: angles(3, 0, -4), head: angles(13, 0, 2),
  right_arm: angles(151, 0, -4), right_forearm: angles(28), left_arm: angles(22, 0, 7), left_forearm: angles(150),
  right_thigh: angles(12, 0, -6), right_shin: angles(-29), left_thigh: angles(24, 0, 5), left_shin: angles(-36),
};
const wallReachLeft = {
  ...wallReachRight, chest: angles(3, 0, 4), head: angles(13, 0, -2),
  right_arm: angles(22, 0, -7), right_forearm: angles(150), left_arm: angles(151, 0, 4), left_forearm: angles(28),
  right_thigh: angles(24, 0, -5), right_shin: angles(-36), left_thigh: angles(12, 0, 6), left_shin: angles(-29),
};
const wallGrip = {
  root: { position: [0, 0, 1] }, chest: angles(2), head: angles(12),
  right_arm: angles(136, 0, -6), right_forearm: angles(51), left_arm: angles(136, 0, 6), left_forearm: angles(51),
  right_thigh: angles(21, 0, -6), right_shin: angles(-32), left_thigh: angles(21, 0, 6), left_shin: angles(-32),
};
const wallRecoil = {
  ...wallGrip, root: { position: [0, -2.25, 2.5] }, chest: angles(9), head: angles(3),
  right_arm: angles(104, 0, -8), right_forearm: angles(82), left_arm: angles(99, 0, 8), left_forearm: angles(86),
  right_thigh: angles(34, 0, -7), right_shin: angles(-48), left_thigh: angles(32, 0, 7), left_shin: angles(-47),
};
const animations = {
  'animation.hunter.idle': animation(2, [[0, standing], [1, { chest: angles(-3), head: angles(2, 0, 2) }], [2, standing]], true),
  'animation.hunter.run': animation(0.52, [[0, runA], [0.13, { chest: angles(-14) }], [0.26, runB],
    [0.39, { chest: angles(-14) }], [0.52, runA]], true),
  'animation.hunter.climb': animation(0.64, [[0, wallReachRight], [0.16, wallGrip], [0.32, wallReachLeft],
    [0.48, wallGrip], [0.64, wallReachRight]], true),
  'animation.hunter.wall_windup': animation(0.6, [[0, wallGrip], [0.23, wallRecoil], [0.49, wallRecoil],
    [0.6, wallGrip]], 'hold_on_last_frame'),
  'animation.hunter.windup': animation(0.6, [[0, standing], [0.18, crouch],
    [0.49, crouch], [0.6, push]], 'hold_on_last_frame'),
  'animation.hunter.flight': animation(0.38, [[0, airborne], [0.38, airborne]], 'hold_on_last_frame'),
  'animation.hunter.land': animation(0.3, [[0, impact], [0.08, impact], [0.19, { ...crouch, root: { position: [0, -2, 0] } }],
    [0.3, standing]], 'hold_on_last_frame'),
};

function write(path, contents) {
  const destination = new URL(path, assets);
  mkdirSync(fileURLToPath(new URL('.', destination)), { recursive: true });
  writeFileSync(destination, typeof contents === 'object' && !Buffer.isBuffer(contents)
    ? JSON.stringify(contents, null, 2) + '\n' : contents);
}
write('geo/entity/hunter.geo.json', { format_version: '1.12.0', 'minecraft:geometry': [{
  description: { identifier: 'geometry.hunter', texture_width: size, texture_height: size,
    visible_bounds_width: 4, visible_bounds_height: 4, visible_bounds_offset: [0, 1.25, 0] },
  bones,
}] });
write('animations/entity/hunter.animation.json', { format_version: '1.8.0', animations });

write('textures/entity/hunter.png', encodeRgbaPng(size, size, pixels));
