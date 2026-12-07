"""生成开门成功音效（两声上行提示音，带衰减），输出到 res/raw/door_open.wav。"""
import math
import os
import struct
import wave

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "res", "raw")
OUT = os.path.join(OUT_DIR, "door_open.wav")

RATE = 44100


def tone(freq, seconds, decay=6.0, volume=0.5):
    n = int(RATE * seconds)
    samples = []
    for i in range(n):
        t = i / RATE
        # 先快速起音，再指数衰减，避免爆音
        attack = min(1.0, t / 0.008)
        env = attack * math.exp(-decay * t)
        value = math.sin(2 * math.pi * freq * t) * env
        # 叠一点二次谐波，听起来更亮
        value += 0.25 * math.sin(2 * math.pi * freq * 2 * t) * env
        samples.append(value * volume)
    return samples


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    # 第一声 880Hz，紧接着 1320Hz，共约 0.55s
    first = tone(880.0, 0.26)
    gap = [0.0] * int(RATE * 0.02)
    second = tone(1320.0, 0.34)
    samples = first + gap + second

    peak = max(abs(s) for s in samples) or 1.0
    scale = 0.85 / peak
    frames = b"".join(
        struct.pack("<h", int(max(-1.0, min(1.0, s * scale)) * 32767)) for s in samples
    )

    with wave.open(OUT, "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(RATE)
        wav.writeframes(frames)
    print("wrote", OUT, len(frames), "bytes", round(len(samples) / RATE, 2), "s")


if __name__ == "__main__":
    main()
