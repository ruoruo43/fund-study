"""Bundle the public Android contract as an offline, no-install review copy. No network or APK input."""
from argparse import ArgumentParser
from pathlib import Path
import hashlib
import json
import math
import re
from urllib.parse import urlsplit

HERE = Path(__file__).resolve().parent
DEFAULT = HERE.parents[1] / "app" / "build" / "reports" / "study" / "testReleaseUnitTest"
ALLOWED = {
    "www.amac.org.cn", "fg.amac.org.cn", "investor.amac.org.cn", "www.csrc.gov.cn",
    "www.chinatax.gov.cn", "www.spp.gov.cn", "www.samr.gov.cn", "www.audit.gov.cn",
    "www.mee.gov.cn", "ipc.court.gov.cn", "www.ccdi.gov.cn", "www.nia.gov.cn",
    "app.www.gov.cn", "www.sec.gov", "www.investor.gov", "ilpa.org", "pages.stern.nyu.edu"
}


def check(ok, text):
    if not ok:
        raise ValueError(text)


def check_url(url):
    parsed = urlsplit(url)
    check(parsed.scheme == "https" and parsed.netloc in ALLOWED, "unrecognized source: " + url)


# SHA-256 of LF-separated "code:ability" pairs, no final LF. Built from the two original
# 2026 AMAC outlines, independently verified against the November exam attachments.
OUTLINE_KEYS = {
    1: "034c4f0e66d90216bfaf555794ad4ba8b363d3da38ab5053602bb5f902d3c823",
    3: "d99f853522033b9389ae74a66d1ebca6a06c8c893b13c5b037c1a15f9bd3b9cf",
}
LEVELS = {"掌握": 3, "理解": 2, "了解": 1}
EXPERIMENTS = {
    "UnitValue", "Exposure", "PriceEarnings", "Weight", "Units", "Redemption",
    "Equity", "Discount", "Ownership", "Timing", "Returns", "Waterfall",
}


def fields(obj, names):
    check(isinstance(obj, dict) and set(obj) == set(names.split()), "unexpected public contract fields")


def check_experiment(lab, cards):
    fields(lab, "id title prompt assumption cards controls presets source")
    check_url(lab["source"])
    ids, controls = lab["cards"], lab["controls"]
    check(ids and len(set(ids)) == len(ids), "duplicate lab link")
    check(all(cards[uid]["experiment"] == lab["id"] for uid in ids), "missing lab card")
    check(2 <= len(controls) <= 3, "unexpected number of controls")
    for knob in controls:
        fields(knob, "label unit min max start scale")
        check(all(type(knob[key]) is int for key in ("min", "max", "start", "scale")), "expected integral ticks")
        check(knob["scale"] > 0 and knob["min"] <= knob["start"] <= knob["max"], "control out of range")
    check(lab["presets"][0]["ticks"] == [k["start"] for k in controls], "inconsistent preset")
    for preset in lab["presets"]:
        fields(preset, "title ticks reading")
        check(len(preset["ticks"]) == len(controls), "incorrect preset")
        for n, knob in zip(preset["ticks"], controls):
            check(type(n) is int and knob["min"] <= n <= knob["max"], "invalid tick")
        reading = preset["reading"]
        fields(reading, "label value formula meaning plot")
        plot = reading["plot"]
        check(plot["type"] in {"parts", "bridge", "curve"}, "unknown chart type")
        points = plot["points"]
        check(points and all(type(n) in (float, int) and math.isfinite(n) for n in points), "invalid chart value")
        if plot["type"] == "curve":
            fields(plot, "type summary unit points focus first xLabel xUnit")
            check(0 <= plot["focus"] < len(points), "invalid focus index")
        else:
            fields(plot, "type summary unit points labels")
            check(len(points) == len(plot["labels"]), "chart labels out of sync")


def validate(doc):
    fields(doc, "schema edition courses experiments intervalDays")
    check(doc["schema"] == "app.lumos.fund.atlas/v1" and doc["edition"] == 2026, "unrecognized edition")
    check(doc["intervalDays"] == [1, 3, 7, 14, 30], "unexpected recall schedule")
    check([course["id"] for course in doc["courses"]] == [1, 3], "unexpected course list")
    expected = {1: (8, 32, 108), 3: (9, 43, 152)}
    labs = {lab["id"]: lab for lab in doc["experiments"]}
    check(len(labs) == len(doc["experiments"]), "duplicate experiments")
    check(set(labs) == EXPERIMENTS, "unknown or incomplete experiments")
    cards = {}
    for course in doc["courses"]:
        fields(course, "id label name source chapters diagrams cards")
        key = course["id"]
        check_url(course["source"])
        counts = tuple(len(course[name]) for name in ("chapters", "diagrams", "cards"))
        check(counts == expected[key], f"incorrect counts for {key}")
        for number, chapter in enumerate(course["chapters"], 1):
            fields(chapter, "number label question")
            check(chapter["number"] == number, "wrong chapter order")
        keys = "\n".join(c["code"] + ":" + c["ability"] for c in course["cards"])
        check(hashlib.sha256(keys.encode()).hexdigest() == OUTLINE_KEYS[key], "2026 course codes or levels changed")
        sections = {diagram["section"] for diagram in course["diagrams"]}
        check(len(sections) == len(course["diagrams"]), "duplicate section")
        for diagram in course["diagrams"]:
            fields(diagram, "section title type label focus related nodes")
            for node in diagram["nodes"]:
                fields(node, "label text")
            check(diagram["related"] in sections and diagram["related"] != diagram["section"], "unresolved section")
            check(diagram["type"] in {"Roles", "Time", "Flow", "Compare", "Check"}, "unknown diagram")
            check(3 <= len(diagram["nodes"]) <= 4, "unrecognized diagram shape")
        for card in course["cards"]:
            fields(card, "code id title question answer section ability level change experiment supplement references")
            check(card["level"] == LEVELS[card["ability"]], "invalid capability")
            if card["supplement"] is not None:
                fields(card["supplement"], "title text")
            code, uid = card["code"], card["id"]
            check(re.fullmatch(r"[1-9]\d*\.[1-9]\d*\.[a-z]", code), "invalid code")
            check(uid not in cards and uid == f"{key}/{code}", "invalid or duplicate card")
            check(card["section"] == code.rsplit(".", 1)[0] and card["section"] in sections, "bad section")
            if card["experiment"]:
                check(uid in labs[card["experiment"]]["cards"], "unresolved experiment")
            for ref in card["references"]:
                fields(ref, "title url")
                check_url(ref["url"])
            cards[uid] = card
    for lab in labs.values():
        check_experiment(lab, cards)


def render(doc):
    template = (HERE / "page.html").read_text(encoding="utf-8")
    encoded = json.dumps(doc, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    # No raw HTML delimiters from course text enter a script block.
    encoded = encoded.replace("&", "\\u0026").replace("<", "\\u003c").replace(">", "\\u003e")
    text = {"DATA": encoded}
    for key, name in (("STYLES", "style.css"), ("ENGINE", "engine.js"), ("APP", "app.js")):
        text[key] = (HERE / name).read_text(encoding="utf-8")
        check(not re.search(r"</(?:style|script)", text[key], re.I), "unsafe closing tag")
    for key in text:
        check(template.count("@@" + key + "@@") == 1, "template marker " + key)
    return re.sub(r"@@([A-Z]+)@@", lambda match: text[match.group(1)], template)


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--reports", type=Path, default=DEFAULT)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    doc = json.loads((args.reports / "atlas-v1.json").read_text(encoding="utf-8"))
    validate(doc)
    html = render(doc)
    directory = args.output.resolve()
    directory.mkdir(parents=True, exist_ok=True)
    (directory / "知屿-学习地图.html").write_text(html, encoding="utf-8")
    (directory / "atlas-v1.json").write_text(json.dumps(doc, ensure_ascii=False, indent=2, sort_keys=True), encoding="utf-8")
    print("Generated public atlas HTML and JSON. No course bundle, personal data or login required.")


if __name__ == "__main__":
    main()
