"""Render the bundled, original Lingo phrases using eSpeak NG 1.52.0."""
from __future__ import annotations

import argparse
import hashlib
import os
from pathlib import Path
import struct
import subprocess
import wave
from tempfile import TemporaryDirectory

VOICES = {"en": "en-us", "es": "es"}


def read_manifest(path: Path) -> list[tuple[str, str]]:
    rows = []
    for line in path.read_text(encoding="utf-8").splitlines():
        language, phrase = line.split("\t", 1)
        if language not in VOICES or not phrase or (language, phrase) in rows:
            raise ValueError("Invalid phrase manifest entry")
        rows.append((language, phrase))
    return rows


def render(binary: Path, rows: list[tuple[str, str]], destination: Path) -> None:
    environment = dict(os.environ, ESPEAK_DATA_PATH=str(binary.parent))
    with TemporaryDirectory(prefix="lingo-speech-") as temp:
        text = Path(temp) / "phrase.txt"
        for language, phrase in rows:
            stem = hashlib.sha256(phrase.encode("utf-8")).hexdigest()[:24]
            output = destination / language / (stem + ".wav")
            output.parent.mkdir(parents=True, exist_ok=True)
            text.write_bytes(phrase.encode("utf-8"))
            subprocess.run(
                [str(binary), "-v", VOICES[language], "-b", "1", "-s", "152",
                 "-f", str(text), "-w", str(output)],
                check=True, env=environment,
            )
            with wave.open(str(output)) as audio:
                if audio.getsampwidth() != 2 or audio.getnframes() < audio.getframerate() // 4:
                    raise ValueError(f"Invalid speech sample: {output}")
                if not any(abs(sample) > 250 for (sample,) in struct.iter_unpack("<h", audio.readframes(audio.getnframes()))):
                    raise ValueError(f"Silent speech sample: {output}")


def main() -> None:
    root = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--espeak", required=True, type=Path)
    parser.add_argument("--manifest", type=Path, default=Path(__file__).with_name("phrases.tsv"))
    parser.add_argument("--output", type=Path, default=root / "app/src/main/assets/speech")
    args = parser.parse_args()
    phrases = read_manifest(args.manifest)
    render(args.espeak.resolve(strict=True), phrases, args.output)
    print("Generated and checked", len(phrases), "speech files")


if __name__ == "__main__":
    main()
