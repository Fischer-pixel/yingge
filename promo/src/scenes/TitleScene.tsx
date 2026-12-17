import React from 'react';
import {AbsoluteFill, interpolate, useCurrentFrame} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt, gradText} from '../theme';
import {Grain} from '../components/ui';

export const TITLE_CARD_DEFAULTS = {
  text: '一格一镜， *一画* 成片。',
  sub: '合成成片 · 按序拼接 · 混入配音 · 9:16 MP4',
  kicker: 'FINAL CUT · 竖屏成片',
  fontSize: 132,
};

export const parseWords = (text: string): {text: string; accent?: boolean}[] =>
  text
    .split(/\s+/)
    .filter(Boolean)
    .map((w) => {
      const m = w.match(/^\*(.+)\*$/);
      return m ? {text: m[1], accent: true} : {text: w};
    });

/** 字卡（paper-title-card 适配到深色品牌）：逐词铅印 + 渐变斜体强调词 + 渐变下划 + mono 副标 */
export const TitleScene: React.FC<{
  duration: number;
  text?: string;
  sub?: string;
  kicker?: string;
  fontSize?: number;
}> = ({duration, text = TITLE_CARD_DEFAULTS.text, sub = TITLE_CARD_DEFAULTS.sub, kicker = TITLE_CARD_DEFAULTS.kicker, fontSize = TITLE_CARD_DEFAULTS.fontSize}) => {
  const f = useCurrentFrame();
  const words = parseWords(text);

  const fadeOut = interpolate(f, [duration - 10, duration], [1, 0], clampOpt);
  const underline = interpolate(f, [20, 38], [0, 1], {...clampOpt, easing: EASE.swift});
  const subT = interpolate(f, [14, 28], [0, 1], {...clampOpt, easing: EASE.out});
  const kickIn = interpolate(f, [2, 12], [0, 1], {...clampOpt, easing: EASE.out});
  const glow = interpolate(f, [0, 24], [0.4, 1], clampOpt);

  return (
    <AbsoluteFill style={{backgroundColor: '#0A0A12', justifyContent: 'center', alignItems: 'center', opacity: fadeOut, overflow: 'hidden'}}>
      <AbsoluteFill
        style={{
          opacity: glow,
          background: `radial-gradient(1100px 720px at 50% 44%, rgba(139,92,246,0.20), transparent 70%), radial-gradient(860px 560px at 50% 66%, rgba(34,211,238,0.10), transparent 72%)`,
        }}
      />
      <div style={{textAlign: 'center', maxWidth: 1640, position: 'relative'}}>
        <div
          style={{
            fontFamily: MONO,
            fontSize: 32,
            letterSpacing: '0.14em',
            color: '#AEAEC8',
            textTransform: 'uppercase',
            opacity: kickIn,
            transform: `translateY(${(1 - kickIn) * 8}px)`,
            display: 'flex',
            justifyContent: 'center',
            alignItems: 'center',
            gap: 16,
            marginBottom: 34,
          }}
        >
          <span style={{width: 10, height: 10, borderRadius: 3, background: GRAD, boxShadow: '0 0 14px rgba(139,92,246,0.8)'}} />
          {kicker}
        </div>
        <div
          style={{
            fontFamily: SANS,
            fontSize,
            fontWeight: 800,
            lineHeight: 1.12,
            letterSpacing: '-0.02em',
            color: C.text,
            display: 'flex',
            flexWrap: 'wrap',
            justifyContent: 'center',
            columnGap: '0.24em',
          }}
        >
          {words.map((w, i) => {
            const delay = 8 + i * 5;
            const t = interpolate(f, [delay, delay + 11], [0, 1], {...clampOpt, easing: EASE.letter});
            return (
              <span
                key={i}
                style={{
                  opacity: t,
                  transform: `scale(${1.26 - 0.26 * t})`,
                  filter: `blur(${(1 - t) * 8}px)`,
                  display: 'inline-block',
                  fontStyle: w.accent ? 'italic' : 'normal',
                  ...(w.accent ? gradText(GRAD) : {}),
                }}
              >
                {w.text}
              </span>
            );
          })}
        </div>
        <div
          style={{
            height: 8,
            width: 280,
            margin: '46px auto 0',
            borderRadius: 4,
            background: GRAD,
            transform: `scaleX(${underline})`,
            boxShadow: '0 0 26px rgba(34,211,238,0.5)',
          }}
        />
        {sub ? (
          <div
            style={{
              fontFamily: MONO,
              fontSize: 34,
              fontWeight: 600,
              letterSpacing: '0.1em',
              color: '#B4B4C8',
              marginTop: 30,
              opacity: subT,
              transform: `translateY(${(1 - subT) * 8}px)`,
              textTransform: 'uppercase',
            }}
          >
            {sub}
          </div>
        ) : null}
      </div>
      <Grain opacity={0.05} />
    </AbsoluteFill>
  );
};
