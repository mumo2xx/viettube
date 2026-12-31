package vn.viettube.browser.engine

object YouTubeJs {
    const val HOME_URL = "https://m.youtube.com"

    // Trang xác thực chính thức của Google (không tự tạo form đăng nhập, không thu thập mật khẩu).
    const val LOGIN_URL = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F&hl=vi"
    const val SIGNUP_URL = "https://accounts.google.com/SignUp?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F&hl=vi"
    const val ACCOUNT_URL = "https://myaccount.google.com/"
    const val ACCOUNT_CHOOSER_URL = "https://accounts.google.com/AccountChooser?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F"
    const val LOGOUT_URL = "https://accounts.google.com/Logout?continue=https%3A%2F%2Fm.youtube.com%2F"

    const val CHECK_AUTH = "try{window.__vtCheckAuth&&window.__vtCheckAuth();}catch(e){}"

    fun seekTo(seconds: Double): String =
        "(function(){try{if(window.__vtSeekTo){window.__vtSeekTo(" + seconds + ");}}catch(e){}})();"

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

  // ---- v1.3: nhan dien video / tieu de / kenh / tai khoan ----
  function mainVideo() {
    return document.querySelector('video.html5-main-video') || document.querySelector('#movie_player video') || document.querySelector('video');
  }
  function ytVideoId() {
    try {
      var p = new URLSearchParams(location.search);
      var id = p.get('v');
      if (id && /^[A-Za-z0-9_-]{6,}$/.test(id)) return id;
      var m = location.pathname.match(/\/shorts\/([A-Za-z0-9_-]{6,})/);
      if (m) return m[1];
      m = location.pathname.match(/\/live\/([A-Za-z0-9_-]{6,})/);
      if (m) return m[1];
      m = location.pathname.match(/\/embed\/([A-Za-z0-9_-]{6,})/);
      if (m) return m[1];
    } catch (e) {}
    return '';
  }
  function cleanTitle() {
    try {
      var sels = ['.ytp-title-link', 'ytm-watch-header h1', 'ytm-video-primary-info-renderer h1', 'h1.slim-video-information-title', 'ytd-watch-metadata h1', '#title h1'];
      for (var i = 0; i < sels.length; i++) {
        var el = document.querySelector(sels[i]);
        if (el) { var t = (el.textContent || '').trim(); if (t) return t.slice(0, 150); }
      }
      var dt = (document.title || '').replace(/\s*-\s*YouTube\s*$/, '').trim();
      return dt.slice(0, 150);
    } catch (e) { return ''; }
  }
  function channelInfo() {
    var name = '', key = '', url = '';
    try {
      var sels = [
        'ytm-slim-owner-renderer a[href*="/channel/"]', 'ytm-slim-owner-renderer a[href^="/@"]',
        'ytd-video-owner-renderer a[href*="/channel/"]', 'ytd-video-owner-renderer a[href^="/@"]',
        '#owner a[href*="/channel/"]', '#owner a[href^="/@"]',
        '#upload-info a[href*="/channel/"]', '#upload-info a[href^="/@"]'
      ];
      var a = null;
      for (var i = 0; i < sels.length && !a; i++) { a = document.querySelector(sels[i]); }
      if (a) {
        name = (a.textContent || '').trim().slice(0, 80);
        var href = a.getAttribute('href') || '';
        url = href.indexOf('http') === 0 ? href : ('https://m.youtube.com' + href);
        var m = href.match(/\/channel\/([A-Za-z0-9_-]+)/);
        if (m) key = m[1];
        else { m = href.match(/\/@([A-Za-z0-9_.\-]+)/); if (m) key = '@' + m[1]; }
      }
      if (!name) {
        var tn = document.querySelector('.ytp-title-channel-name, ytm-slim-owner-renderer .slim-owner-channel-name');
        if (tn) name = (tn.textContent || '').trim().slice(0, 80);
      }
    } catch (e) {}
    return { name: name, key: key, url: url };
  }
  function detectAuth() {
    try {
      if (document.querySelector('a[href*="ServiceLogin"], a[href*="/signin"], ytm-sign-in-button, button[aria-label*="Đăng nhập"], button[aria-label*="Sign in"]')) return '0';
      if (document.querySelector('#avatar-btn, ytm-account-button, button[aria-label*="Tài khoản"], button[aria-label*="Account"]')) return '1';
    } catch (e) {}
    return '';
  }
  window.__vtSeekTo = function (sec) {
    try {
      var v = mainVideo();
      if (!v) return false;
      var d = v.duration;
      if (!isFinite(d) || d <= 0) return false;
      var t = Number(sec);
      if (!isFinite(t)) return false;
      t = Math.max(0, Math.min(t, Math.max(0, d - 1)));
      v.currentTime = t;
      console.log('VT_DIAG seek ' + Math.round(t));
      return true;
    } catch (e) { return false; }
  };
  window.__vtCheckAuth = function () { var a = detectAuth(); if (a !== '') console.log('VT_AUTH ' + a); };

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

  var lastAuth = '', hadId = false, tick = 0, adWasPlaying = false, savedMuted = false;
  setInterval(function () {
    try {
      apply();
      tick++;
      var v = mainVideo();
      var player = document.querySelector('.html5-video-player');
      var adShowing = !!(player && (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting')));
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
      if (tick % 5 === 0) {
        var a = detectAuth();
        if (a !== '' && a !== lastAuth) { lastAuth = a; console.log('VT_AUTH ' + a); }
      }
      var id = ytVideoId();
      if (id) {
        hadId = true;
        var ch = channelInfo();
        var durMs = (v && isFinite(v.duration) && v.duration > 0) ? Math.round(v.duration * 1000) : 0;
        var live = !!(v && !isFinite(v.duration)) || !!document.querySelector('.ytp-live-badge, .ytp-live');
        var info = {
          id: id, playing: playing, ended: !!(v && v.ended), ad: adShowing,
          title: cleanTitle(), channel: ch.name, channelKey: ch.key, channelUrl: ch.url,
          dur: durMs, pos: (v && isFinite(v.currentTime)) ? Math.round(v.currentTime * 1000) : 0,
          live: live, short: location.pathname.indexOf('/shorts/') === 0
        };
        console.log('VT_STATE ' + JSON.stringify(info));
      } else if (hadId) {
        hadId = false;
        console.log('VT_STATE ' + JSON.stringify({ id: '' }));
      }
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
