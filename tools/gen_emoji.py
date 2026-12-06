"""Builds app/src/main/assets/emoji.tsv from Unicode emoji-test.txt and CLDR annotations (en, tr).

Usage: python gen_emoji.py <dir with emoji-test.txt, ann-en.json, der-en.json, ann-tr.json, der-tr.json> <out.tsv>
Columns: group, emoji, keywords (folded, en + tr). Skin tone variants are left out.
"""
import json
import re
import sys
import unicodedata
from pathlib import Path

TONES = {0x1F3FB, 0x1F3FC, 0x1F3FD, 0x1F3FE, 0x1F3FF}


def fold(text: str) -> str:
    text = text.replace("İ", "i").replace("I", "i").replace("ı", "i").lower()
    text = unicodedata.normalize("NFD", text)
    return "".join(c for c in text if not unicodedata.combining(c))


def load(folder: Path, lang: str) -> dict:
    words = {}
    for kind in ("ann", "der"):
        data = json.loads((folder / f"{kind}-{lang}.json").read_text(encoding="utf-8"))
        entries = next(iter(data.values()))["annotations"]
        for emoji, item in entries.items():
            words.setdefault(emoji.replace("️", ""), []).extend(item.get("default", []) + item.get("tts", []))
    return words


def main(folder: Path, out: Path) -> None:
    en, tr = load(folder, "en"), load(folder, "tr")
    group = ""
    bases = {}
    order = []
    for line in (folder / "emoji-test.txt").read_text(encoding="utf-8").splitlines():
        if line.startswith("# group:"):
            group = line.split(":", 1)[1].strip()
            continue
        match = re.match(r"^([0-9A-F ]+);\s*fully-qualified\s*#\s*(\S+)\s+E[\d.]+\s+(.*)$", line)
        if not match or group == "Component":
            continue
        emoji, name = match.group(2), match.group(3)
        tones = [c for c in emoji if ord(c) in TONES]
        if tones:
            continue
        bases[emoji] = {"group": group, "name": name}
        order.append(emoji)

    lines = []
    for emoji in order:
        info = bases[emoji]
        key = emoji.replace("️", "")
        words = [info["name"]] + en.get(key, []) + tr.get(key, [])
        keywords = " ".join(dict.fromkeys(fold(w) for w in words if w))
        lines.append("\t".join([info["group"], emoji, keywords]))
    out.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(lines), "emojis,", len({bases[e]["group"] for e in order}), "groups")


main(Path(sys.argv[1]), Path(sys.argv[2]))
