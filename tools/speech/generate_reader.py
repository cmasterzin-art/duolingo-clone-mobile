"""Render the Reader's existing, aligned passages using the same offline voices as the stories."""
import hashlib
import json
import os
import re
import tempfile
from pathlib import Path

import imageio_ffmpeg
import torch
from kokoro import KPipeline

from generate_kokoro import MODEL_ID, VOICE_PROFILES, encode_m4a, write_pcm16_wav
from generate_radio import ROOT, synthesize

STORIES = ROOT / "java/br/app/lingo/domain/learning/LearningScenarios.kt"
TRACKS = ROOT / "assets/reader"


def scripts():
    source = STORIES.read_text(encoding="utf-8")
    rows = re.split(r"\n    Story\(\s*", source)[1:]
    assert len(rows) == 24
    for row in rows:
        key, course, _, target, translation = map(json.loads, re.findall(r'"(?:\\.|[^"\\])*"', row)[:5])
        assert key.startswith(f"story-{course}-")
        parts = re.split(r"(?<=[.!?])\s+", target.strip())
        assert len(parts) == len(re.split(r"(?<=[.!?])\s+", translation.strip())), key
        yield key, course, parts


def main():
    torch.set_num_threads(min(os.cpu_count() or 2, 3))
    torch.manual_seed(153)
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    pipelines = {}
    made = set()
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / "passage.wav"
        for key, course, parts in scripts():
            profile = VOICE_PROFILES[course]
            if course not in pipelines:
                pipelines[course] = KPipeline(lang_code=profile["lang_code"], repo_id=MODEL_ID, device="cpu")
            directory = TRACKS / course
            directory.mkdir(parents=True, exist_ok=True)
            for part in parts:
                name = hashlib.sha256(part.encode("utf-8")).hexdigest()[:24] + ".m4a"
                track = directory / name
                if track in made:
                    continue
                pcm = synthesize(pipelines[course], part, profile["default"])
                write_pcm16_wav(wav, pcm)
                encode_m4a(ffmpeg, wav, track)
                made.add(track)
            print(key, len(parts), len(made), flush=True)
    assert set(TRACKS.glob("*/*.m4a")) == made, "Remove outdated Reader files before packaging"


if __name__ == "__main__":
    main()
