import { mkdirSync, writeFileSync } from 'node:fs';
import { encodeRgbaPng } from './rgba-png.mjs';

const assets = new URL('../src/main/resources/assets/mod_starter/', import.meta.url);

export function model(name, size, palette, seed) {
  const pixels = Buffer.alloc(size * size * 4);
  const bones = [];
  let u = 1;
  let v = 1;
  let rowHeight = 0;

  function bone(name, pivot, parent) {
    const entry = { name, pivot, ...(parent ? { parent } : {}), cubes: [] };
    bones.push(entry);
    return entry;
  }

  function cube(owner, origin, dimensions, material, details = []) {
    const [width, height, depth] = dimensions;
    const span = 2 * (width + depth);
    if (u + span >= size) {
      u = 1;
      v += rowHeight + 1;
      rowHeight = 0;
    }
    if (v + height + depth >= size) throw new Error(`${name} texture atlas is full`);
    owner.cubes.push({ origin, size: dimensions, uv: [u, v] });
    const pixel = (x, y, color) => pixels.set([...color, 255], ((v + y) * size + u + x) * 4);
    for (let y = 0; y < height + depth; y++) {
      for (let x = 0; x < span; x++) {
        seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
        const noise = ((seed >>> 28) - 8) * 0.7 - (y >= height + depth - 2 ? 4 : 0);
        pixel(x, y, palette[material].map(channel => Math.round(channel + noise)));
      }
    }
    for (const [x, y, color] of details) {
      if (x < 0 || x >= width || y < 0 || y >= height) throw new Error(`${name} texture detail falls outside its face`);
      pixel(depth + x, depth + y, color);
    }
    u += span + 1;
    rowHeight = Math.max(rowHeight, height + depth);
  }

  function save(animations, bounds) {
    write(`geo/entity/${name}.geo.json`, { format_version: '1.12.0', 'minecraft:geometry': [{
      description: { identifier: `geometry.${name}`, texture_width: size, texture_height: size, ...bounds },
      bones,
    }] });
    write(`animations/entity/${name}.animation.json`, { format_version: '1.8.0', animations });
    write(`textures/entity/${name}.png`, encodeRgbaPng(size, size, pixels));
  }

  return { bone, cube, save };
}

export function animation(length, frames, loop = 'hold_on_last_frame') {
  const animatedBones = {};
  for (const name of new Set(frames.flatMap(([, pose]) => Object.keys(pose)))) {
    const channel = name === 'root' ? 'position' : 'rotation';
    const keys = Object.fromEntries(frames.map(([time, pose]) => {
      const [x, y = 0, z = 0] = pose[name] ?? [0];
      // The model faces -Z. GeckoLib 4 negates the X and Y rotation channels when baking.
      return [String(time), channel === 'position' ? [x, y, z] : [-x, -y, z]];
    }));
    animatedBones[name] = { [channel]: keys };
  }
  return { loop, animation_length: length, bones: animatedBones };
}

function write(path, data) {
  const destination = new URL(path, assets);
  mkdirSync(new URL('.', destination), { recursive: true });
  writeFileSync(destination, Buffer.isBuffer(data) ? data : JSON.stringify(data, null, 2) + '\n');
}
