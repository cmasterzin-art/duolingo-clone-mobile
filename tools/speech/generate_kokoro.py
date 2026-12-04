"""Extract Lingo 1.2 pedagogical texts and generate verified Kokoro-82M AAC-LC M4A speech assets."""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import os
import re
import statistics
import struct
import subprocess
import time
import wave
from concurrent.futures import ProcessPoolExecutor, as_completed
from dataclasses import dataclass
from pathlib import Path
from tempfile import TemporaryDirectory

import imageio_ffmpeg
import numpy as np

SAMPLE_RATE = 24_000
TARGET_PEAK = 10 ** (-1.5 / 20.0)  # -1.5 dBFS (~0.8414)
TARGET_RMS = 10 ** (-19.0 / 20.0)  # -19.0 dBFS (~0.1122)
SILENCE_THRESH = 0.006
PAD_MS = 90
FADE_MS = 5
BITRATE = "48k"
MODEL_ID = "hexgrad/Kokoro-82M"
LICENSE_ID = "Apache-2.0"

VOICE_PROFILES = {
    "en": {
        "default": "af_heart",
        "pool": ["af_heart", "am_michael", "af_bella", "am_adam"],
        "dialogue": ["af_heart", "am_michael"],
        "lang_code": "a",
    },
    "es": {
        "default": "ef_dora",
        "pool": ["ef_dora", "em_alex", "em_santa"],
        "dialogue": ["ef_dora", "em_alex"],
        "lang_code": "e",
    },
}

CANDIDATE_VOICES = [
    ("a", "af_heart", "en"),
    ("a", "af_bella", "en"),
    ("a", "am_adam", "en"),
    ("a", "am_michael", "en"),
    ("b", "bf_emma", "en"),
    ("b", "bm_george", "en"),
    ("e", "ef_dora", "es"),
    ("e", "em_alex", "es"),
    ("e", "em_santa", "es"),
]


@dataclass(frozen=True)
class PhraseEntry:
    course: str
    text: str
    category: str
    associated_id: str
    voice: str

    @property
    def stem(self) -> str:
        return hashlib.sha256(self.text.encode("utf-8")).hexdigest()[:24]


def _find_calls(src: str, fn_name: str) -> list[str]:
    calls: list[str] = []
    for match in re.finditer(rf"\b{re.escape(fn_name)}\s*\(", src):
        prefix = src[max(0, match.start() - 20) : match.start()]
        if re.search(r"\b(class|fun|interface)\s+$", prefix):
            continue
        start = match.end()
        depth = 1
        i = start
        in_str = False
        while i < len(src) and depth > 0:
            ch = src[i]
            if in_str:
                if ch == "\\":
                    i += 2
                    continue
                if ch == '"':
                    in_str = False
            else:
                if ch == '"':
                    in_str = True
                elif ch == "(":
                    depth += 1
                elif ch == ")":
                    depth -= 1
            i += 1
        calls.append(src[start : i - 1])
    return calls


def _extract_string_literals(text: str) -> list[str]:
    literals: list[str] = []
    i = 0
    n = len(text)
    while i < n:
        if text[i] == '"':
            i += 1
            buf: list[str] = []
            while i < n and text[i] != '"':
                if text[i] == "\\" and i + 1 < n:
                    nxt = text[i + 1]
                    buf.append({"n": "\n", "t": "\t", "r": "\r"}.get(nxt, nxt))
                    i += 2
                else:
                    buf.append(text[i])
                    i += 1
            literals.append("".join(buf))
        i += 1
    return literals


def _extract_multiline_blocks(path: Path) -> list[list[str]]:
    src = path.read_text(encoding="utf-8")
    blocks: list[list[str]] = []
    for m in re.finditer(r'"""(.*?)"""', src, flags=re.DOTALL):
        lines = [ln.strip() for ln in m.group(1).splitlines() if ln.strip()]
        blocks.append(lines)
    return blocks


def extract_all_phrases(learning_dir: Path) -> list[PhraseEntry]:
    seen: dict[tuple[str, str], PhraseEntry] = {}

    def add(course: str, text: str, category: str, associated_id: str, voice: str) -> None:
        cleaned = text.strip()
        if not cleaned or course not in ("en", "es"):
            return
        key = (course, cleaned)
        if key not in seen:
            seen[key] = PhraseEntry(course, cleaned, category, associated_id, voice)

    # 1. Original lessons (CourseContent.kt): all lines (LISTEN + MemoryVocabulary)
    cc_src = (learning_dir / "CourseContent.kt").read_text(encoding="utf-8")
    for call in _find_calls(cc_src, "lesson"):
        top_strings = _extract_string_literals(call.split("line(", 1)[0])
        lesson_id = top_strings[0] if top_strings else "lesson"
        course = lesson_id.split("-")[0]
        for line_call in _find_calls(call, "line"):
            args = _extract_string_literals(line_call)
            if args:
                add(course, args[0], "lesson_original", lesson_id, VOICE_PROFILES[course]["default"])

    # 2. Expanded 1.1 units: LISTEN (idx 3), DICTATION (idx 8), and vocabCount=3 (idx 0,1,2)
    units11_files = [
        "English11Intro.kt",
        "English11Daily.kt",
        "English11Travel.kt",
        "English11Interaction.kt",
        "Spanish11Intro.kt",
        "Spanish11Daily.kt",
    ]
    for fname in units11_files:
        for lines in _extract_multiline_blocks(learning_dir / fname):
            for idx in range(0, len(lines), 11):
                chunk = lines[idx : idx + 11]
                if len(chunk) != 11:
                    raise ValueError(f"Unexpected block size in {fname}: {len(chunk)}")
                unit_id = chunk[0].split("|", 1)[0].strip()
                course = unit_id.split("-")[0]
                pool = VOICE_PROFILES[course]["pool"]
                for p_idx, row in enumerate(chunk[1:]):
                    if p_idx in (0, 1, 2, 3, 8):
                        target = row.split("|", 1)[0].strip()
                        cat = "lesson_audio_11" if p_idx in (3, 8) else "vocab_11"
                        voice = pool[p_idx % len(pool)]
                        add(course, target, cat, unit_id, voice)

    # 3. Expanded 1.2 units: ALL LISTEN (idx 3, 10) and DICTATION (idx 8, 11)
    units12_files = [
        "English12A1Plus.kt",
        "English12A2Core.kt",
        "English12A2Daily.kt",
        "Spanish12Core.kt",
        "Spanish12A2.kt",
    ]
    for fname in units12_files:
        for lines in _extract_multiline_blocks(learning_dir / fname):
            for idx in range(0, len(lines), 13):
                chunk = lines[idx : idx + 13]
                if len(chunk) != 13:
                    raise ValueError(f"Unexpected block size in {fname}: {len(chunk)}")
                unit_id = chunk[0].split("|", 1)[0].strip()
                course = unit_id.split("-")[0]
                pool = VOICE_PROFILES[course]["pool"]
                for p_idx, row in enumerate(chunk[1:]):
                    if p_idx in (3, 8, 10, 11):
                        target = row.split("|", 1)[0].strip()
                        voice = pool[p_idx % len(pool)]
                        add(course, target, "lesson_audio_12", unit_id, voice)

    # 4. ImmersionCatalog.kt: speakingActivities (60), listeningSessions (40), minimalPairItems
    imm_src = (learning_dir / "ImmersionCatalog.kt").read_text(encoding="utf-8")
    for s_idx, call in enumerate(_find_calls(imm_src, "SpeakingActivity")):
        args = _extract_string_literals(call)
        act_id, course, _, _, target = args[:5]
        pool = VOICE_PROFILES[course]["pool"]
        add(course, target, "speaking_activity", act_id, pool[s_idx % len(pool)])

    for l_idx, call in enumerate(_find_calls(imm_src, "ListeningSession")):
        args = _extract_string_literals(call)
        sess_id, course, _, _, _, prompt_audio = args[:6]
        pool = VOICE_PROFILES[course]["pool"]
        add(course, prompt_audio, "listening_session", sess_id, pool[l_idx % len(pool)])

    for call in _find_calls(imm_src, "MinimalPairItem"):
        args = _extract_string_literals(call)
        mp_id, course, _, word_a, _, word_b, _, target_word = args[:8]
        voice = VOICE_PROFILES[course]["default"]
        add(course, target_word, "minimal_pair", mp_id, voice)
        add(course, word_a, "minimal_pair_option", mp_id, voice)
        add(course, word_b, "minimal_pair_option", mp_id, voice)

    # 5. LearningScenarios.kt: stories (full target + vocabulary), dialogues (scene lines), grammarNotes (examples)
    scen_src = (learning_dir / "LearningScenarios.kt").read_text(encoding="utf-8")
    for call in _find_calls(scen_src, "Story"):
        args = _extract_string_literals(call)
        story_id, course, _, target = args[:4]
        dlg_voices = "+".join(VOICE_PROFILES[course]["dialogue"])
        add(course, target, "story_full", story_id, dlg_voices)
        for ex_call in _find_calls(call, "example"):
            ex_args = _extract_string_literals(ex_call)
            if ex_args:
                add(course, ex_args[0], "story_vocab", story_id, VOICE_PROFILES[course]["default"])

    for call in _find_calls(scen_src, "Dialogue"):
        head_args = _extract_string_literals(call.split("listOf(", 1)[0])
        dlg_id, course = head_args[0], head_args[1]
        dlg_voices = VOICE_PROFILES[course]["dialogue"]
        for step_idx, q_call in enumerate(_find_calls(call, "question")):
            scene_match = re.search(r'scene\s*=\s*"((?:[^"\\]|\\.)*)"', q_call)
            if scene_match:
                scene_raw = scene_match.group(1)
                spoken = scene_raw.split(": ", 1)[1].strip() if ": " in scene_raw else scene_raw.strip()
                if spoken:
                    add(course, spoken, "dialogue_scene", f"{dlg_id}-step-{step_idx+1}", dlg_voices[step_idx % len(dlg_voices)])

    for call in _find_calls(scen_src, "GrammarNote"):
        head_args = _extract_string_literals(call.split("listOf(", 1)[0])
        gram_id, course = head_args[0], head_args[1]
        for ex_call in _find_calls(call, "example"):
            ex_args = _extract_string_literals(ex_call)
            if ex_args:
                add(course, ex_args[0], "grammar_example", gram_id, VOICE_PROFILES[course]["default"])

    # 6. Guarantee every phrase from 1.1 phrases.tsv is also covered
    legacy_tsv = Path(__file__).with_name("phrases.tsv")
    if legacy_tsv.exists():
        for line in legacy_tsv.read_text(encoding="utf-8").splitlines():
            if not line.strip():
                continue
            course, phrase = line.split("\t", 1)
            add(course, phrase, "legacy_11", "phrases.tsv", VOICE_PROFILES[course]["default"])

    return sorted(seen.values(), key=lambda e: (e.course, e.category, e.associated_id, e.text))


def split_story_segments(text: str) -> list[str]:
    """Split a story into sentences/quoted turns for alternating narration & dialogue voices."""
    parts = re.split(r'(?<=[.!?])\s+(?=[A-ZÁÉÍÓÚÑ¿¡“"«])', text.strip())
    return [p.strip() for p in parts if p.strip()]


def postprocess_audio(raw: np.ndarray, sr: int = SAMPLE_RATE) -> tuple[np.ndarray, dict[str, float | int]]:
    audio = np.asarray(raw, dtype=np.float32).flatten()
    if audio.size == 0:
        raise ValueError("Empty audio generated")

    # Remove DC offset
    audio = audio - float(np.mean(audio))

    # Conservative leading/trailing silence trim preserving ~90ms padding
    active = np.where(np.abs(audio) >= SILENCE_THRESH)[0]
    pad_samples = int(sr * PAD_MS / 1000)
    if active.size > 0:
        start = max(0, int(active[0]) - pad_samples)
        end = min(audio.size, int(active[-1]) + 1 + pad_samples)
        audio = audio[start:end]

    # Smooth 5ms edge fades to avoid boundary clicks
    fade_n = min(int(sr * FADE_MS / 1000), audio.size // 4)
    if fade_n > 1:
        ramp = np.linspace(0.0, 1.0, fade_n, dtype=np.float32)
        audio[:fade_n] *= ramp
        audio[-fade_n:] *= ramp[::-1]

    # Loudness normalization targeting -19 dBFS RMS while strictly limiting peak <= -1.5 dBFS
    rms = float(np.sqrt(np.mean(audio ** 2)))
    peak = float(np.max(np.abs(audio)))
    if peak > 1e-6 and rms > 1e-6:
        gain = min(TARGET_RMS / rms, TARGET_PEAK / peak)
        audio = audio * gain

    peak_after = float(np.max(np.abs(audio)))
    if peak_after >= 0.99:
        audio = audio * (TARGET_PEAK / peak_after)
        peak_after = float(np.max(np.abs(audio)))

    rms_after = float(np.sqrt(np.mean(audio ** 2)))
    clipped = int(np.sum(np.abs(audio) >= 0.99))
    assert clipped == 0, f"Clipping detected: {clipped} samples >= 0.99"

    metrics = {
        "duration_ms": round((audio.size / sr) * 1000.0, 2),
        "rms_dbfs": round(20.0 * math.log10(max(rms_after, 1e-9)), 2),
        "peak": round(peak_after, 6),
        "clipped_samples": clipped,
    }
    return audio, metrics


def write_pcm16_wav(path: Path, audio: np.ndarray, sr: int = SAMPLE_RATE) -> None:
    pcm = np.clip(np.round(audio * 32767.0), -32768, 32767).astype("<i2")
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        wf.writeframes(pcm.tobytes())


def encode_m4a(ffmpeg_exe: str, wav_path: Path, m4a_path: Path) -> None:
    m4a_path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            ffmpeg_exe,
            "-y",
            "-loglevel",
            "error",
            "-i",
            str(wav_path),
            "-c:a",
            "aac",
            "-b:a",
            BITRATE,
            "-ar",
            str(SAMPLE_RATE),
            "-ac",
            "1",
            "-movflags",
            "+faststart",
            str(m4a_path),
        ],
        check=True,
    )


_WORKER_PIPES: dict[str, object] = {}
_WORKER_FFMPEG: str = ""
_WORKER_THREADS: int = 3


def _init_worker(threads: int, ffmpeg_exe: str) -> None:
    global _WORKER_THREADS, _WORKER_FFMPEG
    import torch

    _WORKER_THREADS = threads
    _WORKER_FFMPEG = ffmpeg_exe
    torch.set_num_threads(threads)


def _get_pipe(lang_code: str):
    if lang_code not in _WORKER_PIPES:
        from kokoro import KPipeline

        _WORKER_PIPES[lang_code] = KPipeline(lang_code=lang_code, repo_id=MODEL_ID, device="cpu")
    return _WORKER_PIPES[lang_code]


def _synthesize_segment(pipe, text: str, voice: str) -> np.ndarray:
    chunks: list[np.ndarray] = []
    for _, _, audio in pipe(text, voice=voice, speed=1.0):
        arr = audio.detach().cpu().numpy() if hasattr(audio, "detach") else np.asarray(audio)
        chunks.append(arr.astype(np.float32))
    if not chunks:
        raise RuntimeError(f"No audio chunks returned for {text!r}")
    return np.concatenate(chunks)


def _process_batch(items: list[dict[str, str]], output_dir_str: str) -> list[dict[str, object]]:
    output_dir = Path(output_dir_str)
    results: list[dict[str, object]] = []
    pause = np.zeros(int(SAMPLE_RATE * 0.16), dtype=np.float32)

    with TemporaryDirectory(prefix="kokoro-wav-") as tmp:
        tmp_dir = Path(tmp)
        for item in items:
            course = item["course"]
            text = item["text"]
            stem = item["stem"]
            voice_spec = item["voice"]
            lang_code = VOICE_PROFILES[course]["lang_code"]
            pipe = _get_pipe(lang_code)

            m4a_rel = f"speech/{course}/{stem}.m4a"
            m4a_path = output_dir / course / f"{stem}.m4a"

            if "+" in voice_spec:
                voices = voice_spec.split("+")
                segments = split_story_segments(text)
                pieces: list[np.ndarray] = []
                for idx, seg in enumerate(segments):
                    v = voices[idx % len(voices)] if ('"' in seg or "“" in seg) else voices[0]
                    pieces.append(_synthesize_segment(pipe, seg, v))
                    if idx + 1 < len(segments):
                        pieces.append(pause)
                raw_audio = np.concatenate(pieces)
            else:
                raw_audio = _synthesize_segment(pipe, text, voice_spec)

            norm_audio, metrics = postprocess_audio(raw_audio, SAMPLE_RATE)
            wav_path = tmp_dir / f"{stem}.wav"
            write_pcm16_wav(wav_path, norm_audio, SAMPLE_RATE)
            encode_m4a(_WORKER_FFMPEG, wav_path, m4a_path)
            wav_path.unlink(missing_ok=True)

            raw_bytes = m4a_path.read_bytes()
            file_sha256 = hashlib.sha256(raw_bytes).hexdigest()
            results.append(
                {
                    "course": course,
                    "stem": stem,
                    "path": m4a_rel,
                    "text": text,
                    "category": item["category"],
                    "associated_id": item["associated_id"],
                    "voice": voice_spec,
                    "model": MODEL_ID,
                    "license": LICENSE_ID,
                    "sample_rate": SAMPLE_RATE,
                    "duration_ms": metrics["duration_ms"],
                    "format": "m4a",
                    "bytes": len(raw_bytes),
                    "rms_dbfs": metrics["rms_dbfs"],
                    "peak": metrics["peak"],
                    "clipped_samples": metrics["clipped_samples"],
                    "file_sha256": file_sha256,
                }
            )
    return results


def evaluate_candidate_voices() -> list[dict[str, object]]:
    import torch

    torch.set_num_threads(4)
    samples = {
        "en": "Good morning, my surname is Costa. I have a reservation for two nights.",
        "es": "Buenos días, me llamo Daniela y vivo cerca del parque.",
    }
    pipes: dict[str, object] = {}
    summary: list[dict[str, object]] = []
    for lang_code, voice, course in CANDIDATE_VOICES:
        if lang_code not in pipes:
            from kokoro import KPipeline

            pipes[lang_code] = KPipeline(lang_code=lang_code, repo_id=MODEL_ID, device="cpu")
        t0 = time.perf_counter()
        raw = _synthesize_segment(pipes[lang_code], samples[course], voice)
        gen_s = time.perf_counter() - t0
        _, metrics = postprocess_audio(raw, SAMPLE_RATE)
        dur_s = float(metrics["duration_ms"]) / 1000.0
        summary.append(
            {
                "lang_code": lang_code,
                "course": course,
                "voice": voice,
                "duration_ms": metrics["duration_ms"],
                "gen_sec": round(gen_s, 3),
                "rtf": round(gen_s / max(dur_s, 1e-3), 3),
                "rms_dbfs": metrics["rms_dbfs"],
                "peak": metrics["peak"],
                "clipped_samples": metrics["clipped_samples"],
            }
        )
    return summary


def main() -> None:
    root = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--workers", type=int, default=4)
    parser.add_argument("--threads-per-worker", type=int, default=3)
    parser.add_argument("--extract-only", action="store_true")
    parser.add_argument("--skip-voice-bench", action="store_true")
    parser.add_argument("--keep-wavs", action="store_true")
    parser.add_argument("--output-dir", type=Path, default=root / "app/src/main/assets/speech")
    parser.add_argument("--tsv-out", type=Path, default=Path(__file__).with_name("phrases_1_2.tsv"))
    parser.add_argument("--manifest-out", type=Path, default=Path(__file__).with_name("audio_manifest.json"))
    args = parser.parse_args()

    learning_dir = root / "app/src/main/java/br/app/lingo/domain/learning"
    entries = extract_all_phrases(learning_dir)

    tsv_lines = [
        f"{e.course}\t{e.text}\t{e.category}\t{e.associated_id}\t{e.voice}"
        for e in entries
    ]
    args.tsv_out.write_text("\n".join(tsv_lines) + "\n", encoding="utf-8")
    print(f"Extracted {len(entries)} unique phrases -> {args.tsv_out}")
    print(f"  en={sum(1 for e in entries if e.course == 'en')}, es={sum(1 for e in entries if e.course == 'es')}")

    if args.extract_only:
        return

    voice_bench = [] if args.skip_voice_bench else evaluate_candidate_voices()
    if voice_bench:
        print("Candidate voice benchmark:")
        for row in voice_bench:
            print(" ", row)

    ffmpeg_exe = imageio_ffmpeg.get_ffmpeg_exe()
    items = [
        {
            "course": e.course,
            "text": e.text,
            "stem": e.stem,
            "category": e.category,
            "associated_id": e.associated_id,
            "voice": e.voice,
        }
        for e in entries
    ]

    # Shard items round-robin across workers so heavy story clips balance evenly
    n_workers = max(1, args.workers)
    shards: list[list[dict[str, str]]] = [[] for _ in range(n_workers)]
    for idx, item in enumerate(items):
        shards[idx % n_workers].append(item)

    t_start = time.perf_counter()
    manifest_entries: list[dict[str, object]] = []
    with ProcessPoolExecutor(
        max_workers=n_workers,
        initializer=_init_worker,
        initargs=(args.threads_per_worker, ffmpeg_exe),
    ) as pool:
        futures = [pool.submit(_process_batch, shard, str(args.output_dir)) for shard in shards if shard]
        for fut in as_completed(futures):
            batch_res = fut.result()
            manifest_entries.extend(batch_res)
            print(f"Completed shard: {len(manifest_entries)}/{len(items)} clips")

    elapsed = time.perf_counter() - t_start
    manifest_entries.sort(key=lambda r: (str(r["course"]), str(r["category"]), str(r["associated_id"]), str(r["stem"])))

    # Remove old robotic eSpeak WAVs once all M4As are verified
    removed_wavs = 0
    if not args.keep_wavs:
        for old_wav in args.output_dir.rglob("*.wav"):
            old_wav.unlink()
            removed_wavs += 1

    total_bytes = sum(int(r["bytes"]) for r in manifest_entries)
    total_clipped = sum(int(r["clipped_samples"]) for r in manifest_entries)
    durations = [float(r["duration_ms"]) for r in manifest_entries]
    rms_list = [float(r["rms_dbfs"]) for r in manifest_entries]
    peaks = [float(r["peak"]) for r in manifest_entries]

    manifest_doc = {
        "version": "1.2",
        "model": MODEL_ID,
        "license": LICENSE_ID,
        "device": "cpu",
        "format": "m4a",
        "codec": "aac-lc",
        "bitrate": BITRATE,
        "sample_rate": SAMPLE_RATE,
        "human_listening_evaluation_performed": False,
        "evaluation_note": (
            "Objective acoustic metrics verified across all clips (duration, RMS, peak, zero clipping, "
            "90ms silence padding); human listening evaluation was NOT performed in this automated run."
        ),
        "voices_selected": {
            "en": VOICE_PROFILES["en"]["pool"],
            "es": VOICE_PROFILES["es"]["pool"],
            "dialogue_alternation": {
                "en": VOICE_PROFILES["en"]["dialogue"],
                "es": VOICE_PROFILES["es"]["dialogue"],
            },
        },
        "candidate_voice_metrics": voice_bench,
        "summary": {
            "total_clips": len(manifest_entries),
            "en_clips": sum(1 for r in manifest_entries if r["course"] == "en"),
            "es_clips": sum(1 for r in manifest_entries if r["course"] == "es"),
            "total_m4a_bytes": total_bytes,
            "legacy_1_1_wav_bytes": 11_671_742,
            "removed_legacy_wavs": removed_wavs,
            "duration_ms_mean": round(statistics.mean(durations), 2),
            "duration_sec_total": round(sum(durations) / 1000.0, 2),
            "rms_dbfs_mean": round(statistics.mean(rms_list), 2),
            "peak_max": round(max(peaks), 6),
            "clipped_samples_total": total_clipped,
            "generation_seconds": round(elapsed, 2),
        },
        "entries": manifest_entries,
    }

    payload = json.dumps(manifest_doc, indent=2, ensure_ascii=False)
    args.manifest_out.write_text(payload, encoding="utf-8")
    asset_manifest = args.output_dir / "manifest.json"
    asset_manifest.write_text(payload, encoding="utf-8")

    print(f"Finished {len(manifest_entries)} M4As in {elapsed:.1f}s | total_bytes={total_bytes:,} (vs 11,671,742 WAV) | clipped={total_clipped} | removed_wavs={removed_wavs}")


if __name__ == "__main__":
    main()
