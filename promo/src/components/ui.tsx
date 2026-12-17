import React from 'react';
import {AbsoluteFill, interpolate, useCurrentFrame} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt, gradText} from '../theme';
import {dustParticles} from '../lib/motion';

/** 影格 app 图标：胶片画框 + 四角节点连线 + 中心光点（与 launcher icon 同构） */
export const LogoMark: React.FC<{size?: number; style?: React.CSSProperties}> = ({size = 120, style}) => (
  <svg width={size} height={size} viewBox="0 0 108 108" style={{display: 'block', overflow: 'visible', ...style}}>
    <defs>
      <linearGradient id="yg-frame" x1="28" y1="32" x2="80" y2="76" gradientUnits="userSpaceOnUse">
        <stop offset="0" stopColor={C.violet} />
        <stop offset="0.55" stopColor={C.cyan} />
        <stop offset="1" stopColor={C.pink} />
      </linearGradient>
      <linearGradient id="yg-core" x1="49" y1="49" x2="59" y2="59" gradientUnits="userSpaceOnUse">
        <stop offset="0" stopColor={C.violet} />
        <stop offset="1" stopColor={C.cyan} />
      </linearGradient>
    </defs>
    <path
      d="M31,32 L77,32 Q80,32 80,35 L80,73 Q80,76 77,76 L31,76 Q28,76 28,73 L28,35 Q28,32 31,32 Z"
      fill="none"
      stroke="url(#yg-frame)"
      strokeWidth={2.6}
      strokeLinejoin="round"
    />
    <path d="M40,44 L54,54 L68,44 M40,64 L54,54 L68,64" fill="none" stroke={C.cyan} strokeOpacity={0.42} strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round" />
    <circle cx={40} cy={41.6} r={2.9} fill={C.violet} />
    <circle cx={68} cy={41.6} r={2.9} fill={C.cyan} />
    <circle cx={40} cy={66.4} r={2.9} fill={C.cyan} />
    <circle cx={68} cy={66.4} r={2.9} fill={C.pink} />
    <circle cx={54} cy={54} r={5} fill="url(#yg-core)" />
    <circle cx={54} cy={54} r={9.5} fill="none" stroke="rgba(255,255,255,0.33)" strokeWidth={0.9} />
  </svg>
);

/** 胶框图标内的图标块：圆角深色底 + 品牌描边 */
export const LogoBadge: React.FC<{size?: number; style?: React.CSSProperties}> = ({size = 148, style}) => (
  <div
    style={{
      width: size,
      height: size,
      borderRadius: size * 0.26,
      background: `linear-gradient(150deg, ${C.surface2}, ${C.inkElevated} 60%)`,
      border: '1px solid rgba(255,255,255,0.10)',
      boxShadow: `inset 0 1px 0 rgba(255,255,255,0.08), 0 20px 60px rgba(0,0,0,0.55), 0 0 70px rgba(139,92,246,0.22)`,
      display: 'grid',
      placeItems: 'center',
      ...style,
    }}
  >
    <LogoMark size={size * 0.8} />
  </div>
);

/** 胶片颗粒（feTurbulence，确定性） */
export const Grain: React.FC<{opacity?: number}> = ({opacity = 0.06}) => (
  <AbsoluteFill style={{pointerEvents: 'none', opacity, mixBlendMode: 'overlay'}}>
    <svg width="100%" height="100%">
      <filter id="yg-grain">
        <feTurbulence type="fractalNoise" baseFrequency="0.85" numOctaves="2" seed="7" stitchTiles="stitch" />
        <feColorMatrix type="saturate" values="0" />
      </filter>
      <rect width="100%" height="100%" filter="url(#yg-grain)" />
    </svg>
  </AbsoluteFill>
);

/** 浮尘：品牌色微粒（青 / 紫 / 白） */
export const Dust: React.FC<{count?: number; seed?: number; color?: string; opacity?: number; drift?: number}> = ({
  count = 30,
  seed = 4,
  color,
  opacity = 0.6,
  drift = 0.35,
}) => {
  const frame = useCurrentFrame();
  const parts = dustParticles(count, seed);
  return (
    <AbsoluteFill style={{pointerEvents: 'none'}}>
      {parts.map((p, i) => {
        const y = (((p.y * 1080 - frame * p.rise * (0.6 + drift)) % 1080) + 1080) % 1080;
        const x = p.x * 1920 + Math.sin(frame * p.freq + p.phase) * p.sway;
        const tw = 0.65 + 0.35 * Math.sin(frame * 0.19 + p.phase * 2.3);
        const col = color ?? (p.hue < 0.45 ? '#c4b5fd' : p.hue < 0.8 ? '#a5f3fc' : '#ffffff');
        return (
          <div
            key={i}
            style={{
              position: 'absolute',
              left: x,
              top: y,
              width: p.size,
              height: p.size,
              borderRadius: '50%',
              background: col,
              opacity: p.opacity * tw * opacity,
              boxShadow: `0 0 ${p.size * 3}px ${p.size * 0.6}px ${col}`,
            }}
          />
        );
      })}
    </AbsoluteFill>
  );
};

/** 冷白闪转场（暗场版闪白，跨硬切前后 4f，共 8f） */
export const FlashCut: React.FC<{duration?: number; tint?: string}> = ({duration = 8, tint = '210,224,255'}) => {
  const frame = useCurrentFrame();
  const o = interpolate(frame, [0, duration * 0.4, duration], [0, 0.3, 0], clampOpt);
  return (
    <AbsoluteFill
      style={{
        pointerEvents: 'none',
        opacity: o,
        background: `radial-gradient(ellipse at 50% 46%, rgba(${tint},0.95), rgba(${tint},0.42) 50%, transparent 78%)`,
      }}
    />
  );
};

export const CAPTION_DEFAULTS = {
  bottom: 16,
  fontSize: 54,
  color: '#F4F4F8',
  accent: C.cyan,
};

/** 底部解说字幕条：大号中文解说 + 渐变编号（深色胶囊衬底，压在画面上仍可读） */
export const Caption: React.FC<{
  text: string;
  duration: number;
  bottom?: number;
  fontSize?: number;
  color?: string;
  accent?: string;
}> = ({text, duration, bottom = CAPTION_DEFAULTS.bottom, fontSize = CAPTION_DEFAULTS.fontSize, color = CAPTION_DEFAULTS.color, accent = CAPTION_DEFAULTS.accent}) => {
  const frame = useCurrentFrame();
  const inT = interpolate(frame, [0, 8], [0, 1], clampOpt);
  const outT = interpolate(frame, [duration - 8, duration], [1, 0], clampOpt);
  const m = text.match(/^(\d+)\s*·\s*(.*)$/);
  const num = m?.[1];
  const body = m?.[2] ?? text;
  return (
    <div style={{position: 'absolute', left: 0, right: 0, bottom, display: 'flex', justifyContent: 'center', pointerEvents: 'none', opacity: inT * outT, transform: `translateY(${(1 - inT) * 12}px)`}}>
      <div
        style={{
          display: 'flex',
          alignItems: 'center',
          gap: 22,
          padding: '13px 40px 13px 30px',
          borderRadius: 999,
          background: 'rgba(6,6,12,0.80)',
          border: '1px solid rgba(255,255,255,0.12)',
          boxShadow: '0 18px 48px rgba(0,0,0,0.55)',
          fontFamily: SANS,
          fontSize,
          fontWeight: 700,
          letterSpacing: '0.01em',
          lineHeight: 1.15,
          color,
        }}
      >
        {num ? (
          <span style={{display: 'inline-flex', alignItems: 'center', gap: 16, fontFamily: MONO, fontSize: Math.round(fontSize * 0.62), fontWeight: 800, letterSpacing: '0.04em', ...gradText(GRAD)}}>
            {num}
            <span style={{width: 10, height: 10, borderRadius: 3, background: accent, display: 'inline-block', boxShadow: `0 0 12px ${accent}`}} />
          </span>
        ) : (
          <span style={{width: 12, height: 12, background: accent, borderRadius: 3, display: 'inline-block', boxShadow: `0 0 12px ${accent}`}} />
        )}
        <span style={{whiteSpace: 'nowrap'}}>{body}</span>
      </div>
    </div>
  );
};

/** 左侧场景眉题：彩色小标 + mono 编号标签 */
export const Kicker: React.FC<{text: string; color?: string; style?: React.CSSProperties}> = ({text, color = C.violet, style}) => (
  <div style={{display: 'flex', alignItems: 'center', gap: 16, fontFamily: MONO, fontSize: 32, letterSpacing: '0.12em', color: '#B9B9CC', textTransform: 'uppercase', ...style}}>
    <span style={{width: 12, height: 12, borderRadius: 3, background: GRAD, boxShadow: `0 0 14px rgba(139,92,246,0.8)`}} />
    <span>{text}</span>
  </div>
);

/** 逐词升起揭示 */
export const TextReveal: React.FC<{
  text: string;
  start: number;
  each?: number;
  dur?: number;
  style?: React.CSSProperties;
  color?: string;
  weight?: number;
}> = ({text, start, each = 7, dur = 14, style, color, weight}) => {
  const frame = useCurrentFrame();
  const words = text.split(/\s+/).filter(Boolean);
  return (
    <span style={{display: 'inline-flex', flexWrap: 'wrap', columnGap: '0.26em', ...style}}>
      {words.map((w, i) => {
        const d = start + i * each;
        const t = interpolate(frame, [d, d + dur], [0, 1], {...clampOpt, easing: EASE.out});
        return (
          <span
            key={i}
            style={{
              display: 'inline-block',
              opacity: t,
              transform: `translateY(${(1 - t) * 34}px)`,
              filter: `blur(${(1 - t) * 6}px)`,
              color: color ?? undefined,
              fontWeight: weight,
            }}
          >
            {w}
          </span>
        );
      })}
    </span>
  );
};

/** 渐变描边胶囊标签 */
export const Chip: React.FC<{children: React.ReactNode; style?: React.CSSProperties; icon?: React.ReactNode}> = ({children, style, icon}) => (
  <div
    style={{
      display: 'inline-flex',
      alignItems: 'center',
      gap: 12,
      padding: '12px 22px',
      borderRadius: 999,
      background: 'linear-gradient(140deg, rgba(28,28,40,0.94), rgba(16,16,26,0.94))',
      border: '1px solid rgba(255,255,255,0.10)',
      boxShadow: '0 10px 30px rgba(0,0,0,0.35)',
      fontFamily: SANS,
      fontSize: 26,
      fontWeight: 600,
      color: C.text,
      ...style,
    }}
  >
    {icon}
    {children}
  </div>
);

/** 渐变勾选圆点 */
export const CheckDot: React.FC<{size?: number; style?: React.CSSProperties}> = ({size = 34, style}) => (
  <div
    style={{
      width: size,
      height: size,
      borderRadius: '50%',
      background: GRAD,
      display: 'grid',
      placeItems: 'center',
      boxShadow: '0 0 18px rgba(34,211,238,0.35)',
      flex: '0 0 auto',
      ...style,
    }}
  >
    <svg width={size * 0.56} height={size * 0.56} viewBox="0 0 16 16" fill="none">
      <path d="M3.4 8.3 6.6 11l6-6" stroke="#07070C" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  </div>
);

export const GradientText: React.FC<{children: React.ReactNode; grad?: string; style?: React.CSSProperties}> = ({children, grad, style}) => (
  <span style={{...gradText(grad), ...style}}>{children}</span>
);
