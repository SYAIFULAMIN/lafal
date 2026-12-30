// Kartu skor ukuran story (1080x1920) dan tombol bagikan.
export const SITE = 'https://lafal.syaifulamin.web.id/';
export const MAKER = '@syaiful.amin.id';
const C = { bg: '#ff8d8f', soft: '#ffe6e1', ink: '#2c0610', dim: '#6d2a35', lip: '#d3122f', line: '#2c061026' };

const wrap = (x, t, max) => {
  const out = ['']; for (const w of t.split(' ')) { const n = (out.at(-1) + ' ' + w).trim(); if (x.measureText(n).width > max && out.at(-1)) out.push(w); else out[out.length - 1] = n; }
  return out;
};

/** x: {score, title, met: [{n, s}]}; mouth: elemen SVG mulut yang sudah digambar. */
export async function drawCard(x, mouth) {
  const cv = document.createElement('canvas'); cv.width = 1080; cv.height = 1920;
  const c = cv.getContext('2d'), head = '600 60px Unbounded', body = '500 34px Onest';
  // Jangan menunggu huruf terlalu lama; huruf bawaan tetap terbaca.
  await Promise.race([Promise.all([document.fonts.load(head), document.fonts.load(body), document.fonts.load('700 34px Onest')]).catch(() => {}), new Promise(r => setTimeout(r, 2500))]);
  const U = n => `600 ${n}px Unbounded, Onest, sans-serif`, O = (n, w = 500) => `${w} ${n}px Onest, sans-serif`;
  const txt = (t, px, py, font, fill = C.ink, al = 'center') => { c.font = font; c.fillStyle = fill; c.textAlign = al; c.fillText(t, px, py); };
  c.fillStyle = C.bg; c.fillRect(0, 0, 1080, 1920);
  c.fillStyle = C.soft; c.fillRect(0, 1090, 1080, 830);

  txt('Skor latihan bicaraku', 540, 230, O(46, 700));
  // Mulut: salin bentuk dari SVG supaya sama persis dengan di layar.
  const q = s => mouth.querySelector(s), P = s => new Path2D(q(s).getAttribute('d')), num = (e, a) => +e.getAttribute(a);
  c.save(); c.translate(540 - 200 * 1.5, 250); c.scale(1.5, 1.5);
  c.fillStyle = C.lip; c.fill(P('.o'));
  c.globalAlpha = .35; c.fillStyle = '#7a0418'; c.fill(P('.sh')); c.globalAlpha = 1;
  c.fillStyle = '#430510'; c.fill(P('.i'));
  c.save(); c.clip(P('.i'));
  const tg = q('.tg'), tt = q('.tt');
  c.fillStyle = '#f0646f'; c.beginPath(); c.ellipse(num(tg, 'cx'), num(tg, 'cy'), num(tg, 'rx'), num(tg, 'ry'), 0, 0, 7); c.fill();
  c.fillStyle = '#fff8f2'; c.beginPath(); c.roundRect(num(tt, 'x'), num(tt, 'y'), num(tt, 'width'), num(tt, 'height'), 13); c.fill();
  c.restore();
  c.globalAlpha = .75; c.strokeStyle = '#ffb9b6'; c.lineWidth = 7; c.lineCap = 'round'; c.stroke(P('.hl')); c.restore();

  c.font = U(280); const sw = c.measureText(x.score).width; c.font = O(56, 700); const uw = c.measureText('/100').width;
  const sx = 540 - (sw + 14 + uw) / 2;
  txt(x.score, sx, 920, U(280), C.ink, 'left'); txt('/100', sx + sw + 14, 920, O(56, 700), C.dim, 'left');
  c.font = U(40); const tl = wrap(c, x.title, 900).slice(0, 2);
  tl.forEach((l, i) => txt(l, 540, (tl.length > 1 ? 990 : 1012) + i * 52, U(40)));

  const met = x.met.filter(m => m.s != null).slice(0, 8);
  met.forEach((m, i) => {
    const px = 90 + (i % 2) * 470, py = 1170 + (i >> 1) * 92;
    txt(m.n, px, py, O(29, 500), C.ink, 'left'); txt(m.s, px + 430, py, O(31, 700), C.ink, 'right');
    c.fillStyle = C.line; c.beginPath(); c.roundRect(px, py + 14, 430, 16, 8); c.fill();
    if (m.s > 0) { c.fillStyle = m.s < 60 ? C.lip : C.ink; c.beginPath(); c.roundRect(px, py + 14, Math.max(16, 4.3 * m.s), 16, 8); c.fill(); }
  });
  txt('Coba Cermin Bicara gratis di', 540, 1572, O(32), C.dim);
  c.fillStyle = C.ink; c.beginPath(); c.roundRect(140, 1594, 800, 88, 44); c.fill();
  txt(SITE.replace(/^https:\/\/|\/$/g, ''), 540, 1652, O(42, 700), C.soft);
  txt('Dibuat oleh ' + MAKER, 540, 1732, O(32), C.dim);
  return new Promise(r => cv.toBlob(r, 'image/png'));
}

export function caption(x) {
  const f = x.fix[0]?.t;
  return `Skor latihan bicaraku ${x.score}/100 😂` + (f && x.score < 100 ? `\nPR-ku berikutnya: ${f.toLowerCase()}.` : '') + `\n\nSkor kamu berapa? Coba di Cermin Bicara, gratis:\n${SITE}\n\nDibuat oleh ${MAKER}`;
}

export const links = t => ({
  threads: 'https://www.threads.net/intent/post?text=' + encodeURIComponent(t),
  wa: 'https://wa.me/?text=' + encodeURIComponent(t),
  fb: 'https://www.facebook.com/sharer/sharer.php?u=' + encodeURIComponent(SITE)
});
