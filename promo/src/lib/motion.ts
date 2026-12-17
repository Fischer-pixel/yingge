import {mulberry32} from './rand';

export const velocityAt = (
  posAt: (f: number) => {x: number; y: number},
  frame: number,
  dt = 0.5,
) => {
  const before = posAt(frame - dt);
  const after = posAt(frame + dt);
  const vx = (after.x - before.x) / (2 * dt);
  const vy = (after.y - before.y) / (2 * dt);
  return {vx, vy, speed: Math.hypot(vx, vy)};
};

export const dustParticles = (count: number, seed: number) => {
  const rnd = mulberry32(seed);
  return Array.from({length: count}, () => ({
    x: rnd(),
    y: rnd(),
    size: 1.6 + rnd() * 3.2,
    rise: 0.25 + rnd() * 0.55,
    sway: 8 + rnd() * 18,
    freq: 0.018 + rnd() * 0.02,
    phase: rnd() * Math.PI * 2,
    opacity: 0.25 + rnd() * 0.45,
    hue: rnd(),
  }));
};
