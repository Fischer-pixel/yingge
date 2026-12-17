import React from 'react';
import {AbsoluteFill, interpolate, useCurrentFrame, Easing} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt, gradText} from '../theme';
import {Grain} from '../components/ui';

export const OPEN_DURATION = 119;

const WORDMARK = '影格';
const TAG_A = '把一句话，';
const TAG_B = '变成一部短剧';
const KICKER = 'YINGGE · AI SHORT DRAMA STUDIO';

/** S1 品牌开场（brand-ink-open 适配）：准星描画 → 「影格」铅印逐字 → 标语逐词 → 打字机眉题 → 满 1s 静止 → 上浮消散 */
export const OpenScene: React.FC = () => {
  const f = useCurrentFrame();

  const vDraw = interpolate(f, [0, 9], [100, 0], {...clampOpt, easing: Easing.bezier(0.3, 0, 0.2, 1)});
  const hDraw = interpolate(f, [8, 18], [100, 0], {...clampOpt, easing: Easing.linear});
  const crossFade = interpolate(f, [22, 32], [1, 0], clampOpt);

  const tagStart = 38;
  const tagWord = (i: number) => {
    const d = tagStart + i * 7;
    const t = interpolate(f, [d, d + 13], [0, 1], {...clampOpt, easing: EASE.out});
    return {opacity: t, transform: `translateY(${(1 - t) * 18}px)`, filter: `blur(${(1 - t) * 5}px)`};
  };

  const perChar = 0.7;
  const kickStart = 34;
  const kickChars = Math.floor(Math.max(0, f - kickStart) / perChar);
  const kickDone = kickStart + KICKER.length * perChar;
  const cursorOn = (() => {
    if (f < kickStart) return false;
    if (f < kickDone) return true;
    if (f > 102) return false;
    return Math.floor((f - kickDone) / 2) % 2 === 0;
  })();

  const brandOut = interpolate(f, [105, 119], [0, 1], {...clampOpt, easing: Easing.bezier(0.4, 0, 0.5, 1)});
  const groupOpacity = 1 - brandOut;
  const groupY = -brandOut * 44;
  const groupScale = 1 - brandOut * 0.1;

  const glowIn = interpolate(f, [0, 36], [0.35, 1], clampOpt);

  return (
    <AbsoluteFill style={{backgroundColor: C.ink, justifyContent: 'center', alignItems: 'center', overflow: 'hidden'}}>
      {/* 品牌环境光：紫 / 青 */}
      <AbsoluteFill
        style={{
          opacity: glowIn,
          background: `radial-gradient(1000px 640px at 50% 42%, rgba(139,92,246,0.20), transparent 70%), radial-gradient(820px 560px at 50% 64%, rgba(34,211,238,0.10), transparent 72%)`,
        }}
      />
      {/* 细网格（画布暗示） */}
      <AbsoluteFill
        style={{
          opacity: 0.5,
          backgroundImage: 'linear-gradient(rgba(255,255,255,0.028) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,0.028) 1px, transparent 1px)',
          backgroundSize: '96px 96px',
          WebkitMaskImage: 'radial-gradient(900px 620px at 50% 48%, #000 20%, transparent 78%)',
          maskImage: 'radial-gradient(900px 620px at 50% 48%, #000 20%, transparent 78%)',
        }}
      />

      <div style={{textAlign: 'center', opacity: groupOpacity, transform: `translateY(${groupY}px) scale(${groupScale})`, position: 'relative'}}>
        {/* 准星：渐变墨线描画 */}
        <svg width={78} height={78} viewBox="0 0 64 64" style={{display: 'block', margin: '0 auto 38px', opacity: crossFade, filter: 'drop-shadow(0 0 10px rgba(139,92,246,0.7))'}}>
          <defs>
            <linearGradient id="open-cross" x1="2" y1="2" x2="62" y2="62" gradientUnits="userSpaceOnUse">
              <stop offset="0" stopColor={C.violet} />
              <stop offset="1" stopColor={C.cyan} />
            </linearGradient>
          </defs>
          <line x1="32" y1="2" x2="32" y2="62" stroke="url(#open-cross)" strokeWidth={5} strokeLinecap="round" pathLength={100} strokeDasharray={100} strokeDashoffset={vDraw} />
          <line x1="2" y1="32" x2="62" y2="32" stroke="url(#open-cross)" strokeWidth={5} strokeLinecap="round" pathLength={100} strokeDasharray={100} strokeDashoffset={hDraw} />
        </svg>

        {/* 字标：逐字铅印 + 渐变 glint 底划 */}
        <div
          style={{
            fontFamily: SANS,
            fontSize: 172,
            fontWeight: 900,
            color: C.text,
            letterSpacing: '0.1em',
            lineHeight: 1,
            whiteSpace: 'pre',
            display: 'inline-flex',
            alignItems: 'flex-end',
            paddingLeft: '0.1em',
            textShadow: '0 8px 40px rgba(0,0,0,0.5)',
          }}
        >
          {WORDMARK.split('').map((ch, i) => {
            const delay = 12 + i * 11;
            const t = interpolate(f, [delay, delay + 14], [0, 1], {...clampOpt, easing: EASE.letter});
            const glintCenter = delay + 14;
            const glint = interpolate(f, [glintCenter - 4, glintCenter, glintCenter + 4], [0, 1, 0], clampOpt);
            return (
              <span
                key={i}
                style={{
                  position: 'relative',
                  display: 'inline-block',
                  opacity: t,
                  transform: `scale(${1.55 - 0.55 * t})`,
                  transformOrigin: 'center bottom',
                  filter: `blur(${(1 - t) * 8}px)`,
                }}
              >
                {ch}
                <span
                  style={{
                    position: 'absolute',
                    left: '50%',
                    bottom: -8,
                    transform: 'translateX(-50%)',
                    width: `${glint * 86}%`,
                    height: 5,
                    background: GRAD,
                    opacity: glint,
                    borderRadius: 3,
                    boxShadow: '0 0 18px rgba(34,211,238,0.8)',
                  }}
                />
              </span>
            );
          })}
        </div>

        {/* 标语：逐词升起 */}
        <div style={{fontFamily: SANS, fontSize: 44, fontWeight: 600, letterSpacing: '0.05em', marginTop: 38, lineHeight: 1.2, display: 'flex', justifyContent: 'center', gap: '0.05em', color: '#E4E4F0'}}>
          <span style={{display: 'inline-block', ...tagWord(0)}}>{TAG_A}</span>
          <span style={{display: 'inline-block', ...gradText(GRAD), ...tagWord(1)}}>{TAG_B}</span>
        </div>

        {/* 打字机眉题 + 渐变块光标 */}
        <div
          style={{
            fontFamily: MONO,
            fontSize: 30,
            letterSpacing: '0.16em',
            color: '#A2A2BA',
            marginTop: 42,
            textTransform: 'uppercase',
            height: 38,
            display: 'flex',
            justifyContent: 'center',
            alignItems: 'center',
          }}
        >
          <span style={{whiteSpace: 'pre'}}>{KICKER.slice(0, kickChars)}</span>
          <span style={{display: 'inline-block', width: 16, height: 28, marginLeft: 8, background: GRAD, opacity: cursorOn ? 0.9 : 0, borderRadius: 2}} />
        </div>
      </div>

      <Grain opacity={0.055} />
    </AbsoluteFill>
  );
};
