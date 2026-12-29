/* The big screen. The phone runs the game and sends the whole picture each time; this page only draws it. */
(function () {
  'use strict';
  const P = window.Phulkari;
  const stage = document.getElementById('stage');
  const local = /[?&]local=1/.test(location.search);
  const HEROES = false;               // the characters are being redrawn; true brings them back (see also Kit.kt)
  const TEAM = ['#C94C06', '#C21A58', '#12717F', '#55740F', '#3450A8', '#8A2C2C'];
  const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const num = n => String(n).replace(/\B(?=(\d{3})+$)/g, ',');
  const hero = (n, c) => HEROES ? pic(n, c) : '';
  const pic = (n, c) => `<img class="${c || ''}" src="img/${n}.webp" alt="">`;
  const CHECK = '<svg viewBox="0 0 24 24"><path fill="#fff" d="M9.3 19.2L2.8 12.7L5.4 10.1L9.3 14L18.6 4.8L21.2 7.4Z"/></svg>';
  const CROSS = '<svg viewBox="0 0 24 24"><path fill="#fff" d="M5.6 3.5L12 9.9L18.4 3.5L20.5 5.6L14.1 12L20.5 18.4L18.4 20.5L12 14.1L5.6 20.5L3.5 18.4L9.9 12L3.5 5.6Z"/></svg>';

  if (!HEROES) document.body.classList.add('plain');

  // Have every picture ready before it is needed.
  (HEROES ? ['veer_idle', 'veer_happy', 'veer_think', 'veer_oops', 'noor_idle', 'noor_happy', 'noor_think', 'noor_oops', 'bibi'] : ['bibi']).forEach(n => { new Image().src = `img/${n}.webp`; });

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
  /* Rows from the bottom up; the newest one is sewn in from the left. With `ladder` each row carries its points. */
  function cloth(box, m, wide, rowH, ladder, fresh) {
    const rows = P.rows(m.seed, m.cloth.skip), done = m.screen === 'game' ? m.done : m.index, gap = 5, pad = 14;
    const unit = Math.max(1, Math.floor(rowH / P.T)), h = unit * P.T, tag = ladder ? 150 : 0;
    const count = Math.floor((wide - pad * 2 - tag) / h), c = document.createElement('canvas'), g = c.getContext('2d');
    c.width = wide; c.height = pad * 2 + 15 * h + 14 * gap;
    c.style.width = wide / 10 + 'rem'; c.style.height = c.height / 10 + 'rem';
    const left = pad + (wide - pad * 2 - tag - count * h) / 2, top = i => pad + (14 - i) * (h + gap);
    function base() {
      g.fillStyle = m.screen === 'game' ? m.cloth.d : m.cloth.c; g.fillRect(0, 0, c.width, c.height);
      for (let i = 0; i < 15; i++) {
        const y = top(i), safe = ladder && m.safe.includes(i + 1), here = i === m.index && m.screen === 'game';
        if (here && ladder && i >= done) { g.fillStyle = 'rgba(255,209,102,.22)'; g.fillRect(0, y - 2, c.width, h + 4); }
        if (i >= done) { g.fillStyle = 'rgba(255,255,255,.3)'; for (let x = left; x < left + count * h; x += 24) g.fillRect(x, y + h / 2 - 1.5, 12, 3); }
        if (ladder) {
          g.fillStyle = here || safe ? '#FFD166' : i < done ? '#fff' : 'rgba(255,255,255,.72)';
          g.font = `${here || safe ? 800 : 700} ${here ? 36 : 29}px Paaji`; g.textAlign = 'right'; g.textBaseline = 'middle';
          g.fillText(num(m.ladder[i]), c.width - pad, y + h / 2 + 3);
        }
      }
      for (let i = 0; i < done - (fresh ? 1 : 0); i++) P.band(g, rows[i], left, top(i), unit, count);
    }
    box.innerHTML = ''; box.appendChild(c);
    base();
    if (fresh && done) {
      const t0 = performance.now(), i = done - 1;
      (function sew(t) {
        const k = Math.min(1, Math.max(0, (t - t0) / 900));
        g.save(); g.beginPath(); g.rect(left, top(i), count * h * k, h); g.clip(); P.band(g, rows[i], left, top(i), unit, count); g.restore();
        if (k < 1 && box.contains(c)) requestAnimationFrame(sew);
      })(t0);
    }
  }

  // ---------- screens ----------
  const team = (t, i, m) => `<div class="team ${i === m.turn && m.screen !== 'result' ? 'now' : ''}" style="background:${TEAM[t.c % 6]}"><div class="t">${esc(t.n)}</div><div class="n">${num(t.p)} <span>${esc(t.l)}</span></div></div>`;

  function lobby() {
    return `<div class="scr lobby"><img class="logo" src="img/logo.png" alt="SuperSant Sikhi">${hero('noor_idle', 'her')}${hero('veer_idle', 'him')}
      <div class="sill"><canvas width="1920" height="${HEROES ? 60 : 330}"></canvas><h2>Pick a game on the phone to begin</h2></div></div>`;
  }
  function turn(m) {
    const t = m.teams[m.turn];
    return `<div class="scr turn">${hero(m.turn % 2 ? 'noor_idle' : 'veer_idle', 'hero')}<div class="txt"><h1>${esc(t.n)}</h1><p>You're up! ${esc(t.l)} level, for ${num(m.stake)} points</p><p>Round ${m.round} of ${m.rounds}</p></div>
      <div class="row"><div class="teams">${m.teams.map((x, i) => team(x, i, m)).join('')}</div></div></div>`;
  }
  function board(m) {
    const boy = m.mode === 'SOLO' ? m.index % 2 === 0 : m.turn % 2 === 0;
    const q = m.q.length > 95 ? 'long' : m.q.length > 60 ? 'mid' : '';
    let extra = '';
    if (m.talk) extra = '<div class="note">Ask the room! The clock is stopped, so talk it over.</div>';
    else if (m.bibi) extra = `<div class="say"><div class="face">${pic('bibi')}</div><p>${esc(m.bibi)}</p></div>`;
    else if (m.retry) extra = `<div class="note">Chardi kala! Have another go. ${m.chances ? `${m.chances} second chance${m.chances > 1 ? 's' : ''} left.` : 'That was the last second chance.'}</div>`;
    const opts = m.opts.map((o, i) => `<div class="opt ${m.removed.includes(i) ? 'gone' : ''} ${m.selected === i ? 'pick' : ''}"><b><span>${'ABCD'[i]}</span></b><em>${esc(o)}</em>${m.poll && !m.removed.includes(i) ? `<div class="share">${m.poll[i]}%</div>` : ''}</div>`).join('');
    return `<div class="ask">${!HEROES || m.bibi && !m.talk ? '' : `<div class="who">${hero(boy ? 'veer_think' : 'noor_think')}</div>`}<h1 class="${q}">${esc(m.q)}</h1></div>${extra}<div class="opts">${opts}</div>`;
  }
  function told(m) {
    const boy = (m.index + m.turn) % 2 === 0, who = (boy ? 'veer_' : 'noor_') + (m.right ? 'happy' : 'oops'), t = m.teams[m.turn];
    const head = m.right ? ['Shabash!', 'Spot on!', 'Brilliant!', 'Yes!'][(m.index + m.seed) % 4] : m.selected < 0 ? "Time's up" : 'Not this time';
    const pts = m.mode === 'FAMILY' ? (m.right ? `${num(m.stake)} points for ${esc(t.n)}` : 'No points this turn') : m.right ? `${num(t.p)} points` : `You keep ${num(t.p)}`;
    return `<div class="rq">${esc(m.q)}</div><div class="told">${hero(who, 'hero')}<div class="words"><h2>${head}</h2><div class="pts">${pts}</div>
      ${!m.right && m.selected >= 0 ? `<div class="wrong-a">${CROSS}${esc(m.opts[m.selected])}</div>` : ''}<div class="right-a">${CHECK}${esc(m.opts[m.correct])}</div><div class="fact">${esc(m.fact)}</div></div></div>`;
  }
  function game() {
    return `<div class="scr play"><div class="left"><div class="head"></div><div class="clock"><div class="thread"><i></i></div><div class="n"></div></div><div class="body" style="flex:1;display:flex;flex-direction:column;min-height:0"></div></div><div class="right"></div></div>`;
  }
  function ending(m) {
    const both = hero('noor_happy', 'her') + hero('veer_happy', 'him');
    if (m.screen === 'milestone') return `<div class="scr end"><div class="txt"><h1>${m.index === 5 ? 'Five' : 'Ten'} rows stitched!</h1><div class="n big">${num(m.teams[0].p)} points</div><p>Knotted in tight. Nothing can take them away now.</p></div>${both}<div class="cloth"></div></div>`;
    if (m.mode === 'SOLO') {
      const whole = m.index >= m.total, h = whole ? 'Sava lakh! The whole cloth!' : m.walked ? 'Good stop' : m.index >= 10 ? 'What a climb!' : m.index >= 5 ? 'Shabash!' : 'Chardi kala!';
      return `<div class="scr end"><div class="txt"><h1>${h}</h1><div class="n big">${num(m.teams[0].p)} points</div><p>${m.best ? `Best ever at ${esc(m.level)}` : `${m.index} of ${m.total} rows stitched at ${esc(m.level)}`}</p></div>${both}<div class="cloth"></div></div>`;
    }
    const o = m.teams.slice().sort((a, b) => b.p - a.p), top = o.filter(t => t.p === o[0].p);
    return `<div class="scr end"><div class="txt"><h1>${top.length > 1 ? "It's a draw!" : `Shabash, ${esc(top[0].n)}!`}</h1><p>${top.length > 1 ? esc(top.map(t => t.n).join(' and ')) : 'Everyone learned something today'}</p></div>${both}
      <div class="teams ${o.length > 4 ? 'six' : ''}">${o.map(t => `<div class="team" style="background:${TEAM[t.c % 6]}"><div class="p">${o.filter(x => x.p > t.p).length + 1}</div><div><div class="t">${esc(t.n)}</div><span>${t.r} right at ${esc(t.l)}</span></div><div class="n">${num(t.p)}</div></div>`).join('')}</div></div>`;
  }

  // Only what changed is redrawn, so nothing flickers when the clock ticks.
  let now = null, seen = {};
  function put(el, key, html) { if (seen[key] === html) return false; seen[key] = html; el.innerHTML = html; return true; }

  function show(m) {
    if (typeof m === 'string') m = JSON.parse(m);
    const before = now; now = m;
    const shown = m.phase === 'REVEALED' && m.screen === 'game';
    stage.style.backgroundColor = m.screen === 'lobby' ? '#17A2B0' : m.screen === 'turn' ? TEAM[m.teams[m.turn].c % 6]
      : m.screen === 'game' ? m.cloth.c : m.mode === 'FAMILY' ? '#24296B' : m.index >= m.total ? '#C94C06' : '#0C6F7A';
    if (!before || before.screen !== m.screen) seen = {};
    if (m.screen === 'lobby') {
      if (put(stage, 's', lobby())) {
        const g = stage.querySelector('canvas').getContext('2d');
        if (HEROES) P.band(g, P.rows(1469, -1)[2], 0, 6, 3, 40);
        else P.rows(1699, -1).slice(3, 6).forEach((row, i) => P.band(g, row, 0, i * 110, 6, 20));
      }
    } else if (m.screen === 'turn') put(stage, 's', turn(m));
    else if (m.screen === 'game') {
      put(stage, 's', game());
      const $ = c => stage.querySelector(c), play = $('.play');
      play.className = `scr play ${m.phase === 'LOCKED' ? 'locked' : ''}`; play.style.setProperty('--c', m.cloth.c);
      put($('.head'), 'h', m.mode === 'SOLO' ? `<div class="n">For ${num(m.stake)}</div><span>Question ${Math.min(m.index + 1, m.total)} of ${m.total}, ${esc(m.level)}</span>`
        : `<div class="n">${esc(m.teams[m.turn].n)}</div><span>Round ${m.round} of ${m.rounds}, for ${num(m.stake)} points</span>`);
      const clock = $('.clock'), on = m.timed && !shown;
      clock.style.visibility = on ? 'visible' : 'hidden'; clock.className = `clock ${m.time <= 5 ? 'low' : ''}`;
      if (on) {
        const bar = clock.querySelector('i'); bar.style.transitionDuration = m.time === m.full ? '0s' : '1s';
        bar.style.width = `${94 * m.time / m.full}%`; clock.querySelector('.n').textContent = m.time;
      }
      put($('.body'), 'b', shown ? told(m) : board(m));
      const right = $('.right');
      if (m.mode === 'FAMILY') { right.className = `right ${m.teams.length > 4 ? 'tight' : ''}`; put(right, 'r', `<div class="teams">${m.teams.map((t, i) => team(t, i, m)).join('')}</div>`); }
      else {
        const key = `${m.seed}/${m.done}`;
        if (seen.r !== key) { const fresh = !!seen.r || (shown && m.right); seen.r = key; cloth(right, m, 440, 58, true, fresh); }
      }
    } else if (put(stage, 's', ending(m))) { const box = stage.querySelector('.cloth'); if (box) cloth(box, m, 760, 58, false, true); }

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
