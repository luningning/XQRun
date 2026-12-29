"""Offline Windows build. No APK is fetched and no signing key is shipped."""
import os, hashlib, re, subprocess, tempfile, zipfile, shutil
from pathlib import Path

os.chdir(Path(__file__).parent)
version=Path('VERSION').read_text().strip()
major,minor,patch=map(int,version.split('.'))
code=major*10000+minor*100+patch
java=Path(os.getenv('XQ_JDK','D:/Android/jdk/jdk-17.0.21.1+2'))/'bin'
sdk=Path(os.getenv('XQ_SDK','D:/Android/SDK'))
tools=sdk/'build-tools/35.0.0'
jar=sdk/'platforms/android-35/android.jar'
vendor=Path(os.getenv('XQ_VENDOR',Path.home()/'Downloads/com.xqiao.reborn.mobile_2.0.6.7.apk'))
if hashlib.sha256(vendor.read_bytes()).hexdigest()!='b7c3cf7b28425e99ce22e00ff04958bb0116b29d01d9cfc0d55840456ebf4c51':
    raise SystemExit('Original OVICX APK hash mismatch')
def run(*args):
    subprocess.run([str(x) for x in args],check=True)
run('python','test.py')
Path('dist').mkdir(exist_ok=True)
Path('build').mkdir(exist_ok=True)
with tempfile.TemporaryDirectory(dir='build') as folder:
    tmp=Path(folder)
    info=tmp/'BuildInfo.java'
    info.write_text('package local.xq.run; final class BuildInfo {static final String VERSION="'+version+'";}')
    obj=tmp/'obj'
    obj.mkdir()
    base=tmp/'base.apk'
    run(tools/'aapt2.exe','compile','--dir','res','-o',tmp/'res.zip')
    run(tools/'aapt2.exe','link','-I',jar,'--manifest','AndroidManifest.xml','--version-code',code,
        '--version-name',version,'-A','assets','-o',base,tmp/'res.zip')
    run(java/'javac.exe','-encoding','UTF-8','--release','8','-cp',jar,'-d',obj,info,*Path('src').glob('*.java'))
    run(java/'java.exe','-cp',tools/'lib/d8.jar','com.android.tools.r8.D8','--min-api','26',
        '--lib',jar,'--output',tmp/'ui.zip',*obj.rglob('*.class'))
    with zipfile.ZipFile(vendor) as lib,zipfile.ZipFile(base,'a',8) as out,zipfile.ZipFile(tmp/'ui.zip') as ui:
        out.writestr('classes.dex',ui.read('classes.dex'))
        for f in lib.namelist():
            m=re.fullmatch(r'classes(\d*)\.dex',f)
            if m:out.writestr('classes%d.dex'%(int(m[1] or 1)+1),lib.read(f))
            if f.endswith('/libmmkv.so'):out.writestr(f,lib.read(f))
    run(tools/'zipalign.exe','-f','4',base,tmp/'aligned.apk')
    key=Path('build/local-debug.p12')
    if not key.exists():
        run(java/'keytool.exe','-genkeypair','-alias','run','-keystore',key,'-storepass','android',
            '-keyalg','RSA','-validity','3650','-dname','CN=XQRun Local Debug')
    sign=[java/'java.exe','-jar',tools/'lib/apksigner.jar']
    apk=Path('dist')/('XQRun-'+version+'.apk')
    run(*sign,'sign','--ks',key,'--ks-pass','pass:android','--out',apk,tmp/'aligned.apk')
    run(*sign,'verify','--verbose',apk)
    perms=subprocess.check_output([tools/'aapt.exe','dump','permissions',apk])
    if b'android.permission.INTERNET' not in perms:raise RuntimeError('NAS sync requires Internet permission')
    print(perms.decode())
    print(apk,hashlib.sha256(apk.read_bytes()).hexdigest())
