"""
효과음 8개와 배경음악 1곡을 합성합니다(외부 음원 없음).
배경음악: 느와르 재즈 느낌. 80 BPM, 8마디 반복(24초), A단조.
  워킹 베이스 + 로즈 피아노 화음 + 브러시 드럼 + 뮤트 트럼펫 멜로디. 끝과 처음이 자연스럽게 이어지도록
  마디를 넘는 소리 꼬리는 처음으로 되감아 섞습니다.
"""
import os
import wave

import numpy as np

RATE = 22050


def save(raw_dir, name, samples, peak=0.85):
    os.makedirs(raw_dir, exist_ok=True)
    samples = np.asarray(samples, dtype=np.float64)
    m = np.max(np.abs(samples)) or 1.0
    data = (samples / m * peak * 32767).astype("<i2")
    with wave.open(os.path.join(raw_dir, name + ".wav"), "w") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(RATE)
        f.writeframes(data.tobytes())


def t_axis(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def env(t, decay):
    return np.exp(-t / decay)


def note_hz(midi):
    return 440.0 * 2 ** ((midi - 69) / 12)


def lowpass(x, alpha):
    """아주 단순한 1차 저역 통과 필터(소리를 둥글게)."""
    y = np.zeros_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc += alpha * (v - acc)
        y[i] = acc
    return y


# ---------------------------------------------------------------- 효과음

def sfx(raw_dir):
    rnd = np.random.default_rng(1)
    t = t_axis(0.2)
    save(raw_dir, "sfx_shot", (rnd.uniform(-1, 1, t.size) * env(t, 0.03)
                               + np.sin(2 * np.pi * 120 * t) * env(t, 0.05) * 0.6), 0.6)
    t = t_axis(0.16)
    save(raw_dir, "sfx_hit", (np.sin(2 * np.pi * (90 - 240 * t) * t) + rnd.uniform(-0.3, 0.3, t.size)) * env(t, 0.04), 0.7)
    t = t_axis(0.25)
    f = np.where(t < 0.08, 1320, 1760)
    save(raw_dir, "sfx_coin", np.sin(2 * np.pi * f * t) * env(t % 0.08, 0.08) * env(t, 0.15), 0.5)
    t = t_axis(0.06)
    save(raw_dir, "sfx_spin", np.sin(2 * np.pi * 700 * t) * env(t, 0.01) + rnd.uniform(-0.3, 0.3, t.size) * env(t, 0.004), 0.6)
    # 승급: 밝게 올라가는 종소리 아르페지오
    t = t_axis(0.7)
    out = np.zeros_like(t)
    for k, midi in enumerate((69, 73, 76, 81)):
        start = int(k * 0.09 * RATE)
        tt = t[: t.size - start]
        tone = (np.sin(2 * np.pi * note_hz(midi) * tt) + 0.3 * np.sin(2 * np.pi * note_hz(midi) * 3 * tt)) * env(tt, 0.25)
        out[start:] += tone
    save(raw_dir, "sfx_promote", out, 0.6)
    # 한 줄 다시 돌리기: 아래로 휙 내려가는 바람 소리
    t = t_axis(0.35)
    noise = rnd.uniform(-1, 1, t.size)
    sweep = lowpass(noise, 0.25) * np.sin(np.pi * t / 0.35) + np.sin(2 * np.pi * (900 - 1800 * t) * t) * 0.3 * env(t, 0.1)
    save(raw_dir, "sfx_nudge", sweep, 0.6)
    # 보스 등장: 낮은 금관 두 음
    t = t_axis(0.9)
    saw = lambda hz, tt: 2 * ((hz * tt) % 1) - 1
    horn = np.where(t < 0.35, saw(note_hz(40), t), saw(note_hz(39), t)) * np.minimum(1, t * 30) * env(t, 0.5)
    save(raw_dir, "sfx_boss", lowpass(horn, 0.15), 0.8)
    # 치료: 부드러운 차임
    t = t_axis(0.4)
    chime = np.sin(2 * np.pi * note_hz(84) * t) * env(t, 0.15) + np.sin(2 * np.pi * note_hz(88) * t) * env(t, 0.2) * 0.6
    save(raw_dir, "sfx_heal", chime, 0.4)


# ---------------------------------------------------------------- 배경음악

def bgm(raw_dir):
    bpm = 80
    beat = 60 / bpm
    bars = 8
    total = int(RATE * beat * 4 * bars)
    mix = np.zeros(total)
    rnd = np.random.default_rng(7)

    def add(start_sec, samples, gain):
        start = int(start_sec * RATE)
        idx = (np.arange(samples.size) + start) % total  # 넘치는 꼬리는 곡 처음으로
        np.add.at(mix, idx, samples * gain)

    # 마디별 화음(A단조 재즈 진행): 근음 + 화음 구성음(MIDI)
    chords = [
        (45, (57, 60, 64, 67)),  # Am7
        (45, (57, 60, 64, 67)),
        (50, (57, 60, 62, 65)),  # Dm7
        (50, (57, 60, 62, 65)),
        (47, (57, 59, 62, 65)),  # Bm7b5
        (52, (56, 59, 62, 64)),  # E7
        (45, (57, 60, 64, 67)),  # Am7
        (52, (56, 59, 62, 65)),  # E7b9 느낌
    ]
    swing = beat * 2 / 3  # 스윙: 8분음표 뒤쪽이 늦게
    for bar, (root, chord) in enumerate(chords):
        bar_start = bar * 4 * beat
        # 워킹 베이스: 근음 → 3도 → 5도 → 다음 근음 쪽 반음 접근
        next_root = chords[(bar + 1) % bars][0]
        walk = [root, chord[1] - 12, chord[2] - 12, next_root + (1 if next_root < root else -1)]
        for k, midi in enumerate(walk):
            t = t_axis(beat * 0.95)
            hz = note_hz(midi - 12)
            tone = (np.sin(2 * np.pi * hz * t) + 0.4 * np.sin(2 * np.pi * hz * 2 * t)) * env(t, 0.35) * np.minimum(1, t * 200)
            add(bar_start + k * beat, tone, 0.55)
        # 로즈 피아노: 1박 길게, 2박 뒤쪽 짧게
        for start, length, gain in ((0, beat * 1.8, 0.18), (beat + swing, beat * 0.6, 0.12)):
            t = t_axis(length)
            tremolo = 1 + 0.25 * np.sin(2 * np.pi * 5 * t)
            tone = sum(np.sin(2 * np.pi * note_hz(m) * t) + 0.2 * np.sin(2 * np.pi * note_hz(m) * 2 * t) for m in chord)
            add(bar_start + start, tone * tremolo * env(t, length * 0.6) * np.minimum(1, t * 80), gain)
        # 드럼: 라이드 심벌(스윙) + 2·4박 브러시
        for k in range(4):
            for offset, g in ((0, 0.10), (swing, 0.06)):
                if offset and k % 2 == 0:
                    continue
                t = t_axis(0.12)
                hat = np.diff(rnd.uniform(-1, 1, t.size + 1)) * env(t, 0.03)
                add(bar_start + k * beat + offset, hat, g)
            if k in (1, 3):
                t = t_axis(0.3)
                brush = lowpass(rnd.uniform(-1, 1, t.size), 0.3) * env(t, 0.09)
                add(bar_start + k * beat, brush, 0.35)
    # 뮤트 트럼펫 멜로디: (시작 박, 길이 박, MIDI)
    melody = [
        (0, 1.5, 76), (1.67, 0.33, 74), (2, 2, 72),
        (5, 1, 69), (6, 1, 72), (7, 1, 74),
        (8, 1.5, 77), (9.67, 0.33, 76), (10, 2, 74),
        (13, 1, 72), (14, 2, 69),
        (16, 1, 71), (17, 1, 74), (18, 2, 77),
        (20, 1.5, 76), (21.67, 0.33, 74), (22, 2, 71),
        (24, 1, 72), (25, 1, 76), (26, 2, 81),
        (29, 1, 80), (30, 2, 76),
    ]
    for start, length, midi in melody:
        t = t_axis(length * beat)
        vib = 1 + 0.006 * np.sin(2 * np.pi * 5.5 * t) * np.minimum(1, t * 3)
        phase = 2 * np.pi * note_hz(midi) * np.cumsum(vib) / RATE
        tone = np.sin(phase) + 0.5 * np.sin(2 * phase) + 0.25 * np.sin(3 * phase)
        shape = np.minimum(1, t * 25) * np.minimum(1, (t[-1] - t) * 10 + 0.05)
        add(start * beat, lowpass(tone * shape, 0.2), 0.16)
    # 레코드판 잡음
    crackle = np.zeros(total)
    pops = rnd.integers(0, total, 120)
    crackle[pops] = rnd.uniform(-0.3, 0.3, pops.size)
    mix += crackle + rnd.uniform(-0.004, 0.004, total)
    save(raw_dir, "bgm_noir", mix, 0.7)


def generate(raw_dir):
    sfx(raw_dir)
    bgm(raw_dir)
