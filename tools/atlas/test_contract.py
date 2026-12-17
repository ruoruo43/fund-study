"""Negative checks on generated, public data only. Run after :app:testReleaseUnitTest -PexportAtlas."""
import json
from argparse import ArgumentParser
from copy import deepcopy
from pathlib import Path
from build import DEFAULT, render, validate, validate_visual


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--reports", type=Path, default=DEFAULT)
    args = parser.parse_args()
    doc = json.loads((args.reports / "atlas-v1.json").read_text(encoding="utf-8"))
    validate(doc)
    art = json.loads((args.reports / "atlas-visual-v1.json").read_text(encoding="utf-8"))
    validate_visual(doc, art)
    invalid_art = {
        "record in drawing": lambda a: a.update(marks=[]),
        "unexpected picture": lambda a: a["pictures"].update(user=[]),
        "invalid stroke": lambda a: a["pictures"]["bank"]["layers"][0].__setitem__(1, -1),
        "attribute": lambda a: a["pictures"]["bank"]["layers"][0].__setitem__(2, 'M1 " onload="alert(1)'),
        "unrelated fields": lambda a: a["cases"]["1/1.1"].update(user="x"),
        "invalid choice": lambda a: a["cases"]["3/1.1"].update(answer=5),
        "missing case": lambda a: a["cases"].pop("1/8.4"),
        "missing artwork": lambda a: a["cases"]["1/1.1"]["images"].pop(),
    }
    for label, change in invalid_art.items():
        other = deepcopy(art)
        change(other)
        try:
            validate_visual(doc, other)
        except (TypeError, ValueError, KeyError):
            continue
        raise AssertionError("Accepted " + label)
    invalid = {
        "personal fields": lambda d: d["courses"][0]["cards"][0].update(note="not public"),
        "edition mismatch": lambda d: d.update(edition=2025),
        "incorrect level": lambda d: d["courses"][0]["cards"][0].update(level=1, ability="了解"),
        "chapter offset": lambda d: d["courses"][0]["chapters"][0].update(number=2),
        "missing chapter": lambda d: d["courses"][0]["chapters"].pop(),
        "duplicate section": lambda d: d["courses"][0]["diagrams"][0].update(section="1.2"),
        "foreign URL": lambda d: d["courses"][0].update(source="https://example.invalid/"),
        "self reference": lambda d: d["courses"][0]["diagrams"][0].update(related="1.1"),
        "invalid control": lambda d: d["experiments"][0]["controls"][0].update(scale=0),
        "private field in chart": lambda d: d["experiments"][0]["presets"][0]["reading"]["plot"].update(tokens=[]),
        "empty experiments": lambda d: d.update(experiments=[]),
        "duplicate link": lambda d: d["experiments"][0].update(cards=["1/2.1.a", "1/2.1.a"]),
        "invalid preset": lambda d: d["experiments"][0]["presets"][1]["ticks"].__setitem__(0, -100),
    }
    for label, change in invalid.items():
        other = deepcopy(doc)
        change(other)
        try:
            validate(other)
        except (TypeError, ValueError, KeyError):
            continue
        raise AssertionError("Accepted " + label)
    sample = "</script><script>alert(1)</script>"
    doc["courses"][0]["cards"][0]["question"] = sample
    art["cases"]["1/1.1"]["why"] = sample
    assert sample not in render(doc, art)
    print(f"{len(invalid) + len(invalid_art)} invalid inputs rejected; HTML sentinels remained inert.")


if __name__ == "__main__":
    main()
