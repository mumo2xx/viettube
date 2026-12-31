package vn.viettube.browser.engine

object YouTubeJs {
    const val HOME_URL = "https://m.youtube.com"

    const val MAIN_SCRIPT = """(function(){
  if (window.__vtInit) { if (window.__vtEnsure) window.__vtEnsure(); return; }
  window.__vtInit = true;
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
  var noop = function (e) { e.stopImmediatePropagation(); };
  ['visibilitychange', 'webkitvisibilitychange', 'pagehide', 'freeze'].forEach(function (ev) {
    document.addEventListener(ev, noop, true);
    window.addEventListener(ev, noop, true);
  });
  var userPaused = false, lastPointer = 0, forceUntil = 0;
  ['pointerdown', 'touchstart', 'mousedown', 'keydown'].forEach(function (ev) {
    document.addEventListener(ev, function () { lastPointer = Date.now(); }, true);
  });
  function tryResume(why) {
    try {
      if (userPaused && !isNativeHidden() && Date.now() >= forceUntil) return;
      var v = document.querySelector('video');
      if (!v || v.ended) return;
      if (v.paused) { var p = v.play(); if (p && p.catch) p.catch(function () {}); }
    } catch (e) {}
  }
  window.__vtForcePlay = function () { userPaused = false; forceUntil = Date.now() + 8000; tryResume('force'); };
  document.addEventListener('play', function (e) { if (e.target && e.target.tagName === 'VIDEO') { userPaused = false; forceUntil = 0; } }, true);
  document.addEventListener('ended', function (e) { if (e.target && e.target.tagName === 'VIDEO') userPaused = true; }, true);
  document.addEventListener('pause', function (e) {
    if (!e.target || e.target.tagName !== 'VIDEO') return;
    if (isNativeHidden() || Date.now() < forceUntil) { setTimeout(function () { tryResume('pause'); }, 200); return; }
    if (Date.now() - lastPointer < 2000) userPaused = true;
  }, true);
  var lastReport = '';
  setInterval(function () {
    try {
      apply();
      var v = document.querySelector('video');
      var playing = !!(v && !v.paused && !v.ended);
      if (v && v.paused && !v.ended && (isNativeHidden() || Date.now() < forceUntil)) tryResume('interval');
      var t = (document.title || '').slice(0, 120);
      var key = playing + '|' + t;
      if (key !== lastReport) { lastReport = key; console.log('VT_MEDIA ' + JSON.stringify({ playing: playing, title: t })); }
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
