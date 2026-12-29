import hashlib, os, zipfile
from pathlib import Path
os.chdir(Path(__file__).parent)
v=Path("VERSION").read_text().strip()
apk=Path("dist")/("XQRun-"+v+".apk")
files=[Path(f) for f in ["assets/screen.html","VERSION","README.md","AGENTS.md","CHANGELOG.md","NOTICE.md","PRIVACY.md","AndroidManifest.xml",
                         "test.py","build.py","install.ps1","package.py",".gitignore"]]
for directory,pattern in [("src","*.java"),("tests","*.java"),("res","*.xml"),("docs","*.md")]:
    files.extend(Path(directory).rglob(pattern))
files.extend([Path("tests/frames.csv"),Path("tests/storage.py"),apk])
assert all(f.is_file() for f in files)
dest=Path("dist")/("XQRun-"+v+".zip")
with zipfile.ZipFile(dest,"w",zipfile.ZIP_DEFLATED) as z:
    for f in files:z.write(f)
    z.writestr("SHA256SUMS.txt",hashlib.sha256(apk.read_bytes()).hexdigest()+"  "+apk.as_posix()+"\n")
with zipfile.ZipFile(dest) as z:
    assert not z.testzip()
    assert not any(n.endswith((".p12",".jks",".log")) for n in z.namelist())
    print(dest,len(z.namelist()),"files",dest.stat().st_size)
