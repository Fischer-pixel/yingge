import React from 'react';
import {AbsoluteFill, Img, interpolate, staticFile, useCurrentFrame, Easing} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt} from '../theme';
import {Grain, LogoMark, TextReveal} from '../components/ui';

export const DECK_DURATION = 177;

const CARD_W = 188;
const CARD_H = Math.round(CARD_W * (2400 / 1080)); // 382
const COLS = [764, 974, 1184];
const ROWS = [40, 480]; // 网格整体上移：底行卡片下缘 898（屏幕 ≈944），为 54px 字幕条让位
const PILE = {x: 1575, y: 320};
const PILE_CX = PILE.x + CARD_W / 2;
const PILE_CY = PILE.y + CARD_H / 2;

const SCREENS = [
  {file: 'textures/assets.png', label: '资产库'},
  {file: 'textures/tools.png', label: '工具箱'},
  {file: 'textures/skills.png', label: '技能'},
  {file: 'textures/canvaslist.png', label: '画布集合'},
  {file: 'textures/onboard.png', label: '新手引导'},
  {file: 'textures/fc-done.png', label: '合成成片'},
];
const CUES = [36, 49, 60, 69, 77, 84];
const FLIGHT = 9;
const SETTLE = 4;
const HOVER_H = 34;

const CARDS = SCREENS.map((s, k) => ({
  ...s,
  x: COLS[k % 3],
  y: ROWS[Math.floor(k / 3)],
  cue: CUES[k],
  px: PILE.x + (((k * 7) % 9) - 4) * 5,
  py: PILE.y + (((k * 5) % 7) - 3) * 4,
  protZ: ((k * 13) % 9) - 4,
  pz: (SCREENS.length - k) * 12,
}));

const DIVE_EASE = Easing.bezier(0.3, 0, 0.2, 1);
const SETTLE_EASE = Easing.bezier(0.3, 0, 0.25, 1.15);
const ANTICIPATE = {from: 26, to: 36, pileDown: 48, topPull: 30};

// —— 相机：单调三次 Hermite 样条（与 deck-deal-flyin demo 同一套数学） ——
type Cam = {cx: number; cy: number; zoom: number; rotX: number; rotY: number; rotZ: number; persp: number};
type Key = Cam & {frame: number};
const ANCHORS: Key[] = [
  {frame: 0, cx: PILE_CX - 34, cy: PILE_CY + 44, zoom: 1.62, rotX: 46, rotY: -30, rotZ: 9, persp: 1100},
  {frame: 28, cx: PILE_CX + 26, cy: PILE_CY + 18, zoom: 1.5, rotX: 38, rotY: 22, rotZ: -6, persp: 1100},
  {frame: 58, cx: 1068, cy: 469, zoom: 0.9, rotX: 12, rotY: 0, rotZ: 1, persp: 1600},
  // 追牌升起 → 俯看落位跑道 → 回正缓推（对应 demo 的 follow-rise → overhead → settle）
  {frame: 88, cx: 1068, cy: 469, zoom: 0.94, rotX: 21, rotY: -2, rotZ: -1, persp: 2100},
  {frame: 118, cx: 1068, cy: 469, zoom: 0.985, rotX: 3, rotY: -2, rotZ: -1, persp: 1900},
  {frame: 177, cx: 1068, cy: 469, zoom: 1.0, rotX: 2, rotY: -2, rotZ: -1, persp: 1900},
];
const PARAMS: (keyof Cam)[] = ['cx', 'cy', 'zoom', 'rotX', 'rotY', 'rotZ', 'persp'];
const hermite = (xs: number[], ys: number[]) => {
  const n = xs.length;
  const d = xs.slice(0, -1).map((x, i) => (ys[i + 1] - ys[i]) / (xs[i + 1] - x));
  const m = xs.map((_, i) => (i === 0 ? d[0] : i === n - 1 ? 0 : d[i - 1] * d[i] <= 0 ? 0 : (d[i - 1] + d[i]) / 2));
  for (let i = 0; i < n - 1; i++) {
    if (d[i] === 0) {
      m[i] = 0;
      m[i + 1] = 0;
      continue;
    }
    const a = m[i] / d[i];
    const b = m[i + 1] / d[i];
    const h = a * a + b * b;
    if (h > 9) {
      const k = 3 / Math.sqrt(h);
      m[i] = k * a * d[i];
      m[i + 1] = k * b * d[i];
    }
  }
  return (x: number) => {
    if (x <= xs[0]) return ys[0];
    if (x >= xs[n - 1]) return ys[n - 1];
    let i = 0;
    while (i < n - 2 && x > xs[i + 1]) i++;
    const h = xs[i + 1] - xs[i];
    const t = (x - xs[i]) / h;
    const t2 = t * t;
    const t3 = t2 * t;
    return (2 * t3 - 3 * t2 + 1) * ys[i] + (t3 - 2 * t2 + t) * h * m[i] + (-2 * t3 + 3 * t2) * ys[i + 1] + (t3 - t2) * h * m[i + 1];
  };
};
const CURVES = Object.fromEntries(PARAMS.map((p) => [p, hermite(ANCHORS.map((k) => k.frame), ANCHORS.map((k) => k[p]))])) as Record<keyof Cam, (x: number) => number>;
const camAt = (f: number): Cam => Object.fromEntries(PARAMS.map((p) => [p, CURVES[p](f)])) as Cam;

// —— 拉丝石墨桌面（带冷紫调，确定性 feTurbulence） ——
const BRUSH_TILE = (() => {
  const svg =
    `<svg xmlns='http://www.w3.org/2000/svg' width='640' height='640'>` +
    `<filter id='b' x='0' y='0' width='100%' height='100%' color-interpolation-filters='sRGB'>` +
    `<feTurbulence type='fractalNoise' baseFrequency='0.0018 0.62' numOctaves='3' seed='11' stitchTiles='stitch'/>` +
    `<feColorMatrix type='matrix' values='0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  0.4 0.4 0.4 0 -0.5'/>` +
    `</filter><rect width='100%' height='100%' filter='url(#b)'/></svg>`;
  return `url("data:image/svg+xml;utf8,${encodeURIComponent(svg)}")`;
})();
const T = 2500;
const GRID_CX = 1068;
const GRID_CY = 469;

/** S5 全能工具箱（deck-deal-flyin 适配）：牌堆环绕 → 预备 → 6 张真实界面卡加速发进网格 → 相机追牌俯瞰 → 标题 */
export const DeckScene: React.FC = () => {
  const f = useCurrentFrame();
  const cam = camAt(f);

  const lightUp = interpolate(f, [34, 64], [0, 1], {...clampOpt, easing: Easing.bezier(0.5, 0, 0.6, 1)});
  const antT = interpolate(f, [ANTICIPATE.from, ANTICIPATE.to], [0, 1], {...clampOpt, easing: Easing.out(Easing.quad)});

  const landedCount = CARDS.filter((c) => f >= c.cue + FLIGHT + SETTLE).length;
  const statIn = interpolate(f, [94, 108], [0, 1], {...clampOpt, easing: EASE.out});

  const tableBg = [
    `radial-gradient(${1000 + 1300 * lightUp}px ${760 + 1500 * lightUp}px at ${T + PILE_CX - 500 * lightUp}px ${T + PILE_CY + 800 * lightUp}px, rgba(190,196,230,${(0.2 - 0.08 * lightUp).toFixed(3)}), rgba(170,176,214,0.05) 45%, transparent 70%)`,
    `linear-gradient(104deg, transparent ${T + PILE_CX - 1500}px, rgba(180,190,230,0.06) ${T + PILE_CX - 500}px, rgba(204,214,252,0.10) ${T + PILE_CX}px, rgba(180,190,230,0.04) ${T + PILE_CX + 600}px, transparent ${T + PILE_CX + 1700}px)`,
    `${BRUSH_TILE} 0 0 / 640px 640px repeat`,
    'linear-gradient(115deg, #101018 0%, #161624 30%, #0c0c14 56%, #13131f 80%, #090911 100%)',
  ].join(', ');

  const persp = cam.persp * cam.zoom;

  return (
    <AbsoluteFill style={{fontFamily: SANS, overflow: 'hidden', background: '#08080F'}}>
      {/* 3D 相机世界 */}
      <div style={{position: 'absolute', inset: 0, perspective: `${persp.toFixed(2)}px`, perspectiveOrigin: '960px 540px'}}>
        <div
          style={
            {
              position: 'absolute',
              width: 1920,
              height: 1080,
              zoom: cam.zoom,
              transform: `translate(${(960 / cam.zoom - cam.cx).toFixed(3)}px, ${(540 / cam.zoom - cam.cy).toFixed(3)}px) rotateY(${cam.rotY.toFixed(3)}deg) rotateX(${cam.rotX.toFixed(3)}deg) rotateZ(${cam.rotZ.toFixed(3)}deg)`,
              transformOrigin: `${cam.cx.toFixed(2)}px ${cam.cy.toFixed(2)}px`,
              transformStyle: 'preserve-3d',
            } as React.CSSProperties
          }
        >
          {/* 拉丝暗桌 */}
          <div
            style={{
              position: 'absolute',
              left: -T,
              top: -T,
              width: 1920 + 2 * T,
              height: 1080 + 2 * T,
              background: tableBg,
              WebkitMaskImage: `radial-gradient(ellipse 2600px 2600px at ${T + GRID_CX}px ${T + GRID_CY}px, #000 38%, transparent 100%)`,
              maskImage: `radial-gradient(ellipse 2600px 2600px at ${T + GRID_CX}px ${T + GRID_CY}px, #000 38%, transparent 100%)`,
            }}
          />

          {/* 6 张真实界面卡 */}
          {CARDS.map((c, i) => {
            const diveT = interpolate(f, [c.cue, c.cue + FLIGHT], [0, 1], {...clampOpt, easing: DIVE_EASE});
            const settleT = interpolate(f, [c.cue + FLIGHT, c.cue + FLIGHT + SETTLE], [0, 1], {...clampOpt, easing: SETTLE_EASE});
            const dx = (c.px - c.x) * (1 - diveT);
            const dy = (c.py - c.y) * (1 - diveT);
            const rotFlight = c.protZ * (1 - diveT);
            const arc = Math.sin(diveT * Math.PI) * 78;
            const zDive = interpolate(diveT, [0, 1], [c.pz, HOVER_H]) + arc;
            const z = f < c.cue ? c.pz : zDive * (1 - settleT);
            const dealScale = 1 + Math.sin(diveT * Math.PI) * 0.06;
            const press = interpolate(f, [c.cue + FLIGHT + 2, c.cue + FLIGHT + 3, c.cue + FLIGHT + SETTLE], [1, 0.996, 1], clampOpt);
            const scale = dealScale * press;
            const isLanded = f >= c.cue + FLIGHT + SETTLE;
            const inPile = f < c.cue;
            const antDy = inPile ? ANTICIPATE.pileDown * antT * (f < ANTICIPATE.to + 2 ? 1 : 0) : 0;
            const antPull = i === 0 && inPile ? ANTICIPATE.topPull * antT : 0;
            const transform = isLanded
              ? 'translate3d(0px, 0px, 0px)'
              : inPile
                ? `translate3d(${c.px - c.x - antPull}px, ${c.py - c.y + antDy}px, ${c.pz}px) rotateZ(${c.protZ}deg)`
                : `translate3d(${dx}px, ${dy}px, ${z}px) rotateZ(${rotFlight}deg) scale(${scale})`;
            const shadowLag = interpolate(f, [c.cue + FLIGHT, c.cue + FLIGHT + 7], [0, 1], {...clampOpt, easing: EASE.out});
            const shadow = isLanded
              ? `0 ${(3 + 16 * (1 - shadowLag)).toFixed(1)}px ${(8 + 34 * (1 - shadowLag)).toFixed(1)}px rgba(0,0,0,${(0.22 + 0.16 * (1 - shadowLag)).toFixed(3)})`
              : inPile
                ? i === 0
                  ? '0 1px 3px rgba(0,0,0,.45), 0 28px 64px rgba(0,0,0,0.78)'
                  : '0 1px 2px rgba(0,0,0,.4)'
                : `0 ${(36 - 24 * settleT).toFixed(1)}px ${(70 - 50 * settleT).toFixed(1)}px rgba(0,0,0,${(0.48 - 0.25 * settleT).toFixed(3)})`;
            const showGhost = diveT > 0.02 && diveT < 0.98;
            const gx = (c.px - c.x) * 0.06;
            const gy = (c.py - c.y) * 0.06;
            return (
              <div key={c.file} style={{transformStyle: 'preserve-3d'}}>
                {showGhost ? (
                  <div
                    style={{
                      position: 'absolute',
                      left: c.x,
                      top: c.y,
                      width: CARD_W,
                      height: CARD_H,
                      transform: `translate3d(${dx + gx}px, ${dy + gy}px, ${z}px) rotateZ(${rotFlight}deg) scale(${scale})`,
                      opacity: 0.28 * (1 - diveT),
                      filter: 'blur(7px)',
                      borderRadius: 20,
                      overflow: 'hidden',
                    }}
                  >
                    <Img src={staticFile(c.file)} style={{position: 'absolute', inset: 0, width: '100%', height: '100%'}} />
                  </div>
                ) : null}
                <div
                  style={{
                    position: 'absolute',
                    left: c.x,
                    top: c.y,
                    width: CARD_W,
                    height: CARD_H,
                    transform,
                    boxShadow: shadow,
                    borderRadius: 20,
                    overflow: 'hidden',
                    background: '#0b0b12',
                  }}
                >
                  <Img src={staticFile(c.file)} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', display: 'block'}} />
                  {/* 底部标签条（世界坐标内，随卡飞行） */}
                  <div
                    style={{
                      position: 'absolute',
                      left: 0,
                      right: 0,
                      bottom: 0,
                      padding: '36px 12px 12px',
                      background: 'linear-gradient(0deg, rgba(4,4,10,0.94) 0%, rgba(4,4,10,0.72) 45%, rgba(4,4,10,0) 100%)',
                      display: 'flex',
                      alignItems: 'center',
                      gap: 8,
                    }}
                  >
                    <span style={{width: 10, height: 10, borderRadius: '50%', background: GRAD, boxShadow: '0 0 8px rgba(34,211,238,0.8)', flex: '0 0 auto'}} />
                    <span style={{fontFamily: SANS, fontSize: 32, fontWeight: 700, color: '#F4F4F8', letterSpacing: '0.01em', lineHeight: 1.1, whiteSpace: 'nowrap'}}>{c.label}</span>
                  </div>
                  {/* 卡面高光边 */}
                  <div style={{position: 'absolute', inset: 0, borderRadius: 20, border: '1px solid rgba(255,255,255,0.14)', pointerEvents: 'none'}} />
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* 左侧品牌环境光 + 暗角 */}
      <AbsoluteFill style={{pointerEvents: 'none', background: `radial-gradient(720px 520px at 22% 74%, rgba(139,92,246,0.18), transparent 70%)`}} />
      <AbsoluteFill style={{pointerEvents: 'none', background: 'radial-gradient(ellipse 78% 78% at 56% 48%, transparent 46%, rgba(3,3,8,0.62) 100%)'}} />

      {/* 左下标题 + 计数行 */}
      <div style={{position: 'absolute', left: 92, top: 508, display: 'flex', alignItems: 'center', gap: 14, opacity: statIn, transform: `translateY(${(1 - statIn) * 10}px)`}}>
        <LogoMark size={32} />
        <span style={{fontFamily: MONO, fontSize: 34, fontWeight: 700, color: C.text, fontVariantNumeric: 'tabular-nums', minWidth: '2.2ch'}}>{String(landedCount).padStart(2, '0')}</span>
        <span style={{fontFamily: MONO, fontSize: 26, letterSpacing: '0.1em', color: '#A6A6BD'}}>REAL SCREENS · 真实界面实录</span>
      </div>
      <div style={{position: 'absolute', left: 86, top: 564, color: C.text}}>
        <div style={{fontSize: 104, fontWeight: 800, lineHeight: 1.12, letterSpacing: '-0.02em'}}>
          <TextReveal text="工具箱，" start={98} each={10} dur={16} />
        </div>
        <div style={{fontSize: 104, fontWeight: 300, lineHeight: 1.12, letterSpacing: '-0.02em', color: '#B9B9CC', marginTop: 2}}>
          <TextReveal text="都在手机里。" start={106} each={7} dur={16} />
        </div>
      </div>

      <Grain opacity={0.055} />
    </AbsoluteFill>
  );
};
