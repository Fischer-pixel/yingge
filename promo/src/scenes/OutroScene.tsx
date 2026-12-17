import React from 'react';
import {AbsoluteFill, Img, interpolate, staticFile, useCurrentFrame, Easing} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt} from '../theme';
import {Dust, Grain, LogoBadge} from '../components/ui';
import {Phone} from '../components/Phone';

export const OUTRO_DURATION = 150;

const clamp = clampOpt;
const FLY_EASE = Easing.bezier(0.34, 1.4, 0.44, 1);
const CRANE_EASE = Easing.bezier(0.3, 0, 0.2, 1);

type FlyEl = {
  key: string;
  kind: 'phone' | 'cover';
  src: string;
  w: number;
  h: number;
  cx: number;
  cy: number;
  rot: number;
  dx: number;
  dy: number;
  radius: number;
  cue: number;
};

// render order = cue order（后到者叠上）
const ELS: FlyEl[] = [
  {key: 'home', kind: 'phone', src: 'textures/home.png', w: 150, h: 333, cx: 250, cy: 250, rot: -6, dx: -560, dy: 0, radius: 20, cue: 4},
  {key: 'canvas', kind: 'phone', src: 'textures/canvas.png', w: 126, h: 280, cx: 452, cy: 826, rot: 4, dx: -420, dy: 260, radius: 18, cue: 7},
  {key: 'agent', kind: 'phone', src: 'textures/agent.png', w: 150, h: 333, cx: 1670, cy: 250, rot: 5, dx: 560, dy: 0, radius: 20, cue: 10},
  {key: 'assets', kind: 'phone', src: 'textures/assets.png', w: 126, h: 280, cx: 1476, cy: 826, rot: -4, dx: 420, dy: 260, radius: 18, cue: 13},
  {key: 'coverRain', kind: 'cover', src: 'textures/cover-rain.jpg', w: 196, h: 248, cx: 140, cy: 548, rot: 6, dx: -420, dy: 60, radius: 22, cue: 16},
  {key: 'coverAlley', kind: 'cover', src: 'textures/cover-alley.jpg', w: 196, h: 248, cx: 1784, cy: 548, rot: -6, dx: 420, dy: 60, radius: 22, cue: 19},
  {key: 'fc', kind: 'phone', src: 'textures/fc-done.png', w: 86, h: 191, cx: 736, cy: 152, rot: 3, dx: 0, dy: -260, radius: 13, cue: 22},
  {key: 'skills', kind: 'phone', src: 'textures/skills.png', w: 86, h: 191, cx: 1184, cy: 152, rot: -3, dx: 0, dy: -260, radius: 13, cue: 25},
  {key: 'coverBamboo', kind: 'cover', src: 'textures/cover-bamboo.jpg', w: 132, h: 160, cx: 960, cy: 944, rot: 2, dx: 0, dy: 300, radius: 18, cue: 28},
];

// 20 颗品牌色浮尘 + 6 颗前景失焦光斑（全部 index 派生，确定性）
const DUST = Array.from({length: 20}, (_, i) => ({
  x: (i * 439 + 137) % 1920,
  y0: (i * 613 + 271) % 1080,
  rise: 0.28 + (i % 5) * 0.1,
  swayAmp: 9 + (i % 4) * 5,
  swayFreq: 0.022 + (i % 3) * 0.008,
  phase: (i * 0.83) % (Math.PI * 2),
  size: 2.4 + (i % 3) * 0.9,
  opacity: 0.32 + ((i * 7) % 5) * 0.09,
  color: i % 5 === 0 ? '#ffffff' : i % 5 === 1 || i % 5 === 2 ? '#a5f3fc' : '#c4b5fd',
}));
const BOKEH = Array.from({length: 6}, (_, i) => ({
  x: (i * 701 + 260) % 1920,
  y0: (i * 389 + 640) % 1080,
  rise: 0.5 + (i % 3) * 0.18,
  size: 14 + (i % 3) * 7,
  opacity: 0.1 + (i % 2) * 0.06,
  color: i % 2 === 0 ? '#a5f3fc' : '#c4b5fd',
}));

const BG_SHOTS: {src: string; h: number; x: number; y: number; rot: number}[] = [
  {src: 'textures/home.png', h: 560, x: 60, y: 240, rot: -7},
  {src: 'textures/canvas.png', h: 560, x: 400, y: 420, rot: 4},
  {src: 'textures/assets.png', h: 560, x: 760, y: 300, rot: -3},
  {src: 'textures/agent.png', h: 560, x: 1130, y: 380, rot: 5},
  {src: 'textures/skills.png', h: 560, x: 1480, y: 260, rot: -5},
];

/** S9 收尾合影（outro-group-photo-launch 适配）：全片界面元素四方飞来围住字标 + 舞台光 + 浮尘 + 发布会三件套 */
export const OutroScene: React.FC = () => {
  const f = useCurrentFrame();
  const duration = OUTRO_DURATION;

  const blurIn = interpolate(f, [0, 24], [8, 16], clamp);
  const rule = interpolate(f, [58, 70], [0, 1], {...clamp, easing: Easing.bezier(0.3, 0, 0.2, 1)});
  const tag = interpolate(f, [68, 80], [0, 1], {...clamp, easing: EASE.out});
  const tag2 = interpolate(f, [78, 90], [0, 1], {...clamp, easing: EASE.out});
  const fadeOut = 1 - interpolate(f, [duration - 10, duration], [0, 1], {...clamp, easing: EASE.exit});
  const recede = interpolate(f, [42, 50], [0, 1], clamp);

  const craneT = interpolate(f, [0, 40], [0, 1], {...clamp, easing: CRANE_EASE});
  const pushT = interpolate(f, [36, duration - 12], [0, 1], {...clamp, easing: EASE.smooth});
  const camScale = 1.06 - 0.06 * craneT + 0.035 * pushT;
  const camTilt = 4 * (1 - craneT);

  const sweepX = interpolate(f, [2, 14], [-700, 2020], {...clamp, easing: Easing.bezier(0.4, 0, 0.6, 1)});
  const sweepOpacity = interpolate(f, [2, 5, 11, 14], [0, 0.12, 0.12, 0], clamp);

  const stageLight = interpolate(f, [42, 50, 58], [0, 0.72, 0.46], clamp);
  const vignette = interpolate(f, [42, 54], [0, 1], clamp);

  const ruleExt = interpolate(f, [58, 66], [0, 1], {...clamp, easing: Easing.bezier(0.3, 0, 0.2, 1)});
  const ruleExtFade = interpolate(f, [66, 72], [1, 0], clamp);
  const wordSpacing = interpolate(f, [62, 66], [-0.01, 0.005], {...clamp, easing: Easing.bezier(0.3, 0, 0.2, 1)});

  const logoIn = interpolate(f, [38, 46], [0, 1], {...clamp, easing: Easing.bezier(0.2, 0.75, 0.3, 1)});
  const LETTERS = '影格'.split('');

  return (
    <AbsoluteFill style={{background: '#05050A'}}>
      <AbsoluteFill style={{opacity: fadeOut}}>
        {/* 合影层（慢 crane 相机） */}
        <AbsoluteFill style={{transform: `perspective(1400px) rotateX(${camTilt}deg) scale(${camScale})`, transformOrigin: '50% 45%'}}>
          {/* 虚焦背景：真实界面群 */}
          <AbsoluteFill style={{filter: `blur(${blurIn}px) brightness(0.5) saturate(0.9)`, opacity: 0.6}}>
            {BG_SHOTS.map((s, i) => (
              <div
                key={i}
                style={{
                  position: 'absolute',
                  left: s.x,
                  top: s.y,
                  width: Math.round(s.h * 0.45),
                  height: s.h,
                  transform: `rotate(${s.rot}deg) scale(1.25)`,
                  borderRadius: 40,
                  overflow: 'hidden',
                  boxShadow: '0 30px 90px rgba(0,0,0,0.7)',
                }}
              >
                <Img src={staticFile(s.src)} style={{width: '100%', height: '100%', objectFit: 'cover'}} />
              </div>
            ))}
          </AbsoluteFill>
          <AbsoluteFill style={{background: 'radial-gradient(1200px 800px at 50% 46%, rgba(8,8,14,0.80), rgba(8,8,14,0.54) 58%, rgba(8,8,14,0.36))', pointerEvents: 'none'}} />

          {/* 合影元素：四方飞入，落定后轻微后退 */}
          <AbsoluteFill style={{pointerEvents: 'none'}}>
            {ELS.map((el) => {
              if (f < el.cue) return null;
              const t = interpolate(f, [el.cue, el.cue + 12], [0, 1], {...clamp, easing: FLY_EASE});
              const opacity = interpolate(f, [el.cue, el.cue + 3], [0, 1], clamp);
              const x = el.dx * (1 - t);
              const y = el.dy * (1 - t);
              const rot = el.rot * (2 - t);
              const air = Math.max(0, 1 - t);
              const shadow =
                air > 0.01
                  ? `0 ${10 + 26 * air}px ${24 + 46 * air}px rgba(0,0,0,${0.38 + 0.2 * air}), 0 2px 6px rgba(0,0,0,.3)`
                  : '0 12px 30px rgba(0,0,0,.42), 0 2px 6px rgba(0,0,0,.3)';
              const land = interpolate(f, [el.cue + 9, el.cue + 12, el.cue + 16], [0, 1, 0], clamp);
              const settledOpacity = opacity * (1 - 0.12 * recede);
              const saturate = 1 - 0.08 * recede;
              return (
                <div
                  key={el.key}
                  style={{
                    position: 'absolute',
                    left: el.cx - el.w / 2,
                    top: el.cy - el.h / 2,
                    width: el.w,
                    height: el.h,
                    transform: `translate(${x}px, ${y}px) rotate(${rot}deg) scale(${1.1 - 0.1 * t - 0.012 * land})`,
                    transformOrigin: 'center center',
                    opacity: settledOpacity,
                    filter: `saturate(${saturate})`,
                    borderRadius: el.radius,
                    overflow: 'hidden',
                    boxShadow: shadow,
                    border: '1px solid rgba(255,255,255,0.14)',
                    background: '#0b0b12',
                  }}
                >
                  {el.kind === 'phone' ? (
                    <Phone src={el.src} height={el.h} radius={el.radius} bezel={4} style={{border: 'none', boxShadow: 'none', background: 'transparent'}} />
                  ) : (
                    <Img src={staticFile(el.src)} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover', display: 'block'}} />
                  )}
                </div>
              );
            })}
          </AbsoluteFill>
        </AbsoluteFill>

        {/* 品牌色浮尘 + 前景 bokeh */}
        <AbsoluteFill style={{pointerEvents: 'none'}}>
          {DUST.map((d, i) => {
            const y = (((d.y0 - f * d.rise) % 1080) + 1080) % 1080;
            const x = d.x + Math.sin(f * d.swayFreq + d.phase) * d.swayAmp;
            const twinkle = 0.7 + 0.3 * Math.sin(f * 0.21 + d.phase * 3);
            return (
              <div
                key={i}
                style={{
                  position: 'absolute',
                  left: x,
                  top: y,
                  width: d.size,
                  height: d.size,
                  borderRadius: '50%',
                  background: d.color,
                  opacity: d.opacity * twinkle,
                  boxShadow: `0 0 ${d.size * 2.5}px ${d.size * 0.6}px ${d.color}`,
                }}
              />
            );
          })}
          {BOKEH.map((b, i) => {
            const y = (((b.y0 - f * b.rise) % 1180) + 1180) % 1180 - 50;
            return (
              <div
                key={`b${i}`}
                style={{
                  position: 'absolute',
                  left: b.x,
                  top: y,
                  width: b.size,
                  height: b.size,
                  borderRadius: '50%',
                  background: `radial-gradient(circle, ${b.color} 0%, transparent 72%)`,
                  opacity: b.opacity,
                  filter: 'blur(2px)',
                }}
              />
            );
          })}
        </AbsoluteFill>

        {/* 开场光带扫过 */}
        {sweepOpacity > 0 ? (
          <AbsoluteFill style={{pointerEvents: 'none', mixBlendMode: 'overlay'}}>
            <div
              style={{
                position: 'absolute',
                top: 0,
                bottom: 0,
                left: sweepX - 300,
                width: 600,
                background: 'linear-gradient(90deg, rgba(214,228,255,0), rgba(214,228,255,1) 50%, rgba(214,228,255,0))',
                opacity: sweepOpacity,
              }}
            />
          </AbsoluteFill>
        ) : null}

        {/* 字标背后舞台光 */}
        {stageLight > 0 ? (
          <AbsoluteFill
            style={{
              pointerEvents: 'none',
              background: 'radial-gradient(640px 300px at 960px 436px, rgba(139,92,246,0.46), rgba(139,92,246,0.16) 46%, rgba(139,92,246,0) 74%), radial-gradient(520px 250px at 1050px 500px, rgba(34,211,238,0.24), rgba(34,211,238,0) 72%)',
              opacity: stageLight,
            }}
          />
        ) : null}

        {/* 收尾暗角 */}
        {vignette > 0 ? (
          <AbsoluteFill
            style={{
              pointerEvents: 'none',
              background: 'radial-gradient(1400px 900px at 50% 50%, rgba(4,4,10,0) 52%, rgba(4,4,10,0.78) 100%)',
              opacity: vignette,
            }}
          />
        ) : null}

        {/* 字标 sign-off */}
        <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', pointerEvents: 'none'}}>
          <div style={{textAlign: 'center', marginTop: -40}}>
            <div
              style={{
                fontFamily: SANS,
                fontSize: 136,
                fontWeight: 900,
                lineHeight: 1.1,
                color: '#F6F6FB',
                letterSpacing: `${0.05 + wordSpacing}em`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                textShadow: '0 1px 0 rgba(255,255,255,0.18), 0 16px 44px rgba(0,0,0,0.55)',
              }}
            >
              <div
                style={{
                  marginRight: 34,
                  opacity: logoIn,
                  transform: `translateY(${(1 - logoIn) * 28}px) scale(${1.3 - 0.3 * logoIn})`,
                  filter: logoIn < 0.995 ? `blur(${(1 - logoIn) * 8}px)` : undefined,
                }}
              >
                <LogoBadge size={122} />
              </div>
              {LETTERS.map((ch, i) => {
                const delay = 42 + i * 3;
                const t = interpolate(f, [delay, delay + 9], [0, 1], {...clamp, easing: Easing.bezier(0.2, 0.75, 0.3, 1)});
                return (
                  <span
                    key={i}
                    style={{
                      opacity: t,
                      transform: `translateY(${(1 - t) * 28}px) scale(${1.35 - 0.35 * t})`,
                      filter: `blur(${(1 - t) * 8}px)`,
                      display: 'inline-block',
                      whiteSpace: 'pre',
                    }}
                  >
                    {ch}
                  </span>
                );
              })}
            </div>
            {/* 渐变短线 + 延长线 */}
            <div style={{position: 'relative', height: 6, width: 260, margin: '36px auto 0'}}>
              <div style={{position: 'absolute', inset: 0, borderRadius: 3, background: GRAD, transform: `scaleX(${rule})`, boxShadow: '0 0 20px rgba(34,211,238,0.55)'}} />
              {ruleExt > 0 && ruleExtFade > 0 ? (
                <>
                  <div style={{position: 'absolute', top: 2.5, height: 1.5, right: '100%', width: 190 * ruleExt, background: 'rgba(165,243,252,0.8)', opacity: ruleExtFade}} />
                  <div style={{position: 'absolute', top: 2.5, height: 1.5, left: '100%', width: 190 * ruleExt, background: 'rgba(165,243,252,0.8)', opacity: ruleExtFade}} />
                </>
              ) : null}
            </div>
            <div
              style={{
                fontFamily: MONO,
                fontSize: 44,
                fontWeight: 600,
                letterSpacing: '0.14em',
                color: '#D6D6E6',
                marginTop: 30,
                opacity: tag,
                transform: `translateY(${(1 - tag) * 6}px)`,
                whiteSpace: 'nowrap',
              }}
            >
              把一句话，变成一部短剧
            </div>
            <div
              style={{
                fontFamily: MONO,
                fontSize: 34,
                fontWeight: 600,
                letterSpacing: '0.05em',
                color: '#AEAEC8',
                marginTop: 18,
                opacity: tag2,
                transform: `translateY(${(1 - tag2) * 6}px)`,
                whiteSpace: 'nowrap',
              }}
            >
              开源 · 本地优先 · AGPL-3.0 · github.com/Fischer-pixel/yingge
            </div>
          </div>
        </AbsoluteFill>

        <Grain opacity={0.05} />
      </AbsoluteFill>
    </AbsoluteFill>
  );
};
