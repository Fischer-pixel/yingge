import React from 'react';
import {AbsoluteFill, Img, interpolate, staticFile, useCurrentFrame} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt, gradText} from '../theme';
import {Grain, Kicker} from '../components/ui';
import {Phone} from '../components/Phone';

export const CANVAS_DURATION = 177;
export const CANVAS_DEFAULTS = {
  kicker: '02 / CANVAS · 节点画布',
  title: '画布即片场。',
  sub: '文字、图片、视频、配音，都是画布上的节点。拖一拖、连一连，就是一条戏。',
  rows: '一句话 → 短剧分镜：模板 + 技能一键起稿\n分镜图 → 图生视频：首帧驱动，多模型可选\n配音 + 视频 → 资产库 → 合成成片',
};

const PHONE_H = 920;
const PHONE_W = Math.round(PHONE_H * (1080 / 2400)); // 414
const BEZEL = 10;
const SCR_W = PHONE_W - BEZEL * 2;
const SCR_H = PHONE_H - BEZEL * 2;

type Key = {f: number; z: number; fx: number; fy: number};
// 取景：全景 → 推近节点簇 → 下摇视频/配音节点 → 拉回全景
const KEYS: Key[] = [
  {f: 0, z: 1.05, fx: 0.5, fy: 0.5},
  {f: 24, z: 1.05, fx: 0.5, fy: 0.5},
  {f: 66, z: 1.5, fx: 0.51, fy: 0.46},
  {f: 78, z: 1.5, fx: 0.51, fy: 0.46},
  {f: 116, z: 1.58, fx: 0.5, fy: 0.6},
  {f: 130, z: 1.58, fx: 0.5, fy: 0.6},
  {f: 160, z: 1.05, fx: 0.5, fy: 0.5},
  {f: 177, z: 1.05, fx: 0.5, fy: 0.5},
];

const keyAt = (f: number): Key => {
  let a = KEYS[0];
  let b = KEYS[KEYS.length - 1];
  for (let i = 0; i < KEYS.length - 1; i++) {
    if (f >= KEYS[i].f && f <= KEYS[i + 1].f) {
      a = KEYS[i];
      b = KEYS[i + 1];
      break;
    }
  }
  const moving = !(a.f === b.f);
  const t = moving ? interpolate(f, [a.f, b.f], [0, 1], {...clampOpt, easing: EASE.smooth}) : 1;
  return {f, z: a.z + (b.z - a.z) * t, fx: a.fx + (b.fx - a.fx) * t, fy: a.fy + (b.fy - a.fy) * t};
};

/** S3 画布（PageCam 2.5D 运镜，自建）：真实画布截图在手机里推近节点簇 → 下摇 → 拉回 */
export const CanvasScene: React.FC<{
  kicker?: string;
  title?: string;
  sub?: string;
  rows?: string;
}> = ({kicker = CANVAS_DEFAULTS.kicker, title = CANVAS_DEFAULTS.title, sub = CANVAS_DEFAULTS.sub, rows = CANVAS_DEFAULTS.rows}) => {
  const f = useCurrentFrame();
  const k = keyAt(f);
  const tx = (0.5 - k.fx) * SCR_W * k.z;
  const ty = (0.5 - k.fy) * SCR_H * k.z;

  // 入场：手机浮起
  const phoneIn = interpolate(f, [0, 20], [0, 1], {...clampOpt, easing: EASE.out});
  const float = Math.sin(f / 34) * 4;

  // 左栏文案
  const titleT = interpolate(f, [10, 28], [0, 1], {...clampOpt, easing: EASE.out});
  const subT = interpolate(f, [22, 38], [0, 1], {...clampOpt, easing: EASE.out});

  const rowList = rows.split('\n').filter(Boolean);
  const rowCues = [44, 62, 80];
  const titleWords = title.replace(/。$/, '');

  const glow = interpolate(f, [0, 40], [0.3, 1], clampOpt);

  return (
    <AbsoluteFill style={{backgroundColor: C.ink, overflow: 'hidden'}}>
      <AbsoluteFill
        style={{
          opacity: glow,
          background: `radial-gradient(1100px 760px at 72% 48%, rgba(139,92,246,0.20), transparent 70%), radial-gradient(700px 520px at 12% 80%, rgba(34,211,238,0.06), transparent 72%)`,
        }}
      />
      {/* 画布细网格 */}
      <AbsoluteFill
        style={{
          backgroundImage: 'radial-gradient(rgba(255,255,255,0.055) 1px, transparent 1px)',
          backgroundSize: '44px 44px',
          WebkitMaskImage: 'radial-gradient(1000px 700px at 68% 50%, #000 10%, transparent 75%)',
          maskImage: 'radial-gradient(1000px 700px at 68% 50%, #000 10%, transparent 75%)',
        }}
      />

      {/* 左栏 */}
      <div style={{position: 'absolute', left: 110, top: 140, width: 800}}>
        <Kicker text={kicker} />
        <div
          style={{
            marginTop: 34,
            fontFamily: SANS,
            fontSize: 108,
            fontWeight: 800,
            letterSpacing: '-0.02em',
            lineHeight: 1.1,
            color: C.text,
            opacity: titleT,
            transform: `translateY(${(1 - titleT) * 36}px)`,
            filter: `blur(${(1 - titleT) * 8}px)`,
            whiteSpace: 'nowrap',
          }}
        >
          {titleWords.slice(0, 3)}
          <span style={gradText(GRAD)}>{titleWords.slice(3)}</span>
          <span style={{color: C.cyan}}>。</span>
        </div>
        <div
          style={{
            marginTop: 26,
            fontFamily: SANS,
            fontSize: 32,
            lineHeight: 1.58,
            color: '#B4B4C8',
            maxWidth: 720,
            opacity: subT,
            transform: `translateY(${(1 - subT) * 18}px)`,
          }}
        >
          {sub}
        </div>

        {/* 三条流水线 */}
        <div style={{marginTop: 44, display: 'flex', flexDirection: 'column', gap: 18}}>
          {rowList.map((row, i) => {
            const cue = rowCues[i] ?? 44 + i * 18;
            const t = interpolate(f, [cue, cue + 16], [0, 1], {...clampOpt, easing: EASE.out});
            const [head, ...rest] = row.split('：');
            const tail = rest.join('：');
            return (
              <div
                key={i}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 20,
                  height: 88,
                  padding: '0 28px',
                  borderRadius: 22,
                  background: 'linear-gradient(140deg, rgba(28,28,42,0.92), rgba(15,15,24,0.92))',
                  border: '1px solid rgba(255,255,255,0.085)',
                  boxShadow: '0 14px 36px rgba(0,0,0,0.35)',
                  opacity: t,
                  transform: `translateX(${(1 - t) * -28}px)`,
                  filter: `blur(${(1 - t) * 5}px)`,
                  width: 'fit-content',
                }}
              >
                <span style={{fontFamily: MONO, fontSize: 28, fontWeight: 700, ...gradText(GRAD), letterSpacing: '0.04em'}}>{String(i + 1).padStart(2, '0')}</span>
                <span style={{fontFamily: SANS, fontSize: 34, fontWeight: 700, color: C.text, whiteSpace: 'nowrap'}}>{head}</span>
                {tail ? <span style={{fontFamily: SANS, fontSize: 30, color: '#A6A6BD', whiteSpace: 'nowrap'}}>{tail}</span> : null}
              </div>
            );
          })}
        </div>

        <div style={{marginTop: 34, fontFamily: MONO, fontSize: 26, letterSpacing: '0.1em', color: '#8C8CA6', opacity: interpolate(f, [96, 110], [0, 1], clampOpt), textTransform: 'uppercase'}}>
          · 节点自动保存 · 本地优先 · 随时继续编辑
        </div>
      </div>

      {/* 右：真实画布截图的 2.5D 运镜 */}
      <div
        style={{
          position: 'absolute',
          left: 1168,
          top: 80 + float,
          opacity: phoneIn,
          transform: `translateY(${(1 - phoneIn) * 46 + 4}px) perspective(1800px) rotateY(-11deg) rotateX(2deg)`,
          transformOrigin: 'center center',
        }}
      >
        {/* 品牌光晕 */}
        <div style={{position: 'absolute', left: -140, top: -80, width: PHONE_W + 280, height: PHONE_H + 160, background: 'radial-gradient(closest-side, rgba(139,92,246,0.34), rgba(34,211,238,0.10) 55%, transparent 100%)', filter: 'blur(30px)', zIndex: 0}} />
        <Phone
          height={PHONE_H}
          radius={54}
          style={{position: 'relative', zIndex: 1, boxShadow: 'inset 0 0 0 1px rgba(255,255,255,0.05), 0 50px 120px rgba(0,0,0,0.7), 0 0 0 1.5px rgba(139,92,246,0.35), 0 0 80px rgba(139,92,246,0.28)'}}
        >
          {/* 屏幕里的真实截图：焦点推拉 */}
          <div style={{position: 'absolute', inset: 0, overflow: 'hidden', background: C.ink}}>
            <Img
              src={staticFile('textures/canvas.png')}
              style={{
                position: 'absolute',
                left: 0,
                top: 0,
                width: SCR_W,
                height: SCR_H,
                objectFit: 'cover',
                transform: `translate(${tx.toFixed(2)}px, ${ty.toFixed(2)}px) scale(${k.z.toFixed(4)})`,
                transformOrigin: '50% 50%',
                display: 'block',
              }}
            />
          </div>
        </Phone>
      </div>

      {/* 底部渐隐 vignette */}
      <AbsoluteFill style={{pointerEvents: 'none', background: 'radial-gradient(ellipse 82% 82% at 55% 48%, transparent 55%, rgba(3,3,8,0.55) 100%)'}} />
      <Grain opacity={0.055} />
    </AbsoluteFill>
  );
};
