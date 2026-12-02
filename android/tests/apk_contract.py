import sys,zipfile,subprocess
from pathlib import Path
p=Path(__file__).resolve().parents[1]; apk=p/'dist/pad-lab.apk'
assert apk.is_file(), 'falta APK'
with zipfile.ZipFile(apk) as z:
 n=z.namelist();assert all('lib/arm64-v8a/'+s in n for s in ['libengine.so','libopencv_imgproc.so','libopencv_core.so']);assert sum(x.endswith('.bin') for x in n)==3; assert not any(x.lower().endswith(('.jpeg','.jpg','.png','.jks')) for x in n)
out=subprocess.check_output([str(p/'.toolchain/android-15/aapt'),'dump','permissions',str(apk)],text=True)
assert [l for l in out.splitlines() if 'uses-permission' in l]==["uses-permission: name='android.permission.CAMERA'"],out
print('PASS: paquete sin imágenes, tres pesos, JNI ARM64 y solo CAMERA')
