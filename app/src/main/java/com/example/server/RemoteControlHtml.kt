package com.example.server

object RemoteControlHtml {
    fun buildHtml(): String = """<!DOCTYPE html>
<html lang="ru">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <meta name="theme-color" content="#070B14" />
  <link rel="manifest" href="/manifest.webmanifest" />
  <title>Пульт Киоск Плеер Про</title>
  <style>
    :root {
      --bg: #070B14; --surface: #0E1525; --card: #151F35; --border: #283856;
      --cyan: #22D3EE; --blue: #60A5FA; --text: #F1F5F9; --muted: #94A3B8;
      --ok: #10B981; --warn: #F59E0B; --err: #EF4444;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0; padding: 0; background: var(--bg); color: var(--text);
      font-family: -apple-system, BlinkMacSystemFont, "Inter", "Segoe UI", sans-serif;
      padding-bottom: 36px;
    }
    header {
      position: sticky; top: 0; z-index: 20;
      background: rgba(14, 21, 37, 0.94); backdrop-filter: blur(10px);
      border-bottom: 1px solid var(--border); padding: 14px 16px;
    }
    .row { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; }
    .brand { font-weight: 700; font-size: 17px; color: var(--cyan); }
    .badges { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 8px; }
    .badge {
      font-size: 12px; padding: 4px 10px; border-radius: 999px;
      background: var(--card); border: 1px solid var(--border); color: var(--text);
    }
    .badge.ok { border-color: rgba(16,185,129,0.5); color: #6ee7b7; }
    main { max-width: 760px; margin: 0 auto; padding: 14px; display: flex; flex-direction: column; gap: 14px; }
    section {
      background: var(--surface); border: 1px solid var(--border);
      border-radius: 16px; padding: 14px;
    }
    h2 { margin: 0 0 10px; font-size: 15px; color: var(--cyan); font-weight: 600; }
    .btn-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
    button {
      border: 1px solid var(--border); background: var(--card); color: var(--text);
      padding: 12px 14px; border-radius: 12px; font-size: 14px; font-weight: 600;
      cursor: pointer; min-height: 46px;
    }
    button:active { transform: scale(0.98); }
    button.primary { background: var(--cyan); color: #070B14; border-color: var(--cyan); }
    button.danger { background: rgba(239,68,68,0.18); border-color: var(--err); color: #fca5a5; }
    input, select, textarea {
      width: 100%; background: var(--bg); color: var(--text);
      border: 1px solid var(--border); border-radius: 10px;
      padding: 10px 12px; font-size: 14px; margin-bottom: 8px;
    }
    label.check { display: flex; align-items: center; gap: 8px; font-size: 13px; color: var(--muted); margin: 6px 0 10px; }
    label.check input { width: auto; margin: 0; }
    .slide-item {
      display: flex; align-items: center; justify-content: space-between; gap: 8px;
      padding: 10px; border-radius: 12px; background: var(--card); border: 1px solid var(--border);
      margin-bottom: 8px;
    }
    .slide-item.active { border-color: var(--cyan); }
    .slide-meta { font-size: 12px; color: var(--muted); margin-top: 2px; }
  </style>
</head>
<body>
  <header>
    <div class="row">
      <div class="brand">Киоск Плеер Про • Пульт</div>
      <div id="sseStatus" class="badge ok">SSE Подключено</div>
    </div>
    <div class="badges">
      <div id="netBadge" class="badge">Сеть: —</div>
      <div id="slideBadge" class="badge">Слайд: —</div>
      <div id="fpsBadge" class="badge">FPS: —</div>
      <div id="cacheBadge" class="badge">Кэш: 0</div>
    </div>
  </header>

  <main>
    <section>
      <h2>Быстрый запуск URL</h2>
      <input id="quickUrl" type="url" placeholder="https://example.com" />
      <label class="check"><input id="quickProxy" type="checkbox" checked /> Серверный прокси (/api/proxy)</label>
      <div class="btn-grid">
        <button class="primary" onclick="launchUrl(true)">Запустить сейчас</button>
        <button onclick="launchUrl(false)">В плейлист</button>
      </div>
    </section>

    <section>
      <h2>Управление воспроизведением</h2>
      <div class="btn-grid">
        <button onclick="cmd('prev')">◀ Предыдущий</button>
        <button onclick="cmd('next')">Следующий ▶</button>
        <button onclick="cmd('reload')">↻ Перезагрузить</button>
        <button onclick="cmd('toggleFullscreen')">⛶ Во весь экран</button>
        <button onclick="cmd('togglePin')" style="grid-column: span 2;">🔒 Переключить PIN-блокировку</button>
      </div>
    </section>

    <section>
      <h2>Звуковой движок</h2>
      <div class="row" style="margin-bottom:10px;">
        <button id="muteBtn" onclick="cmd('toggleMute')">🔇 Mute</button>
        <div style="flex:1">
          <div style="font-size:12px;color:var(--muted);margin-bottom:4px;">Громкость: <span id="volVal">70</span>%</div>
          <input id="volSlider" type="range" min="0" max="100" value="70" oninput="setVol(this.value)" />
        </div>
      </div>
      <select id="soundSelect" onchange="setSound(this.value)">
        <option value="NONE">Без звука</option>
        <option value="AMBIENT_HUM">Эмбиент-гул</option>
        <option value="CYBER_PULSE">Кибер-пульс</option>
        <option value="DEEP_SPACE">Глубокий космос</option>
      </select>
    </section>

    <section>
      <h2>Экстренное оповещение</h2>
      <input id="alertMsg" type="text" placeholder="Текст срочного объявления..." />
      <select id="alertSev">
        <option value="INFO">Инфо</option>
        <option value="WARNING">Внимание</option>
        <option value="CRITICAL">Тревога</option>
      </select>
      <div class="btn-grid">
        <button class="primary" onclick="sendAlert()">Показать баннер</button>
        <button class="danger" onclick="cmd('clearAlert')">Снять баннер</button>
      </div>
    </section>

    <section>
      <h2>Плейлист</h2>
      <div id="playlistBox"></div>
    </section>
  </main>

  <script>
    if ('serviceWorker' in navigator) {
      navigator.serviceWorker.register('/sw.js').catch(function(){});
    }
    function render(state) {
      document.getElementById('netBadge').textContent = 'Сеть: ' + (state.isOnline ? 'Онлайн' : 'Офлайн');
      document.getElementById('slideBadge').textContent = 'Слайд: ' + (state.activeSlideTitle || '—');
      document.getElementById('fpsBadge').textContent = 'FPS: ' + (state.currentFps || 0);
      document.getElementById('cacheBadge').textContent = 'Кэш: ' + (state.cacheCount || 0);
      var volPct = Math.round((state.settings.masterVolume || 0.7) * 100);
      document.getElementById('volVal').textContent = volPct;
      document.getElementById('volSlider').value = volPct;
      document.getElementById('muteBtn').textContent = state.settings.muted ? '🔊 Вкл. звук' : '🔇 Без звука';
      var list = document.getElementById('playlistBox');
      list.innerHTML = '';
      (state.slides || []).forEach(function(s, idx) {
        var el = document.createElement('div');
        var enabled = s.enabled !== false;
        el.className = 'slide-item' + (idx === state.activeIndex ? ' active' : '');
        if (!enabled) el.style.opacity = '0.55';
        el.innerHTML = '<div style="flex:1;min-width:0;"><strong>' + s.title + '</strong>' +
          '<div class="slide-meta">' + (enabled ? 'Активен' : 'Отключён') + ' • ' + s.type + ' • ' + s.durationSec + 'с</div></div>' +
          '<div style="display:flex;gap:6px;">' +
          '<button onclick="cmd(\'toggleSlideEnabled\', { id: \'' + s.id + '\' })">' + (enabled ? '⏸' : '✓') + '</button>' +
          '<button onclick="playSlide(\'' + s.id + '\')">▶</button></div>';
        list.appendChild(el);
      });
    }
    function cmd(action, extra) {
      fetch('/api/command', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(Object.assign({ action: action }, extra || {}))
      }).then(function(r){ return r.json(); }).then(render).catch(function(){});
    }
    function launchUrl(immediate) {
      var url = document.getElementById('quickUrl').value.trim();
      if (!url) return;
      cmd(immediate ? 'launchUrl' : 'addUrlSlide', {
        url: url,
        useProxy: document.getElementById('quickProxy').checked
      });
    }
    function playSlide(id) { cmd('playSlide', { id: id }); }
    function setVol(v) {
      document.getElementById('volVal').textContent = v;
      cmd('setVolume', { volume: Number(v) / 100 });
    }
    function setSound(s) { cmd('setSoundscape', { soundscape: s }); }
    function sendAlert() {
      var msg = document.getElementById('alertMsg').value.trim();
      if (!msg) return;
      cmd('triggerAlert', {
        message: msg,
        severity: document.getElementById('alertSev').value,
        marquee: true
      });
    }
    fetch('/api/state').then(function(r){ return r.json(); }).then(render).catch(function(){});
    var es = new EventSource('/api/events');
    es.onmessage = function(ev) {
      try { render(JSON.parse(ev.data)); } catch (e) {}
    };
    es.onopen = function() {
      document.getElementById('sseStatus').textContent = 'SSE Подключено';
    };
    es.onerror = function() {
      document.getElementById('sseStatus').textContent = 'Переподключение...';
    };
  </script>
</body>
</html>"""

    const val MANIFEST_JSON = """{
  "name": "Киоск Плеер Про — Пульт",
  "short_name": "Киоск Пульт",
  "start_url": "/?mode=remote",
  "display": "standalone",
  "background_color": "#070B14",
  "theme_color": "#070B14"
}"""

    const val SERVICE_WORKER_JS = """const CACHE = 'kiosk-remote-v1';
self.addEventListener('install', e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(['/', '/?mode=remote', '/manifest.webmanifest'])));
});
self.addEventListener('fetch', e => {
  if (e.request.url.includes('/api/')) return;
  e.respondWith(fetch(e.request).catch(() => caches.match(e.request)));
});"""
}
