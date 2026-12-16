"""Build a local, offline asset from an operator-approved archive. No network use."""
import argparse
import hashlib
from pathlib import Path
import re
import shutil
import zipfile

def build(source: Path, destination: Path, sha256: str):
    root = Path(__file__).resolve().parents[1]
    if destination.resolve().is_relative_to(root) or source.resolve().is_relative_to(root):
        raise ValueError("Keep private input and output outside the repository")
    with source.open("rb") as f:
        if hashlib.file_digest(f, "sha256").hexdigest() != sha256.lower():
            raise ValueError("Unrecognized archive: check its digest")
    destination.mkdir(exist_ok=True, parents=True)
    if any(destination.iterdir()):
        raise ValueError("Choose an empty output folder")
    target = destination / "study.bundle"
    names = set()
    total = 0
    try:
        with zipfile.ZipFile(source) as z, zipfile.ZipFile(target, "x") as packed:
            for item in sorted(z.infolist(), key=lambda i: i.filename):
                name = item.filename.removeprefix("基金从业学习库/")
                if not re.fullmatch(r"fund\.sqlite|body/[13][1-6]-[0-9]{3}\.webp|figures/[a-f0-9]{24}\.png", name):
                    continue
                total += item.file_size
                if name in names or item.file_size > 32*1024**2 or total > 192*1024**2:
                    raise ValueError("Duplicate or oversized item")
                names.add(name)
                new = zipfile.ZipInfo(name)
                new.compress_type = zipfile.ZIP_DEFLATED if name == "fund.sqlite" else zipfile.ZIP_STORED
                with z.open(item) as src, packed.open(new,"w") as dst:
                    shutil.copyfileobj(src, dst)
        if "fund.sqlite" not in names or len(names) != 924:
            raise ValueError("Incomplete offline library")
        with zipfile.ZipFile(target) as z:
            if z.testzip() is not None: raise ValueError("Invalid ZIP entry")
        print(f"Verified {len(names)} items, {total} original bytes, {target.stat().st_size} packed bytes")
    except Exception:
        target.unlink(missing_ok=True)
        raise

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("source",type=Path)
    p.add_argument("destination",type=Path)
    p.add_argument("--sha256",required=True)
    a=p.parse_args()
    build(a.source,a.destination,a.sha256)
