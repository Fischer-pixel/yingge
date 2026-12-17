import React from 'react';
import {Composition} from 'remotion';
import {PromoMain, TOTAL, FPS} from './Main';

export const RemotionRoot: React.FC = () => (
  <Composition
    id="YinggePromo"
    component={PromoMain}
    durationInFrames={TOTAL}
    fps={FPS}
    width={1920}
    height={1080}
    defaultProps={{bgm: true}}
  />
);
