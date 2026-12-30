import { OUTER, INNER, VOWELS, DEFAULT_CALIB, clamp, features, gaze, match, analyze, advice } from './analysis.js';
import { drawCard, caption, links } from './share.js';

const $ = id => document.getElementById(id);
const esc = s => String(s).replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';');
const calm = matchMedia('(prefers-reduced-motion:reduce)').matches;
// Diisi oleh aplikasi Android (MainActivity.java). Di browser biasa nilainya undefined.
const app = window.CerminApp;
// Awalan 'lafal.' sengaja dipertahankan supaya riwayat pengguna lama tidak hilang.
const load = (k, d) => { try { return JSON.parse(localStorage.getItem('lafal.' + k)) ?? d; } catch { return d; } };
const save = (k, v) => { try { localStorage.setItem('lafal.' + k, JSON.stringify(v)); } catch {} };

let calib = { ...DEFAULT_CALIB, ...load('calib', {}) };
let hist = load('hist', []);

/* ---------- Gambar mulut ---------- */
const SHAPES = { A: [96, .92, 0], I: [16, 1.12, 0], U: [20, .5, 1], E: [44, 1.04, 0], O: [66, .64, .8] };
let uid = 0;
function mouthDrawer(svg) {
  const id = 'mulut' + uid++; // jangan 'm1': bentrok dengan id tombol di beranda, gigi jadi keluar dari bibir
  svg.innerHTML = `<defs><clipPath id="${id}"><path/></clipPath><linearGradient id="${id}g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#5e0716"/><stop offset="1" stop-color="#2a030b"/></linearGradient></defs>
  <path class="o" style="fill:var(--lip)"/><path class="sh" fill="#7a0418" opacity=".35"/><path class="i" fill="url(#${id}g)"/>
  <g clip-path="url(#${id})"><ellipse class="tg" fill="#f0646f"/><rect class="tt" fill="#fff8f2" rx="13"/></g>
  <path class="hl" fill="none" stroke="#ffb9b6" stroke-width="7" stroke-linecap="round" opacity=".75"/>`;
  const q = s => svg.querySelector(s), clip = q('clipPath path');
  return ([g, wide, r]) => {
    const cx = 200, c = 145, hw = 158 * wide, x0 = cx - hw, x1 = cx + hw, iw = hw * (.86 - .1 * r);
    const ut = 34 + 10 * r, lt = 46 + 8 * r, yT = c - g * .42 - ut, yB = c + g * .62 + lt, it = c - g * .56, ib = c + g * .83;
    const upper = `M${x0} ${c}C${x0 + .35 * hw} ${yT + 16} ${cx - .4 * hw} ${yT - 4} ${cx - .17 * hw} ${yT}Q${cx - .06 * hw} ${yT} ${cx} ${yT + 11}Q${cx + .06 * hw} ${yT} ${cx + .17 * hw} ${yT}C${cx + .4 * hw} ${yT - 4} ${x1 - .35 * hw} ${yT + 16} ${x1} ${c}`;
    q('.o').setAttribute('d', upper + `C${x1 - .18 * hw} ${yB - 8} ${cx + .5 * hw} ${yB} ${cx} ${yB}C${cx - .5 * hw} ${yB} ${x0 + .18 * hw} ${yB - 8} ${x0} ${c}Z`);
    q('.sh').setAttribute('d', upper + `C${cx + .5 * iw} ${it} ${cx - .5 * iw} ${it} ${x0} ${c}Z`);
    const inner = `M${cx - iw} ${c}C${cx - .5 * iw} ${it} ${cx + .5 * iw} ${it} ${cx + iw} ${c}C${cx + .5 * iw} ${ib} ${cx - .5 * iw} ${ib} ${cx - iw} ${c}Z`;
    q('.i').setAttribute('d', inner); clip.setAttribute('d', inner);
    const tt = q('.tt'), th = clamp(g * .34, 6, 27) * (1 - .55 * r);
    tt.setAttribute('x', cx - iw * .72); tt.setAttribute('width', iw * 1.44); tt.setAttribute('y', c - g * .42 - 12); tt.setAttribute('height', th + 12);
    const tg = q('.tg'); tg.setAttribute('cx', cx); tg.setAttribute('cy', c + g * .72); tg.setAttribute('rx', iw * .55); tg.setAttribute('ry', g * .34);
    const hy = yB - lt * .42;
    q('.hl').setAttribute('d', `M${cx - hw * .3} ${hy}Q${cx - hw * .12} ${hy + 8} ${cx + hw * .04} ${hy + 8}`);
  };
}
function morpher(svg) {
  const draw = mouthDrawer(svg); let cur = [...SHAPES.A], raf = 0;
  draw(cur);
  return v => {
    const to = SHAPES[v], from = [...cur], t0 = performance.now();
    cancelAnimationFrame(raf);
    if (calm) return draw(cur = [...to]);
    const step = now => {
      const k = clamp((now - t0) / 320), e = 1 - (1 - k) ** 3;
      draw(cur = from.map((a, i) => a + (to[i] - a) * e));
      if (k < 1) raf = requestAnimationFrame(step);
    };
    raf = requestAnimationFrame(step);
  };
}
const homeMouth = morpher($('homeMouth')), tgMouth = morpher($('tgMouth'));
const V = ['A', 'I', 'U', 'E', 'O'];
let homeI = 0, homeTimer = 0;
$('homeVow').innerHTML = V.map(v => `<button id="hv${v}" data-v="${v}">${v}</button>`).join('');
function showHome(i) {
  homeI = i; homeMouth(V[i]); $('homeTip').textContent = VOWELS[V[i]].tip;
  for (const b of $('homeVow').children) b.setAttribute('aria-pressed', b.dataset.v === V[i]);
}
$('homeVow').onclick = e => { const v = e.target.dataset.v; if (v) { clearInterval(homeTimer); showHome(V.indexOf(v)); } };
showHome(0);
if (!calm) homeTimer = setInterval(() => { if (!$('home').hidden && !document.hidden) showHome((homeI + 1) % 5); }, 3200);

/* ---------- Navigasi ---------- */
let view = 'home';
const TRAIN = { vokal: 'Tirukan bentuk vokal', senam: 'Senam bibir dan mata', baca: 'Baca naskah di depan kamera' };
function go(v) {
  if (recording) stopRec(false);
  view = v;
  const tr = v in TRAIN;
  $('home').hidden = v !== 'home'; $('train').hidden = !tr; $('result').hidden = v !== 'hasil'; $('maju').hidden = v !== 'maju';
  document.querySelectorAll('nav button').forEach(b => b.dataset.go === v ? b.setAttribute('aria-current', 'page') : b.removeAttribute('aria-current'));
  if (tr) {
    $('trTitle').textContent = TRAIN[v];
    $('pVokal').hidden = v !== 'vokal'; $('pSenam').hidden = v !== 'senam'; $('pBaca').hidden = v !== 'baca';
    $('train').classList.toggle('reading', v === 'baca');
    if (v === 'vokal') startVowels(); if (v === 'senam') setDrill(drill);
    say(''); $('gauge').hidden = !stream || v !== 'baca';
  } else stopCam();
  if (v !== 'hasil') $('play').pause();
  if (v === 'maju') drawHist();
  scrollTo(0, 0);
}
document.addEventListener('click', e => { const b = e.target.closest('[data-go]'); if (b) { if (b.dataset.drill) drill = b.dataset.drill; go(b.dataset.go); } });

/* ---------- Pelacak wajah ---------- */
let landmarker = null, loading = null;
async function getBytes(url, on) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(url + ' ' + r.status);
  if (!r.body) { const b = new Uint8Array(await r.arrayBuffer()); on(b.length); return b; }
  const rd = r.body.getReader(), parts = []; let n = 0;
  for (;;) { const { done, value } = await rd.read(); if (done) break; parts.push(value); n += value.length; on(value.length); }
  const out = new Uint8Array(n); let p = 0;
  for (const c of parts) { out.set(c, p); p += c.length; }
  return out;
}
function loadTracker() {
  return loading ??= (async () => {
    const total = 14.92e6; let got = 0;
    const on = n => { got += n; $('prog').firstChild.style.width = Math.min(100, got / total * 100) + '%'; $('covT').textContent = `Menyiapkan pelacak bibir, ${(got / 1e6).toFixed(0)} dari 15 MB. Hanya sekali.`; };
    $('prog').hidden = false; on(0);
    const [lib, wasm, model] = await Promise.all([import('./vendor/vision_bundle.js'), getBytes('vendor/vision_wasm_internal.wasm', on), getBytes('vendor/face_landmarker.task', on)]);
    // Berkas sudah di memori, jadi serahkan langsung supaya tidak diunduh dua kali.
    self.Module = { instantiateWasm: (imports, ok) => { WebAssembly.instantiate(wasm, imports).then(r => ok(r.instance, r.module)).catch(e => console.error(e)); return {}; } };
    landmarker = await lib.FaceLandmarker.createFromOptions(
      { wasmLoaderPath: new URL('vendor/vision_wasm_internal.js', document.baseURI).href, wasmBinaryPath: 'vendor/vision_wasm_internal.wasm' },
      { baseOptions: { modelAssetBuffer: model, delegate: 'CPU' }, runningMode: 'VIDEO', numFaces: 1, outputFaceBlendshapes: true });
    $('prog').hidden = true;
  })().catch(e => { loading = null; $('prog').hidden = true; throw e; });
}

/* ---------- Kamera ---------- */
const cam = $('cam'), ov = $('ov'), cx = ov.getContext('2d');
let stream = null, mode = null, wake = null, starting = false;
function cover(t, btn = true) { $('cover').hidden = false; $('covT').textContent = t; $('camBtn').hidden = !btn; $('covUpL').hidden = !btn; }
async function startCam() {
  if (stream || starting) return !!stream;
  starting = true;
  try { sessionStorage.setItem('lafal.want', view); } catch {}
  const from = view;
  try {
    if (!navigator.mediaDevices?.getUserMedia) throw Object.assign(new Error(), { name: 'NotAllowedError' });
    cover('Izinkan akses kamera bila diminta.', false);
    const s = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 }, frameRate: { ideal: 30 } } });
    if (view !== from && !(view in TRAIN)) { s.getTracks().forEach(t => t.stop()); return false; }
    stream = s; s.getVideoTracks()[0].onended = () => { stopCam(); cover('Kamera terputus. Nyalakan lagi untuk melanjutkan.'); };
    $('stage').className = 'stage flip';
    cam.srcObject = stream; await cam.play();
    cover('Menyiapkan pelacak bibir.', false);
    await loadTracker();
    if (!stream) return false;
    $('cover').hidden = true; mode = 'live'; neutral = []; resetVowel();
    $('gauge').hidden = view !== 'baca';
    app?.layarNyala(true); try { wake = await navigator.wakeLock?.request('screen'); } catch {}
    requestAnimationFrame(loop);
    return true;
  } catch (e) {
    stopCam();
    cover(e.name === 'NotAllowedError' || e.name === 'SecurityError'
      ? 'Kamera belum diizinkan. Bila tadi kamu sudah mengizinkan, tekan sekali lagi.' + (window.claude ? ' Di dalam aplikasi Claude kamera memang tidak tersedia: buka halaman ini di Chrome atau Safari, atau pakai rekaman video.' : ' Kalau tetap gagal, izinkan kamera di pengaturan situs browser, atau pakai rekaman video.')
      : e.name === 'NotFoundError' ? 'Kamera tidak ditemukan di perangkat ini. Kamu bisa memakai rekaman video.'
      : e.name === 'NotReadableError' ? 'Kamera sedang dipakai aplikasi lain. Tutup aplikasi itu, lalu coba lagi.'
      : 'Pelacak gagal dimuat. Periksa koneksi, lalu coba lagi.');
    console.error(e);
    return false;
  } finally { starting = false; }
}
function stopCam() {
  stream?.getTracks().forEach(t => { t.onended = null; t.stop(); }); stream = null; mode = null;
  cam.pause(); cam.srcObject = null; if (cam.src) { cam.removeAttribute('src'); cam.load(); }
  cx.clearRect(0, 0, ov.width, ov.height); wake?.release?.().catch(() => {}); wake = null; app?.layarNyala(false);
  $('stage').className = 'stage flip'; $('gauge').hidden = true; say('');
  cover('Nyalakan kamera untuk mulai. Duduk menghadap cahaya, wajah terlihat penuh.');
}
$('camBtn').onclick = startCam;

let lastV = -1, lastTs = 0, missing = 0;
function detect() {
  if (cam.videoWidth && ov.width !== cam.videoWidth) { ov.width = cam.videoWidth; ov.height = cam.videoHeight; }
  lastTs = Math.max(lastTs + 1, performance.now());
  const r = landmarker.detectForVideo(cam, lastTs), lm = r.faceLandmarks[0];
  cx.clearRect(0, 0, ov.width, ov.height);
  if (!lm) return null;
  const path = a => a.forEach((i, n) => cx[n ? 'lineTo' : 'moveTo'](lm[i].x * ov.width, lm[i].y * ov.height));
  cx.beginPath(); path(OUTER); cx.closePath(); path(INNER); cx.closePath();
  cx.fillStyle = '#ff5a6e66'; cx.fill('evenodd');
  cx.lineWidth = Math.max(2, ov.width / 260); cx.strokeStyle = '#fff'; cx.stroke();
  cx.fillStyle = '#fff';
  for (const i of [61, 291, 0, 17]) { cx.beginPath(); cx.arc(lm[i].x * ov.width, lm[i].y * ov.height, cx.lineWidth * 1.8, 0, 7); cx.fill(); }
  for (const [c, e] of [[468, 469], [473, 474]]) if (lm[e]) {
    const x = lm[c].x * ov.width, y = lm[c].y * ov.height, r = Math.hypot(lm[e].x * ov.width - x, lm[e].y * ov.height - y);
    cx.beginPath(); cx.arc(x, y, r, 0, 7); cx.stroke();
  }
  return features(lm, r.faceBlendshapes[0]?.categories, ov.width, ov.height);
}
let prev = 0;
function loop(now) {
  if (mode !== 'live') return;
  requestAnimationFrame(loop);
  if (cam.currentTime === lastV || cam.readyState < 2) return;
  lastV = cam.currentTime;
  const dt = Math.min(.12, (now - prev) / 1000); prev = now;
  const f = detect();
  if (!f) { if (++missing > 12) say('Wajah tidak terlihat. Posisikan wajah di tengah'); return; }
  missing = 0;
  if (view === 'vokal') vowelTick(f, dt); else if (view === 'senam') drillTick(f, dt); else if (view === 'baca') readTick(f, now);
}
let said = '';
function say(t) { if (t === said) return; said = t; $('say').textContent = t; $('say').hidden = !t; }

/* ---------- Ukuran mulut rileks ---------- */
/** Titik tengah pandangan dari bingkai saat menatap lensa. */
function aim(list, c) {
  const e = list.filter(n => n.bl < .5); if (e.length < 5) return;
  const mid = k => e.map(n => n[k]).sort((a, b) => a - b)[e.length >> 1];
  c.gx = mid('gx'); c.gy = mid('gy'); c.y0 = clamp(mid('y'), .38, .62);
}
let neutral = [], neutralAt = 0;
function needNeutral(f) {
  if (neutral === null) return false;
  if (!neutral.length) neutralAt = performance.now();
  say('Rilekskan mulut, tatap lensa kamera');
  neutral.push(f);
  // Selesai setelah 24 bingkai bibir rapat, atau 3 detik bila bibir memang tak pernah rapat.
  const shut = neutral.filter(n => n.o < .06);
  if (shut.length >= 24 || neutral.length > 4 && performance.now() - neutralAt > 3000) {
    const use = shut.length > 4 ? shut : neutral.sort((a, b) => a.o - b.o).slice(0, Math.ceil(neutral.length / 2));
    calib.neutral = use.map(n => n.w).sort((a, b) => a - b)[use.length >> 1]; aim(neutral, calib); save('calib', calib); neutral = null;
  }
  return true;
}

/* ---------- Vokal ---------- */
let vi = 0, held = 0, best = {}, done = false, ext = null;
function startVowels() { vi = 0; best = {}; done = false; ext = { open: 0, wide: 0, round: 9 }; resetVowel(); }
function resetVowel() {
  held = 0; const v = V[vi];
  tgMouth(v); $('tgV').textContent = v; $('tgN').textContent = `Bentuk ke-${vi + 1} dari 5`; $('tgTip').textContent = VOWELS[v].tip;
  $('hold').firstChild.style.width = 0;
}
function vowelTick(f, dt) {
  if (done || needNeutral(f)) return;
  const v = V[vi], m = match(v, f, calib.neutral), r = f.w / calib.neutral;
  best[v] = Math.max(best[v] || 0, m.score);
  if (m.score > .7) {
    if (v === 'A') ext.open = Math.max(ext.open, f.o);
    if (v === 'I') ext.wide = Math.max(ext.wide, r);
    if (v === 'U') ext.round = Math.min(ext.round, r);
  }
  held = clamp(held + (m.score >= .75 ? dt / 1.2 : -dt / 2.5));
  $('hold').firstChild.style.width = held * 100 + '%'; $('hold').setAttribute('aria-valuenow', Math.round(held * 100));
  say(m.hint);
  if (held >= 1) nextVowel();
}
function nextVowel() {
  if (vi < 4) { vi++; resetVowel(); return; }
  if (!V.some(v => best[v] > .05)) { startVowels(); return; }
  done = true;
  if (ext.open) calib.open = clamp(ext.open, .18, .6);
  if (ext.wide) calib.wide = clamp(ext.wide, 1.08, 1.4);
  if (ext.round < 9) calib.round = clamp(ext.round, .5, .9);
  save('calib', calib);
  const s = V.map(v => [v, Math.round((best[v] || 0) * 100)]), weak = [...s].sort((a, b) => a[1] - b[1])[0];
  const avg = Math.round(s.reduce((n, x) => n + x[1], 0) / 5);
  log('Vokal', avg);
  showResult({ kind: 'vokal', score: avg, title: avg >= 85 ? 'Kelima bentukmu sudah jelas' : `Huruf ${weak[0]} masih perlu dilatih`, sub: ext.open || ext.wide || ext.round < 9 ? 'Rentang gerak mulutmu sudah disimpan. Skor baca naskah berikutnya memakai ukuran bibirmu sendiri.' : 'Belum ada bentuk yang cukup pas untuk mengukur rentang gerakmu. Coba sekali lagi dengan cahaya lebih terang.',
    met: s.map(([v, n]) => ({ n: 'Vokal ' + v, s: n, v: VOWELS[v].tip })), fix: [avg >= 85 ? { t: 'Pakai di kalimat', d: 'Bentuknya sudah tepat. Sekarang bawa ke kalimat sungguhan sambil membaca naskah.', go: 'baca', b: 'Baca naskah' } : { t: `Ulangi ${weak[0]} di depan cermin`, d: VOWELS[weak[0]].tip, go: 'vokal', b: 'Ulangi vokal' }] });
}
$('skip').onclick = () => { if (!done) nextVowel(); };

/* ---------- Senam bibir ---------- */
const DRILLS = {
  senyum: { n: 'Senyum lalu monyong', goal: 10, unit: 'kali', tip: 'Tarik bibir selebar mungkin, lalu majukan sampai bulat. Satu pasang dihitung satu.' },
  buka: { n: 'Buka lalu tutup', goal: 10, unit: 'kali', tip: 'Jatuhkan rahang selebar yang nyaman, lalu katupkan bibir. Berhenti bila rahang terasa sakit.' },
  tahan: { n: 'Tahan senyum', goal: 10, unit: 'detik', tip: 'Angkat kedua sudut bibir dan tahan. Hitungan berhenti saat senyum turun.' },
  tatap: { n: 'Tahan tatapan', goal: 20, unit: 'detik', tip: 'Tatap lensa kamera, bukan gambarmu di layar. Boleh berkedip; hitungan berhenti saat mata melirik.' }
};
let drill = 'senyum', reps = 0, phase = 0;
$('drills').innerHTML = Object.entries(DRILLS).map(([k, d]) => `<button id="dr-${k}" data-k="${k}">${d.n}</button>`).join('');
$('drills').onclick = e => e.target.dataset.k && setDrill(e.target.dataset.k);
$('drReset').onclick = () => setDrill(drill);
function setDrill(k) {
  drill = k; reps = 0; phase = 0; paintDrill(); $('drTip').textContent = DRILLS[k].tip;
  for (const b of $('drills').children) b.setAttribute('aria-pressed', b.dataset.k === k);
}
function paintDrill() { const d = DRILLS[drill]; $('reps').textContent = Math.floor(reps); $('drBar').style.width = clamp(reps / d.goal) * 100 + '%'; }
function drillTick(f, dt) {
  if (needNeutral(f)) return;
  const d = DRILLS[drill], r = f.w / calib.neutral;
  if (reps >= d.goal) { say(`Selesai, ${d.goal} ${d.unit}. Pilih senam lain atau lanjut baca naskah`); return; }
  if (drill === 'tahan') { if (r > 1.07) { reps += dt; say('Bagus, tahan'); } else say('Angkat sudut bibir'); }
  else if (drill === 'tatap') { const g = gaze(f, calib); if (!g || g === 'lensa') { reps += dt; if (g) say('Bagus, tetap di lensa'); } else say(`Mata ke ${g}. Kembali ke lensa`); }
  else {
    const [a, b, ta, tb] = drill === 'senyum' ? [r > 1.08, r < .87, 'Senyum lebar', 'Sekarang monyong'] : [f.o > .2, f.o < .06, 'Buka lebar', 'Sekarang tutup'];
    if (!phase && a) phase = 1; else if (phase && b) { phase = 0; reps++; }
    say(phase ? tb : ta);
  }
  paintDrill();
  if (reps >= d.goal) log(d.n, null);
}

/* ---------- Baca naskah ---------- */
const TEXTS = [
  { n: 'Pembuka video', t: 'Halo semuanya, selamat datang kembali.\n\nHari ini saya mau berbagi satu kebiasaan kecil yang mengubah cara saya bekerja. Caranya sederhana, tidak butuh alat mahal, dan bisa kamu coba malam ini juga.\n\nSebelum mulai, coba ingat satu tugas yang terus kamu tunda. Sudah ketemu? Simpan dulu di kepala, karena sebentar lagi kita selesaikan bersama.' },
  { n: 'Pengarahan kerja', t: 'Selamat pagi, rekan-rekan.\n\nAda tiga hal untuk hari ini. Pertama, pastikan alat pelindung diri lengkap sebelum masuk area kerja. Kedua, periksa peralatan masing-masing dan laporkan bila ada yang tidak normal. Ketiga, jaga komunikasi dengan tim.\n\nKalau ragu, berhenti dan tanyakan. Tidak ada pekerjaan yang lebih penting dari pulang dengan selamat. Ada pertanyaan?' },
  { n: 'Presentasi', t: 'Terima kasih atas waktunya.\n\nSaya ingin menunjukkan satu masalah, satu usulan, dan satu permintaan. Masalahnya, laporan kita masih disusun manual setiap minggu. Usulannya, data ditarik otomatis sehingga laporan siap setiap pagi.\n\nYang saya minta hari ini adalah persetujuan untuk uji coba selama satu bulan di satu bagian. Bila hasilnya baik, baru kita perluas.' },
  { n: 'Pelafalan sulit', t: 'Ular melingkar-lingkar di atas pagar.\n\nKuku kaki kakekku kaku-kaku.\n\nKelapa diparut, kepala digaruk.\n\nSatu ribu tujuh ratus tujuh puluh tujuh.\n\nDudung, ambilkan dulu dandang di dekat dinding dapur itu.' },
  { n: 'Naskah sendiri', own: 1 }
];
let ti = 0, recording = false, frames = [], t0 = 0, media = null, chunks = [], replay = null, scrollAt = 0, lastOpen = 0, lastLens = 0;
$('own').value = load('own', ''); $('pace').value = load('pace', '0');
$('pace').onchange = () => save('pace', $('pace').value);
$('own').oninput = () => { save('own', $('own').value); $('script').textContent = $('own').value; countWords(); };
$('texts').innerHTML = TEXTS.map((t, i) => `<button id="tx${i}" data-i="${i}">${t.n}</button>`).join('');
$('texts').onclick = e => { if (e.target.dataset.i && !recording) setText(+e.target.dataset.i); };
const script = () => TEXTS[ti].own ? $('own').value.trim() : TEXTS[ti].t;
const wordsOf = s => (s.match(/[\p{L}\p{N}]+(-[\p{L}\p{N}]+)*/gu) || []).length;
function countWords() { const n = wordsOf(script()); $('words').textContent = n ? `${n} kata, kira-kira ${Math.max(5, Math.round(n / 130 * 60))} detik dengan tempo sedang.` : 'Tulis minimal satu paragraf supaya hasilnya berarti.'; }
function setText(i) {
  ti = i; for (const b of $('texts').children) b.setAttribute('aria-pressed', +b.dataset.i === i);
  $('own').hidden = !TEXTS[i].own; $('script').hidden = !!TEXTS[i].own; $('script').textContent = script(); $('script').scrollTop = 0; countWords();
}
setText(0);
const wait = ms => new Promise(r => setTimeout(r, ms));
let counting = false;
$('rec').onclick = async () => {
  if (recording) return stopRec(true);
  if (counting) return;
  if (wordsOf(script()) < 5) { $('words').textContent = 'Naskah masih kosong. Tulis minimal lima kata.'; return; }
  counting = true;
  try {
    if (!stream && !await startCam()) { $('stage').scrollIntoView({ block: 'center' }); return; }
    $('own').hidden = true; $('script').hidden = false; $('script').scrollTop = 0;
    $('count').hidden = false;
    for (const n of [3, 2, 1]) { $('count').textContent = n; await wait(800); if (view !== 'baca' || !stream) return; }
    frames = []; chunks = []; dropReplay(); lastOpen = 0; lastLens = 0; scrollAt = 0; neutral = null;
    try { media = new MediaRecorder(stream); media.ondataavailable = e => e.data.size && chunks.push(e.data); media.start(1000); } catch { media = null; }
    t0 = performance.now(); recording = true; $('rec').textContent = 'Selesai'; say(''); $('train').classList.add('rec'); scrollTo(0, 0);
  } finally { counting = false; $('count').hidden = true; if (!recording && view === 'baca') setText(ti); }
};
function dropReplay() { if (replay) URL.revokeObjectURL(replay); replay = null; $('play').removeAttribute('src'); }
function readTick(f, now) {
  $('gauge').firstChild.style.height = clamp(f.o / (calib.open * .8)) * 100 + '%';
  if (!recording) { if (neutral !== null) { if (!needNeutral(f)) say(''); } else if (!counting) say('Siap. Tekan Mulai baca'); return; }
  const t = (now - t0) / 1000; frames.push({ t, ...f });
  if (f.o > calib.open * .4) lastOpen = t;
  const g = gaze(f, calib); if (!g || g === 'lensa') lastLens = t;
  say(t - lastLens > 1.5 ? 'Kembalikan mata ke lensa' : t - lastOpen > 4 ? 'Buka mulut lebih lebar' : f.y < .3 || f.y > .7 ? 'Hadapkan wajah ke kamera' : '');
  const wpm = +$('pace').value;
  if (wpm) { const el = $('script'), k = t / (wordsOf(script()) / wpm * 60), to = Math.max(0, k * el.scrollHeight - el.clientHeight * .4); if (to > scrollAt) { scrollAt = to; el.scrollTop = to; } }
}
async function stopRec(show) {
  recording = false; $('rec').textContent = 'Mulai baca'; say(''); $('train').classList.remove('rec');
  const m = media; media = null;
  if (m && m.state !== 'inactive') { const end = new Promise(r => m.onstop = r); m.stop(); if (show) await Promise.race([end, wait(1500)]); }
  setText(ti);
  if (!show) return;
  if (chunks.length) replay = URL.createObjectURL(new Blob(chunks, { type: m.mimeType || 'video/webm' }));
  finish(frames, wordsOf(script()));
}

/* ---------- Video dari galeri ---------- */
document.querySelectorAll('.up').forEach(i => {
  i.onchange = () => { const f = i.files[0]; i.value = ''; if (f) runFile(f); };
});
async function runFile(file) {
  go('baca'); stopCam(); dropReplay();
  for (const id of ['pBaca']) $(id).hidden = true;
  $('trTitle').textContent = 'Menganalisis video';
  const url = URL.createObjectURL(file);
  try {
    $('stage').className = 'stage file';
    cover('Menyiapkan pelacak bibir.', false);
    await loadTracker();
    if (view !== 'baca') return;
    cam.src = url; cam.muted = true;
    await new Promise((r, j) => { cam.onloadeddata = r; cam.onerror = () => j(new Error('format')); cam.load(); });
    $('cover').hidden = true; mode = 'file';
    const out = []; let last = -1;
    await cam.play();
    await new Promise(res => {
      const step = () => {
        if (mode !== 'file') return res();
        if (cam.ended) return res();
        if (cam.currentTime !== last && cam.readyState >= 2) {
          last = cam.currentTime; const f = detect(); if (f) out.push({ t: last, ...f });
          say(`Menganalisis ${Math.min(100, Math.round(last / cam.duration * 100)) || 0}%`);
        }
        requestAnimationFrame(step);
      };
      step();
    });
    if (mode !== 'file') return;
    replay = url; const own = { ...calib };
    // Wajah di video bisa orang lain: ukur mulut rileksnya dari video itu sendiri.
    const shut = out.filter(f => f.o < .03).map(f => f.w).sort((a, b) => a - b);
    own.neutral = shut.length > 8 ? shut[shut.length >> 1] : DEFAULT_CALIB.neutral; own.open = DEFAULT_CALIB.open; own.wide = DEFAULT_CALIB.wide; own.round = DEFAULT_CALIB.round;
    // Tanpa kalibrasi, arah pandang yang paling sering dianggap lensa.
    aim(out, own);
    finish(out, null, own);
  } catch (e) {
    console.error(e); stopCam();
    cover(e.message === 'format' ? 'Format video ini tidak bisa dibuka browser. Coba video MP4.' : 'Video gagal dianalisis. Periksa koneksi, lalu coba lagi.');
    if (view === 'baca') { $('pBaca').hidden = false; $('trTitle').textContent = TRAIN.baca; }
  }
}

/* ---------- Hasil ---------- */
const NAMES = { bukaan: 'Bukaan mulut', bentuk: 'Variasi bentuk bibir', tempo: 'Tempo', jeda: 'Jeda', ekspresi: 'Ekspresi', mata: 'Lirikan mata', kamera: 'Arah wajah' };
let cur = null;
function finish(fr, words, cal = calib, demo = false) {
  const r = analyze(fr, words, cal);
  if (!r) {
    go('baca'); stopCam(); dropReplay();
    cover('Rekaman terlalu singkat atau bibir tidak terlihat jelas. Butuh minimal empat detik bicara dengan wajah terang.');
    return;
  }
  const part = +$('part').value;
  const build = r => {
    const top = Object.entries(r.m).filter(x => x[1].score != null).sort((a, b) => b[1].score - a[1].score)[0][0];
    return { kind: 'baca', score: r.score, r, words, fr, cal, demo,
      title: r.score >= 85 ? 'Bicaramu sudah jelas dan hidup' : r.score >= 65 ? 'Dasarnya kuat, tinggal dipertajam' : 'Mulutmu masih banyak tertahan',
      sub: `${demo ? 'Ini contoh dengan data buatan, bukan rekamanmu. ' : ''}Terkuat di ${NAMES[top].toLowerCase()}. Durasi bicara ${Math.round(r.dur)} detik.`,
      met: Object.entries(r.m).map(([k, v]) => ({ n: NAMES[k], s: v.score, v: v.value })), fix: advice(r) };
  };
  $('part').value = '1';
  const id = demo ? null : log('Naskah', r.score);
  $('part').onchange = () => {
    const n = build(analyze(fr, words * +$('part').value, cal));
    const h = hist.find(x => x.id === id); if (h) { h.s = n.score; save('hist', hist); }
    paint(n);
  };
  showResult(build(r));
}
function showResult(x) { go('hasil'); paint(x); }
function paint(x) {
  cur = x;
  $('rScore').textContent = x.score; $('rTitle').textContent = x.title; $('rSub').textContent = x.sub;
  $('again').dataset.go = x.kind; $('share').hidden = !!x.demo;
  $('met').innerHTML = x.met.map(m => `<div class="${m.s != null && m.s < 60 ? 'low' : ''}"><b>${esc(m.n)}</b><em>${m.s ?? 'n/a'}</em><u><i style="width:${m.s ?? 0}%"></i></u><span>${esc(m.v)}</span></div>`).join('');
  $('fix').innerHTML = (x.fix.length ? x.fix : [{ t: 'Naikkan tantangannya', d: 'Semua aspek sudah baik. Coba naskah pelafalan sulit, atau naskahmu sendiri yang lebih panjang.', go: 'baca', b: 'Baca lagi' }])
    .map((f, i) => { const dr = f.go in DRILLS; return `<li><h3>${esc(f.t)}</h3><p>${esc(f.d)}</p><button id="fx${i}" data-go="${dr ? 'senam' : f.go}"${dr ? ` data-drill="${f.go}"` : ''}>${esc(f.b)}</button></li>`; }).join('');
  $('partBox').hidden = !(x.kind === 'baca' && x.words); $('rTime').hidden = x.kind !== 'baca';
  if (x.kind === 'baca') {
    const pl = $('play'); pl.hidden = !replay;
    if (replay && !pl.src) {
      pl.src = replay;
      // Rekaman MediaRecorder tak punya durasi; lompat ke ujung sekali supaya bisa digeser.
      pl.onloadedmetadata = () => { if (pl.duration === Infinity) { pl.currentTime = 1e7; pl.ontimeupdate = () => { pl.ontimeupdate = null; pl.currentTime = 0; }; } };
    }
    const n = x.r.flat.length;
    $('tlNote').textContent = (n ? `Bagian merah: mulut nyaris tidak membuka, ada ${n} bagian. ` : 'Tidak ada bagian yang terlalu datar. ') + 'Celah kosong adalah jeda. ' + (x.r.glances.length ? 'Garis biru di bawah: mata lepas dari lensa.' : 'Mata tidak pernah lama lepas dari lensa.') + (replay ? ' Ketuk grafik untuk memutar detik itu.' : '');
    drawTl();
  }
}
function drawTl() {
  if (cur?.kind !== 'baca' || $('result').hidden) return;
  const el = $('tl'), w = el.clientWidth, h = 170, { line, dur, flat, pauses, glances } = cur.r, b = h - 38;
  if (!w) return;
  const n = Math.max(20, Math.floor(w / 6)), mx = Math.max(cur.r.refO * 1.1, ...line.map(l => l[1]));
  const bin = Array(n).fill(0); for (const [t, o] of line) { const i = Math.min(n - 1, Math.floor(t / dur * n)); bin[i] = Math.max(bin[i], o); }
  const inn = (a, t) => a.some(s => t >= s.a && t <= s.b);
  let s = '';
  bin.forEach((o, i) => { const t = (i + .5) / n * dur; if (inn(pauses, t)) return; const y = Math.max(3, o / mx * (b - 6)); s += `<rect x="${(i / n * w).toFixed(1)}" y="${(b - y).toFixed(1)}" width="4" height="${y.toFixed(1)}" rx="2" style="fill:var(${inn(flat, t) ? '--lip' : '--ink'})"/>`; });
  for (const g of glances) s += `<rect x="${(g.a / dur * w).toFixed(1)}" y="${b + 6}" width="${Math.max(4, (g.b - g.a) / dur * w).toFixed(1)}" height="7" rx="3" style="fill:var(--go)"/>`;
  const st = [5, 10, 15, 30, 60, 120].find(k => dur / k <= 6) || 300;
  for (let t = 0; t <= dur; t += st) s += `<text x="${clamp(t / dur * w, 0, w - 34)}" y="${h - 4}" style="fill:var(--dim);font-size:13px">${t} dtk</text>`;
  el.setAttribute('viewBox', `0 0 ${w} ${h}`); el.innerHTML = s;
}
$('tl').onclick = e => { if (!replay) return; const b = $('tl').getBoundingClientRect(), p = $('play'); p.currentTime = cur.r.t0 + (e.clientX - b.left) / b.width * cur.r.dur; p.play().catch(() => {}); };
$('copy').onclick = async () => {
  const t = `Hasil Cermin Bicara: ${cur.score}/100\n` + cur.met.map(m => `${m.n}: ${m.s ?? 'tidak dinilai'}`).join('\n') + (cur.fix.length ? '\nFokus berikutnya: ' + cur.fix.map(f => f.t).join('; ') : '');
  try { await navigator.clipboard.writeText(t); $('copy').textContent = 'Tersalin'; } catch { $('copy').textContent = 'Gagal menyalin'; }
  setTimeout(() => $('copy').textContent = 'Salin hasil', 1800);
};

/* ---------- Bagikan ---------- */
let card = null, cardUrl = null;
$('share').onclick = async () => {
  const x = cur, t = caption(x), l = links(t), dlg = $('shareBox');
  card = null; if (cardUrl) URL.revokeObjectURL(cardUrl);
  $('cardImg').removeAttribute('src'); $('shText').value = t; $('shNote').textContent = 'Menyiapkan gambar skor.';
  $('shT').href = l.threads; $('shW').href = l.wa; $('shF').href = l.fb;
  $('shGo').hidden = true; $('shSave').hidden = true;
  dlg.showModal();
  try {
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    mouthDrawer(svg)(SHAPES[x.score >= 85 ? 'A' : x.score >= 65 ? 'E' : 'U']);
    const blob = await drawCard(x, svg);
    if (cur !== x) return;
    card = new File([blob], 'skor-cermin-bicara.png', { type: 'image/png' });
    cardUrl = URL.createObjectURL(card); $('cardImg').src = cardUrl; $('shSave').href = cardUrl;
    let can = !!app; if (!can) try { can = !!navigator.canShare?.({ files: [card] }); } catch {}
    $('shGo').hidden = !can; $('shSave').hidden = !!window.claude;
    $('shNote').textContent = can ? 'Untuk story IG, status WA, atau FB: tekan Bagikan gambar, lalu pilih aplikasinya.' : 'Simpan gambarnya, lalu unggah ke story IG, status WA, atau FB.';
  } catch (e) { console.error(e); $('shNote').textContent = 'Gambar gagal dibuat. Kamu masih bisa membagikan teksnya.'; }
};
/** Kirim gambar ke aplikasi Android. Tanpa teks berarti hanya disimpan ke galeri. */
async function toApp(text) {
  const b = new Uint8Array(await card.arrayBuffer()); let s = '';
  for (let i = 0; i < b.length; i += 8192) s += String.fromCharCode(...b.subarray(i, i + 8192));
  $('shNote').textContent = app.gambar(btoa(s), text) ? 'Gambar tersimpan di galeri, album Cermin Bicara.' : 'Gambar gagal disimpan. Kamu masih bisa membagikan teksnya.';
}
$('shSave').onclick = e => { if (app) { e.preventDefault(); toApp(''); } };
$('shGo').onclick = async () => {
  if (app) return toApp($('shText').value);
  try { await navigator.share({ files: [card], text: $('shText').value }); }
  catch (e) { if (e.name !== 'AbortError') $('shNote').textContent = 'Berbagi langsung tidak berhasil. Simpan gambarnya, lalu unggah manual.'; }
};
$('shText').oninput = () => { const l = links($('shText').value); $('shT').href = l.threads; $('shW').href = l.wa; };
$('shCopy').onclick = async () => {
  try { await navigator.clipboard.writeText($('shText').value); $('shCopy').textContent = 'Tersalin'; } catch { $('shText').select(); $('shCopy').textContent = 'Tekan lama untuk salin'; }
  setTimeout(() => $('shCopy').textContent = 'Salin teks', 1800);
};
$('shClose').onclick = () => $('shareBox').close();
$('shareBox').onclick = e => { if (e.target === $('shareBox')) $('shareBox').close(); };

/* ---------- Contoh ---------- */
function sample() {
  const out = []; let seed = 7; const rnd = () => (seed = seed * 16807 % 2147483647) / 2147483647;
  const stops = [[7.2, 7.9], [22.5, 23.3], [33, 33.8]]; let a = .1, w = 1, na = .1, nw = 1, next = 0;
  for (let t = 0; t < 40; t += 1 / 30) {
    const q = stops.some(s => t > s[0] && t < s[1]);
    if (t > next) { next = t + .13 + rnd() * .1; const dull = t > 13 && t < 19; na = rnd() > .45 ? (dull ? .02 + rnd() * .05 : .05 + rnd() * .13) : .012; nw = .9 + rnd() * .2; }
    a += ((q ? .004 : na) - a) * .4; w += ((q ? 1 : nw) - w) * .3;
    const look = [[4, 5], [10, 11.4], [16, 17.2], [24, 25], [30, 31.6], [36, 37]].some(s => t > s[0] && t < s[1]);
    out.push({ t, o: a, w: w * .55, p: 0, s: .1, f: 0, y: .5, gx: 0, gy: look ? -.6 : -.1, bl: 0 });
  }
  return out;
}
$('demo').onclick = () => { dropReplay(); finish(sample(), 82, DEFAULT_CALIB, true); };

/* ---------- Riwayat ---------- */
function log(k, s) { const id = Date.now(); hist.push({ id, k, s }); hist = hist.slice(-200); save('hist', hist); return id; }
function drawHist() {
  const rd = hist.filter(h => h.k === 'Naskah').slice(-20), any = hist.length;
  const d = rd.length > 1 ? rd.at(-1).s - rd[0].s : 0;
  $('mjT').textContent = rd.length > 1 ? (d > 0 ? `Naik ${d} poin sejak latihan pertama` : d < 0 ? `Turun ${-d} poin, saatnya pemanasan lagi` : 'Skormu stabil') : any ? 'Awal yang baik' : 'Belum ada latihan';
  $('mjS').textContent = rd.length > 1 ? `Dari ${rd.length} pembacaan naskah terakhir. Terbaik: ${Math.max(...rd.map(r => r.s))}.` : 'Selesaikan dua kali baca naskah untuk melihat grafik perkembanganmu.';
  $('mjBody').hidden = $('wipe').hidden = !any; $('hist').style.display = rd.length > 1 ? 'block' : 'none';
  $('log').innerHTML = hist.slice(-12).reverse().map(h => `<li><span>${esc(h.k)}<br><span class="small">${new Date(h.id).toLocaleString('id-ID', { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })}</span></span><b>${h.s ?? 'Selesai'}</b></li>`).join('');
  const el = $('hist'), w = el.clientWidth, H = 240; if (rd.length < 2 || !w) return;
  const X = i => 18 + i / (rd.length - 1) * (w - 62), Y = s => H - 24 - s / 100 * (H - 54);
  el.setAttribute('viewBox', `0 0 ${w} ${H}`);
  el.innerHTML = [0, 50, 100].map(g => `<line x1="0" x2="${w - 34}" y1="${Y(g)}" y2="${Y(g)}" style="stroke:var(--line)"/><text x="${w - 28}" y="${Y(g) + 4}" style="fill:var(--dim);font-size:13px">${g}</text>`).join('')
    + `<polyline points="${rd.map((r, i) => X(i) + ',' + Y(r.s)).join(' ')}" style="fill:none;stroke:var(--ink);stroke-width:4;stroke-linejoin:round"/>`
    + rd.map((r, i) => `<circle cx="${X(i)}" cy="${Y(r.s)}" r="6" style="fill:var(--lip);stroke:var(--bg);stroke-width:2"/>`).join('')
    + `<text x="${X(rd.length - 1)}" y="${Y(rd.at(-1).s) - 14}" text-anchor="middle" style="fill:var(--ink);font:700 16px Onest,sans-serif">${rd.at(-1).s}</text>`;
}
let sure = 0;
$('wipe').onclick = () => {
  if (Date.now() - sure > 4000) { sure = Date.now(); $('wipe').textContent = 'Ketuk lagi untuk menghapus'; setTimeout(() => $('wipe').textContent = 'Hapus riwayat', 4000); return; }
  hist = []; save('hist', hist); sure = 0; $('wipe').textContent = 'Hapus riwayat'; drawHist();
};
const ro = new ResizeObserver(() => { drawTl(); if (view === 'maju') drawHist(); }); ro.observe(document.querySelector('main'));

/* ---------- Mulai ---------- */
document.addEventListener('visibilitychange', () => { if (document.hidden && recording) stopRec(true); });
if (app) $('covUpT').textContent = 'Pilih video';
// Tombol kembali Android: tutup dialog, lalu ke beranda. false berarti aplikasi boleh keluar.
window.kembali = () => { if ($('shareBox').open) { $('shareBox').close(); return true; } if (view !== 'home') { go('home'); return true; } return false; };
$('startCam').addEventListener('click', () => startCam());
setDrill('senyum'); startVowels(); cover('Nyalakan kamera untuk mulai. Duduk menghadap cahaya, wajah terlihat penuh.');
// Izin kamera di Claude memuat ulang halaman; kembali ke latihan yang tadi dipilih.
try { const w = sessionStorage.getItem('lafal.want'); sessionStorage.removeItem('lafal.want'); if (w in TRAIN) go(w); } catch {}
// Di aplikasi yang tidak memberi kamera, tawarkan video lebih dulu.
(async () => {
  try {
    const p = await window.claude?.use?.('permissions');
    if (p && await p.state?.('camera') === 'unavailable') { $('startCam').classList.remove('main'); $('homeUpL').classList.add('main'); $('covUpL').classList.add('main'); $('camBtn').classList.remove('main'); }
  } catch {}
})();
