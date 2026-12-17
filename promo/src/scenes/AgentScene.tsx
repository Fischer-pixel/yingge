import React from 'react';
import {AbsoluteFill, interpolate, useCurrentFrame, Easing} from 'remotion';
import {C, EASE, GRAD, MONO, SANS, clampOpt} from '../theme';
import {Grain, Kicker, LogoMark} from '../components/ui';
import {Phone} from '../components/Phone';

export const AGENT_DURATION = 177;

const clamp = clampOpt;
const ease = Easing.bezier(0.2, 0.75, 0.25, 1);

const ROWS: {tool: string; title: string; meta: string}[] = [
  {tool: 'get_canvas', title: '读取画布', meta: '3 节点'},
  {tool: 'add_node', title: '新建 3 个分镜节点', meta: '生图节点'},
  {tool: 'connect_nodes', title: '分镜一 → 二 → 三', meta: '2 条连线'},
  {tool: 'generate_image', title: '生成分镜首帧图', meta: '3 张'},
  {tool: 'generate_video', title: '首帧生视频 + 旁白配音', meta: '720P'},
];
// 摘要 18–32 落定后 hold 14f，首行 cue=46（≥42：ai-stream-response 命门）
const ROW_CUES = [46, 56, 66, 76, 86];
const ROW_H = 76;
const ROW_GAP = 6;

const CheckIcon: React.FC<{progress: number}> = ({progress}) => {
  const ringOpacity = interpolate(progress, [0, 0.45, 0.75], [0.36, 1, 0], clamp);
  const checkOpacity = interpolate(progress, [0.62, 1], [0, 1], clamp);
  const checkScale = interpolate(progress, [0.62, 1], [0.72, 1], {...clamp, easing: ease});
  return (
    <div style={{position: 'relative', width: 30, height: 30, flex: '0 0 auto'}}>
      <div
        style={{
          position: 'absolute',
          inset: 2,
          borderRadius: 99,
          border: '2px solid rgba(155,155,174,0.5)',
          borderTopColor: C.cyan,
          opacity: ringOpacity,
          transform: `rotate(${progress * 120}deg)`,
        }}
      />
      <div
        style={{
          position: 'absolute',
          inset: 0,
          borderRadius: 99,
          background: GRAD,
          opacity: checkOpacity,
          transform: `scale(${checkScale})`,
          display: 'grid',
          placeItems: 'center',
          boxShadow: '0 0 16px rgba(34,211,238,0.35)',
        }}
      >
        <svg width="17" height="17" viewBox="0 0 16 16" fill="none">
          <path d="M3.4 8.3 6.6 11l6-6" stroke="#07070C" strokeWidth="2.3" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      </div>
    </div>
  );
};

const Row: React.FC<{cue: number; tool: string; title: string; meta: string; index: number}> = ({cue, tool, title, meta, index}) => {
  const f = useCurrentFrame();
  const body = interpolate(f, [cue, cue + 12], [0, 1], {...clamp, easing: ease});
  const status = interpolate(f, [cue + 3, cue + 11], [0, 1], {...clamp, easing: ease});
  return (
    <div
      style={{
        position: 'absolute',
        left: 0,
        right: 0,
        top: index * (ROW_H + ROW_GAP),
        height: ROW_H,
        borderRadius: 16,
        border: '1px solid rgba(255,255,255,0.075)',
        background: 'rgba(255,255,255,0.032)',
        display: 'flex',
        alignItems: 'center',
        padding: '0 18px',
        gap: 14,
        opacity: body,
        transform: `translateY(${16 * (1 - body)}px)`,
        filter: `blur(${5 * (1 - body)}px)`,
      }}
    >
      <CheckIcon progress={status} />
      <div style={{flex: 1, display: 'flex', alignItems: 'baseline', gap: 12, whiteSpace: 'nowrap', overflow: 'hidden'}}>
        <span style={{fontFamily: MONO, fontSize: 21, color: '#B49BFF', fontWeight: 700}}>{tool}</span>
        <span style={{fontFamily: SANS, fontSize: 32, fontWeight: 600, color: '#ECECF5', letterSpacing: '-0.01em'}}>{title}</span>
      </div>
      <div style={{fontFamily: SANS, fontSize: 23, fontWeight: 600, color: status > 0.78 ? '#8FE3B0' : '#8A93A1', fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap'}}>{meta}</div>
    </div>
  );
};

/** S4 Agent 对话流（ai-stream-response 适配）：左侧真实条目逐步打勾 + 右侧真实 Agent 页面截图 */
export const AgentScene: React.FC = () => {
  const f = useCurrentFrame();

  const panelIn = interpolate(f, [0, 16], [0, 1], {...clamp, easing: ease});
  const headIn = interpolate(f, [8, 20], [0, 1], {...clamp, easing: ease});
  const questionIn = interpolate(f, [10, 22], [0, 1], {...clamp, easing: ease});
  const summary = interpolate(f, [18, 32], [0, 1], {...clamp, easing: ease});
  const camera = interpolate(f, [0, 110], [1.04, 1], {...clamp, easing: ease});
  const complete = interpolate(f, [104, 116], [0, 1], {...clamp, easing: ease});
  const pulse = interpolate(f, [110, 115, 120], [0, 1, 0], clamp);
  const phoneIn = interpolate(f, [4, 20], [0, 1], {...clamp, easing: EASE.out});

  const titleT = interpolate(f, [6, 20], [0, 1], {...clamp, easing: EASE.out});
  const subT = interpolate(f, [14, 28], [0, 1], {...clamp, easing: EASE.out});

  return (
    <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
      <AbsoluteFill
        style={{
          background: `radial-gradient(1000px 720px at 78% 42%, rgba(139,92,246,0.20), transparent 70%), radial-gradient(760px 560px at 8% 84%, rgba(34,211,238,0.07), transparent 72%)`,
        }}
      />
      <AbsoluteFill style={{transform: `scale(${camera})`, transformOrigin: '50% 50%'}}>
        {/* 左栏：标题 + 执行轨迹面板 */}
        <div style={{position: 'absolute', left: 96, top: 52, width: 820}}>
          <Kicker text="03 / AGENT · 对话式编排" />
          <div
            style={{
              marginTop: 16,
              fontFamily: SANS,
              fontSize: 82,
              fontWeight: 800,
              letterSpacing: '-0.02em',
              lineHeight: 1.1,
              color: C.text,
              opacity: titleT,
              transform: `translateY(${(1 - titleT) * 30}px)`,
              filter: `blur(${(1 - titleT) * 8}px)`,
              whiteSpace: 'nowrap',
            }}
          >
            Agent 自己动手。
          </div>
          <div
            style={{
              marginTop: 12,
              fontFamily: SANS,
              fontSize: 32,
              lineHeight: 1.4,
              color: '#B4B4C8',
              opacity: subT,
              transform: `translateY(${(1 - subT) * 14}px)`,
              whiteSpace: 'nowrap',
            }}
          >
            说一句话：拆需求、调工具、连节点、查结果。
          </div>
        </div>

        {/* 轨迹面板 */}
        <div
          style={{
            position: 'absolute',
            left: 96,
            top: 262,
            width: 800,
            height: 690,
            borderRadius: 28,
            overflow: 'hidden',
            background: 'linear-gradient(145deg, rgba(24,24,36,0.985), rgba(11,11,19,0.99))',
            border: '1px solid rgba(139,92,246,0.38)',
            boxShadow: `0 44px 100px rgba(0,0,0,0.58), inset 0 1px 0 rgba(255,255,255,0.06), 0 0 ${(pulse * 46).toFixed(1)}px rgba(34,211,238,${(pulse * 0.4).toFixed(3)})`,
            opacity: panelIn,
            transform: `translateY(${12 * (1 - panelIn)}px) scale(${0.985 + 0.015 * panelIn})`,
            transformOrigin: 'left top',
          }}
        >
          {/* 面板描边高亮（完成脉冲） */}
          <div style={{position: 'absolute', inset: 0, borderRadius: 28, border: `1px solid rgba(34,211,238,${(pulse * 0.75).toFixed(3)})`, pointerEvents: 'none', zIndex: 2}} />
          {/* 头部 */}
          <div style={{height: 62, display: 'flex', alignItems: 'center', padding: '0 24px', borderBottom: '1px solid rgba(255,255,255,0.065)', opacity: headIn}}>
            <LogoMark size={32} />
            <div style={{marginLeft: 12, fontSize: 24, fontWeight: 650, color: '#F1F1F7', fontFamily: SANS}}>影格 Agent</div>
            <div style={{marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: 9, color: '#8E8EA6', fontSize: 20, fontFamily: MONO}}>
              <span style={{width: 8, height: 8, background: C.green, borderRadius: 99, boxShadow: `0 0 8px ${C.green}`}} /> qwen3.8-max · 工具调用
            </div>
          </div>

          <div style={{padding: '12px 22px 0'}}>
            {/* 用户消息 */}
            <div
              style={{
                height: 46,
                borderRadius: 12,
                background: 'rgba(139,92,246,0.14)',
                border: '1px solid rgba(139,92,246,0.25)',
                display: 'flex',
                alignItems: 'center',
                padding: '0 16px',
                color: '#DBD7F8',
                fontSize: 24,
                fontFamily: SANS,
                opacity: questionIn,
                transform: `translateY(${8 * (1 - questionIn)}px)`,
                whiteSpace: 'nowrap',
              }}
            >
              帮我拆 3 个分镜，在画布上建好节点
            </div>

            {/* 摘要 */}
            <div style={{height: 84, marginTop: 8, overflow: 'hidden', position: 'relative', borderBottom: '1px solid rgba(255,255,255,0.06)'}}>
              <div style={{position: 'absolute', inset: 0, paddingTop: 6, opacity: summary, transform: `translateY(${8 * (1 - summary)}px)`, clipPath: `inset(0 ${100 * (1 - summary)}% 0 0)`}}>
                <div style={{color: '#8E8EA6', fontSize: 16, fontFamily: MONO, letterSpacing: '0.13em', textTransform: 'uppercase', marginBottom: 4}}>执行摘要</div>
                <div style={{color: '#F3F3F8', fontSize: 32, fontWeight: 600, fontFamily: SANS, letterSpacing: '-0.015em', whiteSpace: 'nowrap'}}>已拆成 3 个分镜，画布上连成一条线。</div>
              </div>
            </div>

            {/* 5 条轨迹 */}
            <div style={{position: 'relative', height: ROWS.length * (ROW_H + ROW_GAP) - ROW_GAP, marginTop: 10}}>
              {ROWS.map((r, i) => (
                <Row key={i} cue={ROW_CUES[i]} tool={r.tool} title={r.title} meta={r.meta} index={i} />
              ))}
            </div>
          </div>

          {/* 完成行 */}
          <div style={{position: 'absolute', left: 22, right: 22, bottom: 0, height: 48, borderTop: '1px solid rgba(255,255,255,0.07)', display: 'flex', alignItems: 'center'}}>
            <div style={{display: 'flex', alignItems: 'center', gap: 12, opacity: complete, transform: `translateY(${5 * (1 - complete)}px)`}}>
              <div style={{width: 26, height: 26, borderRadius: 99, background: GRAD, display: 'grid', placeItems: 'center'}}>
                <svg width="15" height="15" viewBox="0 0 16 16" fill="none">
                  <path d="M3.4 8.3 6.6 11l6-6" stroke="#07070C" strokeWidth="2.3" strokeLinecap="round" strokeLinejoin="round" />
                </svg>
              </div>
              <span style={{color: '#D9E6DC', fontSize: 26, fontWeight: 650, fontFamily: SANS}}>执行完成</span>
              <span style={{color: '#8A93A1', fontSize: 21, fontFamily: SANS}}>3 节点 · 2 连线 · 3 张分镜 · 1 条配音</span>
            </div>
          </div>
        </div>

        {/* 右：真实 Agent 页面截图 */}
        <div
          style={{
            position: 'absolute',
            left: 1420,
            top: 96,
            opacity: phoneIn,
            transform: `translateY(${(1 - phoneIn) * 40}px) scale(${0.965 + 0.035 * phoneIn})`,
            transformOrigin: 'center center',
          }}
        >
          <div style={{position: 'absolute', left: -120, top: -60, width: 385 + 240, height: 856 + 120, background: 'radial-gradient(closest-side, rgba(34,211,238,0.2), rgba(139,92,246,0.22) 50%, transparent 100%)', filter: 'blur(36px)'}} />
          <Phone
            src="textures/agent.png"
            height={856}
            radius={52}
            style={{position: 'relative', boxShadow: 'inset 0 0 0 1px rgba(255,255,255,0.05), 0 50px 120px rgba(0,0,0,0.7), 0 0 0 1.5px rgba(34,211,238,0.3), 0 0 80px rgba(139,92,246,0.25)'}}
          />
        </div>
      </AbsoluteFill>

      <AbsoluteFill style={{pointerEvents: 'none', background: 'radial-gradient(ellipse 82% 82% at 55% 48%, transparent 55%, rgba(3,3,8,0.55) 100%)'}} />
      <Grain opacity={0.055} />
    </AbsoluteFill>
  );
};
