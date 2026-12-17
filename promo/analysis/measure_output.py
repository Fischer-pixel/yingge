"""渲后回测：输出音轨偏移 + 切点误差（sound-design §4.6 / music-beat-sync §5b）。

用法：
  python analysis/measure_output.py out/promo.mp4
输出：控制台打印 + analysis/render_backtest.json
"""
import json
import subprocess
import sys
import wave
from pathlib import Path

import numpy as np
from numpy.lib.stride_tricks import sliding_window_view

ROOT = Path(__file__).resolve().parent.parent
SRC_BGM = ROOT / "public" / "audio" / "bgm.mp3"
SR = 16000  # 互相关用 16k 足够


def decode_wav(path: Path, tmp: Path, seconds: float, extra_input_args=None, mono=True):
    cmd = ["ffmpeg", "-y", "-v", "error"]
    if extra_input_args:
        cmd += extra_input_args
    cmd += ["-i", str(path), "-t", str(seconds), "-ac", "1" if mono else "2", "-ar", str(SR), str(tmp)]
    subprocess.run(cmd, check=True)
    w = wave.open(str(tmp))
    ch = w.getnchannels()
    x = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(np.float32) / 32768.0
    w.close()
    tmp.unlink(missing_ok=True)
    if ch > 1:
        x = x.reshape(-1, ch).mean(axis=1)
    return x


def xcorr_lag(a: np.ndarray, b: np.ndarray) -> int:
    """返回 b 相对 a 的滞后样本数（b 晚到为正）。"""
    n = len(a) + len(b) - 1
    nfft = 1 << (n - 1).bit_length()
    A = np.fft.rfft(a - a.mean(), nfft)
    B = np.fft.rfft(b - b.mean(), nfft)
    c = np.fft.irfft(A * np.conj(B), nfft)
    c = np.concatenate([c[-(len(b) - 1):], c[: len(a)]])
    lag = int(np.argmax(c)) - (len(b) - 1)
    return lag


def onset_peaks(x: np.ndarray, sr: int):
    hop, win = 128, 512
    frames = sliding_window_view(x, win)[::hop]
    spec = np.abs(np.fft.rfft(frames * np.hanning(win), axis=1))
    t = (np.arange(len(spec)) * hop + win / 2) / sr
    logs = np.log1p(spec * 20.0)
    flux = np.maximum(0.0, np.diff(np.vstack([logs[:1], logs]), axis=0)).sum(axis=1)
    flux = np.convolve(flux, [0.25, 0.5, 0.25], "same")
    wlen = int(round(0.8 * sr / hop)) | 1
    med = np.median(sliding_window_view(np.pad(flux, (wlen // 2, wlen // 2), mode="edge"), wlen), axis=1)
    thr = med + 0.35 * (flux.max() - np.median(flux)) * 0.08
    peaks = []
    i = 1
    gap = int(0.08 * sr / hop)
    while i < len(flux) - 1:
        if flux[i] > thr[i] and flux[i] >= flux[i - 1] and flux[i] > flux[i + 1]:
            y0, y1, y2 = flux[i - 1], flux[i], flux[i + 1]
            d = 0.5 * (y0 - y2) / (y0 - 2 * y1 + y2 + 1e-9)
            peaks.append(float(t[i] + d * (hop / sr)))
            i += gap
        else:
            i += 1
    return np.array(peaks)


def main():
    mp4 = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "out" / "promo.mp4"
    tmp = ROOT / "analysis" / "_tmp.wav"
    src = decode_wav(SRC_BGM, tmp, 30.0)
    ren = decode_wav(mp4, tmp, 30.0)
    # 本函数返回 b 相对 a 的"提前量"（delay 为正时返回负值），取反得到 b 相对 a 的滞后
    raw = xcorr_lag(src, ren)
    lag = -raw
    offset_sec = lag / SR
    offset_f = offset_sec * 30
    print(f"xcorr lag samples={lag} -> {offset_sec * 1000:.2f} ms = {offset_f:.2f} frames")

    # 切点回测：从渲出音轨检测瞬态，与设计切点 beatF(n) 比对（music-beat-sync §5b）
    beat = json.loads((ROOT / "analysis" / "beat_data.json").read_text(encoding="utf-8"))
    T, t0 = beat["T"], beat["t0"]
    ren46 = decode_wav(mp4, tmp, 46.0)
    peaks = onset_peaks(ren46, SR)
    out = {}
    out["output_audio_offset"] = {"delay_samples_16k": lag, "seconds": round(offset_sec, 5), "frames_30fps": round(offset_f, 3),
                                  "pipeline": "Remotion 4.0.484 + remotion render (H.264/AAC 48k mp4) + Chrome --browser-executable, 2026-12-18",
                                  "method": "16k mono decode, FFT normalized cross-correlation of bgm.mp3[0:30s] vs rendered audio[0:30s]; 正=渲出音轨滞后"}
    used_offset_f = 1.28
    rows = []
    for n in [8, 20, 32, 44, 56, 64, 72, 80]:
        design_f = round((t0 + used_offset_f / 30 + n * T) * 30)
        target_t = design_f / 30
        j = int(np.argmin(np.abs(peaks - target_t)))
        meas_f = peaks[j] * 30
        rows.append({"beat": n, "design_frame": design_f, "measured_peak_frame": round(float(meas_f), 2),
                     "err_frames": round(float(meas_f - design_f), 2), "err_ms": round(float((meas_f - design_f) / 30 * 1000), 1)})
    out["cut_errors"] = rows
    out["cut_error_max_abs_frames"] = round(max(abs(r["err_frames"]) for r in rows), 2)
    (ROOT / "analysis" / "render_backtest.json").write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(out["output_audio_offset"], ensure_ascii=False))
    for r in rows: print(r)


if __name__ == "__main__":
    main()
