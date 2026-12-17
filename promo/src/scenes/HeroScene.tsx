import React from 'react';
import {AbsoluteFill, interpolate, useCurrentFrame, Easing} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt, gradText} from '../theme';
import {Dust, Grain} from '../components/ui';
import {Phone} from '../components/Phone';

export const HERO_DURATION = 177;

// 世界（页面）坐标：手机居中偏右，左侧留注记位
const PHONE_H = 840;
const PHONE_W = 378;
const LEFT = 951;
const TOP = 120;

const RADIUS = 52;

// —— 节拍（与 spotlight-hero-card demo 同一时间表，尾部多 5f hold） ——
const LOCK = 34;
const PUSH0 = 40;
const PUSH1 = 58;
const RISE0 = 56;
const RISE1 = 66;
const RESEAT0 = 124;
const LAND = 142;

const LAMP = '214,224,255'; // 冷白聚光
const DARK = '6,6,12'; // 暗场（墨夜）

const clamp = clampOpt;
const PUSH_EASE = Easing.bezier(0.35, 0, 0.2, 1);
const POP_EASE = Easing.bezier(0.2, 1.25, 0.3, 1);
const RESEAT_EASE = Easing.bezier(0.4, 0, 0.3, 1.05);

type Cam = {frame: number; cx: number; cy: number; zoom: number; rotX: number; rotY: number; rotZ: number; persp: number};
const CAM_KEYS: Cam[] = [
  {frame: 0, cx: 960, cy: 540, zoom: 0.92, rotX: 0, rotY: 0, rotZ: 0, persp: 1200},
  {frame: PUSH0, cx: 960, cy: 540, zoom: 0.92, rotX: 0, rotY: 0, rotZ: 0, persp: 1200},
  {frame: PUSH1, cx: 1020, cy: 540, zoom: 1.38, rotX: 4, rotY: 13, rotZ: 1, persp: 1200},
  {frame: HERO_DURATION, cx: 1020, cy: 540, zoom: 1.38, rotX: 4, rotY: 13, rotZ: 1, persp: 1200},
];

const camAt = (frame: number) => {
  let a = CAM_KEYS[0];
  let b = CAM_KEYS[CAM_KEYS.length - 1];
  for (let i = 0; i < CAM_KEYS.length - 1; i++) {
    if (frame >= CAM_KEYS[i].frame && frame <= CAM_KEYS[i + 1].frame) {
      a = CAM_KEYS[i];
      b = CAM_KEYS[i + 1];
      break;
    }
  }
  const t = a.frame === b.frame ? 1 : interpolate(frame, [a.frame, b.frame], [0, 1], {...clamp, easing: PUSH_EASE});
  const m = (x: number, y: number) => x + (y - x) * t;
  return {
    cx: m(a.cx, b.cx),
    cy: m(a.cy, b.cy),
    zoom: m(a.zoom, b.zoom),
    rotX: m(a.rotX, b.rotX),
    rotY: m(a.rotY, b.rotY),
    rotZ: m(a.rotZ, b.rotZ),
    persp: m(a.persp, b.persp),
  };
};

/** 世界层注记相机：与主 3D 相机同一套坐标数学，注记作为"自发光"字画在灯光层之上 */
const NoteCam: React.FC<{frame: number; children: React.ReactNode}> = ({frame, children}) => {
  const c = camAt(frame);
  return (
    <AbsoluteFill style={{overflow: 'hidden', pointerEvents: 'none'}}>
      <div style={{position: 'absolute', inset: 0, perspective: `${c.persp * c.zoom}px`, perspectiveOrigin: '960px 540px'}}>
        <div
          style={
            {
              position: 'absolute',
              width: 1920,
              height: 1080,
              zoom: c.zoom,
              transformOrigin: `${c.cx}px ${c.cy}px`,
              transformStyle: 'preserve-3d',
              transform: `translate(${960 / c.zoom - c.cx}px, ${540 / c.zoom - c.cy}px) rotateY(${c.rotY}deg) rotateX(${c.rotX}deg) rotateZ(${c.rotZ}deg)`,
            } as React.CSSProperties
          }
        >
          {children}
        </div>
      </div>
    </AbsoluteFill>
  );
};

/** S2 首页主视觉（spotlight-hero-card 适配）：暗场开灯 → 光池游走 → 锁定手机 → 斜侧推进 → 悬浮 + 轮廓光束 → 归位 hold */
export const HeroScene: React.FC = () => {
  const f = useCurrentFrame();

  // 舞台灯：亮 → 回闪 → 稳
  const lamp = interpolate(f, [1, 3, 4, 6], [0, 1, 0.62, 1], clamp);

  // 光池游走 3 站 → 锁定 → 随推进移向画面中
  const ST = [4, 10, 13, 19, 22, 28, LOCK, PUSH1];
  const spotX = interpolate(f, ST, [57, 57, 63, 63, 57, 57, 59.5, 61], {...clamp, easing: EASE.smooth});
  const spotY = interpolate(f, ST, [24, 24, 32, 32, 53, 53, 50, 49], {...clamp, easing: EASE.smooth});
  const poolBase = interpolate(f, [22, LOCK, PUSH1], [410, 300, 420], {...clamp, easing: EASE.swift});
  const pulse = interpolate(f, [LOCK, LOCK + 4, LOCK + 10], [0, 0.06, 0], clamp);
  const breathe = 1 + 0.015 * Math.sin((f - LAND) / 14) * interpolate(f, [LAND, LAND + 20], [0, 1], clamp);
  const poolRx = poolBase * (1 + pulse) * breathe;
  const poolRy = poolBase * interpolate(f, [PUSH0, PUSH1], [0.8, 0.92], clamp) * (1 + pulse) * breathe;
  const dark = interpolate(f, [0, LOCK, PUSH1], [0.86, 0.89, 0.91], clamp);

  // 锁定后：屏幕空间圆光池 → 世界空间手机形光孔
  const cardLight = interpolate(f, [LOCK + 4, PUSH1], [0, 1], {...clamp, easing: EASE.smooth});
  const holdBreath = 1 + 0.012 * Math.sin((f - LAND) / 14) * interpolate(f, [LAND, LAND + 20], [0, 1], clamp);

  // 手机：rise → hover → reseat
  const rise = interpolate(f, [RISE0, RISE1], [0, 1], {...clamp, easing: POP_EASE});
  const reseat = interpolate(f, [RESEAT0, LAND], [0, 1], {...clamp, easing: RESEAT_EASE});
  const lift = rise * (1 - reseat);
  const bob = Math.sin(((f - RISE1) / 40) * Math.PI * 2) * 4 * lift;
  const z = 100 * lift + bob;
  const landed = f >= LAND;
  const press = interpolate(f, [LAND - 4, LAND - 1, LAND], [1, 0.997, 1], clamp);
  const shadow = `${-8 * lift}px ${14 * lift}px ${16 + 16 * lift}px rgba(0,0,0,${0.4 * lift}), ${-30 * lift}px ${54 * lift}px ${90 * lift}px rgba(0,0,0,${0.46 * lift})`;

  const slotVis = Math.min(1, rise * 2) * (1 - reseat);
  const landPulse = interpolate(f, [LAND - 4, LAND, LAND + 14], [0, 1, 0], clamp);
  const slotEdge = Math.min(1, 0.45 * (1 - reseat)) + landPulse * 0.5;

  // 轮廓光束两圈
  const beam1Prog = interpolate(f, [68, 82], [0, 1], {...clamp, easing: EASE.linear});
  const beam1On = f >= 67 && f <= 83;
  const beam2Prog = interpolate(f, [88, 108], [0, 1], {...clamp, easing: EASE.swift});
  const beam2On = f >= 87 && f <= 109;
  const beamTrail = interpolate(f, [108, 122], [0.4, 0], clamp);
  const bw = PHONE_W + 6;
  const bh = PHONE_H + 6;

  const rimOn = 0.5 * Math.min(1, lift + interpolate(f, [PUSH0, PUSH0 + 16], [0, 1], clamp));

  // 注记
  const noteIn = interpolate(f, [70, 84], [0, 1], {...clamp, easing: EASE.out});
  const noteSettle = interpolate(f, [RESEAT0 - 4, LAND], [0, 1], {...clamp, easing: RESEAT_EASE});
  const noteZ = 4 + (88 + Math.sin(((f - 70) / 44) * Math.PI * 2) * 3) * (1 - noteSettle);
  const hl = interpolate(f, [84, 96], [0, 1], {...clamp, easing: EASE.swift});
  const noteSub = interpolate(f, [86, 100], [0, 1], {...clamp, easing: EASE.out});

  // 体积光柱
  const px = (spotX / 100) * 1920;
  const py = (spotY / 100) * 1080;
  const sx = px + 400;
  const sy = -700;
  const coneW = poolRx * 0.55;
  const cone = `${sx - 26}px ${sy}px, ${sx + 26}px ${sy}px, ${px + coneW}px ${py}px, ${px - coneW}px ${py}px`;

  const cam = camAt(f);

  return (
    <AbsoluteFill style={{backgroundColor: '#08080F', overflow: 'hidden'}}>
      {/* 世界层（3D 相机） */}
      <AbsoluteFill style={{overflow: 'hidden'}}>
        <div style={{position: 'absolute', inset: 0, perspective: `${cam.persp * cam.zoom}px`, perspectiveOrigin: '960px 540px'}}>
          <div
            style={
              {
                position: 'absolute',
                width: 1920,
                height: 1080,
                zoom: cam.zoom,
                transformOrigin: `${cam.cx}px ${cam.cy}px`,
                transformStyle: 'preserve-3d',
                transform: `translate(${960 / cam.zoom - cam.cx}px, ${540 / cam.zoom - cam.cy}px) rotateY(${cam.rotY}deg) rotateX(${cam.rotX}deg) rotateZ(${cam.rotZ}deg)`,
              } as React.CSSProperties
            }
          >
            {/* 舞台底：隐约的径向品牌光晕 */}
            <div
              style={{
                position: 'absolute',
                inset: 0,
                background: `radial-gradient(900px 620px at 60% 46%, rgba(139,92,246,0.16), transparent 70%), radial-gradient(700px 480px at 40% 60%, rgba(34,211,238,0.07), transparent 72%)`,
                opacity: lamp,
              }}
            />
            {/* 世界空间暗场：整页压暗，只留手机形软孔（紧孔 + 宽溢光） */}
            {cardLight > 0.001 ? (
              <svg width={1920} height={1080} style={{position: 'absolute', left: 0, top: 0, transform: 'translateZ(1px)', opacity: cardLight, pointerEvents: 'none'}}>
                <defs>
                  <filter id="hero-tight" x="-60%" y="-60%" width="220%" height="220%">
                    <feGaussianBlur stdDeviation="26" />
                  </filter>
                  <filter id="hero-wide" x="-120%" y="-120%" width="340%" height="340%">
                    <feGaussianBlur stdDeviation="64" />
                  </filter>
                  <mask id="hero-hole" maskUnits="userSpaceOnUse" x={0} y={0} width={1920} height={1080}>
                    <rect x={0} y={0} width={1920} height={1080} fill="white" />
                    <rect x={LEFT - 60} y={TOP - 56} width={PHONE_W + 120} height={PHONE_H + 112} rx={112} fill="#262626" filter="url(#hero-wide)" />
                    <rect x={LEFT - 14} y={TOP - 14} width={PHONE_W + 28} height={PHONE_H + 28} rx={RADIUS + 12} fill="black" filter="url(#hero-tight)" />
                  </mask>
                </defs>
                <rect x={0} y={0} width={1920} height={1080} fill={`rgb(${DARK})`} fillOpacity={Math.min(0.97, 0.94 * holdBreath)} mask="url(#hero-hole)" />
              </svg>
            ) : null}

            <div style={{transformStyle: 'preserve-3d'}}>
              {/* 手机起飞后的原位补丁 + 呼吸描边 */}
              {slotVis > 0.02 || landPulse > 0.02 ? (
                <div
                  style={{
                    position: 'absolute',
                    left: LEFT - 2,
                    top: TOP - 2,
                    width: PHONE_W + 4,
                    height: PHONE_H + 4,
                    transform: 'translateZ(1.5px)',
                    background: slotVis > 0.02 ? '#0d0d16' : 'transparent',
                    borderRadius: RADIUS + 2,
                    opacity: Math.max(slotVis, landPulse),
                  }}
                >
                  <div
                    style={{
                      position: 'absolute',
                      inset: 0,
                      borderRadius: RADIUS + 2,
                      border: '1.5px solid rgba(34,211,238,0.55)',
                      opacity: slotEdge,
                      boxShadow: landPulse > 0.02 ? `0 0 ${(30 * landPulse).toFixed(1)}px rgba(34,211,238,0.8)` : undefined,
                    }}
                  />
                </div>
              ) : null}

              {/* 悬浮的手机 */}
              <div
                style={{
                  position: 'absolute',
                  left: LEFT,
                  top: TOP,
                  width: PHONE_W,
                  height: PHONE_H,
                  transform: `translateZ(${(z + 2).toFixed(2)}px) scale(${press})`,
                  transformOrigin: 'center center',
                  transformStyle: 'preserve-3d',
                }}
              >
                <Phone
                  src="textures/home.png"
                  height={PHONE_H}
                  radius={RADIUS}
                  style={{
                    boxShadow: landed
                      ? `inset 0 0 0 1px rgba(255,255,255,0.05), 0 24px 60px rgba(0,0,0,0.55)${landPulse > 0.02 ? `, 0 0 0 2px rgba(34,211,238,${(0.55 * landPulse).toFixed(3)}), 0 0 46px rgba(34,211,238,${(0.4 * landPulse).toFixed(3)})` : ''}`
                      : `inset 0 0 0 1px rgba(255,255,255,0.05), ${shadow}`,
                  }}
                >
                  {/* 悬浮时受光：右上冷白光 → 左下渐暗 */}
                  <div
                    style={{
                      position: 'absolute',
                      inset: 0,
                      background: `linear-gradient(200deg, rgba(${LAMP},0.30), rgba(${LAMP},0) 46%, rgba(6,6,14,0.10) 100%)`,
                      opacity: lift,
                      pointerEvents: 'none',
                    }}
                  />
                </Phone>
                {/* 轮廓光：暖白发丝边 + 品牌色外沿 */}
                <div
                  style={{
                    position: 'absolute',
                    inset: 0,
                    borderRadius: RADIUS,
                    pointerEvents: 'none',
                    boxShadow: `inset 0 0 0 1px rgba(255,255,255,${(0.65 * lift).toFixed(3)}), 0 0 0 1.5px rgba(165,243,252,${(0.62 * cardLight).toFixed(3)}), 0 0 44px rgba(34,211,238,${(0.2 * cardLight).toFixed(3)})`,
                  }}
                />
                {/* 轮廓光束：渐变 + 白芯 圆角矩形行进弧段 */}
                {(beam1On || beam2On) && lift > 0.4 ? (
                  <svg
                    width={bw}
                    height={bh}
                    viewBox={`0 0 ${bw} ${bh}`}
                    style={{
                      position: 'absolute',
                      left: -3,
                      top: -3,
                      overflow: 'visible',
                      pointerEvents: 'none',
                      opacity: beam1On ? 1 : 0.62,
                      filter: 'drop-shadow(0 0 6px rgba(34,211,238,0.9)) drop-shadow(0 0 18px rgba(139,92,246,0.55))',
                    }}
                  >
                    <defs>
                      <linearGradient id="hero-beam" x1="0" y1="0" x2="1" y2="1">
                        <stop offset="0" stopColor={C.violet} />
                        <stop offset="0.55" stopColor={C.cyan} />
                        <stop offset="1" stopColor={C.pink} />
                      </linearGradient>
                    </defs>
                    <rect
                      x={2}
                      y={2}
                      width={bw - 4}
                      height={bh - 4}
                      rx={RADIUS - 2}
                      fill="none"
                      stroke="url(#hero-beam)"
                      strokeWidth={beam1On ? 5 : 3.5}
                      strokeLinecap="round"
                      pathLength={1}
                      strokeDasharray="0.16 1"
                      strokeDashoffset={-(beam1On ? beam1Prog : beam2Prog)}
                    />
                    <rect
                      x={2}
                      y={2}
                      width={bw - 4}
                      height={bh - 4}
                      rx={RADIUS - 2}
                      fill="none"
                      stroke="#FFFFFF"
                      strokeWidth={beam1On ? 2.4 : 1.7}
                      strokeLinecap="round"
                      pathLength={1}
                      strokeDasharray="0.16 1"
                      strokeDashoffset={-(beam1On ? beam1Prog : beam2Prog)}
                    />
                  </svg>
                ) : null}
                {beamTrail > 0.01 ? (
                  <div style={{position: 'absolute', inset: -3, borderRadius: RADIUS + 3, border: '1.5px solid rgba(34,211,238,0.5)', opacity: beamTrail, pointerEvents: 'none'}} />
                ) : null}
              </div>
            </div>
          </div>
        </div>
      </AbsoluteFill>

      {/* 屏幕空间灯光 */}
      <AbsoluteFill
        style={{
          background: `radial-gradient(${(poolRx * 1.35).toFixed(1)}px ${(poolRy * 1.35).toFixed(1)}px at ${spotX}% ${spotY}%, rgba(${DARK},0) 0%, rgba(${DARK},0) 26%, rgba(${DARK},${(dark * 0.25).toFixed(3)}) 44%, rgba(${DARK},${(dark * 0.62).toFixed(3)}) 62%, rgba(${DARK},${(dark * 0.9).toFixed(3)}) 80%, rgba(${DARK},${dark.toFixed(3)}) 100%)`,
          mixBlendMode: 'multiply',
          pointerEvents: 'none',
          opacity: lamp * (1 - cardLight),
        }}
      />
      <AbsoluteFill style={{background: `rgb(${DARK})`, mixBlendMode: 'multiply', opacity: 0.82 * (1 - lamp), pointerEvents: 'none'}} />
      <AbsoluteFill
        style={{
          background: `radial-gradient(${(poolRx * 1.2).toFixed(1)}px ${(poolRy * 1.2).toFixed(1)}px at ${spotX}% ${spotY}%, rgba(${LAMP},0.3) 0%, rgba(${LAMP},0.14) 50%, rgba(${LAMP},0) 80%)`,
          mixBlendMode: 'soft-light',
          pointerEvents: 'none',
          opacity: lamp * (1 - cardLight),
        }}
      />
      {/* 体积光柱 + 浮尘 */}
      <AbsoluteFill style={{mixBlendMode: 'screen', pointerEvents: 'none', opacity: lamp * (1 - 0.45 * interpolate(f, [PUSH0, PUSH0 + 18], [0, 1], {...clamp, easing: EASE.smooth}))}}>
        <div style={{position: 'absolute', inset: 0, filter: 'blur(30px)'}}>
          <div
            style={{
              position: 'absolute',
              inset: 0,
              clipPath: `polygon(${cone})`,
              background: `linear-gradient(${((Math.atan2(py - sy, px - sx) * 180) / Math.PI - 90).toFixed(1)}deg, rgba(${LAMP},0.30) 0%, rgba(${LAMP},0.14) 60%, rgba(${LAMP},0.05) 100%)`,
            }}
          />
        </div>
        <div style={{position: 'absolute', inset: 0, clipPath: `polygon(${cone})`}}>
          <Dust count={30} seed={4} color="#dfe7ff" opacity={0.55} drift={0.25} />
        </div>
      </AbsoluteFill>

      {/* 注记层：同一台相机，画在灯光之上 */}
      <NoteCam frame={f}>
        {f >= 70 ? (
          <div style={{transformStyle: 'preserve-3d', pointerEvents: 'none'}}>
            {/* 暗色衬底 */}
            <div
              style={{
                position: 'absolute',
                left: 436,
                top: 398,
                width: 500,
                height: 340,
                transform: `translateZ(${(noteZ - 1).toFixed(2)}px) translateY(${((1 - noteIn) * 26).toFixed(2)}px)`,
                background: 'radial-gradient(ellipse 50% 50% at 50% 50%, rgba(8,8,14,0.98) 0%, rgba(8,8,14,0.92) 58%, rgba(8,8,14,0) 100%)',
                filter: 'blur(6px)',
                opacity: noteIn,
              }}
            />
            <div
              style={{
                position: 'absolute',
                left: 484,
                top: 446,
                width: 470,
                transform: `translateZ(${noteZ.toFixed(2)}px) translateY(${((1 - noteIn) * 26).toFixed(2)}px)`,
                opacity: noteIn,
                filter: noteIn < 1 ? `blur(${((1 - noteIn) * 4).toFixed(2)}px)` : undefined,
                fontFamily: SANS,
                letterSpacing: '-0.025em',
                lineHeight: 1.14,
              }}
            >
              <div style={{fontSize: 68, fontWeight: 800, color: '#F4F4F8', textShadow: '0 2px 18px rgba(0,0,0,0.6)', whiteSpace: 'nowrap'}}>从一句灵感，</div>
              <div style={{position: 'relative', display: 'inline-block', marginTop: 6}}>
                <div
                  style={{
                    position: 'absolute',
                    left: -8,
                    top: '10%',
                    bottom: '4%',
                    width: `calc(${hl.toFixed(4)} * (100% + 16px))`,
                    background: GRAD,
                    borderRadius: 8,
                    boxShadow: '0 0 24px rgba(34,211,238,0.35)',
                  }}
                />
                <div style={{position: 'relative', fontSize: 68, fontWeight: 800, color: hl > 0.55 ? '#0A0A12' : '#F4F4F8', whiteSpace: 'nowrap'}}>到一部短剧。</div>
              </div>
              <div
                style={{
                  marginTop: 24,
                  fontSize: 26,
                  lineHeight: 1.45,
                  color: '#ABABBF',
                  letterSpacing: 0,
                  opacity: noteSub,
                  transform: `translateY(${((1 - noteSub) * 10).toFixed(2)}px)`,
                  whiteSpace: 'nowrap',
                }}
              >
                Agent 排好分镜、生图、配音、连线。
              </div>
            </div>
          </div>
        ) : null}
      </NoteCam>

      {/* 暗角 + 颗粒 */}
      <AbsoluteFill style={{pointerEvents: 'none', background: 'radial-gradient(ellipse 78% 78% at 55% 48%, transparent 48%, rgba(3,3,8,0.6) 100%)'}} />
      <Grain opacity={0.06} />
    </AbsoluteFill>
  );
};
