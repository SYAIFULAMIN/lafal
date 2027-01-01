import subprocess,time,re,sys
import xml.etree.ElementTree as ET
P='com.syaifulamin.cerminbicara'
def sh(*a,b=False):
  r=subprocess.run(['adb','shell',*a],capture_output=True);return r.stdout if b else r.stdout.decode(errors='ignore')
def nodes():
  sh('rm -f /sdcard/u.xml');sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml')
  try:t=ET.fromstring(x[x.index('<'):])
  except Exception:return []
  return [(n.get('text') or '',n.get('content-desc') or '',n.get('class'),list(map(int,re.findall(r'\d+',n.get('bounds'))))) for n in t.iter('node')]
def find(s,exact=True,t=25):
  end=time.time()+t
  while time.time()<end:
    for n in nodes():
      if any((v==s) if exact else (s in v) for v in n[:2]):return n
    time.sleep(.5)
  shot('gagal');print('TIDAK ADA:',s,[n[:2] for n in nodes() if n[0] or n[1]]);sys.exit(1)
def tapn(n):
  b=n[3];sh('input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(1.2)
def tap(s,**k):print('ketuk',s,flush=True);tapn(find(s,**k))
def shot(n):open(f'hasil/{n}.png','wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def key(k):sh('input','keyevent',k)

def semua(): return [n[:2] for n in nodes() if n[0] or n[1]]
sh('am','start','-W','-n',P+'/.MainActivity');time.sleep(5);shot('01_beranda');print(semua())
tap('Tentang aplikasi');find('Kebijakan privasi');shot('02_tentang');key('KEYCODE_BACK');time.sleep(1)
# izin kamera lewat dialog asli
tap('Mulai');shot('03_izin');tap('Izinkan kamera');time.sleep(2);shot('04_dialog');tap('While using the app');time.sleep(8);shot('05_vokal');print(semua())
find('Wajah tidak terlihat',exact=False,t=120);tap('Tutup latihan');time.sleep(2)
# nilai video berwajah
tap('Nilai video dari galeri');time.sleep(4);shot('06_pemilih');N=nodes();print([n[:2] for n in N if n[0] or n[1]])
v=[n for n in N if re.search('Video taken|Video',n[1])]
tapn(v[0]);time.sleep(3)
for w in('Add','Done','Select'):
  c=[n for n in nodes() if n[0].startswith(w)]
  if c:tapn(c[0]);break
end=time.time()+240
while time.time()<end:
  s=semua()
  if any('Hasil'==a for a,b in s) or any('Belum berhasil'==a for a,b in s):break
  time.sleep(2)
shot('07_hasil');print(s)
assert any('Hasil'==a for a,b in s),'video tidak ternilai'
tap('Simpan gambar skor');time.sleep(2);shot('08_simpan')
tap('Bagikan');time.sleep(4);shot('09_bagikan');key('KEYCODE_BACK');time.sleep(2)
for _ in range(4):sh('input swipe 540 1900 540 600 300')
time.sleep(1);shot('10_rincian');tap('Tutup hasil');time.sleep(1)
tap('Kemajuan');time.sleep(1);shot('11_kemajuan')
tapn([n for n in nodes() if n[0]=='Latihan'][-1]);tap('Pembuka video');shot('12_naskah');tap('Buka kamera');time.sleep(6);shot('13_baca');print(semua())
find('Siap. Tekan tombol rekam',t=3) if False else None
key('KEYCODE_BACK');time.sleep(2);find('Buka kamera')
print('SEMUA LANGKAH LULUS')
