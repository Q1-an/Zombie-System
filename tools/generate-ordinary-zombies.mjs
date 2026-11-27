import { createHash } from 'node:crypto';
import { mkdirSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { deflateSync } from 'node:zlib';

const project = fileURLToPath(new URL('../', import.meta.url));
const textureDirectory = resolve(project, 'src/main/resources/assets/mod_starter/textures/entity/ordinary_zombie');
const previewDirectory = resolve(project, '../zombie-design-preview/ordinary-variants');
const agilePreviewDirectory = resolve(project, '../zombie-design-preview/agile-variants');
const vomiterPreviewDirectory = resolve(project, '../zombie-design-preview/vomiter');
const javaDirectory = resolve(project, 'src/main/java/com/example/modstarter/zombie');
mkdirSync(textureDirectory, { recursive: true });
mkdirSync(previewDirectory, { recursive: true });
mkdirSync(agilePreviewDirectory, { recursive: true });
mkdirSync(vomiterPreviewDirectory, { recursive: true });

const size = 128;
const bones = {
  head: [0, 0, 0],
  body: [0, 0, 0],
  right_arm: [-5, 2, 0], left_arm: [5, 2, 0],
  right_forearm: [-5, 6, 0], left_forearm: [5, 6, 0],
  right_leg: [-2.02, 12, 0], left_leg: [2.02, 12, 0],
};
const parents = { right_forearm: 'right_arm', left_forearm: 'left_arm' };
const shared = {
  skin: '#7e7e77', vein: '#555954', bruised: '#615254', eye: '#9ba4a9', shadow: '#313338',
  hair: '#303232', teeth: '#908773', bone: '#988c77', flesh: '#5c4140', blood: '#4b3132', clot: '#352629',
  fresh: '#6a4642', linen: '#8a8476', sole: '#2d3030', boot: '#44413d', bare: '#72736d',
};
const fabrics = new Set(['top', 'outer', 'seam', 'trousers', 'linen']);

const variants = [
  { id: 'worker', name: '露肋工装', palette: {
    skin: '#777c7a', top: '#77716b', outer: '#494b49', seam: '#343738', trousers: '#45484a', accent: '#837b66',
  } },
  { id: 'suit', name: '裂颌西装', palette: {
    skin: '#7d756e', top: '#aaa59d', outer: '#383a43', seam: '#2a2d35', trousers: '#3a3c45', accent: '#64504f',
  } },
  { id: 'swimmer', name: '泳池残客', palette: {
    skin: '#8a7d71', bare: '#746e65', top: '#858078', outer: '#795a4d', seam: '#554342',
    trousers: '#805e4e', accent: '#4b6269', linen: '#8d8277',
  } },
  { id: 'raincoat', name: '破帽雨衣', palette: {
    skin: '#777e7c', top: '#666b69', outer: '#77705e', seam: '#514e45', trousers: '#444e53', accent: '#8a8166',
  } },
  { id: 'track_runner', name: '田径选手', agile: true, scale: 1.07, palette: {
    skin: '#827970', top: '#4c6974', outer: '#31748a', seam: '#344652', trousers: '#365965', accent: '#a6bd86',
    boot: '#63817b', linen: '#b0b59a',
  } },
  { id: 'basketball', name: '篮球运动员', agile: true, scale: 1.07, palette: {
    skin: '#796b60', top: '#835951', outer: '#a34b44', seam: '#65393d', trousers: '#78464a', accent: '#c99a63',
    boot: '#905d4f', linen: '#b49373',
  } },
];

const vomiterVariant = {
  id: 'vomiter', name: '呕吐者', special: true, scale: 2.2,
  bones: {
    head: [0, 1.5, -1.2], jaw: [0, -0.5, -3.7], body: [0, 0, 0],
    right_arm: [-7, 3, 0], left_arm: [7, 3, 0], right_leg: [-3.4, 14, 0], left_leg: [3.4, 14, 0],
  },
  parents: { jaw: 'head' },
  palette: {
    skin: '#636f42', vein: '#41493a', bruised: '#575040', eye: '#9a9c6e', shadow: '#2f332d',
    flesh: '#624736', blood: '#543132', clot: '#362729', fresh: '#694337', boot: '#383c35',
    outer: '#494939', seam: '#383a30', trousers: '#474941', top: '#6a6250', accent: '#7c7857',
    pustule: '#9b9d59', pus: '#b0a864', sore: '#6d6143', mouth: '#363b27',
  },
};

function vomiterGeometry() {
  const boxes = [];
  const box = (part, name, x, y, z, width, height, depth, material, detail = '') =>
    boxes.push({ part, name, x, y, z, width, height, depth, material, detail });
  box('head', '厚重头颅', -4.46, -7.4, -4.85, 9, 6, 8, 'skin', 'vomiterFace');
  box('head', '肿起的右脸颊', 2.16, -4.42, -5.10, 3, 3, 5, 'skin', 'blisterSkin');
  box('head', '上口腔', -2.6, -2.39, -5.02, 5, 2, 4, 'mouth', 'vomiterMouth');
  box('jaw', '下颌', -3.15, 0.16, -2.7, 6, 2, 5, 'skin', 'vomiterMouth');
  box('body', '增厚的上身', -6.6, 0.05, -4.0, 13, 12, 9, 'skin', 'blisterSkin');
  box('body', '松垂的巨大腹部', -7.05, 5.35, -5.75, 15, 9, 11, 'skin', 'blisterSkin');
  box('body', '腹部下层褶皱', -5.58, 11.68, -4.89, 12, 4, 9, 'skin', 'gutFold');
  box('body', '左肩破衣', 2.93, 0.32, -4.43, 4, 5, 10, 'outer', 'tear');
  box('body', '残衣背片', -5.92, 0.88, 4.1, 12, 8, 2, 'outer', 'coat');
  box('body', '破裂腰线', -6.3, 13.09, -3.46, 13, 3, 8, 'trousers', 'tear');
  box('body', '右腹脓包', -6.44, 6.77, -6.38, 3, 3, 2, 'pustule', 'pustule');
  box('body', '右腹小脓包', -3.88, 5.85, -6.12, 2, 2, 2, 'pustule', 'pustule');
  box('body', '左腹脓包', 3.37, 9.18, -6.09, 3, 2, 2, 'pustule', 'pustule');
  box('body', '肩背脓包', -5.45, -0.49, 3.89, 4, 4, 3, 'pustule', 'pustule');
  box('body', '背部结节', 2.79, 4.79, 5.61, 3, 3, 2, 'pustule', 'pustule');

  for (const side of ['right', 'left']) {
    const right = side === 'right';
    const arm = side + '_arm', leg = side + '_leg';
    const label = right ? '右' : '左';
    box(arm, label + '上臂', right ? -3.65 : -1.35, -2.49, -2.75, 5, 7, 6, 'skin', 'blisterSkin');
    box(arm, label + '前臂', right ? -3.3 : -1.28, 3.9, -2.46, 4, 5, 5, 'skin', 'openArm');
    box(arm, label + '手', right ? -3.0 : -0.98, 8.37, -2.53, 4, 3, 5, 'skin', 'hand');
    box(arm, label + '肩部脓包簇', right ? -4.18 : 2.71, -1.55, -2.99, 2, 4, 3, 'pustule', 'pustule');
    box(leg, label + '破裤腿', -2.85, -0.15, -3.15, 6, 7, 6, 'trousers', 'trousers');
    box(leg, label + '厚重鞋靴', -2.77, 6.17, -3.89, 6, 3, 7, 'boot', 'boot');
    box(leg, label + '鞋底', -2.82, 9, -3.98, 6, 1, 7, 'sole');
  }
  return boxes;
}

function geometry(id) {
  const boxes = [];
  const box = (part, name, x, y, z, width, height, depth, material, detail = '') =>
    boxes.push({ part, name, x, y, z, width, height, depth, material, detail });
  const face = id === 'suit' ? 'tornJaw' : id === 'swimmer' ? 'swimmerFace' : 'face';
  const runner = id === 'track_runner';
  const basketball = id === 'basketball';
  const athlete = runner || basketball;

  if (id === 'suit') {
    box('head', '上半头骨', -4, -8, -4, 8, 6, 8, 'skin', face);
    box('head', '残缺下颌', -3.85, -2, -3.9, 6, 2, 7, 'flesh', 'jaw');
    box('head', '外露齿列', -1, -1.8, -4.22, 3, 1, 1, 'teeth', 'rib');
  } else {
    box('head', '头部', -4, -8, -4, 8, 8, 8, 'skin', face);
  }
  if (id === 'raincoat') {
    box('head', '头顶湿帽', -4.6, -8.45, -4.58, 9, 2, 9, 'outer', 'rain');
    box('head', '向前突出的帽檐', -4.62, -6.63, -5.37, 9, 1, 2, 'seam', 'rain');
    box('head', '湿帽后片', -4.5, -6.5, 3.8, 9, 6, 1, 'outer', 'rain');
    box('head', '右侧裂帽边', -4.5, -6.55, -3.55, 1, 5, 8, 'seam', 'rain');
  } else if (id === 'swimmer') {
    box('head', '泳镜带', -4.23, -5.8, -2.75, 9, 1, 7, 'seam', 'goggle');
    box('head', '破裂泳镜', -3.7, -5.55, -4.58, 3, 2, 1, 'accent', 'goggle');
    box('head', '空镜框', 0.9, -5.49, -4.5, 3, 1, 1, 'seam', 'goggle');
  } else {
    box('head', '乱短发', -3.85, -8.15, -3.81, 7, 1, 8, 'hair', 'hair');
    if (runner) {
      box('head', '磨破的田径发带', -4.45, -6.91, -4.43, 9, 1, 9, 'outer', 'headband');
    }
  }
  box('body', '前探颈部', -1.55, -0.6, -1.95, 3, 2, 3, 'skin', 'arm');

  switch (id) {
    case 'worker':
      box('body', '旧工作衫', -4, 0.4, -1.75, 8, 11, 4, 'top', 'workshirt');
      box('body', '残背心前片', -4.06, 0.9, -2.63, 4, 10, 1, 'outer', 'pocket');
      box('body', '背心后片', -4.02, 0.55, 1.95, 8, 11, 1, 'outer', 'pocket');
      box('body', '左胸衣物断边', 0.6, 0.7, -2.22, 3, 3, 1, 'outer', 'tear');
      box('body', '左胸肋伤', 0.42, 3.45, -2.38, 4, 6, 1, 'flesh', 'wound');
      box('body', '外露上肋', 0.96, 4.45, -2.97, 3, 1, 1, 'bone', 'rib');
      box('body', '外露下肋', 1.8, 6.05, -2.84, 2, 1, 1, 'bone', 'rib');
      box('body', '染血腰带', -4.05, 10.95, -2.11, 8, 1, 5, 'seam', 'belt');
      box('body', '偏重一侧的工装袋', -4.83, 8.75, -2.78, 3, 3, 2, 'outer', 'pocket');
      break;
    case 'suit':
      box('body', '浅衬衫', -3.95, 0.18, -1.58, 8, 12, 4, 'top', 'shirt');
      box('body', '左西装前襟', 1.03, 0.23, -2.24, 3, 11, 1, 'outer', 'lapel');
      box('body', '右西装前襟', -4.04, 0.25, -2.25, 3, 12, 1, 'outer', 'lapel');
      box('body', '西装后片', -4.05, 0.3, 1.9, 8, 12, 1, 'outer', 'coat');
      box('body', '撕长的西装下摆', -4.09, 10.13, 1.75, 4, 4, 1, 'outer', 'tear');
      box('body', '松垮领结', -0.49, 1.6, -2.74, 1, 2, 1, 'accent', 'tie');
      box('body', '断领带', -0.48, 3.48, -2.77, 2, 6, 1, 'accent', 'tie');
      break;
    case 'swimmer':
      box('body', '晒伤裸露上身', -4, 0.3, -1.91, 8, 10, 4, 'skin', 'swimmerBody');
      box('body', '右下腹裂伤', -3.5, 5.65, -2.35, 3, 4, 1, 'flesh', 'wound');
      box('body', '泳裤腰头', -4.1, 9.7, -2.1, 8, 2, 4, 'outer', 'swimBand');
      break;
    case 'raincoat':
      box('body', '雨衣躯干', -4.3, 0.1, -2.15, 9, 11, 5, 'outer', 'rainBody');
      box('body', '偏斜雨衣门襟', -0.73, 1.08, -2.59, 1, 10, 1, 'seam', 'zip');
      box('body', '右侧垂落衣摆', -4.22, 10.34, -1.95, 4, 3, 4, 'outer', 'tear');
      box('body', '雨衣支离后摆', -3.55, 9.9, 2.27, 7, 3, 1, 'outer', 'rain');
      box('body', '雨衣断口', 2.26, 6.03, -2.5, 2, 4, 1, 'flesh', 'wound');
      break;
    case 'track_runner':
      box('body', '无袖田径背心', -4.31, 0.45, -2.08, 9, 10, 5, 'outer', 'trackTop');
      box('body', '污损号码布', -2.37, 3.2, -2.20, 4, 3, 1, 'linen', 'raceBib');
      box('body', '侧腰裂伤', 1.85, 6.4, -2.18, 2, 3, 1, 'flesh', 'wound');
      box('body', '松紧腰头', -3.73, 10.17, -1.71, 8, 2, 4, 'trousers', 'swimBand');
      break;
    case 'basketball':
      box('body', '宽版篮球球衣', -4.88, 0.44, -2.26, 10, 12, 5, 'outer', 'basketTop');
      box('body', '撕裂的侧片', 2.14, 8.51, -2.36, 2, 4, 1, 'flesh', 'wound');
      break;
  }

  for (const side of ['right', 'left']) {
    const left = side === 'left';
    const arm = side + '_arm', forearm = side + '_forearm', leg = side + '_leg';
    const label = left ? '左' : '右';
    const x = left ? -1.14 : -1.8;
    const injured = id === 'swimmer' || runner ? !left : left;
    box(arm, label + '上臂', athlete ? x - (left ? 0.32 : 0.64) : x, athlete ? -2.03 : -1.9,
      athlete ? -1.91 : -1.67, athlete ? 4 : 3, 6, athlete ? 4 : 3, 'skin', injured ? 'openArm' : 'arm');
    if (id !== 'swimmer' && !athlete) {
      const shortSleeve = id === 'worker' && left;
      box(arm, label + '肩袖', x - 0.16, -2.03, -1.92, 3, shortSleeve ? 2 : 6, 4,
        id === 'worker' ? 'top' : 'outer', id === 'raincoat' ? 'rain' : 'tear');
    }
    if (id === 'suit' && !left || id === 'raincoat' && left) {
      box(forearm, label + '下袖', x + 0.08, 0, -1.66, 3, 5, 3, 'outer', id === 'raincoat' ? 'rain' : 'tear');
    } else {
      box(forearm, label + '前臂', x + 0.2, 0, -1.62, 2, 5, 3, 'skin', injured ? 'openArm' : 'arm');
      if (injured && id !== 'suit') {
        box(forearm, label + '暴露的筋骨', x + 0.47, 1, -1.9, 1, 3, 1, 'flesh', 'rib');
      }
    }
    box(forearm, label + '手', x + 0.17, 4.8, -1.85, 2, 3, 3, 'skin', 'hand');
    if (basketball && !left) {
      box(forearm, '球员护腕', x + 0.05, 3.22, -1.79, 3, 2, 4, 'linen', 'wrap');
    }

    if (athlete) {
      const hem = runner ? 3.8 : 6.15;
      box(leg, label + '运动裤腿', -1.94, -0.25, -2, 4, runner ? 4 : 6, 4, 'trousers',
        runner ? 'trackShorts' : 'basketShorts');
      box(leg, label + '小腿', -1.4, hem - 0.25, -1.53, 3, runner ? 6 : 3, 3,
        'skin', injured ? 'openArm' : 'arm');
      if (basketball || left) {
        box(leg, label + '运动袜', -1.45, runner ? 8.15 : 7.76, -1.63, 3, 2, 3, 'linen', 'sportSock');
      }
      box(leg, label + (runner ? '钉鞋' : '高帮球鞋'), -1.65, runner ? 10.05 : 9.16,
        runner ? -2.72 : -2.93, 4, runner ? 1 : 2, 5, 'boot', 'sportShoe');
      box(leg, label + '磨损的外底', -1.69, 11, runner ? -2.76 : -2.97, 4, 1, 5, 'sole', 'sportShoe');
      continue;
    }
    if (id === 'swimmer') {
      box(leg, label + '泳裤', -1.92, -0.5, -2.03, 4, 5, 4, 'trousers', 'swimShorts');
      box(leg, label + '裸露小腿', -1.45, 4.05, -1.55, 3, 6, 3, 'skin', injured ? 'openArm' : 'arm');
      box(leg, label + '赤脚', -1.42, 10, -2.93, 3, 2, 4, 'bare', 'toes');
      continue;
    }

    const wrapped = id === 'worker' && left;
    const tallBoot = id === 'raincoat';
    box(leg, label + '裤腿', -1.89, -0.15, -1.84, 4, tallBoot ? 8 : wrapped ? 8 : 10, 4,
      'trousers', id === 'suit' ? 'pleat' : 'trousers');
    if (wrapped) {
      box(leg, '单侧脚踝绷带', -1.65, 7.72, -1.66, 3, 3, 3, 'linen', 'wrap');
    }
    box(leg, label + '鞋身', -1.83, tallBoot ? 7.75 : 9.55, -2.9, 4, tallBoot ? 4 : 2, 5,
      id === 'suit' ? 'sole' : 'boot', 'boot');
    box(leg, label + '鞋底', -1.87, 11, -2.93, 4, 1, 5, 'sole');
  }
  return boxes;
}

function paintFace(atlas, rect, face, cube, palette, random) {
  const [u, v, w, h] = rect;
  function pixel(x, y, color, paint = 1) {
    if (x < 0 || x >= w || y < 0 || y >= h) return;
    const rgb = typeof color === 'string' ? palette[color] : color;
    if (!rgb) throw new Error('Unknown color: ' + color);
    const at = ((v + y) * size + u + x) * 4;
    for (let channel = 0; channel < 3; channel++) {
      atlas[at + channel] = Math.round(atlas[at + channel] * (1 - paint) + rgb[channel] * paint);
    }
    atlas[at + 3] = 255;
  }
  function row(x, y, length, color, paint = 1) {
    for (let i = x; i < x + length; i++) pixel(i, y, color, paint);
  }
  const foldSide = random() < 0.5 ? 0.2 : 0.79;
  const stainX = random() * Math.max(1, w - 1);
  const stainY = h * (0.37 + random() * 0.43);
  const cloth = fabrics.has(cube.material);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const across = Math.abs(x - (w - 1) * foldSide) / Math.max(1, w * 0.44);
    const mottling = Math.max(0, 1 - Math.hypot((x - stainX) / 2.3, (y - stainY) / 3.2));
    const edge = y === h - 1 ? 4 : 0;
    const noise = (random() - 0.5) * 9 + 5 * Math.max(0, 1 - across) - 10 * mottling - edge;
    pixel(x, y, palette[cube.material].map(c => Math.max(0, Math.min(255, c + noise))));
    if (cloth && mottling > 0.17) pixel(x, y, 'shadow', 0.25 * mottling);
  }

  const front = face === 'north';
  if (['face', 'tornJaw', 'swimmerFace'].includes(cube.detail)) {
    if (front) {
      if (cube.detail !== 'swimmerFace') {
        row(0, 0, w - 1, 'hair', 0.9);
        pixel(0, 1, 'hair', 0.8); pixel(4, 1, 'hair', 0.4);
      }
      row(0, 2, 3, 'shadow', 0.45); row(4, 2, 4, 'shadow', 0.46);
      row(0, 3, 3, 'shadow', 0.72); row(5, 3, 3, 'shadow', 0.78);
      row(0, 4, 3, 'vein', 0.71); row(5, 4, 3, 'bruised', 0.78);
      pixel(1, 3, 'eye', 0.82); pixel(2, 3, 'eye', 0.59);
      pixel(5, 3, 'eye', 0.72); pixel(6, 3, 'shadow', 0.72);
      pixel(3, 4, 'vein', 0.65); pixel(7, 4, 'blood', 0.72);
      row(2, 5, 2, 'shadow', 0.60); row(4, 5, 4, 'clot', 0.85);
      pixel(5, 5, 'teeth', 0.72);
      row(3, 6, 3, 'clot', 0.76); row(6, 6, 2, 'flesh', 0.8);
      pixel(5, 6, 'teeth', 0.51); pixel(6, 7, 'blood', 0.82); pixel(7, 7, 'clot', 0.68);
    } else if (face === 'south' && cube.detail !== 'swimmerFace') {
      for (let y = 0; y < 3; y++) row(0, y, w, 'hair');
      row(0, 3, 3, 'hair');
    } else if (face === 'west' || face === 'east') {
      row(1, 0, w - 2, 'hair');
      row(0, 3, w - 2, 'bruised', 0.25); pixel(3, 3, 'vein', 0.68); pixel(2, 4, 'vein', 0.45);
      if (face === 'east') { row(0, 5, 3, 'blood', 0.72); pixel(2, 6, 'fresh', 0.51); pixel(1, 7, 'clot', 0.72); }
    } else if (face === 'up' && cube.detail !== 'swimmerFace') {
      for (let y = 0; y < h; y++) row(0, y, w, 'hair');
    }
  }
  if (cube.detail === 'goggle' && front) {
    row(0, 0, w, 'shadow', 0.84); pixel(1, 1, 'accent', 0.67); pixel(2, 1, 'linen', 0.29);
  }
  if (cube.detail === 'jaw' && front) {
    row(0, 1, w, 'clot'); row(3, 0, 3, 'teeth');
  }
  if (['pocket', 'workshirt', 'shirt', 'lapel', 'coat', 'rainBody'].includes(cube.detail) && front) {
    const middle = Math.floor(w / 2);
    row(0, 0, w, 'seam');
    if (cube.detail === 'lapel') {
      pixel(cube.x < 0 ? w - 1 : 0, 1, 'top', 0.4); pixel(cube.x < 0 ? w - 2 : 1, 2, 'seam', 0.72);
      pixel(cube.x < 0 ? w - 1 : 0, 5, 'linen', 0.32);
    } else {
      for (let y = 2; y < h - 2; y++) pixel(middle, y, y % 4 === 0 ? 'accent' : 'seam', 0.55);
      row(0, 5, 2, 'seam', 0.65); pixel(1, 6, 'accent', 0.49);
    }
    pixel(w - 1, h - 4, 'blood', 0.46); pixel(w - 2, h - 2, 'flesh', 0.55);
  }
  if (['tear', 'rain', 'zip'].includes(cube.detail)) {
    row(0, h - 1, w, 'seam', 0.7);
    if (front) { pixel(0, h - 2, 'blood', 0.44); pixel(w - 1, h - 3, 'vein', 0.54); }
  }
  if (['wound', 'openArm', 'arm', 'swimmerBody'].includes(cube.detail) && (front || face === 'east' || face === 'west')) {
    const exposed = cube.detail === 'wound' || cube.detail === 'openArm';
    for (let y = 1; y < h; y++) {
      const x = Math.max(0, Math.round(w * 0.54) - 1 + Math.round((y / h - 0.5) * (w - 1)));
      if (exposed || y % 3 !== 1) pixel(x, y, exposed ? 'clot' : 'vein', exposed ? 0.88 : 0.58);
      if (exposed) {
        pixel(x + 1, y, 'flesh', 0.73);
        if (y % 3 === 0) pixel(x + 1, y, 'fresh', 0.48);
        pixel(x - 1, y, 'blood', 0.41);
      }
    }
    pixel(w - 1, 3, 'bruised');
    if (cube.detail === 'swimmerBody' && front) { row(1, 2, 2, 'bruised'); row(5, 2, 2, 'bruised'); pixel(3, 7, 'vein'); }
  }
  if (cube.detail === 'rib' && w > 1) pixel(w - 1, 0, 'flesh');
  if (cube.detail === 'hand') {
    row(0, h - 1, w, 'blood', 0.87); pixel(0, h - 2, 'flesh', 0.55); pixel(w - 1, h - 1, 'clot', 0.73);
  }
  if (['trousers', 'pleat'].includes(cube.detail) && front) {
    for (let y = 1; y < h - 1; y++) pixel(0, y, 'seam');
    pixel(2, 3, 'blood', 0.55); pixel(2, 4, 'clot', 0.52); pixel(3, 6, 'flesh', 0.45);
    if (cube.detail === 'trousers') { pixel(1, h - 3, 'linen', 0.33); pixel(2, h - 3, 'bruised', 0.50); }
  }
  if (['swimBand', 'swimShorts'].includes(cube.detail)) {
    if (cube.detail === 'swimBand') row(0, 0, w, 'seam');
    if (front) {
      for (let y = 1; y < h - 1; y++) pixel(w - 1, y, 'linen', 0.54);
      pixel(1, h - 2, 'clot', 0.68); pixel(2, h - 1, 'blood', 0.60);
    }
  }
  if (cube.detail === 'belt' || cube.detail === 'tie') pixel(Math.floor(w / 2), 0, 'accent');
  if (cube.detail === 'wrap') { row(0, 1, w, 'top'); pixel(w - 1, h - 1, 'blood'); }
  if (cube.detail === 'boot' && face === 'up') row(1, 1, 2, 'linen');
  if (cube.detail === 'toes' && front) { pixel(0, 0, 'bruised'); pixel(w - 1, 0, 'blood'); }
  if (cube.detail === 'headband') {
    pixel(Math.floor(w / 2), 0, 'accent', 0.67);
  }
  if (['trackTop', 'basketTop'].includes(cube.detail) && (front || face === 'south')) {
    row(0, 0, w, 'seam', 0.61);
    pixel(2, 0, 'linen', 0.6); pixel(w - 3, 0, 'linen', 0.6);
    row(3, 1, 2, 'linen', 0.61);
    if (cube.detail === 'trackTop') {
      for (let y = 2; y < h - 1; y++) pixel(1, y, 'accent', 0.69);
    } else {
      row(2, 4, 4, 'accent', 0.68);
      for (let y = 6; y <= 8; y++) pixel(4, y, 'linen', 0.67);
      pixel(3, 6, 'accent', 0.66);
    }
    pixel(w - 1, h - 2, 'blood', 0.7);
  }
  if (cube.detail === 'raceBib' && front) {
    for (let y = 0; y < h; y++) {
      pixel(1, y, 'seam', 0.66); pixel(2, y, 'seam', y === 0 || y === h - 1 ? 0.75 : 0.16);
    }
    pixel(3, h - 1, 'blood', 0.5);
  }
  if (['trackShorts', 'basketShorts'].includes(cube.detail) && (front || face === 'west' || face === 'east')) {
    const edge = cube.part === 'left_leg' ? w - 1 : 0;
    for (let y = 1; y < h - 1; y++) pixel(edge, y, 'accent', 0.75);
    if (cube.detail === 'basketShorts') row(0, h - 1, w, 'accent', 0.52);
    pixel(w - 2, h - 2, 'blood', 0.6);
  }
  if (cube.detail === 'sportSock') row(0, 0, w, 'seam', 0.58);
  if (cube.detail === 'sportShoe' && (face === 'up' || face === 'east' || face === 'west')) {
    row(1, Math.floor(h / 2), Math.max(1, w - 2), 'linen', 0.49);
  }
  if (cube.detail === 'blisterSkin' || cube.detail === 'gutFold') {
    for (let y = 1; y < h - 1; y++) {
      const fold = Math.floor(Math.sin(y * 1.13) * Math.min(2, w / 3) + w / 2);
      pixel(fold, y, 'vein', 0.37);
      if (y % 3 === 1) {
        row(fold - 1, y, 3, 'bruised', 0.43);
        pixel(fold + 1, y - 1, 'sore', 0.39);
      }
    }
    if (cube.detail === 'gutFold') row(0, h - 1, w, 'vein', 0.64);
  }
  if (cube.detail === 'pustule') {
    row(0, h - 1, w, 'sore', 0.75);
    pixel(Math.floor(w / 2), 0, 'pus', 0.8);
    pixel(w - 1, Math.floor(h / 2), 'sore', 0.51);
  }
  if (cube.detail === 'vomiterFace' && front) {
    row(0, 1, w, 'vein', 0.68);
    row(0, 2, 4, 'shadow', 0.73); row(5, 2, 3, 'shadow', 0.75);
    pixel(2, 2, 'eye', 0.82); pixel(6, 2, 'eye', 0.64);
    row(2, 4, 5, 'mouth', 0.83); row(1, 5, 7, 'mouth', 0.65);
    pixel(4, 3, 'sore', 0.75); pixel(7, 4, 'blood', 0.55);
  }
  if (cube.detail === 'vomiterMouth' && (front || face === 'up')) {
    row(0, 0, w, 'mouth', 0.75);
    pixel(1, 0, 'teeth', 0.73); pixel(w - 2, 0, 'pus', 0.71);
    if (h > 1) pixel(Math.floor(w / 2), 1, 'sore', 0.65);
  }
}

function buildVariant(variant, index) {
  const boxes = variant.special ? vomiterGeometry() : geometry(variant.id);
  const atlas = Buffer.alloc(size * size * 4);
  const palette = Object.fromEntries(Object.entries({ ...shared, ...variant.palette }).map(([key, hex]) =>
    [key, [1, 3, 5].map(offset => parseInt(hex.slice(offset, offset + 2), 16))]));
  let x = 1, y = 1, rowHeight = 0, seed = 23229 + index * 731;
  function random() {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return seed / 4294967296;
  }
  for (const cube of boxes) {
    const { width: w, height: h, depth: d } = cube;
    const width = 2 * (w + d), height = h + d;
    if (x + width >= size) { x = 1; y += rowHeight + 1; rowHeight = 0; }
    if (y + height >= size) throw new Error('Texture atlas is full for ' + variant.id);
    cube.u = x; cube.v = y;
    // Match Minecraft ModelPart.Cube's unfolded UV layout.
    cube.faces = {
      west: [x, y + d, d, h], north: [x + d, y + d, w, h],
      east: [x + d + w, y + d, d, h], south: [x + d * 2 + w, y + d, w, h],
      up: [x + d + w, y, w, d], down: [x + d, y, w, d],
    };
    for (const [face, rect] of Object.entries(cube.faces)) paintFace(atlas, rect, face, cube, palette, random);
    x += width + 1;
    rowHeight = Math.max(rowHeight, height);
  }
  const texture = png(size, size, atlas);
  writeFileSync(resolve(textureDirectory, (variant.special ? '../' : '') + variant.id + '.png'), texture);
  const modelDirectory = variant.special ? vomiterPreviewDirectory : variant.agile ? agilePreviewDirectory : previewDirectory;
  writeFileSync(resolve(modelDirectory, variant.id + '.bbmodel'),
    JSON.stringify(blockbench(variant, boxes, texture), null, 2) + '\n');
  return { ...variant, boxes, atlas };
}

const crcTable = Array.from({ length: 256 }, (_, value) => {
  for (let i = 0; i < 8; i++) value = value & 1 ? 0xedb88320 ^ (value >>> 1) : value >>> 1;
  return value >>> 0;
});

function png(width, height, rgba) {
  function chunk(type, payload) {
    const bytes = Buffer.alloc(12 + payload.length);
    bytes.writeUInt32BE(payload.length);
    bytes.write(type, 4);
    payload.copy(bytes, 8);
    let crc = -1;
    for (let i = 4; i < bytes.length - 4; i++) crc = crcTable[(crc ^ bytes[i]) & 255] ^ (crc >>> 8);
    bytes.writeUInt32BE((crc ^ -1) >>> 0, bytes.length - 4);
    return bytes;
  }
  const header = Buffer.alloc(13);
  header.writeUInt32BE(width);
  header.writeUInt32BE(height, 4);
  header[8] = 8;
  header[9] = 6;
  const stride = width * 4;
  const scan = Buffer.alloc(height * (stride + 1));
  for (let y = 0; y < height; y++) rgba.copy(scan, y * (stride + 1) + 1, y * stride, (y + 1) * stride);
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk('IHDR', header), chunk('IDAT', deflateSync(scan)), chunk('IEND', Buffer.alloc(0))]);
}

function uuid(seed) {
  const hex = createHash('sha256').update(seed).digest('hex');
  return [hex.slice(0, 8), hex.slice(8, 12), '4' + hex.slice(13, 16),
    '8' + hex.slice(17, 20), hex.slice(20, 32)].join('-');
}

const restingPose = {
  head: [0.15, 0.65, -1.7, 0.09], body: [0.13, 0, -0.8], right_arm: [-0.06, 0, -0.8, 0.09],
  left_arm: [-0.04, 0, -0.65, -0.13], right_forearm: [-0.11, 0, 0], left_forearm: [-0.23, 0, 0],
};

function agilePose(variant, phase) {
  const track = variant.id === 'track_runner';
  const running = phase !== undefined;
  const stride = running ? Math.cos(phase) : 0;
  const tilt = track ? (running ? 0.35 : 0.17) : (running ? 0.26 : 0.14);
  const drop = 11 * (Math.cos(0.13) - Math.cos(0.13 + tilt));
  const forward = 11 * (Math.sin(0.13) - Math.sin(0.13 + tilt));
  const legs = stride * (track ? 1.03 : 0.77);
  const arms = stride * (track ? 0.81 : 0.57);
  return {
    head: [0.15 - tilt * 0.45, 0.65 + drop, -1.7 + forward],
    body: [0.13 + tilt, drop, -0.8 + forward],
    right_arm: [running ? -arms + (track ? 0.08 : -0.16) : (track ? -0.24 : -0.38),
      drop, -0.8 + forward, track ? 0.10 : 0.31],
    left_arm: [running ? arms + (track ? 0.08 : -0.02) : (track ? -0.12 : -0.28),
      drop, -0.65 + forward, track ? -0.10 : -0.40],
    right_forearm: [track ? (running ? -1.12 : -0.70) : (running ? -0.80 : -0.55), 0, 0],
    left_forearm: [track ? (running ? -1.05 : -0.55) : (running ? -0.60 : -0.44), 0, 0],
    right_leg: [legs, 0, 0], left_leg: [-legs, 0, 0],
  };
}

function runningAnimation(variant, groups) {
  const length = variant.id === 'track_runner' ? 0.8 : 0.6;
  const frames = Array.from({ length: 9 }, (_, index) => agilePose(variant, index * Math.PI / 4));
  const animators = {};
  const degrees = 180 / Math.PI;
  for (const [name, group] of Object.entries(groups)) {
    const keyframes = frames.flatMap((frame, i) => {
      const [angle, dy, dz, roll = 0] = frame[name];
      const key = (channel, x, y, z) => ({
        uuid: uuid(variant.id + name + channel + i), channel, time: i * length / 8,
        interpolation: 'linear', data_points: [{ x: String(x), y: String(y), z: String(z) }],
      });
      const rotation = key('rotation', -angle * degrees, 0, -roll * degrees);
      return dy || dz ? [rotation, key('position', 0, -dy, dz)] : [rotation];
    });
    animators[group.uuid] = { name, type: 'bone', keyframes };
  }
  return { name: 'run', uuid: uuid(variant.id + 'run'), loop: 'loop', length, snapping: 40, animators };
}

function blockbench(variant, boxes, texture) {
  const editor = ([x, y, z]) => [x + 8, 24 - y, z + 8];
  const variantBones = variant.bones ?? bones;
  const variantParents = variant.parents ?? parents;
  const groups = Object.fromEntries(Object.entries(variantBones).map(([name, pivot]) =>
    [name, { name, uuid: uuid(variant.id + name), origin: editor(pivot), rotation: [0, 0, 0],
      export: true, visibility: true, children: [] }]));
  const root = { name: variant.special ? variant.name : '普通僵尸', uuid: uuid(variant.id + 'root'), origin: [8, 0, 8], rotation: [0, 0, 0],
    export: true, visibility: true, isOpen: true, children: [] };
  for (const [name, group] of Object.entries(groups)) (groups[variantParents[name]] ?? root).children.push(group);
  const elements = boxes.map((cube, index) => {
    const [x, y, z] = variantBones[cube.part];
    const id = uuid(variant.id + 'box' + index);
    groups[cube.part].children.push(id);
    const faces = Object.fromEntries(Object.entries(cube.faces).map(([face, [u, v, w, h]]) =>
      [face, { uv: [u, v, u + w, v + h], texture: 0 }]));
    return { name: cube.name, type: 'cube', uuid: id, from: editor([x + cube.x, y + cube.y + cube.height, z + cube.z]),
      to: editor([x + cube.x + cube.width, y + cube.y, z + cube.z + cube.depth]),
      origin: groups[cube.part].origin, box_uv: false, autouv: 0, faces };
  });
  return { meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name: variant.name,
    resolution: { width: size, height: size }, elements, outliner: [root],
    ...(variant.agile ? { animations: [runningAnimation(variant, groups)] } : {}),
    textures: [{ id: '0', name: variant.id + '.png', uuid: uuid(variant.id + 'texture'), mode: 'bitmap',
      width: size, height: size, uv_width: size, uv_height: size, saved: true,
      source: 'data:image/png;base64,' + texture.toString('base64') }] };
}

function writeJava(art) {
  const sections = art.map(({ id, boxes }, index) =>
    '            case ' + index + ' -> { // ' + id + '\n' + javaBoxes(boxes, '                ') + '\n            }').join('\n');
  writeFileSync(resolve(javaDirectory, 'OrdinaryZombieGeometry.java'),
    'package com.example.modstarter.zombie;\n\nimport java.util.Map;\n' +
    'import net.minecraft.client.model.geom.builders.CubeListBuilder;\n\n' +
    '// Generated by tools/generate-ordinary-zombies.mjs from the texture and model source.\n' +
    'final class OrdinaryZombieGeometry {\n    private OrdinaryZombieGeometry() {}\n\n' +
    '    static void addCubes(int appearance, Map<String, CubeListBuilder> parts) {\n        switch (appearance) {\n' +
    sections + '\n            default -> throw new IllegalArgumentException("Invalid zombie appearance: " + appearance);\n' +
    '        }\n    }\n}\n');
}

function javaBoxes(boxes, indent) {
  return boxes.map(cube => indent + 'parts.get("' + cube.part + '").texOffs(' + cube.u + ', ' + cube.v + ').addBox(' +
    [cube.x, cube.y, cube.z, cube.width, cube.height, cube.depth].map(value => value + 'F').join(', ') + ');').join('\n');
}

function writeVomiterJava(boxes) {
  writeFileSync(resolve(javaDirectory, 'VomiterGeometry.java'),
    'package com.example.modstarter.zombie;\n\nimport java.util.Map;\n' +
    'import net.minecraft.client.model.geom.builders.CubeListBuilder;\n\n' +
    '// Generated by tools/generate-ordinary-zombies.mjs from the texture and model source.\n' +
    'final class VomiterGeometry {\n    private VomiterGeometry() {}\n\n' +
    '    static void addCubes(Map<String, CubeListBuilder> parts) {\n' + javaBoxes(boxes, '        ') + '\n    }\n}\n');
}

function writeBileIcon() {
  const iconDirectory = resolve(textureDirectory, '../../mob_effect');
  mkdirSync(iconDirectory, { recursive: true });
  const pixels = Buffer.alloc(18 * 18 * 4);
  const rows = [[8, 8], [8, 9], [7, 9], [7, 10], [6, 10], [5, 11], [5, 12], [4, 12],
    [4, 13], [4, 13], [4, 13], [5, 12], [6, 11], [7, 10]];
  rows.forEach(([left, right], y) => {
    for (let x = left; x <= right; x++) {
      const color = x === left || x === right || y === rows.length - 1 ? [57, 75, 31] :
        x === left + 1 && y < 10 ? [176, 182, 86] : [122, 148, 50];
      pixels.set([...color, 255], ((y + 2) * 18 + x) * 4);
    }
  });
  writeFileSync(resolve(iconDirectory, 'bile_coated.png'), png(18, 18, pixels));
}

function vomiterPreviewPose(index) {
  const walking = index === 1;
  const windingUp = index === 2;
  const swing = walking ? 0.67 : 0;
  const sway = walking ? 0.28 : 0;
  const rightLeg = 0.84 * swing;
  const leftLeg = -rightLeg;
  const soleY = angle => 14 + 10 * Math.cos(angle) - (angle >= 0 ? -3.98 : 3.02) * Math.sin(angle);
  const correction = 24 - Math.max(soleY(rightLeg), soleY(leftLeg));
  return {
    head: [windingUp ? -0.34 : 0.03, correction, 0], jaw: [windingUp ? 0.68 : 0.08, 0, 0],
    body: [0, correction, 0, sway * 0.055],
    right_arm: [windingUp ? -0.26 : -0.14 - swing * 0.39, correction, 0, 0.2 + sway * 0.045],
    left_arm: [windingUp ? -0.38 : -0.12 + swing * 0.36, correction, 0, -0.22 + sway * 0.045],
    right_leg: [rightLeg, correction, 0], left_leg: [leftLeg, correction, 0],
  };
}

function renderPreview(art, destination, showRunning = true) {
  const panel = art.length > 4 ? 252 : 280, width = panel * art.length, height = 500;
  const pixels = Buffer.alloc(width * height * 4);
  const depth = new Float32Array(width * height).fill(-Infinity);
  function setPixel(x, y, color) {
    pixels.set([...color, 255], (y * width + x) * 4);
  }
  for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
    const local = x % panel;
    const matte = 23 + Math.max(0, 12 - Math.hypot((local - panel / 2) / 12, (y - 237) / 23));
    const shadow = Math.max(0, 1 - Math.hypot((local - panel / 2) / 90, (y - 436) / 16)) * 11;
    const border = local < 2 || local >= panel - 2 ? -5 : 0;
    const tone = matte - shadow + border;
    setPixel(x, y, [tone, tone + 4, tone + 3]);
  }

  const light = [-0.42, 0.65, -0.63];
  const cameras = art.map((_, index) => index % 2 === 0 ? -23 : 22).map(degrees => {
    const yaw = degrees * Math.PI / 180;
    const el = 0.14;
    return {
      right: [Math.cos(yaw), 0, Math.sin(yaw)],
      up: [-Math.sin(yaw) * Math.sin(el), Math.cos(el), Math.cos(yaw) * Math.sin(el)],
      forward: [Math.sin(yaw) * Math.cos(el), Math.sin(el), -Math.cos(yaw) * Math.cos(el)],
    };
  });
  const dot = (a, b) => a.reduce((sum, v, i) => sum + v * b[i], 0);
  function pose(vector, part, normal, angles, variantBones, variantParents) {
    for (let name = part; name; name = variantParents[name]) {
      const [angle, dy, dz, roll = 0] = angles[name] ?? [0, 0, 0];
      const [px, py, pz] = normal ? [0, 0, 0] : variantBones[name];
      const x = vector[0] - px, y = vector[1] - py, z = vector[2] - pz;
      const rotatedX = x * Math.cos(roll) - y * Math.sin(roll);
      const rotatedY = x * Math.sin(roll) + y * Math.cos(roll);
      vector = [px + rotatedX, py + rotatedY * Math.cos(angle) - z * Math.sin(angle) + (normal ? 0 : dy),
        pz + rotatedY * Math.sin(angle) + z * Math.cos(angle) + (normal ? 0 : dz)];
    }
    return [vector[0], (normal ? 0 : 24) - vector[1], vector[2]];
  }

  art.forEach((variant, index) => {
    const { boxes, atlas } = variant;
    const phase = showRunning ? (index % 2 === 0 ? 0.61 : 2.48) : undefined;
    const angles = variant.special ? vomiterPreviewPose(index) : variant.agile ? agilePose(variant, phase) : restingPose;
    const variantBones = variant.bones ?? bones;
    const variantParents = variant.parents ?? parents;
    const { right, up, forward } = cameras[index];
    const center = (index + 0.5) * panel;
    const scale = variant.scale ?? 1;
    const heightScale = variant.agile ? 2.2 * 16 / 32.15 : scale;
    const pixelsPerUnit = variant.special ? 5 : 12;
    const project = ([x, y, z]) => {
      const scaled = [x * scale, y * heightScale, z * scale];
      return [center + dot(scaled, right) * pixelsPerUnit, 435 - dot(scaled, up) * pixelsPerUnit, dot(scaled, forward)];
    };
    for (const cube of boxes) {
      const [px, py, pz] = variantBones[cube.part];
      const x = px + cube.x, y = py + cube.y, z = pz + cube.z;
      const rightX = x + cube.width, bottomY = y + cube.height, backZ = z + cube.depth;
      const frontTopLeft = [x, y, z], frontTopRight = [rightX, y, z];
      const frontBottomLeft = [x, bottomY, z], frontBottomRight = [rightX, bottomY, z];
      const backTopLeft = [x, y, backZ], backTopRight = [rightX, y, backZ];
      const backBottomLeft = [x, bottomY, backZ], backBottomRight = [rightX, bottomY, backZ];
      const sides = [
        ['north', [0, 0, -1], [frontTopLeft, frontTopRight, frontBottomRight, frontBottomLeft]],
        ['south', [0, 0, 1], [backTopRight, backTopLeft, backBottomLeft, backBottomRight]],
        ['west', [-1, 0, 0], [backTopLeft, frontTopLeft, frontBottomLeft, backBottomLeft]],
        ['east', [1, 0, 0], [frontTopRight, backTopRight, backBottomRight, frontBottomRight]],
        ['up', [0, -1, 0], [backTopLeft, backTopRight, frontTopRight, frontTopLeft]],
        ['down', [0, 1, 0], [frontBottomLeft, frontBottomRight, backBottomRight, backBottomLeft]],
      ];
      for (const [side, outward, corners] of sides) {
        const normal = pose(outward, cube.part, true, angles, variantBones, variantParents);
        if (dot(normal, forward) <= 0) continue;
        const points = corners.map(corner => project(pose(corner, cube.part, false, angles, variantBones, variantParents)));
        const [u, v, w, h] = cube.faces[side];
        const uv = [[u, v], [u + w, v], [u + w, v + h], [u, v + h]];
        const shade = 0.72 + 0.34 * Math.max(0, dot(normal, light));
        for (const triangle of [[0, 1, 2], [0, 2, 3]]) {
          const [a, b, c] = triangle.map(i => points[i]);
          const [ta, tb, tc] = triangle.map(i => uv[i]);
          const denominator = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1]);
          if (Math.abs(denominator) < 0.00001) continue;
          const xMin = Math.max(index * panel, Math.floor(Math.min(a[0], b[0], c[0])));
          const xMax = Math.min((index + 1) * panel - 1, Math.ceil(Math.max(a[0], b[0], c[0])));
          const yMin = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1])));
          const yMax = Math.min(height - 1, Math.ceil(Math.max(a[1], b[1], c[1])));
          for (let sy = yMin; sy <= yMax; sy++) for (let sx = xMin; sx <= xMax; sx++) {
            const dx = sx + 0.5 - c[0], dy = sy + 0.5 - c[1];
            const fa = ((b[1] - c[1]) * dx + (c[0] - b[0]) * dy) / denominator;
            const fb = ((c[1] - a[1]) * dx + (a[0] - c[0]) * dy) / denominator;
            const fc = 1 - fa - fb;
            if (Math.min(fa, fb, fc) < -0.00001) continue;
            const cameraDepth = a[2] * fa + b[2] * fb + c[2] * fc, at = sy * width + sx;
            if (cameraDepth <= depth[at]) continue;
            depth[at] = cameraDepth;
            const tx = Math.max(u, Math.min(u + w - 1, Math.floor(ta[0] * fa + tb[0] * fb + tc[0] * fc)));
            const ty = Math.max(v, Math.min(v + h - 1, Math.floor(ta[1] * fa + tb[1] * fb + tc[1] * fc)));
            const sample = (ty * size + tx) * 4;
            setPixel(sx, sy, [0, 1, 2].map(channel => Math.min(255, atlas[sample + channel] * shade)));
          }
        }
      }
    }
  });
  writeFileSync(destination, png(width, height, pixels));
}

const art = variants.map(buildVariant);
const vomiter = buildVariant(vomiterVariant, variants.length);
writeJava(art);
writeVomiterJava(vomiter.boxes);
writeBileIcon();
renderPreview(art.filter(variant => !variant.agile), resolve(previewDirectory, 'ordinary-zombie-variants.png'));
renderPreview(art.filter(variant => variant.agile), resolve(agilePreviewDirectory, 'agile-zombie-variants.png'));
renderPreview(art, resolve(previewDirectory, '../zombie-type-lineup.png'), false);
renderPreview([vomiter, vomiter, vomiter], resolve(vomiterPreviewDirectory, 'vomiter-preview.png'));
