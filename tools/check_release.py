"""Check distribution type, tests, manifest and packed library. Never publish an embedded APK."""
import argparse, hashlib, json, re, sys, zipfile, xml.etree.ElementTree as ET
from pathlib import Path
from tempfile import TemporaryFile
import shutil

root=Path(__file__).resolve().parent.parent
p=argparse.ArgumentParser()
p.add_argument("apk",type=Path)
p.add_argument("code",type=int)
p.add_argument("--embedded",action="store_true",help="explicit private build, never upload")
p.add_argument("--atlas-preview",action="store_true",help="separate offline study preview, no private assets or network")
args=p.parse_args()
assert not (args.atlas_preview and args.embedded)
apk=args.apk
code=args.code
if not __debug__: raise RuntimeError("Run without Python optimization flags")
assert apk.is_file() and apk.stat().st_size<(192 if args.embedded else 64)*1024**2
raw=root/'app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml'
manifest=ET.parse(raw).getroot()
android='{http://schemas.android.com/apk/res/android}'
prop=lambda node,attr: node.get(android+attr)
package="app.lumos.fund.atlas" if args.atlas_preview else "app.lumos.fund"
assert manifest.get('package')==package
assert int(prop(manifest,'versionCode'))==code
permissions=sorted(prop(n,'name') for n in manifest.findall('uses-permission'))
dynamic_permission=package+'.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
normal_permissions={'android.permission.INTERNET','android.permission.REQUEST_INSTALL_PACKAGES'}
required=set() if args.atlas_preview else normal_permissions
assert required <= set(permissions) <= required | {dynamic_permission}
if args.atlas_preview:
    assert prop(manifest,'versionName').endswith('-preview')
app=manifest.find('application')
assert prop(app,'allowBackup')=='false'
assert prop(app,'usesCleartextTraffic')=='false'
assert prop(app,'debuggable')!='true'
components=[e for e in app if e.tag in ['receiver','service','provider','activity','activity-alias']]
exported=[prop(e,'name') for e in components if prop(e,'exported')!='false']
assert exported==['app.lumos.fund.MainActivity'],exported
if args.atlas_preview:
    assert not any(prop(node,'name')=='androidx.core.content.FileProvider' for node in components)
embedded="assets/study.bundle"
with zipfile.ZipFile(apk) as z:
    assert z.testzip() is None
    assert z.namelist().count(embedded)==int(args.embedded)
    for info in z.infolist():
        path=info.filename
        path_l=path.lower()
        if path==embedded and args.embedded:
            with TemporaryFile() as tmp:
                with z.open(path) as doc:shutil.copyfileobj(doc,tmp)
                tmp.seek(0)
                with zipfile.ZipFile(tmp) as study:
                    assert len(set(study.namelist()))==len(study.namelist())==924
                    assert 'fund.sqlite' in study.namelist()
                    assert all(re.fullmatch(r"fund\.sqlite|body/[13][1-6]-[0-9]{3}\.webp|figures/[a-f0-9]{24}\.png",x) for x in study.namelist())
                    assert study.testzip() is None
            continue
        assert not re.search(r'\.(db|sqlite|jsonl|csv|p12|key|pem|jks|keystore|dpapi|zip|apk|bundle)$',path_l),path
        assert not re.match(r'(assets/)?(body|figures|personal|questions|credentials)/',path_l),path
        if path_l.startswith("assets/"):assert path_l.startswith("assets/dexopt/"),path
        data=z.read(info)
        assert not data.startswith((b'SQLite format 3\x00',b'PK\x03\x04')),path
        if path_l.endswith('.dex'):
            for bad in [b'fake-test-session',b'PRIVATE KEY-----',b'MockWebServer',b'app.lumos.fund.ClientTest',
                        '保存更新令牌'.encode(),'更新令牌已保存'.encode()]:
                assert bad not in data,bad
            assert not re.search(rb'(gh[pousr]_[A-Za-z0-9_]{30,}|github_pat_[A-Za-z0-9_]{40,}|sk-[A-Za-z0-9_-]{24,})',data)
wrapper=root/'gradle/wrapper/gradle-wrapper.jar'
assert hashlib.sha256(wrapper.read_bytes()).hexdigest()=='2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046'
tests=[ET.parse(f).getroot() for f in (root/'app/build/test-results/testReleaseUnitTest').glob('TEST-*.xml')]
assert len(tests)>=3 and sum(int(t.get('errors'))+int(t.get('failures'))+int(t.get('skipped')) for t in tests)==0
assert (root/'app/build/reports/lint-results-release.txt').read_text(encoding='utf8').strip()=='No issues found.'
r=dict(package=manifest.get('package'),version=prop(manifest,'versionName'),code=code,permissions=permissions,
       exported=exported,embedded=args.embedded,atlas_preview=args.atlas_preview,tests=sum(int(t.get('tests')) for t in tests),lint='no issues',size=apk.stat().st_size,
       sha256=hashlib.sha256(apk.read_bytes()).hexdigest())
print(json.dumps(r,indent=2))
