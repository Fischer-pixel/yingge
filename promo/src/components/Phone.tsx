import React from 'react';
import {Img, staticFile} from 'remotion';
import {C} from '../theme';

/** 手机屏幕宽高比（截图 1080×2400） */
export const PHONE_RATIO = 1080 / 2400;

/**
 * 真实手机（竖屏）外框：深色窄边 + 圆角屏 + 高光描边。
 * 子元素渲染在屏幕内（绝对定位铺满），用于叠 progress / video 等。
 */
export const Phone: React.FC<{
  src?: string;
  height: number;
  radius?: number;
  style?: React.CSSProperties;
  screenStyle?: React.CSSProperties;
  bezel?: number;
  glow?: string;
  children?: React.ReactNode;
}> = ({src, height, radius, style, screenStyle, bezel = 10, glow, children}) => {
  const width = Math.round(height * PHONE_RATIO);
  const r = radius ?? Math.round(height * 0.062);
  const innerR = Math.max(8, r - bezel);
  return (
    <div
      style={{
        width,
        height,
        padding: bezel,
        boxSizing: 'border-box',
        borderRadius: r,
        background: 'linear-gradient(160deg, #17171f 0%, #0a0a10 55%, #13131c 100%)',
        border: '1px solid rgba(255,255,255,0.11)',
        boxShadow: `inset 0 0 0 1px rgba(255,255,255,0.05), 0 40px 100px rgba(0,0,0,0.62), 0 10px 30px rgba(0,0,0,0.5)${glow ? `, ${glow}` : ''}`,
        ...style,
      }}
    >
      <div
        style={{
          position: 'relative',
          width: '100%',
          height: '100%',
          borderRadius: innerR,
          overflow: 'hidden',
          background: C.ink,
          ...screenStyle,
        }}
      >
        {src ? (
          <Img
            src={staticFile(src)}
            style={{position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover', display: 'block'}}
          />
        ) : null}
        {children}
        {/* 屏幕玻璃反光 */}
        <div
          style={{
            position: 'absolute',
            inset: 0,
            pointerEvents: 'none',
            background: 'linear-gradient(118deg, rgba(255,255,255,0.07) 0%, rgba(255,255,255,0) 26%, rgba(255,255,255,0) 78%, rgba(255,255,255,0.035) 100%)',
          }}
        />
      </div>
    </div>
  );
};
