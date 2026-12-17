"""Bundle the public Android contract as an offline, no-install review copy. No network or APK input."""
from argparse import ArgumentParser
from pathlib import Path
import json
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


def validate(doc):
    check(doc["schema"] == "app.lumos.fund.atlas/v1" and doc["edition"] == 2026, "unrecognized edition")
    check(doc["intervalDays"] == [1, 3, 7, 14, 30], "unexpected recall schedule")
    check([course["id"] for course in doc["courses"]] == [1, 3], "unexpected course list")
    expected = {1: (8, 32, 108), 3: (9, 43, 152)}
    labs = {lab["id"]: lab for lab in doc["experiments"]}
    check(len(labs) == len(doc["experiments"]), "duplicate experiments")
    cards = {}
    for course in doc["courses"]:
        key = course["id"]
        check_url(course["source"])
        counts = tuple(len(course[name]) for name in ("chapters", "diagrams", "cards"))
        check(counts == expected[key], f"incorrect counts for {key}")
        sections = {diagram["section"] for diagram in course["diagrams"]}
        check(len(sections) == len(course["diagrams"]), "duplicate section")
        for diagram in course["diagrams"]:
            check(diagram["related"] in sections and diagram["related"] != diagram["section"], "unresolved section")
            check(diagram["type"] in {"Roles", "Time", "Flow", "Compare", "Check"}, "unknown diagram")
            check(3 <= len(diagram["nodes"]) <= 4, "unrecognized diagram shape")
        for card in course["cards"]:
            code, uid = card["code"], card["id"]
            check(re.fullmatch(r"[1-9]\d*\.[1-9]\d*\.[a-z]", code), "invalid code")
            check(uid not in cards and uid == f"{key}/{code}", "invalid or duplicate card")
            check(card["section"] == code.rsplit(".", 1)[0] and card["section"] in sections, "bad section")
            if card["experiment"]:
                check(uid in labs[card["experiment"]]["cards"], "unresolved experiment")
            for ref in card["references"]:
                check_url(ref["url"])
            cards[uid] = card
    for lab in labs.values():
        check_url(lab["source"])
        check(all(cards[uid]["experiment"] == lab["id"] for uid in lab["cards"]), "missing lab card")
        check(lab["presets"][0]["ticks"] == [k["start"] for k in lab["controls"]], "inconsistent preset")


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
