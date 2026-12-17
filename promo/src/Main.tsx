import React from 'react';
import {AbsoluteFill, Audio, Sequence, interpolate, staticFile, useCurrentFrame} from 'remotion';
import {C, clampOpt} from './theme';
import {OpenScene} from './scenes/OpenScene';
import {HeroScene} from './scenes/HeroScene';
import {CanvasScene, CANVAS_DEFAULTS} from './scenes/CanvasScene';
import {AgentScene} from './scenes/AgentScene';
import {DeckScene} from './scenes/DeckScene';
import {TitleScene, TITLE_CARD_DEFAULTS, parseWords} from './scenes/TitleScene';
import {FinalFlowScene} from './scenes/FinalFlowScene';
import {FinalVideoScene} from './scenes/FinalVideoScene';
import {OutroScene} from './scenes/OutroScene';
import {FlashCut, Caption, CAPTION_DEFAULTS} from './components/ui';

// ───────────── 音乐网格（analysis/beat_data.json：house-vibez.mp3，121.98 BPM） ─────────────
export const FPS = 30;
export const SOURCE_BEAT0 = 0.05; // 源音乐分析 t0（秒），永不掺入渲染偏移
export const BEAT_INT = 0.491884; // T（秒）
// 输出音轨偏移（Remotion 4.0.484 + AAC 48kHz + mp4，2026-12-18 渲后交叉相关实测）
export const OUTPUT_AUDIO_OFFSET_F = 1.28;
export const OUTPUT_AUDIO_OFFSET_SEC = OUTPUT_AUDIO_OFFSET_F / FPS;
export const beatT = (n: number) => SOURCE_BEAT0 + OUTPUT_AUDIO_OFFSET_SEC + n * BEAT_INT;
export const beatF = (n: number) => Math.round(beatT(n) * FPS);

// ───────────── 镜头时间线（所有边界锚在拍号上） ─────────────
const B = {open: 0, hero: 8, canvas: 20, agent: 32, deck: 44, title: 56, flow: 64, video: 72, outroEnd: 80};
const cut = (n: number) => beatF(n);
export const SHOTS = {
  open: {from: 0, duration: cut(B.hero)},
  hero: {from: cut(B.hero), duration: cut(B.canvas) - cut(B.hero)},
  canvas: {from: cut(B.canvas), duration: cut(B.agent) - cut(B.canvas)},
  agent: {from: cut(B.agent), duration: cut(B.deck) - cut(B.agent)},
  deck: {from: cut(B.deck), duration: cut(B.title) - cut(B.deck)},
  title: {from: cut(B.title), duration: cut(B.flow) - cut(B.title)},
  flow: {from: cut(B.flow), duration: cut(B.video) - cut(B.flow)},
  video: {from: cut(B.video), duration: cut(B.outroEnd) - cut(B.video)},
  outro: {from: cut(B.outroEnd), duration: 150},
} as const;
export const TOTAL = SHOTS.outro.from + SHOTS.outro.duration; // ≈ 1332f / 44.4s

// 品牌字标 / 标题卡文案（*词* = 渐变强调）
export const TITLE_CARDS = {
  title: {text: TITLE_CARD_DEFAULTS.text, sub: TITLE_CARD_DEFAULTS.sub, kicker: TITLE_CARD_DEFAULTS.kicker},
} as const;

// 硬切上的冷白闪（跨切点前后各 4f；全片 ≤3 处且间距 ≥16 拍：b20 / b44 / b72）
export const FLASH_CUTS = [SHOTS.canvas.from, SHOTS.deck.from, SHOTS.video.from];

// 底部解说字幕（绝对帧；片尾 outro 保持干净；字号 54px，单条 ≥2.5s）
export const CAPTIONS = [
  {from: SHOTS.hero.from + 54, duration: 112, text: '01 · 竖屏短剧创作台，装进一部手机'},
  {from: SHOTS.canvas.from + 34, duration: 126, text: '02 · 无限画布：每个节点，都是一镜'},
  {from: SHOTS.agent.from + 40, duration: 120, text: '03 · Agent 编排：拆需求、调工具、连节点'},
  {from: SHOTS.deck.from + 84, duration: 92, text: '04 · 资产库、技能、画布集合，全内置'},
  {from: SHOTS.flow.from + 32, duration: 84, text: '05 · 选镜头、混配音，一键合成'},
  {from: SHOTS.video.from + 42, duration: 76, text: '06 · 9:16 MP4 存入相册，随时分享'},
] as const;

// ───────────── 声音设计（SFX 全部 Freesound CC0；峰值对齐 + 输出偏移补偿） ─────────────
// 音源峰值滞后（逐文件实测，audio-manifest.json energy_peak_seconds × 30fps）
export const PEAK_LAG_F: Record<string, number> = {
  'fs-701104.mp3': 0.505 * 30, // Whoosh stereo light：峰值 0.505s
  'fs-877977.mp3': 0.705 * 30, // Whoosh Deep Heavy：峰值 0.705s
  'fs-877978.mp3': 0.295 * 30, // Whoosh Fast Pass-By：峰值 0.295s
  'fs-120508.mp3': 0.035 * 30, // 1cards.wav 翻牌：峰值 0.035s
  'fs-859482.mp3': 2.285 * 30, // Cinematic Riser #3 subtle：峰值 2.285s
  'fs-754422.mp3': 0.045 * 30, // Deep Cinematic Impact：峰值 0.045s
  'fs-879797.mp3': 0.205 * 30, // Shine Chime：峰值 0.205s
  'fs-880771.mp3': 0.105 * 30, // Sparkle Burst：峰值 0.105s
  'fs-872341.mp3': 0.005 * 30, // Click_9：峰值 0.005s
  'fs-878254.mp3': 0.045 * 30, // UI Toast Notification：峰值 0.045s
  'fs-554208.mp3': 0.155 * 30, // cardsound32562 翻牌 B：峰值 0.155s
};

// Sequence.from = 目标峰值帧 − 音源峰值滞后帧 − 输出音轨偏移帧（sound-design §4.6）
export const sfxFrom = (targetPeakF: number, src: string) =>
  Math.max(0, Math.round(targetPeakF - (PEAK_LAG_F[src] ?? 0) - OUTPUT_AUDIO_OFFSET_F));

export type SfxCue = {target: number; src: string; volume: number; dur: number; note: string};

// S5 六连翻牌：A/B 双样本交替（fs-120508 / fs-554208），音量阶梯递减，间隔跟随发牌加速
const DECK_CUES = [36, 49, 60, 69, 77, 84];
const DECK_MIX: {src: string; volume: number; dur: number}[] = [
  {src: 'fs-120508.mp3', volume: 2.07, dur: 6}, // 峰 −7.0 dBFS
  {src: 'fs-554208.mp3', volume: 0.484, dur: 8}, // 峰 −6.5 dBFS
  {src: 'fs-120508.mp3', volume: 1.84, dur: 6}, // 峰 −8.0 dBFS
  {src: 'fs-554208.mp3', volume: 0.432, dur: 8}, // 峰 −7.5 dBFS
  {src: 'fs-120508.mp3', volume: 1.64, dur: 6}, // 峰 −9.0 dBFS
  {src: 'fs-554208.mp3', volume: 0.385, dur: 8}, // 峰 −8.5 dBFS
];

// 混音基线（2026-12-18 终检重平衡）：BGM 0.27（mean ≈ −23.4 dBFS，peak ≈ −11.9），
// SFX 按 audio-manifest 源峰值定 volume（允许 >1 增益），使每条 SFX 峰值落在 −3.5…−12 dBFS、高于 BGM 峰值
export const SFX_CUES: SfxCue[] = [
  // S2 聚光首页
  {target: SHOTS.hero.from + 2, src: 'fs-872341.mp3', volume: 0.4, dur: 14, note: 'S2 开灯：灯闸轻响（峰 −9 dBFS）'},
  {target: SHOTS.hero.from + 48, src: 'fs-877977.mp3', volume: 0.624, dur: 56, note: 'S2 相机斜侧推进：深 whoosh（峰 −6.5 dBFS）'},
  {target: SHOTS.hero.from + 60, src: 'fs-877978.mp3', volume: 0.528, dur: 40, note: 'S2 手机弹起悬浮：快速 pass-by（峰 −8 dBFS）'},
  {target: SHOTS.hero.from + 70, src: 'fs-879797.mp3', volume: 1.03, dur: 56, note: 'S2 轮廓光束：Shine Chime（峰 −9.5 dBFS）'},
  {target: SHOTS.hero.from + 142, src: 'fs-754422.mp3', volume: 1.28, dur: 110, note: 'S2 手机归位落地：Deep Impact（峰 −4.5 dBFS）'},
  // S3 画布
  {target: SHOTS.canvas.from + 2, src: 'fs-701104.mp3', volume: 0.63, dur: 48, note: 'S3 画布入场：轻 whoosh（峰 −8 dBFS）'},
  {target: SHOTS.canvas.from + 88, src: 'fs-877978.mp3', volume: 0.374, dur: 36, note: 'S3 下摇节点：快速 pass-by（峰 −11 dBFS）'},
  // S4 Agent
  {target: SHOTS.agent.from + 2, src: 'fs-701104.mp3', volume: 0.63, dur: 48, note: 'S4 Agent 入场：轻 whoosh（峰 −8 dBFS）'},
  {target: SHOTS.agent.from + 114, src: 'fs-878254.mp3', volume: 0.76, dur: 24, note: 'S4 执行完成：UI Toast（峰 −8 dBFS）'},
  // S5 发牌
  {target: SHOTS.deck.from + 6, src: 'fs-877977.mp3', volume: 0.557, dur: 50, note: 'S5 牌堆拉远：深 whoosh（峰 −7.5 dBFS）'},
  ...DECK_CUES.map((cue, k): SfxCue => ({
    target: SHOTS.deck.from + cue + 10,
    src: DECK_MIX[k].src,
    volume: DECK_MIX[k].volume,
    dur: DECK_MIX[k].dur,
    note: `S5 第 ${k + 1} 张卡落位：翻牌 ${k % 2 === 0 ? 'A' : 'B'}`,
  })),
  {target: SHOTS.deck.from + 97, src: 'fs-754422.mp3', volume: 0.539, dur: 70, note: 'S5 最后一张落位：轻 impact（峰 −12 dBFS）'},
  // S6 字卡
  {target: SHOTS.title.from + 2, src: 'fs-701104.mp3', volume: 0.54, dur: 46, note: 'S6 字卡入场：轻 whoosh（峰 −9.5 dBFS）'},
  {target: SHOTS.title.from + 24, src: 'fs-880771.mp3', volume: 1.05, dur: 44, note: 'S6 渐变下划：Sparkle Burst（峰 −10 dBFS）'},
  // S7 合成成片流程
  {target: SHOTS.flow.from + 2, src: 'fs-701104.mp3', volume: 0.63, dur: 46, note: 'S7 流程入场：轻 whoosh（峰 −8 dBFS）'},
  {target: SHOTS.flow.from + 25, src: 'fs-872341.mp3', volume: 0.596, dur: 14, note: 'S7 点击「开始合成成片」（峰 −5.5 dBFS）'},
  {target: SHOTS.flow.from + 58, src: 'fs-878254.mp3', volume: 0.855, dur: 26, note: 'S7 成片已导出：UI Toast（峰 −7 dBFS）'},
  // S8 成片播放
  {target: SHOTS.video.from + 4, src: 'fs-877977.mp3', volume: 0.624, dur: 48, note: 'S8 成片播放入场：深 whoosh（峰 −6.5 dBFS）'},
  // S9 收尾：riser → impact → sparkle
  {target: SHOTS.outro.from + 58, src: 'fs-859482.mp3', volume: 0.47, dur: 70, note: 'S9 字标落定前 riser（峰 −8.5 dBFS）'},
  {target: SHOTS.outro.from + 58, src: 'fs-754422.mp3', volume: 1.28, dur: 110, note: 'S9 字标落定：Deep Impact（峰 −4.5 dBFS）'},
  {target: SHOTS.outro.from + 70, src: 'fs-880771.mp3', volume: 1.225, dur: 50, note: 'S9 渐变短线延长：Sparkle Burst（峰 −8.5 dBFS）'},
];

export const SEQUENCED_SFX = SFX_CUES.map((s) => ({
  ...s,
  from: sfxFrom(s.target, s.src),
}));

export const BGM_VOLUME = 0.27;
export const bgmVolumeAt = (f: number) =>
  interpolate(f, [0, 4, TOTAL - 26, TOTAL], [0, BGM_VOLUME, BGM_VOLUME, 0], clampOpt);

export type PromoProps = {bgm?: boolean};

/** 影格开源宣传片 · 44.4s @30fps（BGM: house-vibez 121.98 BPM，边界全部锚在拍上） */
export const PromoMain: React.FC<PromoProps> = ({bgm = true}) => {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill style={{backgroundColor: C.ink}}>
      {bgm ? <Audio src={staticFile('audio/bgm.mp3')} volume={(f) => bgmVolumeAt(f)} /> : null}
      {SEQUENCED_SFX.map((s, i) => (
        <Sequence key={`sfx-${i}`} from={s.from} durationInFrames={s.dur}>
          <Audio src={staticFile(`audio/sfx/${s.src}`)} volume={s.volume} />
        </Sequence>
      ))}

      <Sequence from={SHOTS.open.from} durationInFrames={SHOTS.open.duration}>
        <OpenScene />
      </Sequence>
      <Sequence from={SHOTS.hero.from} durationInFrames={SHOTS.hero.duration}>
        <HeroScene />
      </Sequence>
      <Sequence from={SHOTS.canvas.from} durationInFrames={SHOTS.canvas.duration}>
        <CanvasScene />
      </Sequence>
      <Sequence from={SHOTS.agent.from} durationInFrames={SHOTS.agent.duration}>
        <AgentScene />
      </Sequence>
      <Sequence from={SHOTS.deck.from} durationInFrames={SHOTS.deck.duration}>
        <DeckScene />
      </Sequence>
      <Sequence from={SHOTS.title.from} durationInFrames={SHOTS.title.duration}>
        <TitleScene
          duration={SHOTS.title.duration}
          text={TITLE_CARDS.title.text}
          sub={TITLE_CARDS.title.sub}
          kicker={TITLE_CARDS.title.kicker}
        />
      </Sequence>
      <Sequence from={SHOTS.flow.from} durationInFrames={SHOTS.flow.duration}>
        <FinalFlowScene />
      </Sequence>
      <Sequence from={SHOTS.video.from} durationInFrames={SHOTS.video.duration}>
        <FinalVideoScene />
      </Sequence>
      <Sequence from={SHOTS.outro.from} durationInFrames={SHOTS.outro.duration}>
        <OutroScene />
      </Sequence>

      {/* 解说字幕条 */}
      {CAPTIONS.map((c) => (
        <Sequence key={c.from} from={c.from} durationInFrames={c.duration}>
          <Caption text={c.text} duration={c.duration} />
        </Sequence>
      ))}
      {/* 冷白闪转场 */}
      {FLASH_CUTS.map((cutF) => (
        <Sequence key={cutF} from={cutF - 4} durationInFrames={8}>
          <FlashCut duration={8} />
        </Sequence>
      ))}
      {/* 末尾淡出到墨夜 */}
      {frame >= TOTAL - 10 ? (
        <AbsoluteFill style={{backgroundColor: '#05050A', opacity: interpolate(frame, [TOTAL - 10, TOTAL - 1], [0, 1], clampOpt), pointerEvents: 'none'}} />
      ) : null}
    </AbsoluteFill>
  );
};

export {parseWords, CANVAS_DEFAULTS, CAPTION_DEFAULTS};
