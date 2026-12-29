/* Counted-thread embroidery, drawn stitch by stitch.
   app/.../art/Phulkari.kt is the same algorithm in Kotlin: change both together. */
(function (root) {
  const T = 16;                       // cells across one motif
  const MOTIFS = 7;
  // Thread colours: marigold, cotton white, rani pink, leaf green, kesri, sky
  const THREADS = ['#F7A81B', '#FFF6E6', '#DB2469', '#9CBF3B', '#F06A1D', '#4FB3BF'];

  function rng(seed) {
    let a = seed | 0;
    return () => {
      a = (a + 0x6D2B79F5) | 0;
      let t = Math.imul(a ^ (a >>> 15), 1 | a);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  /* Cell value: 0 = bare cloth, else colour slot (1..3) * 2 + direction (0 across, 1 up-down). */
  function cell(motif, x, y) {
    const dx = x - 7.5, dy = y - 7.5, ax = Math.abs(dx), ay = Math.abs(dy), m = ax + ay;
    const side = ax > ay ? 0 : 1, quad = dx * dy > 0 ? 0 : 1;
    switch (motif) {
      case 0:                                             // quartered diamond, two flosses
        if (m > 8) return 0;
        if (ax < 1 || ay < 1) return m < 2 ? 6 : 0;
        return quad ? 5 : 2;
      case 1:                                             // solid diamond, light catching each quarter
        if (m > 8) return m > 13 ? 4 + quad : 0;
        return (m < 2 ? 6 : m < 5 ? 4 : 2) + quad;
      case 2: {                                           // flower with four paired petals
        if (m < 2) return 6;
        const lo = Math.min(ax, ay), hi = Math.max(ax, ay);
        if (lo > 0.6 && hi < 7 && hi - lo > 0.4 && hi - lo < 3.2 && m > 3) return 2 + side;
        if (lo < 1 && hi > 5) return 4 + side;
        return 0;
      }
      case 3: {                                           // lehriya, running waves
        const w = Math.floor(y + (x < 8 ? x : 15 - x)) % 9;
        return w < 3 ? 2 + (x < 8 ? 0 : 1) : w < 5 ? 4 + (x < 8 ? 1 : 0) : w === 6 ? 6 : 0;
      }
      case 4: {                                           // four small diamonds
        const sx = (x % 8) - 3.5, sy = (y % 8) - 3.5;
        if (Math.abs(sx) + Math.abs(sy) > 4) return 0;
        const alt = (x < 8) === (y < 8);
        return (alt ? 2 : 4) + (sx * sy > 0 ? 0 : 1);
      }
      case 5:                                             // kanak, an ear of wheat
        if (ax < 1) return y > 1 ? 7 : 3;
        if (ax < 6 && y > ax - 1 && y < 14 && (Math.floor(ax + (15 - y)) % 4) < 2) return (y < 5 ? 4 : 2) + 1;
        return 0;
      default: {                                          // ghunghat border, nested triangles
        const d = Math.floor(y - 2 * ax);
        if (d >= 0) return Math.floor(d / 3) % 2 === 0 ? (d < 3 ? 3 : 5) : (y > 12 ? 7 : 0);
        return d < -3 && y < 12 && Math.floor(-d / 3) % 2 === 1 ? 4 : 0;
      }
    }
  }

  function shade(hex, k) {
    const n = parseInt(hex.slice(1), 16);
    const f = v => Math.max(0, Math.min(255, Math.round(v * k)));
    return `rgb(${f(n >> 16)},${f((n >> 8) & 255)},${f(n & 255)})`;
  }

  /* What each of the fifteen rows looks like for a given game.
     `skip` is the thread that would vanish into this level's cloth (-1 for none). */
  function rows(seed, skip) {
    const r = rng(seed), out = [];
    let last = -1;
    for (let i = 0; i < 15; i++) {
      let m = Math.floor(r() * MOTIFS); if (m === last) m = (m + 1) % MOTIFS; last = m;
      const pool = [0, 1, 2, 3, 4, 5].filter(t => t !== skip);
      const pick = () => pool.splice(Math.floor(r() * pool.length), 1)[0];
      const a = pick(), b = pick(), c = pick();
      out.push({ motif: m, colours: [a, b, c] });
    }
    return out;
  }

  /* Stitch one band of `count` motifs into ctx at (ox, oy); u = size of one cell in px. */
  function band(ctx, row, ox, oy, u, count, reveal) {
    const W = count * T, end = reveal === undefined ? W : Math.round(W * reveal);
    ctx.lineCap = 'round';
    const at = (x, y) => cell(row.motif, x % T, y);
    const stroke = (v, x0, y0, x1, y1) => {
      const col = THREADS[row.colours[(v >> 1) - 1]], up = v & 1;
      ctx.lineWidth = u * 0.62;
      ctx.strokeStyle = shade(col, up ? 0.84 : 1);        // floss reflects differently by direction
      ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(x1, y1); ctx.stroke();
    };
    for (let y = 0; y < T; y++)
      for (let x = 0; x < end; x++) {
        const v = at(x, y); if (!v || v & 1) continue;
        let e = x; while (e + 1 < end && e - x < 7 && at(e + 1, y) === v) e++;
        stroke(v, ox + (x + 0.35) * u, oy + (y + 0.5) * u, ox + (e + 0.65) * u, oy + (y + 0.5) * u); x = e;
      }
    for (let x = 0; x < end; x++)
      for (let y = 0; y < T; y++) {
        const v = at(x, y); if (!v || !(v & 1)) continue;
        let e = y; while (e + 1 < T && e - y < 7 && at(x, e + 1) === v) e++;
        stroke(v, ox + (x + 0.5) * u, oy + (y + 0.35) * u, ox + (x + 0.5) * u, oy + (e + 0.65) * u); y = e;
      }
  }

  root.Phulkari = { T, MOTIFS, THREADS, rng, cell, rows, band, shade };
})(typeof window === 'undefined' ? globalThis : window);
