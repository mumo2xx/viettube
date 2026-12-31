package vn.viettube.browser.engine

object YouTubeJs {
    const val HOME_URL = "https://m.youtube.com"

    const val MAIN_SCRIPT = """(function(){
  var nativeHidden = null;
  try { var d = Object.getOwnPropertyDescriptor(Document.prototype, 'hidden'); if (d && d.get) nativeHidden = d.get; } catch (e) {}
  function isNativeHidden() { try { return nativeHidden ? nativeHidden.call(document) : false; } catch (e) { return false; } }
  function apply() {
    try {
      var def = function (o, p, v) { try { Object.defineProperty(o, p, { get: function () { return v; }, configurable: true }); } catch (e) {} };
      def(document, 'hidden', false);
      def(document, 'visibilityState', 'visible');
      def(document, 'webkitHidden', false);
      def(document, 'webkitVisibilityState', 'visible');
      try { document.hasFocus = function () { return true; }; } catch (e) {}
    } catch (e) {}
  }
  window.__vtEnsure = apply;
  apply();
  if (window.__vtInit) return;
  window.__vtInit = true;

  // Gui console.error (da rut gon, bo query) ve native de chan doan
  try {
    var origErr = console.error;
    console.error = function () {
      try {
        var s = '';
        for (var i = 0; i < arguments.length && i < 3; i++) { s += ' ' + String(arguments[i]); }
        s = s.replace(/[?][^\s]*/g, '').slice(0, 160);
        console.log('VT_DIAG console-error' + s);
      } catch (e) {}
      return origErr.apply(console, arguments);
    };
  } catch (e) {}

  var noop = function (e) { e.stopImmediatePropagation(); };
  ['visibilitychange', 'webkitvisibilitychange', 'pagehide', 'freeze'].forEach(function (ev) {
    document.addEventListener(ev, noop, true);
    window.addEventListener(ev, noop, true);
  });
  window.addEventListener('blur', function (e) { if (e.target === window) e.stopImmediatePropagation(); }, true);

  // An khung quang cao
  try {
    var style = document.createElement('style');
    style.textContent = 'ytd-ad-slot-renderer,ytd-promoted-sparkles-web-renderer,ytd-display-ad-renderer,ytd-companion-slot-renderer,ytd-action-companion-ad-renderer,ytd-in-feed-ad-layout-renderer,ytd-promoted-video-renderer,.video-ads,#player-ads,.ytp-ad-module,.ytp-ad-overlay-container,.ytm-promoted-sparkles-web-renderer{display:none!important;}';
    (document.head || document.documentElement).appendChild(style);
  } catch (e) {}

  var userPaused = false, lastPointer = 0, forceUntil = 0, lastResume = 0;
  ['pointerdown', 'touchstart', 'mousedown', 'keydown'].forEach(function (ev) {
    document.addEventListener(ev, function () { lastPointer = Date.now(); }, true);
  });
  function tryResume(why) {
    try {
      if (Date.now() - lastResume < 1500) return;
      if (userPaused && !isNativeHidden() && Date.now() >= forceUntil) return;
      var v = document.querySelector('video');
      if (!v || v.ended || v.error) return;
      var player = document.querySelector('.html5-video-player');
      if (player && (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting'))) return;
      if (v.paused) { lastResume = Date.now(); var p = v.play(); if (p && p.catch) p.catch(function () {}); console.log('VT_DIAG resume ' + why); }
    } catch (e) {}
  }
  window.__vtForcePlay = function () { userPaused = false; forceUntil = Date.now() + 8000; tryResume('force'); };
  document.addEventListener('play', function (e) { if (e.target && e.target.tagName === 'VIDEO') { userPaused = false; forceUntil = 0; } }, true);
  document.addEventListener('ended', function (e) { if (e.target && e.target.tagName === 'VIDEO') userPaused = true; }, true);
  document.addEventListener('pause', function (e) {
    if (!e.target || e.target.tagName !== 'VIDEO') return;
    if (isNativeHidden() || Date.now() < forceUntil) { setTimeout(function () { tryResume('pause'); }, 250); return; }
    if (Date.now() - lastPointer < 2000) userPaused = true;
  }, true);
  document.addEventListener('error', function (e) {
    if (e.target && e.target.tagName === 'VIDEO') { try { console.log('VT_DIAG video-error code=' + (e.target.error && e.target.error.code)); } catch (x) {} }
  }, true);

  // Khoi phuc mem: bam nut thu lai cua YouTube neu co, hoac play lai
  window.__vtRecover = function () {
    try {
      var btn = document.querySelector('.ytp-error .ytp-button, .ytp-error-button, ytm-player-error-message-renderer button, .ytm-player-error button');
      if (btn) { btn.click(); console.log('VT_DIAG recover-click'); return; }
      var v = document.querySelector('video');
      if (v && v.error) { try { v.load(); console.log('VT_DIAG recover-load'); } catch (e) {} }
      tryResume('recover');
    } catch (e) {}
  };

  // Ghi nho vi tri phat
  function posKey() {
    try {
      var p = new URLSearchParams(location.search);
      var id = p.get('v');
      if (id) return 'vt_pos_' + id;
      return 'vt_pos_path_' + location.pathname.slice(0, 80);
    } catch (e) { return ''; }
  }
  var seekDone = false;
  function restorePos(v) {
    if (seekDone || !v) return;
    try {
      var k = posKey(); if (!k) return;
      var raw = localStorage.getItem(k); if (!raw) return;
      seekDone = true;
      var o = JSON.parse(raw);
      if (!o || !o.t || Date.now() - o.ts > 86400000) { localStorage.removeItem(k); return; }
      if (v.currentTime < 3 && o.t > 5) { v.currentTime = o.t; console.log('VT_DIAG restore-pos ' + Math.floor(o.t)); }
      localStorage.removeItem(k);
    } catch (e) {}
  }
  function savePos(v) {
    try {
      if (!v || v.paused || v.ended || !v.currentTime) return;
      var k = posKey(); if (!k) return;
      localStorage.setItem(k, JSON.stringify({ t: v.currentTime, ts: Date.now() }));
    } catch (e) {}
  }

  // Phat hien buffering keo dai / loi phat
  var bufferingSince = 0, lastRecoverReport = 0;
  function checkStall(v) {
    try {
      if (!v) return;
      if (v.paused || v.ended) { bufferingSince = 0; return; }
      if (v.readyState < 3) {
        if (!bufferingSince) { bufferingSince = Date.now(); console.log('VT_DIAG buffering-start'); }
        else if (Date.now() - bufferingSince > 12000 && Date.now() - lastRecoverReport > 30000) {
          lastRecoverReport = Date.now();
          console.log('VT_RECOVER stall ' + Math.round((Date.now() - bufferingSince) / 1000));
        }
      } else if (bufferingSince) {
        console.log('VT_DIAG buffering-end ms=' + (Date.now() - bufferingSince));
        bufferingSince = 0;
      }
    } catch (e) {}
  }
  function checkErrorOverlay() {
    try {
      var e = document.querySelector('.ytp-error, ytm-player-error-message-renderer, .ytm-player-error');
      if (e && e.getBoundingClientRect().height > 0) {
        if (Date.now() - lastRecoverReport > 30000) { lastRecoverReport = Date.now(); console.log('VT_RECOVER error'); }
      }
    } catch (x) {}
  }

  var lastReport = '', tick = 0, adWasPlaying = false, savedMuted = false;
  setInterval(function () {
    try {
      apply();
      tick++;
      var v = document.querySelector('video');
      var player = document.querySelector('.html5-video-player');
      var adShowing = player && (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting'));
      if (adShowing && v) {
        if (!adWasPlaying) { savedMuted = v.muted; adWasPlaying = true; }
        v.muted = true;
        if (isFinite(v.duration) && v.duration > 0) { try { v.currentTime = v.duration - 0.01; } catch (x) {} }
        var skip = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button');
        if (skip) skip.click();
      } else if (adWasPlaying && v) {
        adWasPlaying = false;
        v.muted = savedMuted;
        console.log('VT_DIAG ad-skipped');
      }
      var playing = !!(v && !v.paused && !v.ended);
      if (v && v.paused && !v.ended && !v.error && (isNativeHidden() || Date.now() < forceUntil)) tryResume('interval');
      checkStall(v);
      if (tick % 5 === 0) checkErrorOverlay();
      if (v && playing) { restorePos(v); if (tick % 5 === 0) savePos(v); }
      var t = (document.title || '').slice(0, 120);
      var key = playing + '|' + t;
      var heartbeat = playing && (tick % 10 === 0);
      if (key !== lastReport || heartbeat) { lastReport = key; console.log('VT_MEDIA ' + JSON.stringify({ playing: playing, title: t })); }
    } catch (e) {}
  }, 1000);
})();"""

    const val PLAY_PAUSE = "(function(){var v=document.querySelector('video');if(!v)return;if(v.paused){v.play();}else{v.pause();}})();"
    const val PLAY = "(function(){var v=document.querySelector('video');if(v)v.play();})();"
    const val PAUSE = "(function(){var v=document.querySelector('video');if(v)v.pause();})();"
    const val NEXT = "(function(){var b=document.querySelector('.ytp-next-button');if(b){b.click();return;}var els=document.querySelectorAll('button');for(var i=0;i<els.length;i++){var a=(els[i].getAttribute('aria-label')||'').toLowerCase();if(a.indexOf('next')>=0){els[i].click();return;}}})();"
    const val PREV = "(function(){var b=document.querySelector('.ytp-prev-button');if(b){b.click();return;}var els=document.querySelectorAll('button');for(var i=0;i<els.length;i++){var a=(els[i].getAttribute('aria-label')||'').toLowerCase();if(a.indexOf('previous')>=0){els[i].click();return;}}})();"
    const val FULLSCREEN = "(function(){var b=document.querySelector('.ytp-fullscreen-button');if(b){b.click();return;}var v=document.querySelector('video');if(v&&v.requestFullscreen)v.requestFullscreen();})();"

    fun seekBy(seconds: Int): String =
        "(function(){var v=document.querySelector('video');if(!v)return;try{v.currentTime=Math.max(0,v.currentTime+(" + seconds + "));}catch(e){}})();"
}
