#!/usr/bin/env python3
"""Synthesize the original 24-second electronic track for the alien music disc.

Everything is generated from math and seeded noise; no existing recording or
sample is used.  The output is a 44.1 kHz stereo Ogg Vorbis file.

Usage:
    python tools/generate_alien_music.py
    python tools/generate_alien_music.py --output path/to/song.ogg
"""

from __future__ import annotations

import argparse
import shutil
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np


SR = 44100
DURATION = 24.0
BPM = 120.0
BEAT = 60.0 / BPM
BAR = 4.0 * BEAT
SEED = 20261221


def midi_hz(note: int) -> float:
    return 440.0 * 2.0 ** ((note - 69) / 12.0)


def triangle(phase: np.ndarray) -> np.ndarray:
    return 2.0 * np.abs(2.0 * (phase % 1.0) - 1.0) - 1.0


def fade_edges(signal: np.ndarray, attack: float = 0.004, release: float = 0.025) -> np.ndarray:
    tt = np.arange(signal.size, dtype=np.float64) / SR
    length = signal.size / SR
    envelope = np.minimum(1.0, tt / attack) * np.minimum(1.0, (length - tt) / release)
    return signal * np.clip(envelope, 0.0, 1.0)


def make_track() -> np.ndarray:
    rng = np.random.default_rng(SEED)
    n_samples = int(round(SR * DURATION))
    tt = np.arange(n_samples, dtype=np.float64) / SR
    mix = np.zeros((n_samples, 2), dtype=np.float64)

    def add(signal: np.ndarray, start: float, pan: float = 0.0, gain: float = 1.0) -> None:
        index = int(round(start * SR))
        if index >= n_samples:
            return
        count = min(signal.size, n_samples - index)
        angle = (pan + 1.0) * np.pi / 4.0
        mix[index:index + count, 0] += signal[:count] * np.cos(angle) * gain
        mix[index:index + count, 1] += signal[:count] * np.sin(angle) * gain

    # ------------------------------------------------------------------
    # 1. Deep drone: two slightly detuned saws under a D1 sub oscillator.
    # ------------------------------------------------------------------
    for channel, detune in enumerate((0.997, 1.003)):
        raw = 2.0 * ((midi_hz(38) * detune * tt + 0.17 * channel) % 1.0) - 1.0
        lowpass = np.convolve(raw, np.ones(64) / 64.0, mode="same")
        envelope = (1.0 - np.exp(-tt / 0.55)) * (0.64 + 0.22 * np.sin(2.0 * np.pi * tt / 8.0 - np.pi / 2.0))
        mix[:, channel] += 0.082 * lowpass * envelope

    sub = np.sin(2.0 * np.pi * midi_hz(26) * tt) * (1.0 - np.exp(-tt / 0.8))
    sub *= 0.70 + 0.20 * np.sin(2.0 * np.pi * tt / 8.0)
    mix += 0.064 * sub[:, None]

    # ------------------------------------------------------------------
    # 2. Bed of crackle/static.  The rise near bar 10 is a separate sweep.
    # ------------------------------------------------------------------
    static_envelope = np.interp(
        tt,
        [0.0, 0.6, 3.8, 4.2, 19.8, 20.2, 22.0, 24.0],
        [0.0, 0.036, 0.030, 0.021, 0.022, 0.032, 0.026, 0.018],
    )
    for channel in range(2):
        noise = rng.standard_normal(n_samples)
        bright = np.diff(noise, prepend=0.0)
        mix[:, channel] += 0.028 * bright * static_envelope

    # ------------------------------------------------------------------
    # 3. Drums: a 120 BPM groove with noise hats/claps and a synth kick.
    # ------------------------------------------------------------------
    def kick() -> np.ndarray:
        length = 0.34
        local = np.arange(int(length * SR), dtype=np.float64) / SR
        sweep = 46.0 + (168.0 - 46.0) * np.exp(-local / 0.026)
        phase = 2.0 * np.pi * np.cumsum(sweep) / SR
        body = np.sin(phase) * np.exp(-local / 0.105)
        click = rng.standard_normal(local.size) * np.exp(-local / 0.003) * 0.10
        return fade_edges(0.78 * body + click, 0.002, 0.02)

    def clap() -> np.ndarray:
        length = 0.28
        local = np.arange(int(length * SR), dtype=np.float64) / SR
        noise = rng.standard_normal(local.size)
        noise = noise - np.convolve(noise, np.ones(14) / 14.0, mode="same")
        envelope = np.zeros(local.size, dtype=np.float64)
        for offset, strength in ((0.0, 1.0), (0.012, 0.72), (0.027, 0.58)):
            shifted = local - offset
            envelope += np.where(shifted >= 0.0, np.exp(-np.maximum(shifted, 0.0) / 0.055), 0.0) * strength
        tone = np.sin(2.0 * np.pi * 190.0 * local) * np.exp(-local / 0.045) * 0.22
        return fade_edges(0.52 * noise * envelope + tone, 0.002, 0.025)

    def hat(length: float = 0.065) -> np.ndarray:
        local = np.arange(int(length * SR), dtype=np.float64) / SR
        noise = rng.standard_normal(local.size)
        bright = np.diff(noise, prepend=0.0)
        return fade_edges(bright * np.exp(-local / 0.017), 0.001, 0.008)

    groove_bars = list(range(2, 6)) + list(range(6, 10)) + [11]
    for bar in groove_bars:
        bar_start = bar * BAR
        for beat in range(4):
            add(kick(), bar_start + beat * BEAT, gain=0.73)
        for beat in (1, 3):
            add(clap(), bar_start + beat * BEAT, pan=(-0.08 if beat == 1 else 0.08), gain=0.46)
        for eighth in range(8):
            gain = 0.15 if eighth % 2 else 0.09
            add(hat(), bar_start + eighth * BEAT / 2.0, pan=0.25 if eighth % 2 else -0.22, gain=gain)

    # Short rolls leading into the breakdown and the final bar.
    for start, gain in ((19.50, 0.17), (19.625, 0.20), (19.75, 0.24), (19.875, 0.28), (21.875, 0.23)):
        add(hat(0.085), start, pan=0.2, gain=gain)

    # ------------------------------------------------------------------
    # 4. Bit-crushed bass riff.  Each bar has its own root.
    # ------------------------------------------------------------------
    bass_roots = {2: 38, 3: 38, 4: 41, 5: 36, 6: 38, 7: 41, 8: 43, 9: 45, 11: 38}
    bass_offsets = (0, 0, 12, 0, 7, 0, -5, 3)

    def bass_note(note: int, duration: float) -> np.ndarray:
        local = np.arange(int(duration * SR), dtype=np.float64) / SR
        frequency = midi_hz(note)
        phase = frequency * local
        raw = 0.68 * (2.0 * (phase % 1.0) - 1.0) + 0.25 * np.sign(np.sin(2.0 * np.pi * phase))
        smooth = np.convolve(raw, np.ones(24) / 24.0, mode="same")
        crushed = np.round(smooth * 10.0) / 10.0
        envelope = (1.0 - np.exp(-local / 0.006)) * np.exp(-local / 0.16)
        return fade_edges(np.tanh(crushed * 1.35) * envelope, 0.003, 0.035)

    for bar, root in bass_roots.items():
        for step, offset in enumerate(bass_offsets):
            note = bass_note(root + offset, 0.205)
            start = bar * BAR + step * BEAT / 2.0
            gain = 0.58 if step in (0, 3, 6) else 0.46
            add(note, start, pan=0.0, gain=gain)

    # ------------------------------------------------------------------
    # 5. FM/triangle lead: an original motif with dotted-eighth echoes.
    # ------------------------------------------------------------------
    motif_a = [62, 69, 65, 72, 74, 69, 72, 65, 62, 69, 76, 72, 74, 72, 69, 65]
    motif_b = [65, 72, 69, 74, 77, 72, 74, 69, 65, 72, 81, 77, 76, 74, 72, 69]
    motif_break = [81, 77, 76, 74, 72, 69, 72, 65, 69, 65, 74, 72, 77, 76, 81, 77]
    intro = [62, 69, 74, 81, 77, 72, 69, 74]

    def lead_note(note: int) -> np.ndarray:
        local = np.arange(int(0.125 * SR), dtype=np.float64) / SR
        frequency = midi_hz(note)
        phase = 2.0 * np.pi * frequency * local
        gliding_fm = np.sin(phase + 1.15 * np.exp(-local * 22.0) * np.sin(phase * 2.005))
        tri = triangle(frequency * local)
        raw = 0.58 * gliding_fm + 0.38 * tri
        crushed = np.round(raw * 18.0) / 18.0
        envelope = (1.0 - np.exp(-local / 0.003)) * np.exp(-local / 0.062)
        return fade_edges(crushed * envelope, 0.002, 0.022)

    def lead_bar(bar: float, notes: list[int], gain: float, echoes: bool = True) -> None:
        for step, note in enumerate(notes):
            pan = 0.44 * np.sin(step * 2.1)
            start = bar * BAR + step * BEAT / 4.0
            signal = lead_note(note)
            add(signal, start, pan=pan, gain=gain)
            if echoes:
                add(signal, start + 0.375, pan=-pan, gain=gain * 0.28)
                add(signal, start + 0.75, pan=pan * 0.5, gain=gain * 0.12)

    for bar, note in enumerate(intro):
        add(lead_note(note), 1.0 + bar * BEAT / 2.0, pan=0.42 * np.sin(bar * 1.7), gain=0.24)
        add(lead_note(note), 1.0 + bar * BEAT / 2.0 + 0.375, pan=-0.3, gain=0.075)

    for bar in range(2, 6):
        lead_bar(bar, motif_a, 0.32)
    for bar in range(6, 10):
        lead_bar(bar, motif_b, 0.31)
    lead_bar(10, motif_break, 0.29)
    lead_bar(11, motif_a, 0.34)

    # ------------------------------------------------------------------
    # 6. Radio-static riser over bar 10: noise multiplied by a rising carrier.
    # ------------------------------------------------------------------
    sweep_length = BAR
    local = np.arange(int(sweep_length * SR), dtype=np.float64) / SR
    carrier_hz = 330.0 + (5200.0 - 330.0) * (local / sweep_length) ** 1.8
    carrier_phase = 2.0 * np.pi * np.cumsum(carrier_hz) / SR
    riser_envelope = (local / sweep_length) ** 1.6 * np.minimum(1.0, (sweep_length - local) / 0.018)
    for channel, pan in enumerate((-0.55, 0.55)):
        noise = rng.standard_normal(local.size)
        signal = noise * np.sin(carrier_phase + channel * 0.35) * riser_envelope
        add(signal, 10 * BAR, pan=pan, gain=0.36)

    # A reversed-feeling chirp lands on the final bar.
    chirp_length = 0.55
    local = np.arange(int(chirp_length * SR), dtype=np.float64) / SR
    chirp_freq = 2800.0 * (180.0 / 2800.0) ** (local / chirp_length)
    chirp_phase = 2.0 * np.pi * np.cumsum(chirp_freq) / SR
    chirp = np.sin(chirp_phase) * np.exp(-local / 0.16) * (1.0 - np.exp(-local / 0.003))
    add(chirp, 11 * BAR - 0.08, pan=-0.15, gain=0.09)
    add(chirp, 11 * BAR - 0.08 + 0.125, pan=0.24, gain=0.055)

    # ------------------------------------------------------------------
    # 7. Master: soft saturation, normalisation and clean edge fades.
    # ------------------------------------------------------------------
    mix = np.tanh(mix * 1.12)
    peak = float(np.max(np.abs(mix)))
    if peak > 0.0:
        mix *= 0.91 / peak
    edge_in = np.minimum(1.0, tt / 0.06)
    edge_out = np.clip((DURATION - tt) / 0.35, 0.0, 1.0) ** 1.5
    mix *= (edge_in * edge_out)[:, None]
    return np.clip(mix, -1.0, 1.0)


def write_wav(path: Path, stereo: np.ndarray) -> None:
    pcm = np.round(stereo * 32767.0).astype("<i2")
    with wave.open(str(path), "wb") as handle:
        handle.setnchannels(2)
        handle.setsampwidth(2)
        handle.setframerate(SR)
        handle.writeframes(pcm.tobytes())


def main() -> None:
    repo = Path(__file__).resolve().parents[1]
    default_output = repo / "kubejs" / "assets" / "kubejs" / "sounds" / "deep_space_static.ogg"
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=default_output, help="Ogg Vorbis output path")
    args = parser.parse_args()
    ffmpeg = shutil.which("ffmpeg")
    if ffmpeg is None:
        raise SystemExit("ffmpeg is required to encode Ogg Vorbis")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    stereo = make_track()
    with tempfile.TemporaryDirectory(prefix="alien_music_") as temporary:
        wav_path = Path(temporary) / "deep_space_static.wav"
        write_wav(wav_path, stereo)
        subprocess.run(
            [
                ffmpeg,
                "-y",
                "-hide_banner",
                "-loglevel",
                "error",
                "-i",
                str(wav_path),
                "-map_metadata",
                "-1",
                "-c:a",
                "libvorbis",
                "-q:a",
                "6",
                "-ar",
                str(SR),
                "-ac",
                "2",
                "-metadata",
                "title=Deep-Space Static (KubeJS Synth)",
                str(args.output),
            ],
            check=True,
        )
    print(f"Wrote {args.output} ({args.output.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
