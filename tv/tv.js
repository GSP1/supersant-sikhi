/* The big screen. The phone runs the game and sends the whole picture each time; this page only draws it. */
(function () {
  'use strict';
  const P = window.Phulkari;
  const stage = document.getElementById('stage');
  const local = /[?&]local=1/.test(location.search);
  const TEAM = ['#C94C06', '#C21A58', '#12717F', '#55740F', '#3450A8', '#8A2C2C'];
  const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const num = n => String(n).replace(/\B(?=(\d{3})+$)/g, ',');
  const icon = d => `<svg viewBox="0 0 24 24"><path fill="#fff" fill-rule="evenodd" d="${d}"/></svg>`;
  const CHECK = icon('M9.3 19.2L2.8 12.7L5.4 10.1L9.3 14L18.6 4.8L21.2 7.4Z');
  const CROSS = icon('M5.6 3.5L12 9.9L18.4 3.5L20.5 5.6L14.1 12L20.5 18.4L18.4 20.5L12 14.1L5.6 20.5L3.5 18.4L9.9 12L3.5 5.6Z');
  const BIBI = '<div class="bibi"><img src="img/bibi.webp" alt=""></div>';
  // Drawn from the same shapes as res/drawable/shield.xml.
  const S = 'M76,47.5C72,41 66.5,39.5 60,39.5C51,39.5 46,43.5 46,48.8C46,62 77,55.5 77,70.5C77,77 70.5,81 61.5,81C53.5,81 47.5,77.5 44.5,71';
  const SHIELD = `<svg class="shield" viewBox="0 0 120 120" fill="none"><circle cx="60" cy="60" r="56" fill="#0A1C57" stroke="#FF9A1F" stroke-width="5"/><circle cx="60" cy="60" r="51.5" stroke="#FFD79A" stroke-width="1.2"/><circle cx="60" cy="60" r="39" fill="#2450D6" stroke="#FF9A1F" stroke-width="2.5"/>
    ${[0, 1, 2, 3, 4, 5, 6, 7].map(i => `<path transform="rotate(${i * 45} 60 60)" fill="${i % 2 ? '#35B9F2' : '#FFD79A'}" d="M60 10.5L64 15L60 19.5L56 15Z"/>`).join('')}<path d="${S}" stroke="#0A1C57" stroke-width="19"/><path d="${S}" stroke="#FF9A1F" stroke-width="13"/></svg>`;
  const LIFE = [['HALF', 'Half', '50:50'],
    ['SANGAT', 'Sangat', icon('M12 3.5A3.6 3.6 0 1 1 12 10.7A3.6 3.6 0 1 1 12 3.5ZM5 6.5A2.7 2.7 0 1 1 5 11.9A2.7 2.7 0 1 1 5 6.5ZM19 6.5A2.7 2.7 0 1 1 19 11.9A2.7 2.7 0 1 1 19 6.5ZM12 12.2C15.6 12.2 18 14.4 18 17.6V20.5H6V17.6C6 14.4 8.4 12.2 12 12.2ZM4.9 13.2C5.5 13.2 6 13.3 6.4 13.4C5 14.5 4.3 16 4.3 18V19H.8V17.2C.8 14.8 2.5 13.2 4.9 13.2ZM19.1 13.2C21.5 13.2 23.2 14.8 23.2 17.2V19H19.7V18C19.7 16 19 14.5 17.6 13.4C18 13.3 18.5 13.2 19.1 13.2Z')],
    ['BIBI', 'Bibi Ji', BIBI], ['SWAP', 'Swap', icon('M7 3L2 8L7 13V9.6H15V6.4H7ZM17 11V14.4H9V17.6H17V21L22 16Z')]];
  const wired = (inner, c) => `<div class="wire ${c || ''}"><i></i>${inner}</div>`;

  // The room itself never changes, only the colour of its light.
  stage.innerHTML = `<div id="glow"></div><svg id="beams" viewBox="0 0 192 108" preserveAspectRatio="none"><defs><linearGradient id="b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".1"/><stop offset=".75" stop-color="#fff" stop-opacity="0"/></linearGradient></defs>
    ${[-3, -2, -1, 0, 1, 2, 3].map(k => { const t = 96 + k * 17, f = 96 + k * 62; return `<path fill="url(#b)" d="M${t - 1.5} 0H${t + 1.5}L${f + 13} 108H${f - 13}Z"/>`; }).join('')}</svg><div id="show"></div>`;
  const room = document.getElementById('show'), glow = document.getElementById('glow');
  new Image().src = 'img/bibi.webp';

  // ---------- sound ----------
  const Ctx = window.AudioContext || window.webkitAudioContext;
  const audio = Ctx ? new Ctx() : null;
  const clips = {};
  let loop = null, lastCue = null;
  if (audio) ['tap', 'tick', 'lock', 'correct', 'wrong', 'lifeline', 'milestone', 'win', 'think'].forEach(n => {
    fetch(`sound/${n}.ogg`).then(r => r.arrayBuffer()).then(b => audio.decodeAudioData(b, d => { clips[n] = d; if (now) music(now); })).catch(() => {});
  });
  function play(name, repeat) {
    if (!audio || !clips[name]) return null;
    if (audio.state === 'suspended') audio.resume();
    const s = audio.createBufferSource(), g = audio.createGain();
    s.buffer = clips[name]; s.loop = !!repeat; g.gain.value = repeat ? .55 : 1;
    s.connect(g); g.connect(audio.destination); s.start();
    return { stop() { g.gain.linearRampToValueAtTime(0, audio.currentTime + .25); s.stop(audio.currentTime + .3); } };
  }
  function music(m) {
    const want = m.music && m.screen === 'game' && (m.phase === 'ASKING' || m.phase === 'LOCKED');
    if (want && !loop) loop = play('think', true);
    if (!want && loop) { loop.stop(); loop = null; }
  }

  // ---------- cloth ----------
  /* Rows from the bottom up; the newest one is sewn in from the left. */
  function cloth(box, m, wide, rowH) {
    const rows = P.rows(m.seed, m.cloth.skip), done = m.index, gap = 5, pad = 14;
    const unit = Math.max(1, Math.floor(rowH / P.T)), h = unit * P.T;
    const count = Math.floor((wide - pad * 2) / h), c = document.createElement('canvas'), g = c.getContext('2d');
    c.width = wide; c.height = pad * 2 + 15 * h + 14 * gap;
    c.style.width = wide / 10 + 'rem'; c.style.height = c.height / 10 + 'rem';
    const left = pad + (wide - pad * 2 - count * h) / 2, top = i => pad + (14 - i) * (h + gap);
    g.fillStyle = m.cloth.c; g.fillRect(0, 0, c.width, c.height);
    for (let i = 0; i < 15; i++) {
      if (i < done - 1) P.band(g, rows[i], left, top(i), unit, count);
      else if (i >= done) { g.fillStyle = 'rgba(255,255,255,.3)'; for (let x = left; x < left + count * h; x += 24) g.fillRect(x, top(i) + h / 2 - 1.5, 12, 3); }
    }
    box.innerHTML = ''; box.appendChild(c);
    if (!done) return;
    const t0 = performance.now(), i = done - 1;
    (function sew(t) {
      const k = Math.min(1, Math.max(0, (t - t0) / 900));
      g.save(); g.beginPath(); g.rect(left, top(i), count * h * k, h); g.clip(); P.band(g, rows[i], left, top(i), unit, count); g.restore();
      if (k < 1 && box.contains(c)) requestAnimationFrame(sew);
    })(t0);
  }

  /* Fifteen steps; the climbed ones carry the stitch they earned. */
  function ladder(box, m, fresh) {
    box.innerHTML = m.ladder.map((p, i) => {
      const here = i === m.index, won = i < m.done;
      return `<div class="step ${here ? 'here bar' : m.safe.includes(i + 1) ? 'safe' : ''} ${won ? 'won' : ''} ${fresh && i === m.done - 1 ? 'new' : ''}"><b>${i + 1}</b><u>${won ? '<canvas width="32" height="32"></canvas>' : ''}</u>${num(p)}</div>`;
    }).reverse().join('');
    const rows = P.rows(m.seed, m.cloth.skip);
    [...box.querySelectorAll('canvas')].reverse().forEach((c, i) => P.band(c.getContext('2d'), rows[i], 0, 0, 2, 1));
  }

  // ---------- screens ----------
  const team = (t, i, m) => `<div class="team ${i === m.turn ? 'now' : ''}" style="background:${TEAM[t.c % 6]}"><div class="t">${esc(t.n)}</div><div class="n">${num(t.p)}</div></div>`;

  const lobby = () => `<div class="scr lobby"><img class="logo" src="img/logo.png" alt="SuperSant Sikhi">${SHIELD}${wired('<div class="bar"><h2>Pick a game on the phone to begin</h2></div>')}</div>`;
  function turn(m) {
    const t = m.teams[m.turn];
    return `<div class="scr turn">${wired(`<div class="bar"><h1>${esc(t.n)}</h1></div>`)}<p>You're up! ${esc(t.l)} level, for ${num(m.stake)} points</p><p>Round ${m.round} of ${m.rounds}</p>
      <div class="row box"><div class="teams ${m.teams.length > 3 ? 'tight' : ''}">${m.teams.map((x, i) => team(x, i, m)).join('')}</div></div></div>`;
  }
  /* The box on the left: where we are and what help is left, or whatever is being said right now. */
  function side(m) {
    const t = m.teams[m.turn];
    if (m.phase === 'REVEALED') {
      const head = m.right ? ['Shabash!', 'Spot on!', 'Brilliant!', 'Yes!'][(m.index + m.seed) % 4] : m.selected < 0 ? "Time's up" : 'Not this time';
      const pts = m.mode === 'FAMILY' ? (m.right ? `${num(m.stake)} points for ${esc(t.n)}` : 'No points this turn') : m.right ? `${num(t.p)} points` : `You keep ${num(t.p)}`;
      return `<div class="told ${m.right ? 'yes' : ''}"><h2>${head}</h2><p>${pts}</p><p class="fact">${esc(m.fact)}</p></div>`;
    }
    if (m.talk) return `<h2 class="lead">Ask the room!</h2><p>${m.timed ? 'The clock is stopped, so talk it over.' : 'Talk it over. Anyone can help.'}</p>`;
    if (m.bibi) return `<div class="said">${BIBI}<p>${esc(m.bibi)}</p></div>`;
    if (m.retry) return `<h2 class="lead">Chardi kala!</h2><p>Have another go. ${m.chances ? `${m.chances} second chance${m.chances > 1 ? 's' : ''} left.` : 'That was the last second chance.'}</p>`;
    const where = m.mode === 'SOLO' ? [`For ${num(m.stake)}`, `Question ${Math.min(m.index + 1, m.total)} of ${m.total}, ${esc(m.level)}`] : [esc(t.n), `Round ${m.round} of ${m.rounds}, for ${num(m.stake)}`];
    return `<div class="where"><h2>${where[0]}</h2><p>${where[1]}</p></div><div class="lifes">${LIFE.map(l => `<div class="life ${m.used.includes(l[0]) ? 'used' : ''}"><div class="oval">${l[2]}</div>${l[1]}</div>`).join('')}</div>`;
  }
  function options(m) {
    const shown = m.phase === 'REVEALED';
    const one = i => {
      const yes = shown && i === m.correct, no = shown && !yes && i === m.selected, gone = m.removed.includes(i) && !yes;
      return `<div class="bar opt ${yes ? 'yes' : no ? 'no' : gone ? 'gone' : m.selected === i ? 'pick' : ''}">${yes ? CHECK : no ? CROSS : ''}<b>${'ABCD'[i]}:</b><em>${esc(m.opts[i])}</em>${m.poll && !gone && !shown ? `<div class="share">${m.poll[i]}%</div>` : ''}</div>`;
    };
    return [[0, 1], [2, 3]].map(l => wired(`${one(l[0])}${one(l[1])}`, 'line')).join('');
  }
  const ask = m => wired(`<div class="bar"><h1 class="${m.q.length > 80 ? 'long' : m.q.length > 60 ? 'mid' : ''}">${esc(m.q)}</h1></div>`, 'askw');
  function dial(full) {
    const w = 6.283 * 42 / full * .56;
    return Array.from({ length: full }, (_, i) => `<line x1="50" y1="4.5" x2="50" y2="12" stroke-width="${w.toFixed(2)}" class="${i % 5 ? '' : 'f'}" transform="rotate(${360 / full * (i + .5)} 50 50)"/>`).join('');
  }
  const game = () => `<div class="scr play"><div class="top"><div class="side box"></div><div class="mid">${SHIELD}<div class="clock"><svg viewBox="0 0 100 100"><circle cx="50" cy="50" r="49" fill="#050A2B" fill-opacity=".8" stroke="#7F97E6" stroke-width="1.4"/><circle cx="50" cy="50" r="35" fill="none" stroke="#7F97E6" stroke-opacity=".55" stroke-width=".7"/><g></g></svg><div class="n"></div></div></div><div class="right box"></div></div><div class="ask"></div><div class="opts"></div></div>`;
  function ending(m) {
    if (m.screen === 'milestone') return `<div class="scr end"><div class="txt"><h1>${m.index === 5 ? 'Five' : 'Ten'} rows stitched!</h1><div class="n big">${num(m.teams[0].p)} points</div><p>Knotted in tight. Nothing can take them away now.</p></div><div class="cloth box"></div></div>`;
    if (m.mode === 'SOLO') {
      const whole = m.index >= m.total, h = whole ? 'Sava lakh! The whole cloth!' : m.walked ? 'Good stop' : m.index >= 10 ? 'What a climb!' : m.index >= 5 ? 'Shabash!' : 'Chardi kala!';
      return `<div class="scr end"><div class="txt"><h1>${h}</h1><div class="n big">${num(m.teams[0].p)} points</div><p>${m.best ? `Best ever at ${esc(m.level)}` : `${m.index} of ${m.total} rows stitched at ${esc(m.level)}`}</p></div><div class="cloth box"></div></div>`;
    }
    const o = m.teams.slice().sort((a, b) => b.p - a.p), top = o.filter(t => t.p === o[0].p);
    return `<div class="scr end"><div class="txt" style="width:80rem"><h1>${top.length > 1 ? "It's a draw!" : `Shabash, ${esc(top[0].n)}!`}</h1><p>${top.length > 1 ? esc(top.map(t => t.n).join(' and ')) : 'Everyone learned something today'}</p></div>
      <div class="teams ${o.length > 4 ? 'six' : ''}">${o.map(t => `<div class="team bar" style="--f:${TEAM[t.c % 6]}"><div class="p">${o.filter(x => x.p > t.p).length + 1}</div><div class="who"><div class="t">${esc(t.n)}</div><span>${t.r} right at ${esc(t.l)}</span></div><div class="n">${num(t.p)}</div></div>`).join('')}</div></div>`;
  }

  // Only what changed is redrawn, so nothing flickers when the clock ticks.
  let now = null, seen = {};
  function put(el, key, html) { if (seen[key] === html) return false; seen[key] = html; el.innerHTML = html; return true; }

  function show(m) {
    if (typeof m === 'string') m = JSON.parse(m);
    const before = now; now = m;
    const shown = m.phase === 'REVEALED' && m.screen === 'game';
    glow.style.backgroundColor = m.screen === 'turn' ? TEAM[m.teams[m.turn].c % 6] : m.phase === 'LOCKED' ? '#13297C'
      : shown ? (m.right ? '#12805A' : '#55307F') : m.screen === 'result' && m.mode === 'SOLO' && m.index >= m.total ? '#B8520A' : '#1F46C8';
    if (!before || before.screen !== m.screen) seen = {};
    if (m.screen === 'lobby') put(room, 's', lobby());
    else if (m.screen === 'turn') put(room, 's', turn(m));
    else if (m.screen === 'game') {
      put(room, 's', game());
      const $ = c => room.querySelector(c);
      $('.play').className = `scr play ${m.phase === 'LOCKED' ? 'locked' : shown ? 'shown' : ''}`;
      put($('.side'), 'l', side(m)); put($('.ask'), 'q', ask(m)); put($('.opts'), 'o', options(m));
      const clock = $('.clock'), on = m.timed && !shown;
      clock.style.display = on ? '' : 'none'; $('.mid').className = `mid ${on ? '' : 'one'}`; clock.className = `clock ${m.time <= 5 ? 'low' : ''}`;
      if (on) {
        put(clock.querySelector('g'), 'c', dial(m.full));
        clock.querySelectorAll('line').forEach((l, i) => l.classList.toggle('o', i >= m.time)); clock.querySelector('.n').textContent = m.time;
      }
      const right = $('.right');
      if (m.mode === 'FAMILY') { right.className = `right box ${m.teams.length > 4 ? 'tight' : ''}`; put(right, 'r', `<div class="teams">${m.teams.map((t, i) => team(t, i, m)).join('')}</div>`); }
      else { const key = `${m.seed}/${m.index}/${m.done}`; if (seen.r !== key) { seen.r = key; ladder(right, m, shown && m.right); } }
    } else if (put(room, 's', ending(m))) { const box = room.querySelector('.cloth'); if (box) cloth(box, m, 760, 58); }

    if (m.cueId !== lastCue) { if (lastCue !== null && m.sound && m.cue) play(m.cue); lastCue = m.cueId; }
    music(m);
  }

  window.SuperSant = { show };
  show({ screen: 'lobby', cueId: null, sound: false, music: false });
  if (document.fonts && document.fonts.load) Promise.all(['800 30px Paaji', '700 30px Mukta', '500 30px Mukta'].map(f => document.fonts.load(f))).then(() => { const m = now; now = null; seen = {}; show(m); });

  // ---------- Chromecast ----------
  if (local) return;                    // inside the app, on a cable or wireless display
  const sdk = document.createElement('script');
  sdk.src = 'https://www.gstatic.com/cast/sdk/libs/caf_receiver/v3/cast_receiver_framework.js';
  sdk.onload = () => {
    const NS = 'urn:x-cast:com.supersantsikhi.game', cx = cast.framework.CastReceiverContext.getInstance();
    const hello = id => { try { cx.sendCustomMessage(NS, id, { hello: 1 }); } catch (e) { /* the phone also sends when it connects */ } };
    let leaving = null;
    cx.addCustomMessageListener(NS, e => show(e.data));
    cx.addEventListener(cast.framework.system.EventType.READY, () => hello(undefined));
    cx.addEventListener(cast.framework.system.EventType.SENDER_CONNECTED, e => { clearTimeout(leaving); hello(e.senderId); });
    cx.addEventListener(cast.framework.system.EventType.SENDER_DISCONNECTED, () => {
      // A sleeping phone may come back, so wait a while before giving the TV back.
      if (!cx.getSenders().length) leaving = setTimeout(() => cx.stop(), 10 * 60 * 1000);
    });
    const o = new cast.framework.CastReceiverOptions();
    o.disableIdleTimeout = true;        // there is no video, and that isn't idling
    o.customNamespaces = { [NS]: cast.framework.system.MessageType.JSON };
    cx.start(o);
  };
  document.head.appendChild(sdk);
})();
