import {Easing} from 'remotion';

export const C = {
  ink: '#07070C',
  inkElevated: '#101018',
  surface1: '#14141D',
  surface2: '#1C1C28',
  surface3: '#262635',
  stroke: '#2B2B3A',
  text: '#F4F4F8',
  text2: '#9B9BAE',
  text3: '#6B6B7E',
  violet: '#8B5CF6',
  violetDeep: '#6D3BEF',
  cyan: '#22D3EE',
  pink: '#FF4D8D',
  amber: '#FBBF24',
  green: '#34D399',
} as const;

export const GRAD = `linear-gradient(90deg, ${C.violet}, ${C.cyan})`;
export const GRAD_TRI = `linear-gradient(90deg, ${C.violet} 0%, ${C.cyan} 55%, ${C.pink} 100%)`;

export const SANS = '"Inter", "Segoe UI", "Microsoft YaHei", "PingFang SC", "Noto Sans SC", sans-serif';
export const MONO = '"JetBrains Mono", "Cascadia Code", Consolas, "Microsoft YaHei", ui-monospace, monospace';

export const clampOpt = {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'} as const;

export const EASE = {
  out: Easing.bezier(0.16, 1, 0.3, 1),
  pop: Easing.bezier(0.2, 1.25, 0.3, 1),
  swift: Easing.bezier(0.3, 0, 0.2, 1),
  smooth: Easing.bezier(0.45, 0, 0.25, 1),
  linear: Easing.linear,
  exit: Easing.bezier(0.5, 0, 0.75, 0),
  letter: Easing.bezier(0.2, 0.75, 0.25, 1),
} as const;

export const gradText = (grad: string = GRAD) =>
  ({
    backgroundImage: grad,
    WebkitBackgroundClip: 'text',
    backgroundClip: 'text',
    color: 'transparent',
  }) as const;
