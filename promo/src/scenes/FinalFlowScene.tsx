import React from 'react';
import {AbsoluteFill, Img, interpolate, staticFile, useCurrentFrame, Easing} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt, gradText} from '../theme';
import {Grain, Kicker, CheckDot} from '../components/ui';
import {Phone} from '../components/Phone';

export const FINALFLOW_DURATION = 117;

const STATE_PROGRESS = 30;
const STATE_DONE = 58;
const TAP_AT = 25;

const clamp = clampOpt;

/** S7 合成成片流程（真实界面三态）：配置页 → 点击「开始合成」→ 进度 → 成片已导出 */
export const FinalFlowScene: React.FC = () => {
  const f = useCurrentFrame();

  const phoneIn = interpolate(f, [0, 12], [0, 1], {...clamp, easing: EASE.out});
  const donePop = interpolate(f, [STATE_DONE, STATE_DONE + 4, STATE_DONE + 12], [1, 1.012, 1], clamp);
  const zoom = 1 + 0.04 * (f / FINALFLOW_DURATION);

  // 三态硬切（与真实界面一致，避免半透明叠字）
  const state: 0 | 1 | 2 = f < STATE_PROGRESS ? 0 : f < STATE_DONE ? 1 : 2;

  // 点击涟漪（配置页按钮中心：x 50%，y 80.9%）
  const rippleT = interpolate(f, [TAP_AT, TAP_AT + 13], [0, 1], clamp);
  const rippleOn = f >= TAP_AT && f < TAP_AT + 15;

  // 合成中：不确定进度条（呼应真实截图的「正在合成 3%」，不给矛盾读数）
  const shimmerT = interpolate(f, [STATE_PROGRESS, STATE_DONE], [0, 1], clamp);

  // 右栏入场
  const kickIn = interpolate(f, [4, 16], [0, 1], {...clamp, easing: EASE.out});
  const headIn = interpolate(f, [8, 24], [0, 1], {...clamp, easing: EASE.out});
  const subIn = interpolate(f, [16, 30], [0, 1], {...clamp, easing: EASE.out});
  const cardIn = interpolate(f, [12, 24], [0, 1], {...clamp, easing: EASE.out});

  const bullets = ['按顺序拼接视频，可调整镜头顺序', '保留原声 · 混入画布配音', '720P / 1080P 竖屏 MP4'];
  const bulletCues = [16, 26, 36];

  const checkPop = interpolate(f, [STATE_DONE, STATE_DONE + 8], [0, 1], {...clamp, easing: EASE.pop});

  return (
    <AbsoluteFill style={{backgroundColor: C.ink, overflow: 'hidden'}}>
      <AbsoluteFill
        style={{
          background: `radial-gradient(1000px 720px at 30% 48%, rgba(139,92,246,0.20), transparent 70%), radial-gradient(760px 560px at 82% 78%, rgba(34,211,238,0.08), transparent 72%)`,
        }}
      />
      <AbsoluteFill style={{transform: `scale(${zoom})`, transformOrigin: '50% 50%'}}>
        {/* 左：真实手机（三态截图） */}
        <div
          style={{
            position: 'absolute',
            left: 360,
            top: 84,
            opacity: phoneIn,
            transform: `translateY(${(1 - phoneIn) * 30}px) scale(${(0.965 + 0.035 * phoneIn) * donePop})`,
            transformOrigin: 'center center',
          }}
        >
          <div style={{position: 'absolute', left: -120, top: -60, width: 396 + 240, height: 880 + 120, background: 'radial-gradient(closest-side, rgba(139,92,246,0.32), rgba(34,211,238,0.12) 55%, transparent 100%)', filter: 'blur(34px)'}} />
          <Phone
            height={880}
            radius={54}
            style={{
              position: 'relative',
              boxShadow: `inset 0 0 0 1px rgba(255,255,255,0.05), 0 50px 120px rgba(0,0,0,0.7), 0 0 0 1.5px rgba(139,92,246,0.32), 0 0 80px rgba(139,92,246,0.25)${f >= STATE_DONE ? `, 0 0 70px rgba(34,211,238,${(0.28 * checkPop).toFixed(3)})` : ''}`,
            }}
          >
            {state === 0 ? <Img src={staticFile('textures/fc-sheet.png')} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover'}} /> : null}
            {state === 1 ? <Img src={staticFile('textures/fc-progress.png')} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover'}} /> : null}
            {state === 2 ? <Img src={staticFile('textures/fc-done.png')} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover'}} /> : null}

            {/* 点击涟漪：中心对准「开始合成成片」按钮 */}
            {rippleOn ? (
              <div style={{position: 'absolute', left: '50%', top: '80.9%', width: 0, height: 0, pointerEvents: 'none'}}>
                {[0, 5].map((delay) => {
                  const t = interpolate(f, [TAP_AT + delay, TAP_AT + delay + 12], [0, 1], {...clamp, easing: EASE.out});
                  if (t <= 0 || t >= 1) return null;
                  return (
                    <div
                      key={delay}
                      style={{
                        position: 'absolute',
                        left: -110,
                        top: -110,
                        width: 220,
                        height: 220,
                        borderRadius: '50%',
                        border: '4px solid rgba(165,243,252,0.95)',
                        boxShadow: '0 0 30px rgba(34,211,238,0.8), inset 0 0 24px rgba(139,92,246,0.5)',
                        opacity: 1 - t,
                        transform: `scale(${0.2 + 0.85 * t})`,
                      }}
                    />
                  );
                })}
                <div
                  style={{
                    position: 'absolute',
                    left: -70,
                    top: -70,
                    width: 140,
                    height: 140,
                    borderRadius: '50%',
                    background: 'radial-gradient(circle, rgba(255,255,255,0.85), rgba(165,243,252,0.35) 45%, transparent 70%)',
                    opacity: interpolate(f, [TAP_AT, TAP_AT + 3, TAP_AT + 10], [0, 0.9, 0], clamp),
                    transform: `scale(${0.5 + 0.5 * rippleT})`,
                  }}
                />
              </div>
            ) : null}
          </Phone>
        </div>

        {/* 右：文案 + 清单 + 状态卡 */}
        <div style={{position: 'absolute', left: 1010, top: 104, width: 790}}>
          <Kicker text="05 / FINAL CUT · 合成成片" style={{opacity: kickIn, transform: `translateY(${(1 - kickIn) * 10}px)`}} />
          <div
            style={{
              marginTop: 18,
              fontFamily: SANS,
              fontSize: 84,
              fontWeight: 800,
              letterSpacing: '-0.02em',
              lineHeight: 1.14,
              color: C.text,
              opacity: headIn,
              transform: `translateY(${(1 - headIn) * 34}px)`,
              filter: `blur(${(1 - headIn) * 8}px)`,
            }}
          >
            <div>从画布到相册，</div>
            <div>
              只差<span style={gradText(GRAD)}>一次点击</span>。
            </div>
          </div>
          <div style={{marginTop: 12, fontFamily: SANS, fontSize: 32, color: '#B4B4C8', opacity: subIn, transform: `translateY(${(1 - subIn) * 12}px)`, whiteSpace: 'nowrap'}}>
            不用导出到电脑，手机上直接拼出成片。
          </div>

          {/* 清单 */}
          <div style={{marginTop: 28, display: 'flex', flexDirection: 'column', gap: 14}}>
            {bullets.map((b, i) => {
              const cue = bulletCues[i];
              const t = interpolate(f, [cue, cue + 14], [0, 1], {...clamp, easing: EASE.out});
              return (
                <div key={b} style={{display: 'flex', alignItems: 'center', gap: 18, opacity: t, transform: `translateX(${(1 - t) * -24}px)`}}>
                  <CheckDot size={34} style={{transform: `scale(${0.6 + 0.4 * t})`}} />
                  <span style={{fontFamily: SANS, fontSize: 34, fontWeight: 600, color: '#ECECF5', whiteSpace: 'nowrap'}}>{b}</span>
                </div>
              );
            })}
          </div>

          {/* 状态卡 */}
          <div
            style={{
              position: 'relative',
              marginTop: 30,
              width: 760,
              height: 196,
              borderRadius: 26,
              background: 'linear-gradient(145deg, rgba(26,26,40,0.96), rgba(13,13,22,0.97))',
              border: `1px solid ${f >= STATE_DONE ? 'rgba(52,211,153,0.45)' : 'rgba(255,255,255,0.09)'}`,
              boxShadow: f >= STATE_DONE ? '0 24px 60px rgba(0,0,0,0.5), 0 0 46px rgba(52,211,153,0.16)' : '0 24px 60px rgba(0,0,0,0.5)',
              opacity: cardIn,
              transform: `translateY(${(1 - cardIn) * 18}px)`,
              overflow: 'hidden',
            }}
          >
            {/* 状态 0：准备就绪 */}
            {state === 0 ? (
              <div style={{position: 'absolute', inset: 0, padding: '24px 34px'}}>
                <div style={{fontFamily: MONO, fontSize: 22, letterSpacing: '0.12em', color: '#9A9AB2', textTransform: 'uppercase'}}>READY · 合成参数</div>
                <div style={{marginTop: 14, fontFamily: SANS, fontSize: 40, fontWeight: 700, color: C.text}}>1 段视频 · 1 条配音 · 720×1280</div>
                <div style={{marginTop: 10, fontFamily: SANS, fontSize: 28, color: '#A6A6BD'}}>预计成片约 5 秒 · 点击手机上的「开始合成成片」</div>
              </div>
            ) : null}

            {/* 状态 1：合成中（不确定进度条，避免与手机截图读数矛盾） */}
            {state === 1 ? (
              <div style={{position: 'absolute', inset: 0, padding: '24px 34px'}}>
                <div style={{display: 'flex', alignItems: 'baseline', justifyContent: 'space-between'}}>
                  <div style={{fontFamily: MONO, fontSize: 22, letterSpacing: '0.12em', color: '#9A9AB2', textTransform: 'uppercase'}}>RENDERING · 正在合成成片</div>
                  <div style={{display: 'flex', gap: 8, alignItems: 'center'}}>
                    {[0, 1, 2].map((i) => {
                      const on = Math.floor((f - STATE_PROGRESS) / 3) % 3 === i;
                      return <span key={i} style={{width: 10, height: 10, borderRadius: '50%', background: on ? C.cyan : 'rgba(255,255,255,0.16)', boxShadow: on ? `0 0 10px ${C.cyan}` : undefined}} />;
                    })}
                  </div>
                </div>
                <div style={{marginTop: 14, fontFamily: SANS, fontSize: 34, fontWeight: 600, color: C.text}}>Media3 Transformer · H.264 + AAC</div>
                <div style={{marginTop: 22, height: 14, borderRadius: 7, background: 'rgba(255,255,255,0.08)', overflow: 'hidden', position: 'relative'}}>
                  <div
                    style={{
                      position: 'absolute',
                      top: 0,
                      bottom: 0,
                      width: '42%',
                      left: `${(-42 + 142 * shimmerT).toFixed(2)}%`,
                      borderRadius: 7,
                      background: GRAD,
                      boxShadow: '0 0 18px rgba(34,211,238,0.65)',
                    }}
                  />
                </div>
              </div>
            ) : null}

            {/* 状态 2：已导出 */}
            {state === 2 ? (
              <div style={{position: 'absolute', inset: 0, padding: '22px 32px', display: 'flex', alignItems: 'center', gap: 24}}>
                <div
                  style={{
                    width: 88,
                    height: 88,
                    borderRadius: '50%',
                    background: 'rgba(52,211,153,0.14)',
                    border: '1.5px solid rgba(52,211,153,0.55)',
                    display: 'grid',
                    placeItems: 'center',
                    flex: '0 0 auto',
                    transform: `scale(${0.5 + 0.5 * checkPop})`,
                    opacity: checkPop,
                    boxShadow: '0 0 30px rgba(52,211,153,0.35)',
                  }}
                >
                  <svg width="44" height="44" viewBox="0 0 24 24" fill="none">
                    <path d="M5 12.5 10 17.5 19 7.5" stroke={C.green} strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" />
                  </svg>
                </div>
                <div style={{minWidth: 0}}>
                  <div style={{fontFamily: SANS, fontSize: 42, fontWeight: 800, color: C.text}}>成片已导出</div>
                  <div style={{marginTop: 8, fontFamily: MONO, fontSize: 26, color: '#ECECF5', whiteSpace: 'nowrap'}}>yingge-雨夜天台-20261217-164323.mp4</div>
                  <div style={{marginTop: 8, fontFamily: SANS, fontSize: 24, color: '#A6A6BD', whiteSpace: 'nowrap'}}>5.0s · 720×1280 · 已保存到相册 · 已记入资产库</div>
                </div>
              </div>
            ) : null}
          </div>
        </div>
      </AbsoluteFill>

      <AbsoluteFill style={{pointerEvents: 'none', background: 'radial-gradient(ellipse 82% 82% at 50% 48%, transparent 56%, rgba(3,3,8,0.55) 100%)'}} />
      <Grain opacity={0.055} />
    </AbsoluteFill>
  );
};
