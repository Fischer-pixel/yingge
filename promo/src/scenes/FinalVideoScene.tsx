import React from 'react';
import {AbsoluteFill, OffthreadVideo, interpolate, staticFile, useCurrentFrame} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt, gradText} from '../theme';
import {Grain, Kicker, CheckDot} from '../components/ui';

export const FINALVIDEO_DURATION = 119;

const clamp = clampOpt;
const VIDEO_H = 860;
const VIDEO_W = Math.round(VIDEO_H * (9 / 16)); // 484
const CLIP_SECONDS = 5.0; // 真实成片 5.056s，读数按 5.0s 显示；进度条与时间码同源

const BULLETS = ['自动保存到相册 Movies/Yingge', '同步记入资产库，随时再剪', '系统分享，发送到任意应用'];
const BULLET_CUES = [36, 48, 60];

/** S8 成片播放（ClipCard 思路）：真实导出的成片在 9:16 画框里直接播放 + 导出信息 */
export const FinalVideoScene: React.FC = () => {
  const f = useCurrentFrame();

  const frameIn = interpolate(f, [0, 10], [0, 1], {...clamp, easing: EASE.out});
  const kickIn = interpolate(f, [8, 20], [0, 1], {...clamp, easing: EASE.out});
  const headIn = interpolate(f, [12, 28], [0, 1], {...clamp, easing: EASE.out});
  const subIn = interpolate(f, [24, 38], [0, 1], {...clamp, easing: EASE.out});
  const cardIn = interpolate(f, [52, 64], [0, 1], {...clamp, easing: EASE.out});
  const barIn = interpolate(f, [40, 52], [0, 1], {...clamp, easing: EASE.out});

  const cur = Math.min(CLIP_SECONDS, f / 30);
  const progress = cur / CLIP_SECONDS;

  return (
    <AbsoluteFill style={{backgroundColor: C.ink, overflow: 'hidden'}}>
      <AbsoluteFill
        style={{
          background: `radial-gradient(1000px 760px at 30% 50%, rgba(139,92,246,0.22), transparent 70%), radial-gradient(760px 560px at 84% 24%, rgba(34,211,238,0.08), transparent 72%)`,
        }}
      />

      {/* 左：9:16 成片画框（真实导出视频直接播放） */}
      <div
        style={{
          position: 'absolute',
          left: 368,
          top: 80,
          width: VIDEO_W,
          height: VIDEO_H,
          opacity: frameIn,
          transform: `translateY(${(1 - frameIn) * 22}px) scale(${0.97 + 0.03 * frameIn})`,
          transformOrigin: 'center center',
        }}
      >
        <div style={{position: 'absolute', left: -130, top: -70, width: VIDEO_W + 260, height: VIDEO_H + 140, background: 'radial-gradient(closest-side, rgba(139,92,246,0.34), rgba(34,211,238,0.12) 55%, transparent 100%)', filter: 'blur(36px)'}} />
        <div
          style={{
            position: 'relative',
            width: VIDEO_W,
            height: VIDEO_H,
            borderRadius: 46,
            overflow: 'hidden',
            background: '#000',
            border: '1px solid rgba(255,255,255,0.14)',
            boxShadow: '0 54px 130px rgba(0,0,0,0.75), 0 0 0 1.5px rgba(34,211,238,0.30), 0 0 90px rgba(139,92,246,0.26)',
          }}
        >
          <OffthreadVideo src={staticFile('final-cut.mp4')} muted style={{position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover'}} />
          {/* 顶部小标 */}
          <div
            style={{
              position: 'absolute',
              left: 18,
              top: 18,
              padding: '9px 16px',
              borderRadius: 999,
              background: 'rgba(6,6,12,0.72)',
              border: '1px solid rgba(255,255,255,0.14)',
              fontFamily: MONO,
              fontSize: 20,
              letterSpacing: '0.08em',
              color: '#ECECF5',
              display: 'flex',
              alignItems: 'center',
              gap: 9,
            }}
          >
            <span style={{width: 9, height: 9, borderRadius: '50%', background: C.green, boxShadow: `0 0 8px ${C.green}`}} />
            FINAL CUT · 720×1280
          </div>
          {/* 播放进度条（与时间码同源：cur / 5.0s） */}
          <div style={{position: 'absolute', left: 0, right: 0, bottom: 0, height: 6, background: 'rgba(255,255,255,0.18)'}}>
            <div style={{width: `${(progress * 100).toFixed(2)}%`, height: '100%', background: GRAD, boxShadow: '0 0 14px rgba(34,211,238,0.8)'}} />
          </div>
        </div>
      </div>

      {/* 右：导出信息 */}
      <div style={{position: 'absolute', left: 996, top: 112, width: 800}}>
        <Kicker text="06 / EXPORT · 即导即发" style={{opacity: kickIn, transform: `translateY(${(1 - kickIn) * 10}px)`}} />
        <div
          style={{
            marginTop: 20,
            fontFamily: SANS,
            fontSize: 100,
            fontWeight: 800,
            letterSpacing: '-0.02em',
            lineHeight: 1.1,
            whiteSpace: 'nowrap',
            opacity: headIn,
            transform: `translateY(${(1 - headIn) * 34}px)`,
            filter: `blur(${(1 - headIn) * 8}px)`,
          }}
        >
          <span style={{color: C.text}}>导出</span>
          <span style={gradText(GRAD)}>即成片。</span>
        </div>
        <div style={{marginTop: 14, fontFamily: SANS, fontSize: 32, color: '#B4B4C8', opacity: subIn, transform: `translateY(${(1 - subIn) * 12}px)`, whiteSpace: 'nowrap'}}>
          打开相册就能看到 —— 原生竖屏 MP4，随时分享。
        </div>

        <div style={{marginTop: 30, display: 'flex', flexDirection: 'column', gap: 14}}>
          {BULLETS.map((b, i) => {
            const cue = BULLET_CUES[i];
            const t = interpolate(f, [cue, cue + 14], [0, 1], {...clamp, easing: EASE.out});
            return (
              <div key={b} style={{display: 'flex', alignItems: 'center', gap: 18, opacity: t, transform: `translateX(${(1 - t) * -24}px)`}}>
                <CheckDot size={34} />
                <span style={{fontFamily: SANS, fontSize: 34, fontWeight: 600, color: '#ECECF5', whiteSpace: 'nowrap'}}>{b}</span>
              </div>
            );
          })}
        </div>

        {/* 文件卡 */}
        <div
          style={{
            marginTop: 30,
            width: 780,
            height: 108,
            borderRadius: 22,
            background: 'linear-gradient(145deg, rgba(26,26,40,0.96), rgba(13,13,22,0.97))',
            border: '1px solid rgba(255,255,255,0.09)',
            boxShadow: '0 22px 54px rgba(0,0,0,0.48)',
            display: 'flex',
            alignItems: 'center',
            gap: 20,
            padding: '0 24px',
            opacity: cardIn,
            transform: `translateY(${(1 - cardIn) * 16}px)`,
          }}
        >
          <div style={{width: 58, height: 58, borderRadius: 16, background: GRAD, display: 'grid', placeItems: 'center', flex: '0 0 auto', boxShadow: '0 0 24px rgba(34,211,238,0.35)'}}>
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
              <path d="M8 5.5v13l11-6.5-11-6.5Z" fill="#07070C" />
            </svg>
          </div>
          <div style={{minWidth: 0}}>
            <div style={{fontFamily: MONO, fontSize: 26, color: '#F4F4F8', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis'}}>yingge-雨夜天台-20261217-164323.mp4</div>
            <div style={{marginTop: 6, fontFamily: SANS, fontSize: 24, color: '#A6A6BD'}}>5.0s · 720×1280 · H.264 + AAC · 已保存到相册</div>
          </div>
        </div>

        {/* 播放器读数 */}
        <div style={{marginTop: 24, display: 'flex', alignItems: 'center', gap: 16, width: 780, opacity: barIn, transform: `translateY(${(1 - barIn) * 12}px)`}}>
          <svg width="26" height="26" viewBox="0 0 24 24" fill="none">
            <path d="M7 4.5v15l13-7.5L7 4.5Z" fill={C.cyan} />
          </svg>
          <span style={{fontFamily: MONO, fontSize: 28, color: '#D2D2E2', fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap'}}>
            {cur.toFixed(1).padStart(4, '0')}s / 05.0s
          </span>
          <div style={{flex: 1, height: 8, borderRadius: 4, background: 'rgba(255,255,255,0.10)', overflow: 'hidden'}}>
            <div style={{width: `${(progress * 100).toFixed(2)}%`, height: '100%', borderRadius: 4, background: GRAD, boxShadow: '0 0 14px rgba(34,211,238,0.6)'}} />
          </div>
          <span style={{fontFamily: MONO, fontSize: 22, letterSpacing: '0.08em', color: '#8E8EA6'}}>PLAYING</span>
        </div>
      </div>

      <AbsoluteFill style={{pointerEvents: 'none', background: 'radial-gradient(ellipse 82% 82% at 50% 48%, transparent 56%, rgba(3,3,8,0.55) 100%)'}} />
      <Grain opacity={0.055} />
    </AbsoluteFill>
  );
};
