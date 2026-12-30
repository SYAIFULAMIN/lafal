package com.syaifulamin.cerminbicara

/** Rekaman buatan 40 detik, angka acaknya sama dengan sample() di app.js. */
fun contoh(): List<Bingkai> {
    var benih = 7L; fun acak(): Double { benih = benih * 16807 % 2147483647; return benih / 2147483647.0 }
    val diam = listOf(7.2 to 7.9, 22.5 to 23.3, 33.0 to 33.8); val lirik = listOf(4.0 to 5.0, 10.0 to 11.4, 16.0 to 17.2, 24.0 to 25.0, 30.0 to 31.6, 36.0 to 37.0)
    var a = .1; var w = 1.0; var na = .1; var nw = 1.0; var berikut = 0.0; var t = 0.0
    return buildList {
        while (t < 40) {
            val q = diam.any { t > it.first && t < it.second }
            if (t > berikut) {
                berikut = t + .13 + acak() * .1; val datar = t > 13 && t < 19
                na = if (acak() > .45) (if (datar) .02 + acak() * .05 else .05 + acak() * .13) else .012; nw = .9 + acak() * .2
            }
            a += ((if (q) .004 else na) - a) * .4; w += ((if (q) 1.0 else nw) - w) * .3
            add(Bingkai(t = t, o = a, w = w * .55, s = .1, gy = if (lirik.any { t > it.first && t < it.second }) -.6 else -.1))
            t += 1.0 / 30
        }
    }
}
