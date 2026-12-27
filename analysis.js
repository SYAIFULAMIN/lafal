// Perhitungan murni: dari titik wajah menjadi angka, lalu skor dan saran.
// Semua jarak dibagi jarak antar sudut luar mata, jadi jauh-dekat kamera tidak berpengaruh.

export const OUTER = [61,146,91,181,84,17,314,405,321,375,291,409,270,269,267,0,37,39,40,185];
export const INNER = [78,95,88,178,87,14,317,402,318,324,308,415,310,311,312,13,82,81,80,191];

export const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const mean = a => a.length ? a.reduce((s, v) => s + v, 0) / a.length : 0;
export const pct = (a, p) => {
  if (!a.length) return 0;
  const s = [...a].sort((x, y) => x - y);
  return s[Math.min(s.length - 1, Math.max(0, Math.round(p * (s.length - 1))))];
};

/** Satu bingkai: titik wajah -> {o: bukaan, w: lebar, p: monyong, s: senyum, f: cemberut, y: arah wajah, gx/gy: arah bola mata, bl: kedip} */
export function features(lm, shapes, vw, vh) {
  const d = (a, b) => Math.hypot((lm[a].x - lm[b].x) * vw, (lm[a].y - lm[b].y) * vh, (lm[a].z - lm[b].z) * vw);
  const eye = d(33, 263) || 1;
  const g = n => shapes?.find(c => c.categoryName === n)?.score ?? 0;
  const span = lm[263].x - lm[33].x;
  return {
    o: d(13, 14) / eye,
    w: d(61, 291) / eye,
    p: Math.max(g('mouthPucker'), g('mouthFunnel')),
    s: (g('mouthSmileLeft') + g('mouthSmileRight')) / 2,
    f: (g('mouthFrownLeft') + g('mouthFrownRight')) / 2,
    y: span ? (lm[1].x - lm[33].x) / span : .5,
    // Positif = ke kiri subjek / ke atas.
    gx: (g('eyeLookOutLeft') - g('eyeLookInLeft') + g('eyeLookInRight') - g('eyeLookOutRight')) / 2,
    gy: (g('eyeLookUpLeft') + g('eyeLookUpRight') - g('eyeLookDownLeft') - g('eyeLookDownRight')) / 2,
    bl: (g('eyeBlinkLeft') + g('eyeBlinkRight')) / 2
  };
}

export const DEFAULT_CALIB = { neutral: .55, open: .28, wide: 1.15, round: .8, gx: 0, gy: -.1, y0: .5 };

/** Arah pandang terhadap lensa: 'lensa' | 'kiri' | 'kanan' | 'atas' | 'bawah', atau null saat berkedip. */
export function gaze(f, c) {
  if (f.bl > .5) return null;
  // Kepala menoleh sambil mata tetap ke lensa saling meniadakan, jadi keduanya dijumlah.
  const x = f.gx - c.gx + (f.y - c.y0) * 1.5, y = f.gy - c.gy;
  if (Math.abs(x) > .25 && Math.abs(x) >= Math.abs(y) * .8) return x > 0 ? 'kiri' : 'kanan';
  // Toleransi ke bawah lebih longgar karena naskah berada sedikit di bawah lensa.
  return y < -.3 ? 'bawah' : y > .22 ? 'atas' : 'lensa';
}

// Target tiap vokal. o = bukaan, r = lebar dibanding mulut rileks.
export const VOWELS = {
  A: { o: [.2, .6],   r: [.8, 1.25],  tip: 'Jatuhkan rahang, lidah rebah di dasar mulut. Dua jari harus bisa masuk.' },
  I: { o: [.015, .14], r: [1.09, 1.5], tip: 'Tarik kedua sudut bibir ke samping, gigi hampir bertemu.' },
  U: { o: [0, .13],   r: [.4, .84],   tip: 'Majukan bibir membentuk lubang kecil, seperti meniup lilin.' },
  E: { o: [.06, .24], r: [1.02, 1.4], tip: 'Rahang turun sedikit, sudut bibir tetap melebar.' },
  O: { o: [.09, .34], r: [.45, .92],  tip: 'Bulatkan bibir, beri ruang seukuran telur puyuh.' }
};

/** Kecocokan bentuk 0..1 dan petunjuk untuk selisih terbesar. */
export function match(v, f, neutral) {
  const t = VOWELS[v], r = f.w / neutral;
  const gap = (x, [a, b], tol) => x < a ? (x - a) / tol : x > b ? (x - b) / tol : 0;
  const go = gap(f.o, t.o, .14), gr = gap(r, t.r, .22);
  const score = clamp(1 - Math.hypot(go, gr));
  let hint = 'Pas, tahan bentuk ini';
  if (score < .999) {
    if (Math.abs(go) >= Math.abs(gr)) hint = go < 0 ? 'Buka mulut lebih lebar' : 'Rapatkan rahang sedikit';
    else hint = gr < 0 ? 'Tarik sudut bibir ke samping' : 'Bulatkan, majukan bibir';
  }
  return { score, hint };
}

const interp = (x, pts) => {
  if (x <= pts[0][0]) return pts[0][1];
  for (let i = 1; i < pts.length; i++) if (x <= pts[i][0]) {
    const [a, b] = pts[i - 1], [c, d] = pts[i];
    return b + (d - b) * (x - a) / (c - a);
  }
  return pts.at(-1)[1];
};

/**
 * frames: [{t (detik), o,w,p,s,f,y}] ; words: jumlah kata atau null.
 * Mengembalikan null bila bicara yang terekam terlalu singkat.
 */
export function analyze(frames, words, calib = DEFAULT_CALIB) {
  if (frames.length < 20) return null;
  // Bicara = bukaan atau lebar berubah dalam jendela 0,3 detik.
  let lo = 0, hi = 0;
  const act = frames.map((f, i) => {
    while (frames[lo].t < f.t - .15) lo++;
    while (hi < frames.length - 1 && frames[hi + 1].t <= f.t + .15) hi++;
    let a = 9, b = -9, c = 9, d = -9;
    for (let k = lo; k <= hi; k++) { const q = frames[k]; a = Math.min(a, q.o); b = Math.max(b, q.o); c = Math.min(c, q.w); d = Math.max(d, q.w); }
    return b - a > .014 || d - c > .03;
  });
  const first = act.indexOf(true), last = act.lastIndexOf(true);
  if (first < 0) return null;
  const F = frames.slice(first, last + 1), A = act.slice(first, last + 1);
  const t0 = F[0].t, dur = F.at(-1).t - t0;
  if (dur < 4) return null;

  // Jeda: diam sedikitnya kira-kira 0,4 detik (jendela gerak memakan 0,15 detik di tiap sisi).
  const pauses = [], talk = [];
  let s = 0;
  for (let i = 1; i <= F.length; i++) if (i === F.length || A[i] !== A[s]) {
    const seg = { a: F[s].t - t0 - .15, b: F[Math.min(i, F.length - 1)].t - t0 + .15 };
    if (!A[s] && seg.b - seg.a >= .4) pauses.push(seg);
    s = i;
  }
  let p = 0;
  for (const q of [...pauses, { a: dur, b: dur }]) { if (q.a > p) talk.push(q.a - p); p = q.b; }
  const quiet = pauses.reduce((n, q) => n + q.b - q.a, 0) / dur;
  const longest = Math.max(0, ...talk);

  const T = F.filter((_, i) => A[i]);
  const open = pct(T.map(f => f.o), .9), refO = calib.open * .55;
  const ws = T.map(f => f.w / calib.neutral);
  const range = pct(ws, .95) - pct(ws, .05), refR = Math.max(.12, (calib.wide - calib.round) * .7);
  const smile = mean(T.map(f => f.s)), frown = mean(T.map(f => f.f));
  const facing = F.filter(f => f.y > .33 && f.y < .67).length / F.length;
  const wpm = words ? words / dur * 60 : null;

  // Lirikan: mata lepas dari lensa sedikitnya 0,25 detik. Kedipan mengikuti arah sebelumnya.
  const glances = []; let dir = 'lensa', off = 0, from = 0;
  F.forEach((f, i) => {
    const g = gaze(f, calib) ?? dir, t = f.t - t0;
    if (i && dir !== 'lensa') off += Math.min(.2, f.t - F[i - 1].t);
    if (g !== dir || i === F.length - 1) {
      if (dir !== 'lensa' && t - from >= .25) glances.push({ a: from, b: t, d: dir });
      dir = g; from = t;
    }
  });
  const onLens = 1 - off / dur, perMin = glances.length / dur * 60;

  // Bagian datar: 3 detik bicara tanpa sekali pun membuka mulut cukup lebar.
  const flat = [];
  for (let a = 0; a + 3 <= dur; a += .5) {
    const win = F.filter((f, i) => f.t - t0 >= a && f.t - t0 < a + 3);
    const on = F.filter((f, i) => A[i] && f.t - t0 >= a && f.t - t0 < a + 3).length;
    if (win.length && on / win.length > .6 && Math.max(...win.map(f => f.o)) < refO * .6) {
      const l = flat.at(-1);
      if (l && a <= l.b) l.b = a + 3; else flat.push({ a, b: a + 3 });
    }
  }

  const n = x => Math.round(100 * clamp(x));
  const m = {
    bukaan: { score: n(interp(open / refO, [[.2, .1], [.6, .55], [1, 1]])), value: Math.round(100 * open / calib.open) + '% dari bukaan terlebar' },
    bentuk: { score: n(interp(range / refR, [[.15, .1], [.6, .6], [1, 1]])), value: range / refR >= .9 ? 'Bibir bergerak kaya' : range / refR >= .55 ? 'Cukup bervariasi' : 'Bentuk hampir sama terus' },
    tempo: { score: wpm ? n(interp(wpm, [[50, .15], [85, .6], [110, 1], [150, 1], [180, .6], [230, .15]])) : null, value: wpm ? Math.round(wpm) + ' kata per menit' : 'Perlu naskah untuk dihitung' },
    jeda: { score: n(Math.min(interp(quiet, [[0, .2], [.08, 1], [.3, 1], [.55, .3]]), interp(longest, [[9, 1], [20, .3]]))), value: pauses.length + ' jeda, terpanjang tanpa henti ' + longest.toFixed(0) + ' detik' },
    ekspresi: { score: n(interp(smile - frown * .6, [[0, .35], [.06, .6], [.22, 1]])), value: smile > .22 ? 'Hangat dan ramah' : smile > .06 ? 'Netral' : 'Cenderung datar' },
    kamera: { score: n(interp(facing, [[.3, .1], [.7, .6], [.92, 1]])), value: Math.round(facing * 100) + '% waktu menghadap depan' },
    mata: { score: n(Math.min(interp(onLens, [[.3, .1], [.6, .5], [.88, 1]]), interp(perMin, [[8, 1], [30, .35]]))), value: Math.round(onLens * 100) + '% menatap lensa, ' + glances.length + ' lirikan' }
  };
  const W = { bukaan: 20, bentuk: 20, tempo: 15, jeda: 15, mata: 15, ekspresi: 10, kamera: 5 };
  let sum = 0, tot = 0;
  for (const k in W) if (m[k].score != null) { sum += W[k] * m[k].score; tot += W[k]; }
  return { score: Math.round(sum / tot), m, dur, wpm, quiet, longest, pauses, flat, glances, t0, refO, line: F.map(f => [f.t - t0, f.o]) };
}

/** Tiga hal terpenting untuk diperbaiki, dari skor terendah. */
export function advice(r) {
  const slow = r.wpm && r.wpm < 110, nonstop = r.longest > 10;
  const sum = {}; for (const g of r.glances) sum[g.d] = (sum[g.d] || 0) + g.b - g.a;
  const where = Object.entries(sum).sort((a, b) => b[1] - a[1])[0]?.[0] ?? 'bawah';
  const A = {
    bukaan: { t: 'Buka mulut lebih lebar', d: 'Rahang yang tertahan membuat suara terdengar bergumam. Baca ulang naskah dengan bukaan dilebih-lebihkan dua kali, lalu baca normal.', go: 'buka', b: 'Latihan rahang' },
    bentuk: { t: 'Bedakan bentuk tiap vokal', d: 'Bibirmu kurang berpindah antara melebar dan membulat, jadi I, U, E, O terdengar mirip. Latih perpindahan ekstremnya dulu.', go: 'senyum', b: 'Senyum lalu monyong' },
    tempo: slow
      ? { t: 'Percepat sedikit', d: 'Tempo di bawah 110 kata per menit mudah terasa berat. Ucapkan per frasa, bukan kata demi kata.', go: 'baca', b: 'Ulangi naskah' }
      : { t: 'Pelankan bicaramu', d: 'Di atas 150 kata per menit, akhir kata sering tertelan. Pakai gulir otomatis Santai dan ikuti lajunya.', go: 'baca', b: 'Ulangi naskah' },
    jeda: nonstop || r.quiet < .08
      ? { t: 'Beri jeda di akhir kalimat', d: `Kamu bicara sampai ${r.longest.toFixed(0)} detik tanpa berhenti. Tutup bibir dan ambil napas di setiap titik; pendengar butuh waktu mencerna.`, go: 'baca', b: 'Ulangi naskah' }
      : { t: 'Kurangi jeda panjang', d: 'Banyak waktu kosong di antara kalimat. Baca naskah sekali dalam hati sebelum merekam supaya mengalir.', go: 'baca', b: 'Ulangi naskah' },
    ekspresi: { t: 'Angkat sudut bibir', d: 'Senyum tipis saat bicara mengubah raut sekaligus warna suara. Mulai dan tutup rekaman dengan senyum.', go: 'tahan', b: 'Tahan senyum' },
    mata: { t: 'Kembalikan mata ke lensa', d: where === 'bawah'
      ? 'Matamu paling sering turun, biasanya karena membaca. Dekatkan naskah ke lensa, atau baca satu frasa lalu ucapkan sambil menatap lensa.'
      : where === 'atas' ? 'Matamu paling sering naik, biasanya saat mengingat kalimat. Ganti dengan jeda diam sambil tetap menatap lensa.'
      : `Matamu paling sering melirik ke ${where}mu. Singkirkan hal yang mengganggu di sisi itu dan tatap lensa sampai kalimat selesai.`, go: 'tatap', b: 'Tahan tatapan' },
    kamera: { t: 'Tetap menghadap kamera', d: 'Wajahmu sering menoleh. Letakkan naskah tepat di dekat lensa dan sejajarkan kamera dengan mata.', go: 'baca', b: 'Ulangi naskah' }
  };
  return Object.entries(r.m).filter(([, v]) => v.score != null && v.score < 85)
    .sort((a, b) => a[1].score - b[1].score).slice(0, 3).map(([k]) => ({ k, ...A[k] }));
}
