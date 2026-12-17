// 一次打包、多帧静帧（QA 用）：node scripts/qa-stills.mjs [--frames 30,70,...]
import {bundle} from '@remotion/bundler';
import {renderStill, selectComposition} from '@remotion/renderer';
import {mkdirSync} from 'node:fs';
import {dirname, join, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const args = process.argv.slice(2);
const fi = args.indexOf('--frames');
const DEFAULT = [30, 70, 112, 133, 185, 220, 271, 307, 368, 420, 463, 495, 530, 565, 615, 640, 666, 708, 750, 790, 820, 849, 889, 962, 980, 990, 1017, 1040, 1085, 1145, 1175, 1195, 1233, 1293];
const frames = fi >= 0 ? args[fi + 1].split(',').map(Number) : DEFAULT;
const browserExecutable = process.env.REMOTION_BROWSER || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const outDir = join(root, 'out', 'qa');
mkdirSync(outDir, {recursive: true});

const serveUrl = await bundle({entryPoint: join(root, 'src', 'index.ts'), publicDir: join(root, 'public')});
const composition = await selectComposition({serveUrl, id: 'YinggePromo', browserExecutable, inputProps: {bgm: true}});
for (const frame of frames) {
  const output = join(outDir, `f${String(frame).padStart(4, '0')}.png`);
  await renderStill({composition, serveUrl, frame, output, browserExecutable, inputProps: {bgm: true}, imageFormat: 'png'});
  console.log('still', frame, '->', output);
}
console.log('QA stills done:', frames.length);
