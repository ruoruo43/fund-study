"""Check only public Maven coordinates. No application source, files, tokens or user data."""
import json,sys,urllib.request,hashlib,os,time
from pathlib import Path
root=Path(__file__).resolve().parent.parent
file=root/'app/build/reports/study/runtime.txt'
out=root/'app/build/reports/study/osv.json'
packages=[]
for line in file.read_text(encoding='utf8').splitlines():
    group,artifact,version=line.split(':')
    if not group.startswith(('org.jetbrains','com.google','com.android','androidx','org.checkerframework','org.jspecify','com.squareup','javax.inject','org.codehaus','org.reactivestreams','org.intellij','org.jonathon','org.apache','com.fasterxml','org.chromium','org.slf4j','org.conscrypt','javax.annotation','com.jakewharton','com.github','org.json','com.googlecode','org.mockito')):
        raise ValueError("Unexpected dependency group, must be reviewed before submitting to OSV: "+group)
    packages.append({'package':{'ecosystem':'Maven','name':group+':'+artifact},'version':version})
assert packages
hits=[]
page=0
while page<len(packages):
    batch=packages[page:page+75]
    req=urllib.request.Request('https://api.osv.dev/v1/querybatch',
        data=json.dumps({'queries':batch}).encode('utf8'),
        headers={'Content-Type':'application/json','User-Agent':'FundStudy-Dependency-Check/1'})
    for attempt in range(3):
        try:
            with urllib.request.urlopen(req,timeout=28) as res:results=json.load(res)['results']
            break
        except Exception:
            if attempt==2:raise
            time.sleep(2)
    assert len(results)==len(batch)
    for package, result in zip(batch,results):
        if result.get('vulns') or result.get('next_page_token'):hits.append((package,result))
    page+=len(batch)
summary={'checked':len(packages),'findings':hits,'source':'https://api.osv.dev/v1/querybatch','runtime_sha256':hashlib.sha256(file.read_bytes()).hexdigest()}
out.write_text(json.dumps(summary,indent=2),encoding='utf8')
print(json.dumps(summary)[:1800])
if hits:sys.exit(1)
