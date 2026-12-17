"""Optional end-to-end test. Only reads a locally generated review HTML and its public contract.

    python tools/atlas/smoke.py build/atlas [--browser /path/to/chromium]

Uses an isolated temporary profile, blocks the network, writes no real notes or course material.
Requires Playwright for Python and its Chromium engine, not needed for normal use.
"""
import argparse
import json
import tempfile
from pathlib import Path
from playwright.sync_api import sync_playwright


def verify_coverage(page, data):
    art = json.loads(page.locator("#art").text_content())
    # Use the same buttons and range events as a learner, including the last section and both subjects.
    for course in data["courses"]:
        page.locator(f'#menu [data-a=course][data-v="{course["id"]}"]').click()
        page.locator('#menu .chapter').first.click()
        for index, scene in enumerate(course["diagrams"]):
            if index:
                page.locator('[data-a=offset][data-v="1"]').click()
            assert scene["section"] in page.locator("h1").inner_text()
            assert scene["focus"] == page.locator(".diagram h2").inner_text()
            kind = scene["type"]
            region = page.locator("#visual")
            key = f"{course['id']}/{scene['section']}"
            scenario = art["cases"][key]
            assert scenario["prompt"] in region.inner_text()
            choices = region.locator('[data-a="case"]')
            assert choices.count() == 2
            choices.nth(1 - scenario["answer"]).click()
            assert "再想一步" in region.inner_text() and scenario["why"] in region.inner_text()
            choices.nth(scenario["answer"]).click()
            assert "对了。" in region.inner_text()
            if key == "1/1.1":
                assert "企业收到 100 元" in region.inner_text()
                region.locator('[data-a="focus"][data-v="1"]').click()
                assert "小林收到 98 元" in region.inner_text()
                region.locator('[data-a="play"]').click()
                assert region.locator(".harbor.play").count() == 1
            elif kind in ("Roles", "Flow", "Time"):
                nodes = region.locator(".event" if kind == "Time" else ".node")
                assert nodes.count() == len(scene["nodes"])
                nodes.last.click()
                assert scene["nodes"][-1]["text"] in region.inner_text()
            elif kind == "Compare":
                if key == "3/1.1":
                    region.locator('[data-a="focus"]').last.click()
                    assert "转让也受合同及规则限制" in region.inner_text()
                else:
                    region.locator('[data-a="pair"]').last.click()
                    assert scene["nodes"][-1]["text"] in region.inner_text()
                toggles = region.locator('[data-a="toggle"]')
                assert toggles.count() == 2
                toggles.first.click()
                assert "点击揭晓" in region.inner_text()
                toggles.first.click()
                assert "点击揭晓" not in region.inner_text()
            else:
                toggles = region.locator('[data-a="toggle"]')
                assert toggles.count() == len(scene["nodes"])
                toggles.first.click()
                assert "已核对 1" in region.inner_text()
            page.locator('[data-a=reading][data-v="1"]').click()
            section = [c for c in course["cards"] if c["section"] == scene["section"]]
            assert region.locator("details").count() == len(section)
            assert all(c["answer"] in region.text_content() for c in section)
            page.locator('[data-a=reading][data-v="0"]').click()
            assert page.locator(".cue-row").count() == len(section)
            for card in section:
                page.locator(f'.cue-row[data-v="{card["code"]}"]').click()
                assert page.locator("#cue .ask").inner_text() == card["question"]
                page.locator("#cue [data-a=reveal]").click()
                assert page.locator("#cue .answer p").inner_text() == card["answer"]
            assert page.locator("#mastery .track").get_attribute("aria-valuenow") == "0"
        assert page.locator('[data-a=offset][data-v="1"]').is_disabled()
        page.locator('#menu [data-a=mode][data-v=labs]').click()
        labs = [lab for lab in data["experiments"] if any(
            c["id"] in lab["cards"] for c in course["cards"])]
        assert page.locator(".lab-link").count() == len(labs)
        for lab in labs:
            page.locator(f'.lab-link[data-v="{lab["id"]}"]').click()
            assert page.locator("h1").inner_text() == lab["title"]
            for i, preset in enumerate(lab["presets"]):
                page.locator(f'.preset [data-v="{i}"]').click()
                assert page.locator(".lab-result").inner_text() == preset["reading"]["value"]
            if lab["id"] in ("Timing", "Discount", "PriceEarnings"):
                index = {"Timing": 1, "Discount": 2, "PriceEarnings": 0}[lab["id"]]
                slider = page.locator("#knob" + str(index))
                page.locator('[data-point="0"]').click()
                assert slider.input_value() == "1"
                page.locator(".plot details summary").click()
                page.locator('[data-a="point"]').last.click()
                assert int(slider.input_value()) == lab["controls"][index]["max"]
                assert page.locator(".plot details").get_attribute("open") is not None
            for i, control in enumerate(lab["controls"]):
                slider = page.locator("#knob" + str(i))
                for key, bound in (("Home", "min"), ("End", "max")):
                    slider.press(key)
                    assert int(slider.input_value()) == control[bound]
                    assert slider.get_attribute("aria-valuetext")
                    result = page.locator("#lab-report").inner_text()
                    assert not any(s in result for s in ("undefined", "NaN", "Infinity"))
            assert page.locator("#mastery .track").get_attribute("aria-valuenow") == "0"
        print(course["label"], len(course["diagrams"]), "diagrams,", len(course["cards"]), "cues,", len(labs), "labs")


def offline_review(page, folder):
    page.locator('#menu [data-a=course][data-v="1"]').click()
    page.locator('#menu .chapter').first.click()

    def click(action, value=None, parent=""):
        selector = f'{parent} [data-a="{action}"]'
        if value is not None:
            selector += f'[data-v="{value}"]'
        page.locator(selector).first.click()

    note = '先看分母 🧭\n</textarea><b>这是纯文字</b>'
    click("note")
    page.locator("#my-note").fill(note)
    click("save")
    click("pin")
    click("reveal")
    assert page.locator("#cue .note").inner_text() == note
    assert page.locator("#cue .note b").count() == 0
    click("vote", 0)
    assert "待回忆" in page.locator("#cue").inner_text()
    page.reload()
    click("search", parent="#menu")
    page.locator("#find").fill("金融市场 分母")
    assert page.locator(".result-card").count() == 1
    click("filter", "已收藏")
    assert page.locator(".result-card").count() == 1
    click("course", 3, "#menu")
    assert page.locator("#mastery .track").get_attribute("aria-valuenow") == "0"
    click("course", 1, "#menu")
    click("begin", parent="#top")
    for i in range(5):
        click("reveal", parent="#round")
        click("vote", 0 if i == 0 else 1, "#round")
    assert "4 张能说清，1 张需要回看" in page.locator("#round").inner_text()
    click("retry", parent="#round")
    click("reveal", parent="#round")
    click("vote", 1, "#round")
    click("close", parent="#round")
    assert page.locator("#mastery .track").get_attribute("aria-valuenow") == "5"
    click("backup")
    with page.expect_download() as export:
        click("export")
    dest = folder / "test.json"
    export.value.save_as(dest)
    records = json.loads(dest.read_text(encoding="utf-8"))["records"]
    assert len(records) == 5 and records[0]["note"] == note
    click("cancelBackup")
    click("backup")
    with page.expect_file_chooser() as opened:
        click("import")
    opened.value.set_files(dest)
    page.locator("#exchange h2", has_text="没有可新增").wait_for()
    click("cancelBackup")
    page.evaluate("localStorage.clear()")  # isolated test context, not a live profile
    page.reload()
    click("backup")
    page.locator("#backup-file").set_input_files(dest)
    page.locator("#exchange h2", has_text="确认导入").wait_for()
    assert page.locator("#mastery .track").get_attribute("aria-valuenow") == "0"
    click("confirmBackup")
    page.reload()
    assert page.locator("#mastery .track").get_attribute("aria-valuenow") == "5"
    click("reveal")
    assert page.locator("#cue .note").inner_text() == note
    click("backup")
    wrong = {"name": "unrelated.json", "mimeType": "application/json", "buffer": b'{"records":[]}'}
    page.locator("#backup-file").set_input_files(wrong)
    page.locator("#transfer-status", has_text="无法读取").wait_for()
    click("cancelBackup")
    assert page.locator("#mastery .track").get_attribute("aria-valuenow") == "5"


def small_screen(page):
    page.set_viewport_size({"width": 320, "height": 640})
    page.locator('#top [data-a=menu]').click()
    page.locator('#menu [data-a=course][data-v="3"]').click()
    page.locator('#top [data-a=tone]').click()
    assert page.locator("html").get_attribute("data-tone") == "dark"
    page.locator('#top [data-a=menu]').click()
    page.locator('#menu [data-a=mode][data-v=labs]').click()
    page.locator('.lab-link[data-v=Timing]').click()
    assert page.locator(".lab-result").inner_text() == "10%"
    page.locator('.preset [data-v="1"]').click()
    assert page.locator(".lab-result").inner_text() == "21%"
    page.locator('.preset [data-v="2"]').click()
    assert page.locator(".lab-result").inner_text() == "-10%"
    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1")
    page.locator('#top [data-a=search]').click()
    page.locator("#find").fill("IRR")
    assert page.locator(".result-card").count() > 0
    page.locator(".result-card").first.click()
    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1")
    assert page.locator("#main").get_attribute("inert") is None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--browser", type=Path, help="Optional Chromium test executable")
    args = parser.parse_args()
    data = json.loads((args.directory / "atlas-v1.json").read_text(encoding="utf-8"))
    url = (args.directory / "知屿-图解课堂.html").resolve().as_uri()
    with tempfile.TemporaryDirectory() as tmp, sync_playwright() as pw:
        options = {"executable_path": str(args.browser.resolve())} if args.browser else {}
        browser = pw.chromium.launch(headless=True, args=["--disable-gpu"], **options)
        context = browser.new_context(viewport={"width": 1440, "height": 900},
                                      color_scheme="light", locale="zh-CN", offline=True)
        page = context.new_page()
        page.set_default_timeout(4000)
        errors, requests = [], []
        page.on("pageerror", lambda e: errors.append(str(e)))
        page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
        page.on("request", lambda r: requests.append(r.url) if r.url.startswith(("http:", "https:")) else None)
        try:
            page.goto(url)
            verify_coverage(page, data)
            offline_review(page, Path(tmp))
            small_screen(page)
            page.add_init_script("Object.defineProperty(window, 'localStorage', {get(){throw Error()}})")
            page.reload()
            assert "不允许保存" in page.locator("#status").inner_text()
            page.locator("#cue [data-a=reveal]").click()
            assert page.locator("#cue .answer").is_visible()
        finally:
            browser.close()
            assert not requests, requests
            assert not errors, errors
    print("Offline UI, storage fallback, notes, scheduling, backup, import, dark mode and 320 px layout passed.")


if __name__ == "__main__":
    main()
