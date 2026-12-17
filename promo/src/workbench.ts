// Workbench manifest — 成片拆解清单（结构见 video-shotcraft references/workbench.md §2）
// 所有时间表从 Main.tsx import，与渲染同源；节奏命门（缓动/相机键/钉帧）保持常量不暴露。
import {createElement, type FC} from 'react';
import {
  PromoMain,
  SHOTS,
  TOTAL,
  FPS,
  CAPTIONS,
  FLASH_CUTS,
  SEQUENCED_SFX,
  BGM_VOLUME,
  TITLE_CARDS,
} from './Main';
import {OpenScene} from './scenes/OpenScene';
import {HeroScene} from './scenes/HeroScene';
import {CanvasScene, CANVAS_DEFAULTS} from './scenes/CanvasScene';
import {AgentScene} from './scenes/AgentScene';
import {DeckScene} from './scenes/DeckScene';
import {TitleScene, TITLE_CARD_DEFAULTS} from './scenes/TitleScene';
import {FinalFlowScene} from './scenes/FinalFlowScene';
import {FinalVideoScene} from './scenes/FinalVideoScene';
import {OutroScene} from './scenes/OutroScene';
import {Caption, CAPTION_DEFAULTS, FlashCut} from './components/ui';
import {C} from './theme';

type Field = Record<string, unknown> & {type: string; key: string; label: string; default: unknown};
const text = (key: string, label: string, def: string): Field => ({type: 'text', key, label, default: def});
const textarea = (key: string, label: string, def: string): Field => ({type: 'textarea', key, label, default: def});
const color = (key: string, label: string, def: string): Field => ({type: 'color', key, label, default: def});
const size = (key: string, label: string, def: number, min: number, max: number): Field => ({
  type: 'slider',
  key,
  label,
  default: def,
  min,
  max,
  step: 1,
  unit: 'px',
});

type TitleProps = Partial<typeof TITLE_CARD_DEFAULTS> & {duration?: number};
const TitleCardUnit: FC<TitleProps> = ({
  duration = 118,
  text: titleText = TITLE_CARD_DEFAULTS.text,
  sub = TITLE_CARD_DEFAULTS.sub,
  kicker = TITLE_CARD_DEFAULTS.kicker,
  fontSize = TITLE_CARD_DEFAULTS.fontSize,
}) => createElement(TitleScene, {duration, text: titleText, sub, kicker, fontSize});
TitleCardUnit.displayName = 'TitleScene';

type CanvasProps = Partial<typeof CANVAS_DEFAULTS>;
const CanvasUnit: FC<CanvasProps> = ({kicker = CANVAS_DEFAULTS.kicker, title = CANVAS_DEFAULTS.title, sub = CANVAS_DEFAULTS.sub, rows = CANVAS_DEFAULTS.rows}) =>
  createElement(CanvasScene, {kicker, title, sub, rows});
CanvasUnit.displayName = 'CanvasScene';

type CaptionProps = Partial<typeof CAPTION_DEFAULTS> & {text?: string; bottom?: number; duration?: number};
const CaptionUnit: FC<CaptionProps> = ({text: t = '', bottom = CAPTION_DEFAULTS.bottom, duration = 60, ...style}) =>
  createElement(Caption, {text: t, bottom, duration, ...style});
CaptionUnit.displayName = 'Caption';

const FlashUnit: FC<{duration?: number}> = ({duration = 8}) => createElement(FlashCut, {duration});
FlashUnit.displayName = 'FlashCut';

const SCHEMAS = {
  title: [
    textarea('text', '文案（*词* = 渐变强调）', TITLE_CARD_DEFAULTS.text),
    text('sub', '副标（等宽小字）', TITLE_CARD_DEFAULTS.sub),
    text('kicker', '眉题', TITLE_CARD_DEFAULTS.kicker),
    size('fontSize', '字号', TITLE_CARD_DEFAULTS.fontSize, 72, 180),
  ],
  canvas: [
    text('kicker', '眉题', CANVAS_DEFAULTS.kicker),
    text('title', '主标题', CANVAS_DEFAULTS.title),
    textarea('sub', '副标', CANVAS_DEFAULTS.sub),
    textarea('rows', '三条流水线（每行一条：标题：说明）', CANVAS_DEFAULTS.rows),
  ],
  caption: [
    text('text', '解说文案', ''),
    {type: 'slider', key: 'bottom', label: '底距', default: CAPTION_DEFAULTS.bottom, min: 8, max: 240, step: 2, unit: 'px'} as Field,
    size('fontSize', '字号', CAPTION_DEFAULTS.fontSize, 28, 96),
    color('color', '文字色', CAPTION_DEFAULTS.color),
    color('accent', '方点色', CAPTION_DEFAULTS.accent),
  ],
};

export const WORKBENCH = {
  name: '影格 Yingge · 开源宣传片',
  fps: FPS,
  width: 1920,
  height: 1080,
  total: TOTAL,
  background: C.ink,
  shots: [
    {id: 'open', label: 'S1 品牌开场 · 墨线字标', from: SHOTS.open.from, duration: SHOTS.open.duration, component: OpenScene, props: {}, schema: [], cardId: 'open', cardName: '品牌开场'},
    {id: 'hero', label: 'S2 首页主视觉 · 聚光推进', from: SHOTS.hero.from, duration: SHOTS.hero.duration, component: HeroScene, props: {}, schema: [], cardId: 'hero', cardName: '聚光主视觉'},
    {
      id: 'canvas',
      label: 'S3 画布 · 2.5D 运镜',
      from: SHOTS.canvas.from,
      duration: SHOTS.canvas.duration,
      component: CanvasUnit as FC<Record<string, unknown>>,
      props: {...CANVAS_DEFAULTS},
      schema: SCHEMAS.canvas,
      cardId: 'canvas',
      cardName: '画布运镜',
    },
    {id: 'agent', label: 'S4 Agent · 轨迹打勾流', from: SHOTS.agent.from, duration: SHOTS.agent.duration, component: AgentScene, props: {}, schema: [], cardId: 'agent', cardName: 'Agent 轨迹'},
    {id: 'deck', label: 'S5 六屏发牌 · 工具箱', from: SHOTS.deck.from, duration: SHOTS.deck.duration, component: DeckScene, props: {}, schema: [], cardId: 'deck', cardName: '发牌桌面'},
    {
      id: 'title',
      label: 'S6 字卡 · 一格一镜，一画成片',
      from: SHOTS.title.from,
      duration: SHOTS.title.duration,
      component: TitleCardUnit as FC<Record<string, unknown>>,
      props: {
        text: TITLE_CARDS.title.text,
        sub: TITLE_CARDS.title.sub,
        kicker: TITLE_CARDS.title.kicker,
        fontSize: TITLE_CARD_DEFAULTS.fontSize,
      },
      schema: SCHEMAS.title,
      durationProp: 'duration',
      cardId: 'title-card',
      cardName: '字卡 · 霓虹墨夜',
    },
    {id: 'flow', label: 'S7 合成成片 · 三态流程', from: SHOTS.flow.from, duration: SHOTS.flow.duration, component: FinalFlowScene, props: {}, schema: [], cardId: 'flow', cardName: '合成成片流程'},
    {id: 'video', label: 'S8 成片播放 · 9:16 画框', from: SHOTS.video.from, duration: SHOTS.video.duration, component: FinalVideoScene, props: {}, schema: [], cardId: 'video', cardName: '成片播放'},
    {id: 'outro', label: 'S9 合影收尾 · 字标 sign-off', from: SHOTS.outro.from, duration: SHOTS.outro.duration, component: OutroScene, props: {}, schema: [], cardId: 'outro', cardName: '合影收尾'},
  ],
  transitions: FLASH_CUTS.map((cut, i) => ({
    id: `flash-${i + 1}`,
    label: `冷白闪 @${cut}f`,
    from: cut - 4,
    duration: 8,
    component: FlashUnit as FC<Record<string, unknown>>,
    durationProp: 'duration',
    cardId: 'flash-cut',
    cardName: '冷白闪转场',
  })),
  captions: CAPTIONS.map((c, i) => ({
    id: `caption-${i + 1}`,
    label: c.text,
    from: c.from,
    duration: c.duration,
    component: CaptionUnit as FC<Record<string, unknown>>,
    props: {text: c.text, ...CAPTION_DEFAULTS},
    schema: SCHEMAS.caption,
    durationProp: 'duration',
    cardId: 'caption',
    cardName: '解说字幕条',
  })),
  overlays: [],
  sfx: SEQUENCED_SFX.map((s) => ({
    from: s.from,
    duration: s.dur,
    src: `audio/sfx/${s.src}`,
    volume: s.volume,
  })),
  bgm: [{from: 0, duration: TOTAL, src: 'audio/bgm.mp3', volume: BGM_VOLUME}],
  order: ['transitions', 'captions', 'overlays'] as const,
  original: PromoMain as FC<Record<string, unknown>>,
};
