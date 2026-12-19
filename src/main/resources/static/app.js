(() => {
  const canvas = document.getElementById("gameCanvas");
  const ctx = canvas.getContext("2d");

  const elGold = document.getElementById("statGold");
  const elLives = document.getElementById("statLives");
  const elWave = document.getElementById("statWave");
  const elScore = document.getElementById("statScore");
  const elMsg = document.getElementById("statusMessage");
  const elSubtitle = document.getElementById("mapSubtitle");
  const elPalette = document.getElementById("towerPalette");
  const elInspector = document.getElementById("inspectorBody");
  const elMapSelect = document.getElementById("mapSelect");
  const elEndBanner = document.getElementById("endBanner");
  const elEndTitle = document.getElementById("endTitle");
  const elEndSummary = document.getElementById("endSummary");

  const btnWave = document.getElementById("btnWave");
  const btnPause = document.getElementById("btnPause");
  const btnSpeed = document.getElementById("btnSpeed");
  const btnNew = document.getElementById("btnNew");
  const btnMute = document.getElementById("btnMute");
  const btnPlayAgain = document.getElementById("btnPlayAgain");

  let catalog = [];
  let state = null;
  let selectedBuildType = "PULSE";
  let selectedTowerId = null;
  let hoverTile = null;
  let muted = false;
  let speeds = [1, 2, 3];
  let speedIdx = 0;

  let audioCtx = null;
  function tone(freq, dur = 0.08, type = "triangle", vol = 0.06) {
    if (muted) return;
    try {
      if (!audioCtx) audioCtx = new (window.AudioContext || window.webkitAudioContext)();
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();
      osc.type = type;
      osc.frequency.value = freq;
      gain.gain.value = vol;
      osc.connect(gain);
      gain.connect(audioCtx.destination);
      osc.start();
      gain.gain.exponentialRampToValueAtTime(0.001, audioCtx.currentTime + dur);
      osc.stop(audioCtx.currentTime + dur);
    } catch (_) {}
  }

  async function api(path, method = "GET", body = null) {
    const opts = { method, headers: {} };
    if (body !== null) {
      opts.headers["Content-Type"] = "application/json";
      opts.body = JSON.stringify(body);
    }
    const res = await fetch(path, opts);
    return res.json();
  }

  async function loadCatalog() {
    catalog = await api("/api/catalog");
    renderPalette();
  }

  function renderPalette() {
    elPalette.innerHTML = "";
    catalog.forEach((item) => {
      const card = document.createElement("div");
      card.className = "tower-card" + (selectedBuildType === item.type ? " active" : "");
      card.innerHTML = `
        <span class="tower-swatch" style="background:${item.color};box-shadow:0 0 10px ${item.color}"></span>
        <div class="tower-info">
          <strong>${item.name}</strong>
          <span>${item.description}</span>
        </div>
        <span class="tower-cost">${item.cost}g</span>
      `;
      card.onclick = () => {
        selectedBuildType = item.type;
        selectedTowerId = null;
        renderPalette();
        renderInspector();
      };
      elPalette.appendChild(card);
    });
  }

  function renderInspector() {
    if (!state || !selectedTowerId) {
      elInspector.className = "inspector-empty";
      elInspector.textContent = "Click a deployed tower to inspect, upgrade, change targeting, or salvage.";
      return;
    }
    const t = state.towers.find((x) => x.id === selectedTowerId);
    if (!t) {
      selectedTowerId = null;
      return renderInspector();
    }
    elInspector.className = "";
    const powerLabel = t.powered ? "ONLINE (100%)" : "LOW (40%)";
    elInspector.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;">
        <strong style="color:${t.color}">${t.name} T${t.level}</strong>
        <span style="font-size:11px;color:${t.powered ? '#34d399' : '#fbbf24'}">${powerLabel}</span>
      </div>
      <div class="inspector-grid">
        <div class="inspector-stat"><span>DMG</span>${t.damage.toFixed(1)}</div>
        <div class="inspector-stat"><span>RANGE</span>${t.range.toFixed(1)}</div>
        <div class="inspector-stat"><span>RATE</span>${t.fireRate.toFixed(2)}/s</div>
        <div class="inspector-stat"><span>KILLS</span>${t.kills}</div>
      </div>
      <div class="inspector-actions">
        ${t.upgradeCost > 0 ? `<button class="btn primary small" id="btnUpg">Upgrade (${t.upgradeCost}g)</button>` : `<span style="font-size:11px;color:#34d399;align-self:center;">MAX TIER</span>`}
        <button class="btn danger small" id="btnSell">Sell (+${t.sellValue}g)</button>
      </div>
      <div style="margin-top:8px;display:flex;gap:6px;align-items:center;">
        <span style="font-size:11px;color:#94a3b8;">Target:</span>
        <select id="targetSel" class="control-select" style="height:28px;font-size:11px;flex:1;">
          ${["FIRST", "STRONGEST", "CLOSEST", "LOWEST_HP"].map((m) => `<option value="${m}" ${t.targeting === m ? "selected" : ""}>${m}</option>`).join("")}
        </select>
      </div>
    `;
    const btnUpg = document.getElementById("btnUpg");
    if (btnUpg) {
      btnUpg.onclick = async () => {
        const res = await api("/api/tower/upgrade", "POST", { id: t.id });
        if (res.ok) tone(660, 0.12);
        applyState(res.state || res);
      };
    }
    document.getElementById("btnSell").onclick = async () => {
      const res = await api("/api/tower/sell", "POST", { id: t.id });
      if (res.ok) {
        selectedTowerId = null;
        tone(320, 0.1);
      }
      applyState(res.state || res);
    };
    document.getElementById("targetSel").onchange = async (e) => {
      const res = await api("/api/tower/target", "POST", { id: t.id, mode: e.target.value });
      applyState(res.state || res);
    };
  }

  function applyState(next) {
    if (!next || !next.map) return;
    state = next;
    elGold.textContent = state.gold;
    elLives.textContent = state.lives;
    elWave.textContent = `${state.wave} / ${state.maxWaves}`;
    elScore.textContent = state.score.toLocaleString();
    elMsg.textContent = state.message;
    elSubtitle.textContent = `${state.map.name} — ${state.map.subtitle}`;
    btnPause.textContent = state.paused ? "Resume" : "Pause";
    btnSpeed.textContent = `${state.speed}x`;

    if (state.status === "VICTORY" || state.status === "DEFEAT") {
      elEndBanner.classList.remove("hidden");
      elEndTitle.textContent = state.status;
      elEndTitle.style.color = state.status === "VICTORY" ? "#34d399" : "#fb7185";
      elEndSummary.textContent = `Wave ${state.wave}/${state.maxWaves} • Score ${state.score.toLocaleString()}`;
    } else {
      elEndBanner.classList.add("hidden");
    }
    renderInspector();
  }

  async function refreshState() {
    try {
      const s = await api("/api/state");
      applyState(s);
    } catch (_) {}
  }

  canvas.addEventListener("mousemove", (e) => {
    if (!state) return;
    const rect = canvas.getBoundingClientRect();
    const scaleX = canvas.width / rect.width;
    const scaleY = canvas.height / rect.height;
    const tileW = canvas.width / state.map.width;
    const tileH = canvas.height / state.map.height;
    hoverTile = {
      x: Math.floor(((e.clientX - rect.left) * scaleX) / tileW),
      y: Math.floor(((e.clientY - rect.top) * scaleY) / tileH),
    };
  });

  canvas.addEventListener("mouseleave", () => { hoverTile = null; });

  canvas.addEventListener("click", async () => {
    if (!state || !hoverTile) return;
    const existing = state.towers.find((t) => t.x === hoverTile.x && t.y === hoverTile.y);
    if (existing) {
      selectedTowerId = existing.id;
      renderInspector();
      tone(520, 0.05);
      return;
    }
    const res = await api("/api/tower/place", "POST", {
      x: hoverTile.x,
      y: hoverTile.y,
      type: selectedBuildType,
    });
    if (res.ok) tone(560, 0.09);
    else tone(180, 0.12, "sawtooth", 0.05);
    applyState(res.state || res);
  });

  btnWave.onclick = async () => {
    const res = await api("/api/wave/start", "POST", {});
    if (res.ok) tone(440, 0.18, "triangle", 0.08);
    applyState(res.state || res);
  };

  btnPause.onclick = async () => {
    const s = await api("/api/control", "POST", { paused: !(state && state.paused) });
    applyState(s);
  };

  btnSpeed.onclick = async () => {
    speedIdx = (speedIdx + 1) % speeds.length;
    const s = await api("/api/control", "POST", { speed: speeds[speedIdx] });
    applyState(s);
  };

  btnMute.onclick = () => {
    muted = !muted;
    btnMute.textContent = muted ? "🔇" : "🔊";
  };

  async function startNew() {
    selectedTowerId = null;
    const s = await api("/api/new", "POST", { mapId: elMapSelect.value, demo: false });
    applyState(s);
  }
  btnNew.onclick = startNew;
  btnPlayAgain.onclick = startNew;

  function draw() {
    requestAnimationFrame(draw);
    if (!state) return;

    const w = canvas.width;
    const h = canvas.height;
    const cols = state.map.width;
    const rows = state.map.height;
    const tw = w / cols;
    const th = h / rows;

    ctx.fillStyle = "#060a12";
    ctx.fillRect(0, 0, w, h);

    // Draw map tiles
    for (let y = 0; y < rows; y++) {
      const row = state.map.rows[y];
      for (let x = 0; x < cols; x++) {
        const ch = row[x];
        const px = x * tw;
        const py = y * th;

        if (ch === "#") {
          ctx.fillStyle = "#162033";
          ctx.fillRect(px + 1, py + 1, tw - 2, th - 2);
          ctx.fillStyle = "#1f2e4a";
          ctx.fillRect(px + 3, py + 3, tw - 6, th - 8);
        } else {
          ctx.fillStyle = (x + y) % 2 === 0 ? "#0b1220" : "#0e1627";
          ctx.fillRect(px, py, tw, th);
          ctx.strokeStyle = "rgba(148,163,184,0.06)";
          ctx.strokeRect(px, py, tw, th);
        }

        if (ch === "C") {
          const cx = px + tw / 2;
          const cy = py + th / 2;
          const g = ctx.createRadialGradient(cx, cy, 2, cx, cy, tw * 0.45);
          g.addColorStop(0, "#6ee7b7");
          g.addColorStop(0.5, "rgba(52,211,153,0.35)");
          g.addColorStop(1, "rgba(52,211,153,0)");
          ctx.fillStyle = g;
          ctx.beginPath();
          ctx.arc(cx, cy, tw * 0.45, 0, Math.PI * 2);
          ctx.fill();
          ctx.fillStyle = "#34d399";
          ctx.beginPath();
          ctx.moveTo(cx, cy - 11);
          ctx.lineTo(cx + 9, cy);
          ctx.lineTo(cx, cy + 11);
          ctx.lineTo(cx - 9, cy);
          ctx.closePath();
          ctx.fill();
        } else if (ch === "S") {
          const cx = px + tw / 2;
          const cy = py + th / 2;
          const g = ctx.createRadialGradient(cx, cy, 3, cx, cy, tw * 0.48);
          g.addColorStop(0, "#fb7185");
          g.addColorStop(1, "rgba(244,63,94,0)");
          ctx.fillStyle = g;
          ctx.beginPath();
          ctx.arc(cx, cy, tw * 0.48, 0, Math.PI * 2);
          ctx.fill();
          ctx.strokeStyle = "#fda4af";
          ctx.lineWidth = 2;
          ctx.beginPath();
          ctx.arc(cx, cy, 12, 0, Math.PI * 2);
          ctx.stroke();
        } else if (ch === "N") {
          const cx = px + tw / 2;
          const cy = py + th / 2;
          const g = ctx.createRadialGradient(cx, cy, 4, cx, cy, tw * 0.55);
          g.addColorStop(0, "#7dd3fc");
          g.addColorStop(0.6, "rgba(56,189,248,0.28)");
          g.addColorStop(1, "rgba(56,189,248,0)");
          ctx.fillStyle = g;
          ctx.beginPath();
          ctx.arc(cx, cy, tw * 0.55, 0, Math.PI * 2);
          ctx.fill();
          ctx.fillStyle = "#38bdf8";
          ctx.beginPath();
          ctx.arc(cx, cy, 12, 0, Math.PI * 2);
          ctx.fill();
          ctx.strokeStyle = "#e0f2fe";
          ctx.lineWidth = 2;
          ctx.stroke();
        }
      }
    }

    // Draw A* enemy path previews
    ctx.save();
    ctx.setLineDash([7, 7]);
    ctx.lineWidth = 2.2;
    ctx.strokeStyle = "rgba(56, 189, 248, 0.28)";
    for (const path of state.paths || []) {
      if (path.length < 2) continue;
      ctx.beginPath();
      path.forEach(([px, py], i) => {
        const sx = (px + 0.5) * tw;
        const sy = (py + 0.5) * th;
        if (i === 0) ctx.moveTo(sx, sy);
        else ctx.lineTo(sx, sy);
      });
      ctx.stroke();
    }
    ctx.restore();

    // Draw Aether conduit links
    ctx.save();
    ctx.lineWidth = 1.6;
    ctx.strokeStyle = "rgba(52, 211, 153, 0.42)";
    for (const l of state.links || []) {
      ctx.beginPath();
      ctx.moveTo(l.x1 * tw, l.y1 * th);
      ctx.lineTo(l.x2 * tw, l.y2 * th);
      ctx.stroke();
    }
    ctx.restore();

    // Draw range circle for selected tower or hovered build tile
    if (selectedTowerId) {
      const t = state.towers.find((x) => x.id === selectedTowerId);
      if (t) {
        ctx.save();
        ctx.fillStyle = "rgba(56,189,248,0.08)";
        ctx.strokeStyle = "rgba(56,189,248,0.5)";
        ctx.lineWidth = 1.5;
        ctx.beginPath();
        ctx.arc((t.x + 0.5) * tw, (t.y + 0.5) * th, t.range * tw, 0, Math.PI * 2);
        ctx.fill();
        ctx.stroke();
        ctx.restore();
      }
    } else if (hoverTile && hoverTile.x >= 0 && hoverTile.x < cols && hoverTile.y >= 0 && hoverTile.y < rows) {
      const ch = state.map.rows[hoverTile.y][hoverTile.x];
      const occupied = state.towers.some((t) => t.x === hoverTile.x && t.y === hoverTile.y);
      const valid = ch === "." && !occupied;
      const spec = catalog.find((c) => c.type === selectedBuildType);
      if (spec) {
        ctx.save();
        ctx.fillStyle = valid ? "rgba(52,211,153,0.16)" : "rgba(244,63,94,0.22)";
        ctx.strokeStyle = valid ? "#34d399" : "#f43f5e";
        ctx.lineWidth = 2;
        ctx.fillRect(hoverTile.x * tw + 1, hoverTile.y * th + 1, tw - 2, th - 2);
        ctx.strokeRect(hoverTile.x * tw + 1, hoverTile.y * th + 1, tw - 2, th - 2);
        if (valid) {
          ctx.fillStyle = "rgba(56,189,248,0.05)";
          ctx.strokeStyle = "rgba(56,189,248,0.35)";
          ctx.lineWidth = 1;
          ctx.beginPath();
          ctx.arc((hoverTile.x + 0.5) * tw, (hoverTile.y + 0.5) * th, spec.range * tw, 0, Math.PI * 2);
          ctx.fill();
          ctx.stroke();
        }
        ctx.restore();
      }
    }

    // Draw towers
    for (const t of state.towers) {
      const cx = (t.x + 0.5) * tw;
      const cy = (t.y + 0.5) * th;
      // Base platform
      ctx.fillStyle = "#1e293b";
      ctx.strokeStyle = t.powered ? t.color : "#475569";
      ctx.lineWidth = selectedTowerId === t.id ? 3 : 2;
      ctx.beginPath();
      ctx.roundRect(cx - 16, cy - 16, 32, 32, 7);
      ctx.fill();
      ctx.stroke();

      if (t.type === "RELAY") {
        ctx.fillStyle = t.powered ? "#34d399" : "#64748b";
        ctx.beginPath();
        ctx.arc(cx, cy, 8, 0, Math.PI * 2);
        ctx.fill();
      } else {
        ctx.save();
        ctx.translate(cx, cy);
        ctx.rotate(t.angle || 0);
        ctx.fillStyle = t.color;
        ctx.fillRect(0, -3.5, 16, 7);
        ctx.beginPath();
        ctx.arc(0, 0, 8.5, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      }

      // Level pips
      for (let i = 0; i < t.level; i++) {
        ctx.fillStyle = "#fbbf24";
        ctx.beginPath();
        ctx.arc(cx - 7 + i * 7, cy + 12, 2.2, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // Draw enemies
    for (const e of state.enemies) {
      const cx = e.x * tw;
      const cy = e.y * th;
      const r = e.radius * tw;
      ctx.fillStyle = e.slowed ? "#67e8f9" : e.color;
      ctx.beginPath();
      ctx.arc(cx, cy, r, 0, Math.PI * 2);
      ctx.fill();
      ctx.strokeStyle = "#0f172a";
      ctx.lineWidth = 1.5;
      ctx.stroke();

      // HP bar
      const bw = 26;
      const pct = Math.max(0, e.hp / e.maxHp);
      ctx.fillStyle = "rgba(15,23,42,0.85)";
      ctx.fillRect(cx - bw / 2, cy - r - 9, bw, 4);
      ctx.fillStyle = pct > 0.5 ? "#34d399" : pct > 0.25 ? "#fbbf24" : "#f43f5e";
      ctx.fillRect(cx - bw / 2, cy - r - 9, bw * pct, 4);
    }

    // Draw projectiles
    for (const p of state.projectiles) {
      ctx.fillStyle = p.color;
      ctx.shadowColor = p.color;
      ctx.shadowBlur = 10;
      ctx.beginPath();
      ctx.arc(p.x * tw, p.y * th, p.type === "MORTAR" ? 5 : 3.5, 0, Math.PI * 2);
      ctx.fill();
      ctx.shadowBlur = 0;
    }

    // Draw FX (beams, rings, bursts)
    for (const f of state.fx || []) {
      const alpha = Math.max(0, f.ttl / (f.maxTtl || 0.2));
      ctx.save();
      ctx.globalAlpha = alpha;
      if (f.kind === "beam") {
        ctx.strokeStyle = f.color;
        ctx.lineWidth = 2.6;
        ctx.beginPath();
        ctx.moveTo(f.x1 * tw, f.y1 * th);
        ctx.lineTo(f.x2 * tw, f.y2 * th);
        ctx.stroke();
      } else if (f.kind === "ring") {
        ctx.strokeStyle = f.color;
        ctx.lineWidth = 3;
        ctx.beginPath();
        ctx.arc(f.x1 * tw, f.y1 * th, (1 - alpha) * tw * 1.5, 0, Math.PI * 2);
        ctx.stroke();
      } else {
        ctx.fillStyle = f.color;
        ctx.beginPath();
        ctx.arc(f.x1 * tw, f.y1 * th, (1 - alpha) * 14 + 3, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();
    }
  }

  (async () => {
    await loadCatalog();
    await refreshState();
    setInterval(refreshState, 90);
    draw();
  })();
})();
