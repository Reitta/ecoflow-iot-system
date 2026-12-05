if (window.tailwind) window.tailwind.config = {
  darkMode: 'class',
  theme: {
    extend: {
      fontFamily: {
        sans: ['Inter', 'sans-serif'],
        mono: ['JetBrains Mono', 'monospace'],
      },
      colors: {
        navy: {
          950: '#060911',
          900: '#080c14',
          850: '#0b111d',
          800: '#0d1422',
          700: '#131d2f',
        },
        emerald: {
          450: '#26d07c',
        }
      }
    }
  }
};

// =========================================================================
// ESTADO GLOBAL DE ECOFLOW MONITOR
// =========================================================================
const state = {
  activeTab: 'dashboard',
  liveSimulation: true,
  currentLoadKw: 760,
  contractLimitKw: 800,
  loadSheddingActive: false,
  powerFactor: 0.91,
  phaseL2L3: 12.5,
  anomaliesCount: 2,
  sensors: [
    { id: 'SEN-001', circuit: 'Planta A', voltage: 220, current: 80, freq: 60, lastSeen: 'Ahora', status: 'Activo' },
    { id: 'SEN-002', circuit: 'Data Center', voltage: 218, current: 42, freq: 60, lastSeen: 'Hace 10 s', status: 'Revisar' },
    { id: 'SEN-008', circuit: 'Compresores', voltage: null, current: null, freq: null, lastSeen: 'Hace 18 min', status: 'Desconectado' },
    { id: 'SEN-014', circuit: 'Oficinas', voltage: 221, current: 18, freq: 60, lastSeen: 'Ahora', status: 'Activo' },
    { id: 'SEN-019', circuit: 'Línea Ensamble', voltage: 220, current: 64, freq: 60, lastSeen: 'Ahora', status: 'Activo' },
  ],
  historyEvents: [
    { date: '2026-05-19 14:12', type: 'Sobredemanda', detail: '95% límite contratado', resolution: 'Reducción de carga' },
    { date: '2026-05-19 13:47', type: 'Anomalía de fase', detail: 'Fase B desviada 12.5%', resolution: 'Inspección eléctrica' },
    { date: '2026-05-18 20:05', type: 'Sensor', detail: 'SEN-008 desconectado', resolution: 'Reconexión manual' },
  ]
};

const tabTitles = {
  dashboard: 'Dashboard principal',
  us013: 'US-013 Carga Activa',
  us001: 'US-001 Lectura IoT',
  us002: 'US-002 Anomalías',
  us006: 'US-006 Costos',
  us008: 'US-008 Factor Potencia',
  historico: 'Histórico',
  reportes: 'Reportes',
  sprint1: 'Sprint 1 — Cumplimiento',
  configuracion: 'Configuración del Sistema'
};

let charts = {};
const metricsUrl = '/api/metrics';
const alertsUrl = '/api/alerts';
const auditChainUrl = '/api/audit/chain';
const devicesUrl = '/api/devices';
const demoSensors = state.sensors;
const demoEvents = state.historyEvents;
const localEvents = [];
let hasMetrics = false;
let refreshInProgress;
let manualRefreshRequested = false;
let registeredDevices = [];
let backendMetrics = [];
let selectedDeviceIds = null;
let chartsRequest;
let chartsScope;

function canRefreshLive() {
  return state.liveSimulation && !document.hidden && !document.activeElement?.matches(
    'input:not([type="checkbox"]):not([type="radio"]):not([readonly]), textarea, select, [contenteditable]:not([contenteditable="false"])'
  );
}

function setStatusText(id, value) {
  const element = document.getElementById(id);
  if (element.textContent !== value) element.textContent = value;
}

async function readRecords(url) {
  const response = await fetch(url, { cache: 'no-store' });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  const records = await response.json();
  if (!Array.isArray(records)) throw new Error('Respuesta inesperada');
  return records.sort((first, second) => String(second.timestamp).localeCompare(String(first.timestamp)));
}

let hasBackendDeviceData = false;

function replaceOptions(select, options, placeholder) {
  const nextOptions = [new Option(placeholder, ''), ...options];
  if (select.options.length === nextOptions.length && nextOptions.every((option, index) =>
    option.value === select.options[index].value && option.text === select.options[index].text)) return;
  const previous = select.value;
  select.replaceChildren(...nextOptions);
  if (options.some(option => option.value === previous)) select.value = previous;
}

function renderDeviceData() {
  hasBackendDeviceData = true;
  const devices = new Map(registeredDevices.map(device => [device.deviceId, device]));
  const latest = new Map();
  for (const metric of backendMetrics) {
    const id = metric.deviceId;
    if (!latest.has(id)) latest.set(id, metric);
    if (!devices.has(id)) devices.set(id, { deviceId: id, name: id, sector: 'Sin sector' });
  }

  const sectorSelect = document.getElementById('dashboardSector');
  const deviceSelect = document.getElementById('dashboardDevice');
  const sectors = [...new Set([...devices.values()].map(device => device.sector))].sort();
  document.getElementById('historySectors').replaceChildren(...sectors.map(sector => new Option(sector, sector)));
  document.getElementById('historyDevices').replaceChildren(
    ...[...devices.keys()].sort().map(deviceId => new Option(deviceId, deviceId))
  );
  replaceOptions(sectorSelect, sectors.map(sector => new Option(sector, sector)), 'Todos los sectores');
  const inSector = [...devices.values()].filter(device => !sectorSelect.value || device.sector === sectorSelect.value);
  replaceOptions(deviceSelect, inSector.map(device => {
    const label = device.name === device.deviceId ? device.name : `${device.name} (${device.deviceId})`;
    return new Option(device.active === false ? `${label} · Inactivo` : label, device.deviceId);
  }), 'Todos los dispositivos');

  state.sensors = [...devices.values()].map(device => {
    const metric = latest.get(device.deviceId);
    return {
      id: device.deviceId,
      circuit: device.sector,
      voltage: metric?.voltage ?? null,
      current: metric?.current ?? null,
      freq: null,
      lastSeen: metric ? formatTimestamp(metric.timestamp) : 'Sin lecturas',
      status: device.active === false ? 'Inactivo'
        : !metric ? 'Sin lecturas'
        : metric.powerFactor != null && metric.powerFactor < 0.90 ? 'Revisar' : 'Registrado'
    };
  });
  const selectedIds = new Set(inSector
    .filter(device => !deviceSelect.value || device.deviceId === deviceSelect.value)
    .map(device => device.deviceId));
  selectedDeviceIds = sectorSelect.value || deviceSelect.value ? selectedIds : null;
  document.getElementById('dash-kpi-iot').textContent = String(selectedIds.size);
  const currentWatts = [...selectedIds].reduce((sum, id) => sum + (latest.get(id)?.power ?? 0), 0);
  state.currentLoadKw = Number((currentWatts / 1000).toFixed(2));
  const reading = backendMetrics.find(metric => selectedIds.has(metric.deviceId));
  setStatusText('lastReadingTime', reading ? formatTimestamp(reading.timestamp, 19) : '—');
  const apparentPower = reading ? reading.voltage * reading.current : 0;
  setPowerFactor(reading?.powerFactor ?? (apparentPower > 0 ? reading.power / apparentPower : null), false);
  updateLoadMetrics();
  renderSensorsTable();
}

function renderMetricCharts(loadSeries, sectorDistribution, message = 'Sin lecturas para la selección.') {
  const loadChart = charts.dashboardLoad;
  if (loadChart) {
    loadChart.data.labels = loadSeries.map(reading => `${formatTimestamp(reading.timestamp, 19)} · ${reading.deviceId}`);
    loadChart.data.datasets[0].data = loadSeries.map(reading => reading.powerKw);
    loadChart.update('none');
  }
  setStatusText('dashboardLoadStatus', loadSeries.length ? '' : message);
  const labels = sectorDistribution.map(entry => entry.sector);
  const values = sectorDistribution.map(entry => entry.powerKw);
  const chart = charts.sectorDonut;
  if (chart) {
    chart.data.labels = labels;
    chart.data.datasets[0].data = values;
    chart.update('none');
  }
  const legend = document.getElementById('sectorLegend');
  legend.replaceChildren(...labels.map((label, index) => {
    const item = document.createElement('span');
    item.textContent = `${label} · ${values[index].toFixed(2)} kW`;
    return item;
  }));
  if (!labels.length) legend.textContent = message;
  const total = values.reduce((sum, power) => sum + power, 0);
  setStatusText('donutTotalLabel', values.length ? `${total.toFixed(2)} kW` : '—');
}

async function refreshMetricCharts(canApply = () => true) {
  const scope = dashboardFilterParams().toString();
  chartsRequest?.abort();
  const request = new AbortController();
  chartsRequest = request;
  if (scope !== chartsScope) {
    chartsScope = scope;
    renderMetricCharts([], [], 'Consultando lecturas…');
  }

  try {
    const response = await fetch(`/api/metrics/charts?${scope}`, { cache: 'no-store', signal: request.signal });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const { loadSeries, sectorDistribution } = await response.json();
    if (!request.signal.aborted && canApply()) renderMetricCharts(loadSeries, sectorDistribution);
  } catch {
    if (!request.signal.aborted && canApply()) {
      renderMetricCharts([], [], 'No se pudieron consultar las lecturas.');
    }
  }
}

function renderRegisteredDevices() {
  const sectors = [...new Set(registeredDevices.map(device => device.sector))].sort();
  document.getElementById('registeredSectors').replaceChildren(...sectors.map(sector => new Option(sector, sector)));
  const list = document.getElementById('deviceList');
  list.replaceChildren(...registeredDevices.map(device => {
    const item = document.createElement('li');
    item.className = 'flex flex-wrap items-center justify-between gap-2 py-2';
    const description = document.createElement('span');
    description.textContent = `${device.name} (${device.deviceId}) · ${device.sector} · ${device.active ? 'Activo' : 'Inactivo'}`;
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'rounded-lg bg-slate-800 px-3 py-1';
    button.textContent = device.active ? 'Desactivar' : 'Activar';
    button.onclick = () => saveDevice(`${devicesUrl}/${device.id}/status`, 'PATCH', { active: !device.active }, button);
    item.append(description, button);
    return item;
  }));
  if (!registeredDevices.length) {
    const item = document.createElement('li');
    item.textContent = 'No hay dispositivos registrados.';
    list.append(item);
  }
}

async function saveDevice(url, method, payload, button) {
  const status = document.getElementById('deviceStatus');
  const key = document.getElementById('metricsApiKey').value.trim();
  if (!key) {
    status.textContent = 'Ingresa la clave API para gestionar dispositivos.';
    return false;
  }
  button.disabled = true;
  status.textContent = 'Guardando…';
  try {
    const response = await fetch(url, {
      method,
      headers: { 'Content-Type': 'application/json', 'X-API-Key': key },
      body: JSON.stringify(payload)
    });
    if (response.status === 401) throw new Error('Clave API incorrecta.');
    if (response.status === 409) throw new Error('Ese identificador ya está registrado.');
    if (response.status === 400) throw new Error('Revisa el identificador, el nombre y el sector.');
    if (!response.ok) throw new Error(`No se pudo guardar el dispositivo (HTTP ${response.status}).`);
    const saved = await response.json();
    await refreshInProgress;
    registeredDevices = [...registeredDevices.filter(device => device.id !== saved.id), saved]
      .sort((first, second) => first.deviceId.localeCompare(second.deviceId));
    renderRegisteredDevices();
    renderDeviceData();
    status.textContent = method === 'POST' ? 'Dispositivo registrado.' : 'Estado actualizado.';
    return true;
  } catch (error) {
    status.textContent = error.message;
    return false;
  } finally {
    button.disabled = false;
  }
}

let backendAlerts = [];
let auditBlocksByAlert = null;
const pendingAcknowledgments = new Set();

async function readAuditChain() {
  const response = await fetch(auditChainUrl, { cache: 'no-store' });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  const chain = await response.json();
  if (typeof chain.valid !== 'boolean' || !Array.isArray(chain.blocks)) {
    throw new Error('Respuesta de auditoría inesperada');
  }
  return chain;
}

function applyAuditChain(result) {
  const chain = result.status === 'fulfilled' ? result.value : null;
  auditBlocksByAlert = chain && new Map(chain.blocks.map(block => [block.alertId, block]));
  const status = document.getElementById('auditChainStatus');
  let label = 'No disponible';
  if (chain) label = chain.valid ? 'Verificada' : 'Alteración detectada';
  setStatusText('auditChainStatus', `Integridad Blockchain: ${label}`);
  status.classList.toggle('text-slate-400', !chain);
  status.classList.toggle('text-emerald-300', chain?.valid === true);
  status.classList.toggle('text-rose-300', chain?.valid === false);
}

async function copyAuditHash(hash) {
  try {
    await navigator.clipboard.writeText(hash);
    showToast('Hash copiado.');
  } catch {
    window.prompt('Copia el hash completo del bloque.', hash);
  }
}

function applyAlerts(alerts) {
  backendAlerts = alerts;
  const demoMode = !hasMetrics && alerts.length === 0;
  const events = demoMode ? demoEvents : alerts.map(alert => ({
    date: formatTimestamp(alert.timestamp),
    type: alert.message.startsWith('ALERTA: Bajo factor de potencia') ? 'Factor de potencia' : 'Sobredemanda',
    detail: alert.message,
    resolution: alert.acknowledged ? 'Atendida' : 'Pendiente'
  }));
  state.historyEvents = [...localEvents, ...events];
  renderAlerts();
  renderHistoryTable();
}

function renderAlerts() {
  const alerts = selectedDeviceIds
    ? backendAlerts.filter(alert => selectedDeviceIds.has(alert.deviceId))
    : backendAlerts;
  const activeCount = alerts.filter(alert => !alert.acknowledged).length;
  setStatusText('headerAlertCount', activeCount === 1 ? '1 alerta activa' : `${activeCount} alertas activas`);
  setStatusText('navAnomalyBadge', String(activeCount));
  setStatusText('alertListStatus', alerts.length ? '' : 'No hay alertas para la selección.');
  const list = document.getElementById('alertList');
  const template = document.getElementById('alertItemTemplate');
  list.replaceChildren(...alerts.map(alert => {
    const item = template.content.cloneNode(true);
    item.querySelector('[data-alert-detail]').textContent = alert.message;
    item.querySelector('[data-alert-device]').textContent = `${alert.deviceId} · ${formatTimestamp(alert.timestamp)}`;
    item.querySelector('[data-alert-status]').textContent = alert.acknowledged ? 'Atendida' : 'Pendiente';
    const block = auditBlocksByAlert?.get(alert.id);
    const blockLabel = item.querySelector('[data-audit-block]');
    if (block) {
      const hash = `0x${block.blockHash}`;
      blockLabel.textContent = `Bloque #${block.blockIndex}`;
      item.querySelector('[data-audit-hash]').textContent = `${hash.slice(0, 12)}…`;
      const copyButton = item.querySelector('[data-copy-hash]');
      copyButton.hidden = false;
      copyButton.setAttribute('aria-label', `Copiar hash del bloque ${block.blockIndex}`);
      copyButton.addEventListener('click', () => copyAuditHash(hash));
    } else {
      blockLabel.textContent = auditBlocksByAlert ? 'Sin bloque registrado' : 'Auditoría no disponible';
    }
    const button = item.querySelector('[data-acknowledge-alert]');
    button.hidden = alert.acknowledged;
    button.disabled = pendingAcknowledgments.has(alert.id);
    button.addEventListener('click', () => acknowledgeAlert(alert.id));
    return item;
  }));
}

async function acknowledgeAlert(id) {
  const key = document.getElementById('metricsApiKey').value.trim();
  if (!key) {
    showToast('Ingresa la clave API en Configuración.');
    return;
  }
  if (pendingAcknowledgments.has(id)) return;
  pendingAcknowledgments.add(id);
  renderAlerts();

  try {
    const response = await fetch(`${alertsUrl}/${encodeURIComponent(id)}/acknowledge`, {
      method: 'PATCH',
      headers: { 'X-API-Key': key }
    });
    if (response.status === 401) {
      showToast('Clave API incorrecta. Revísala en Configuración.');
      return;
    }
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const updated = await response.json();
    await refreshInProgress;
    applyAlerts(backendAlerts.map(alert => alert.id === id ? updated : alert));
    showToast('Alerta marcada como atendida.');
  } catch {
    showToast('No se pudo marcar la alerta como atendida.');
  } finally {
    pendingAcknowledgments.delete(id);
    renderAlerts();
  }
}

function refreshBackend(automatic = false) {
  if (!automatic) manualRefreshRequested = true;
  if (refreshInProgress) return refreshInProgress;
  const canApply = () => manualRefreshRequested || canRefreshLive();
  refreshInProgress = Promise.allSettled([
    readRecords(metricsUrl), readRecords(alertsUrl), readRecords(devicesUrl), readAuditChain()
  ])
    .then(([metrics, alerts, devices, audit]) => {
      const results = { metrics, alerts, devices };
      if (!canApply()) return results;
      if (metrics.status === 'fulfilled') {
        backendMetrics = metrics.value;
        hasMetrics = backendMetrics.length > 0;
      }
      if (devices.status === 'fulfilled') {
        registeredDevices = devices.value;
        renderRegisteredDevices();
      } else if (!document.getElementById('deviceList').childElementCount) {
        document.getElementById('deviceStatus').textContent = 'No se pudo consultar el catálogo de dispositivos.';
      }
      if (metrics.status === 'fulfilled' || devices.status === 'fulfilled') renderDeviceData();
      applyAuditChain(audit);
      if (alerts.status === 'fulfilled') applyAlerts(alerts.value);
      else {
        renderAlerts();
        setStatusText('alertListStatus', 'No se pudieron consultar las alertas.');
      }
      const connected = [metrics, alerts, devices].every(result => result.status === 'fulfilled');
      const hasRecords = hasMetrics || registeredDevices.length > 0 || (alerts.status === 'fulfilled' && alerts.value.length > 0);
      const label = connected
        ? (hasRecords ? 'Backend conectado' : 'Backend conectado · sin registros')
        : (hasRecords || backendAlerts.length > 0
          ? 'Conexión parcial · últimos datos'
          : 'Simulación local');
      setStatusText('backendStatusLabel', label);
      return Promise.all([refreshCostSummary(canApply), refreshMetricCharts(canApply)]).then(() => results);
    })
    .finally(() => {
      refreshInProgress = null;
      manualRefreshRequested = false;
    });
  return refreshInProgress;
}

function formatTimestamp(timestamp, length = 16) {
  return String(timestamp).replace('T', ' ').slice(0, length);
}

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, char => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[char]);
}

// =========================================================================
// NAVEGACIÓN ENTRE PESTAÑAS
// =========================================================================
function switchTab(tabId) {
  state.activeTab = tabId;

  // Actualizar botones del sidebar
  document.querySelectorAll('#sidebarNav .nav-item').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.tab === tabId);
  });

  // Mostrar vista correspondiente
  document.querySelectorAll('.view-section').forEach(sec => {
    sec.classList.add('hidden');
  });
  const target = document.getElementById(`view-${tabId}`);
  if (target) target.classList.remove('hidden');
  if (target?.querySelector('[data-reading-filters] form')) void loadReadingView(target);
  if (tabId === 'us002') void refreshBackend();

  // Actualizar título superior
  document.getElementById('headerTitle').textContent = tabTitles[tabId] || 'Dashboard principal';

  // Cerrar sidebar en móvil
  toggleMobileSidebar(false);

  // Redimensionar gráficos si entran en vista
  Object.values(charts).forEach(ch => ch && ch.resize());
}

function toggleMobileSidebar(open) {
  const sidebar = document.getElementById('sidebar');
  const overlay = document.getElementById('sidebarOverlay');
  if (open) {
    sidebar.classList.remove('-translate-x-full');
    overlay.classList.remove('hidden');
  } else {
    sidebar.classList.add('-translate-x-full');
    overlay.classList.add('hidden');
  }
}

// =========================================================================
// GRÁFICOS CHART.JS
// =========================================================================
function initCharts() {
  Chart.defaults.color = '#94a3b8';
  Chart.defaults.font.family = "'Inter', sans-serif";

  // 1. Dashboard: Carga Activa
  const ctxDash = document.getElementById('dashboardLoadChart').getContext('2d');
  const gradEmerald = ctxDash.createLinearGradient(0, 0, 0, 280);
  gradEmerald.addColorStop(0, 'rgba(52, 211, 153, 0.35)');
  gradEmerald.addColorStop(1, 'rgba(52, 211, 153, 0.01)');

  charts.dashboardLoad = new Chart(ctxDash, {
    type: 'line',
    data: {
      labels: [],
      datasets: [{
        label: 'Carga Activa (kW)',
        data: [],
        borderColor: '#34d399',
        borderWidth: 3,
        backgroundColor: gradEmerald,
        fill: true,
        tension: 0.4,
        pointRadius: 4,
        pointBackgroundColor: '#34d399',
        pointHoverRadius: 6
      }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: '#0f172a',
          borderColor: '#334155',
          borderWidth: 1,
          padding: 10,
          callbacks: {
            label: ctx => ` ${ctx.parsed.y} kW`
          }
        }
      },
      scales: {
        x: {
          grid: { color: 'rgba(51, 65, 85, 0.25)' },
          ticks: { font: { family: "'JetBrains Mono', monospace", size: 11 } }
        },
        y: {
          grid: { color: 'rgba(51, 65, 85, 0.25)' },
          ticks: { font: { family: "'JetBrains Mono', monospace", size: 11 } }
        }
      }
    }
  });

  // 2. Dashboard: Donut Sectores
  const ctxDonut = document.getElementById('sectorDonutChart').getContext('2d');
  charts.sectorDonut = new Chart(ctxDonut, {
    type: 'doughnut',
    data: {
      labels: [],
      datasets: [{
        data: [],
        backgroundColor: ['#34d399', '#38bdf8', '#a78bfa', '#fbbf24', '#f87171'],
        borderColor: '#0d1422',
        borderWidth: 3,
        hoverOffset: 6
      }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      cutout: '66%',
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: '#0f172a',
          borderColor: '#334155',
          borderWidth: 1,
          callbacks: {
            label: ctx => ` ${ctx.label}: ${ctx.parsed.toFixed(2)} kW`
          }
        }
      }
    }
  });

  // 3. US-013: Carga Activa 24h vs Límite Contratado
  const ctxUs013 = document.getElementById('us013Chart').getContext('2d');
  charts.us013 = new Chart(ctxUs013, {
    type: 'line',
    data: {
      labels: ['00:00', '03:00', '06:00', '09:00', '12:00', '15:00', '18:00', '21:00'],
      datasets: [
        {
          label: 'Carga Activa kW',
          data: [355, 420, 510, 610, 760, 720, 580, 430],
          borderColor: '#34d399',
          borderWidth: 3,
          backgroundColor: gradEmerald,
          fill: true,
          tension: 0.4,
          pointRadius: 4,
          pointBackgroundColor: '#34d399'
        },
        {
          label: 'Límite contratado',
          data: [800, 800, 800, 800, 800, 800, 800, 800],
          borderColor: '#f87171',
          borderWidth: 2,
          borderDash: [5, 5],
          pointRadius: 3,
          pointBackgroundColor: '#f87171',
          fill: false
        }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: '#0f172a',
          borderColor: '#334155',
          borderWidth: 1
        }
      },
      scales: {
        x: {
          grid: { color: 'rgba(51, 65, 85, 0.25)' },
          ticks: { font: { family: "'JetBrains Mono', monospace", size: 11 } }
        },
        y: {
          min: 350,
          max: 850,
          grid: { color: 'rgba(51, 65, 85, 0.25)' },
          ticks: { font: { family: "'JetBrains Mono', monospace", size: 11 } }
        }
      }
    }
  });

  // 4. US-008: Tendencia Factor de Potencia
  const ctxPf = document.getElementById('powerFactorChart').getContext('2d');
  const gradAmber = ctxPf.createLinearGradient(0, 0, 0, 260);
  gradAmber.addColorStop(0, 'rgba(250, 204, 21, 0.28)');
  gradAmber.addColorStop(1, 'rgba(250, 204, 21, 0.01)');

  charts.pfTrend = new Chart(ctxPf, {
    type: 'line',
    data: {
      labels: ['Semana 1', 'Semana 2', 'Semana 3', 'Semana 4'],
      datasets: [{
        label: 'Factor Potencia',
        data: [0.88, 0.91, 0.94, 0.97],
        borderColor: '#facc15',
        borderWidth: 3,
        backgroundColor: gradAmber,
        fill: true,
        tension: 0.25,
        pointRadius: 4,
        pointBackgroundColor: '#facc15'
      }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { display: false } },
      scales: {
        x: { grid: { color: 'rgba(51, 65, 85, 0.25)' } },
        y: {
          min: 0.88,
          max: 0.98,
          grid: { color: 'rgba(51, 65, 85, 0.25)' },
          ticks: { font: { family: "'JetBrains Mono', monospace", size: 11 } }
        }
      }
    }
  });
}

// =========================================================================
// LÓGICA INTERACTIVA DE VISTAS
// =========================================================================
function updateLoadMetrics() {
  const pct = Math.round((state.currentLoadKw / state.contractLimitKw) * 100);
  document.getElementById('dash-kpi-load').textContent = `${state.currentLoadKw} kW`;
  document.getElementById('us013-demand').textContent = `${state.currentLoadKw} kW`;

  const usageEl = document.getElementById('us013-usage');
  const noteEl = document.getElementById('us013-usage-note');
  usageEl.textContent = `${pct}%`;

  if (pct >= 90) {
    usageEl.className = 'text-3xl font-extrabold text-rose-400 font-mono mt-1.5';
    noteEl.textContent = 'Umbral preventivo ≥ 90% superado';
    noteEl.className = 'text-[11px] text-rose-300/80 mt-1 block';
  } else {
    usageEl.className = 'text-3xl font-extrabold text-emerald-400 font-mono mt-1.5';
    noteEl.textContent = 'Operación dentro de margen seguro';
    noteEl.className = 'text-[11px] text-emerald-300/80 mt-1 block';
  }
}

function updateContractLimit(val) {
  const num = Math.max(500, Math.min(1500, Number(val) || 800));
  state.contractLimitKw = num;
  if (charts.us013) {
    charts.us013.data.datasets[1].data = Array(8).fill(num);
    charts.us013.options.scales.y.max = Math.max(850, num + 50);
    charts.us013.update();
  }
  updateLoadMetrics();
  showToast(`Límite contratado actualizado a ${num} kW`);
}

function triggerLoadShedding() {
  state.loadSheddingActive = !state.loadSheddingActive;
  const btnText = document.getElementById('btnLoadSheddingText');
  if (state.loadSheddingActive) {
    state.currentLoadKw = 640;
    btnText.textContent = 'Restaurar Carga Nominal (760 kW)';
    if (charts.us013) charts.us013.data.datasets[0].data[4] = 640;
    showToast('Deslastre aplicado: demanda bajó a 640 kW (80%)');
  } else {
    state.currentLoadKw = 760;
    btnText.textContent = 'Simular Deslastre de Carga (-120 kW)';
    if (charts.us013) charts.us013.data.datasets[0].data[4] = 760;
    showToast('Carga nominal restaurada a 760 kW');
  }
  charts.us013?.update();
  if (hasBackendDeviceData) renderDeviceData();
  else updateLoadMetrics();
}

// US-001 Tabla de sensores
function renderSensorsTable() {
  const q = (document.getElementById('sensorSearchInput')?.value || '').toLowerCase();
  const tbody = document.getElementById('sensorsTableBody');
  const filtered = state.sensors.filter(s =>
    s.id.toLowerCase().includes(q) || s.circuit.toLowerCase().includes(q) || s.status.toLowerCase().includes(q)
  );

  tbody.innerHTML = filtered.map(s => {
    let statusClass = 'text-emerald-400';
    if (s.status === 'Revisar') statusClass = 'text-amber-400';
    if (s.status === 'Desconectado' || s.status === 'Inactivo') statusClass = 'text-rose-400';
    if (s.status === 'Sin lecturas') statusClass = 'text-slate-400';

    return `
      <tr class="hover:bg-slate-800/40 transition">
        <td class="py-3.5 px-4 font-mono font-bold text-slate-200">${escapeHtml(s.id)}</td>
        <td class="py-3.5 px-4 text-slate-300">${escapeHtml(s.circuit)}</td>
        <td class="py-3.5 px-4 font-mono text-slate-200">${s.voltage !== null ? s.voltage + ' V' : '--'}</td>
        <td class="py-3.5 px-4 font-mono text-slate-200">${s.current !== null ? s.current + ' A' : '--'}</td>
        <td class="py-3.5 px-4 font-mono text-slate-200">${s.freq !== null ? s.freq + ' Hz' : '--'}</td>
        <td class="py-3.5 px-4 text-slate-400">${escapeHtml(s.lastSeen)}</td>
        <td class="py-3.5 px-4 font-semibold ${statusClass}">${s.status}</td>
      </tr>
    `;
  }).join('');
}

async function simulateNewIoTReading(button) {
  const key = document.getElementById('metricsApiKey').value.trim();
  if (key) {
    button.disabled = true;
    try {
      const response = await fetch(metricsUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-API-Key': key },
        body: JSON.stringify({ deviceId: 'SEN-DEMO', voltage: 220, current: 5, powerFactor: state.powerFactor ?? 0.91 })
      });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      await refreshInProgress;
      await refreshBackend();
      showToast('Lectura de prueba registrada');
    } catch (error) {
      showToast(`Error al registrar la lectura: ${error.message}`);
    } finally {
      button.disabled = false;
    }
    return;
  }
  if (hasMetrics) {
    showToast('Ingresa la clave API en Configuración para registrar una lectura de prueba');
    return;
  }
  const simulated = demoSensors.map(s => {
    if (s.status === 'Desconectado') return s;
    const deltaV = Math.floor(Math.random() * 5) - 2;
    const deltaA = Math.floor(Math.random() * 7) - 3;
    return {
      ...s,
      voltage: 220 + deltaV,
      current: Math.max(12, s.current + deltaA),
      lastSeen: 'Ahora'
    };
  });
  demoSensors.splice(0, demoSensors.length, ...simulated);
  state.sensors = demoSensors;
  renderSensorsTable();
  showToast('Lectura simulada localmente');
}

// US-002 Anomalías e Intervención
function openInterventionModal() {
  const modal = document.getElementById('interventionModal');
  modal.classList.remove('hidden');
  modal.classList.add('flex');
}

function closeInterventionModal() {
  const modal = document.getElementById('interventionModal');
  modal.classList.add('hidden');
  modal.classList.remove('flex');
}

function submitIntervention() {
  const tech = document.getElementById('techNameInput').value.trim() || 'Técnico de turno';
  const action = document.getElementById('techActionSelect').value;

  state.phaseL2L3 = 2.8;
  state.anomaliesCount = 0;

  // Actualizar tarjetas US-002
  const valEl = document.getElementById('phase-l2l3');
  valEl.textContent = '2.8%';
  valEl.className = 'text-3xl sm:text-4xl font-extrabold text-emerald-400 font-mono mt-2';
  document.getElementById('phase-l2l3-status').textContent = 'Normalizado tras intervención';
  document.getElementById('phase-l2l3-status').className = 'text-xs text-emerald-300 mt-1.5 block';
  document.getElementById('phase-l2l3-pill').textContent = 'Normal';
  document.getElementById('phase-l2l3-pill').className = 'px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-500/20 text-emerald-300 border border-emerald-500/30';
  document.getElementById('phase-l2l3-card').className = 'rounded-2xl p-5 bg-slate-900/75 border border-emerald-500/40';

  // Actualizar KPIs globales
  document.getElementById('dash-kpi-anomalies').textContent = '0';

  // Agregar al histórico
  const now = new Date();
  const stamp = `${now.getFullYear()}-${String(now.getMonth()+1).padStart(2,'0')}-${String(now.getDate()).padStart(2,'0')} ${String(now.getHours()).padStart(2,'0')}:${String(now.getMinutes()).padStart(2,'0')}`;
  const intervention = {
    date: stamp,
    type: 'Anomalía de fase',
    detail: `L2-L3 corregido (12.5% → 2.8%) por ${tech}`,
    resolution: action
  };
  localEvents.unshift(intervention);
  state.historyEvents = [intervention, ...state.historyEvents];
  renderHistoryTable();
  closeInterventionModal();
  showToast('Intervención registrada en el Histórico');
}

function simulatePhaseSpike() {
  state.phaseL2L3 = 13.4;
  state.anomaliesCount = 2;

  const valEl = document.getElementById('phase-l2l3');
  valEl.textContent = '13.4%';
  valEl.className = 'text-3xl sm:text-4xl font-extrabold text-amber-400 font-mono mt-2';
  document.getElementById('phase-l2l3-status').textContent = 'Atención requerida';
  document.getElementById('phase-l2l3-status').className = 'text-xs text-amber-300/90 mt-1.5 block';
  document.getElementById('phase-l2l3-pill').textContent = 'Desviación crítica';
  document.getElementById('phase-l2l3-pill').className = 'px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-500/20 text-amber-300 border border-amber-500/30';
  document.getElementById('phase-l2l3-card').className = 'rounded-2xl p-5 bg-amber-950/15 border border-amber-500/45';

  document.getElementById('dash-kpi-anomalies').textContent = '2';
  showToast('Alerta US-002: Desequilibrio L2-L3 en 13.4%');
}

const soles = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' });
const energy = new Intl.NumberFormat('es-PE', { maximumFractionDigits: 4 });
let costRequest;
let costScope;
let costSummary;

function renderCostSummary(summary, message) {
  costSummary = summary?.hasIntervals ? summary : null;
  document.getElementById('cost-status').textContent = message;
  document.getElementById('cost-consumption').textContent = costSummary ? `${energy.format(costSummary.totalKwh)} kWh` : '—';
  document.getElementById('cost-base').textContent = costSummary ? soles.format(costSummary.baseCostPen) : '—';
  document.getElementById('cost-penalty').textContent = costSummary ? soles.format(costSummary.lowPowerFactorPenaltyPen) : '—';
  const savings = costSummary ? soles.format(costSummary.potentialSavingsPen) : '—';
  document.getElementById('cost-savings').textContent = savings;
  document.getElementById('dash-kpi-savings').textContent = savings;
}

function dashboardFilterParams() {
  const deviceId = document.getElementById('dashboardDevice').value;
  const sector = document.getElementById('dashboardSector').value;
  const params = new URLSearchParams();
  if (deviceId) params.set('deviceId', deviceId);
  if (sector) params.set('sector', sector);
  return params;
}

async function refreshCostSummary(canApply = () => true) {
  const params = dashboardFilterParams();
  const scope = params.toString();
  costRequest?.abort();
  const request = new AbortController();
  costRequest = request;
  if (scope !== costScope) {
    costScope = scope;
    renderCostSummary(null, 'Consultando costos…');
  }
  document.getElementById('cost-scope').textContent =
    [params.get('sector'), params.get('deviceId')].filter(Boolean).join(' · ') || 'Todos los dispositivos';

  try {
    const response = await fetch(`/api/costs/summary?${scope}`, { cache: 'no-store', signal: request.signal });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const summary = await response.json();
    if (request.signal.aborted || !canApply()) return;
    const message = summary.hasIntervals
      ? 'Totales del historial disponible.'
      : summary.metricCount ? 'Se necesitan dos lecturas en instantes distintos del mismo dispositivo.'
        : 'No hay lecturas para los filtros seleccionados.';
    renderCostSummary(summary, message);
  } catch {
    if (!request.signal.aborted && canApply()) {
      renderCostSummary(costSummary, 'No se pudo consultar el resumen de costos.');
    }
  }
}

function updateRecCounter() {
  const checked = document.querySelectorAll('.rec-check:checked').length;
  document.getElementById('recProgressBadge').textContent = `${checked}/4 activas`;
}

// US-008 Factor de Potencia
function setPowerFactor(pf, simulated = true) {
  state.powerFactor = pf;
  const pfStr = pf?.toFixed(2) ?? '—';
  const giant = document.getElementById('pf-giant-value');
  const label = document.getElementById('pf-state-label');
  const dashVal = document.getElementById('dash-kpi-pf');
  const dashSub = document.getElementById('dash-kpi-pf-sub');
  const banner = document.getElementById('criticalBanner');

  giant.textContent = pfStr;
  dashVal.textContent = pfStr;

  if (pf == null) {
    label.textContent = 'Factor de potencia sin lectura';
    dashSub.textContent = 'Sin lectura';
    banner.classList.add('hidden');
  } else if (pf < 0.90) {
    giant.className = 'text-6xl font-extrabold text-rose-400 font-mono tracking-tight';
    label.textContent = 'Estado: ALERTA CRÍTICA (< 0.90)';
    label.className = 'text-xs sm:text-sm font-bold text-rose-400 mt-1.5';
    dashSub.textContent = 'US-008 alerta crítica';
    dashSub.className = 'text-xs font-semibold text-rose-400 mt-1.5';
    banner.classList.remove('hidden');
    document.getElementById('criticalBannerTitle').textContent = `Alerta US-008: Factor de Potencia Crítico (${pfStr})`;
    document.getElementById('criticalBannerDesc').textContent = 'Regla backend activada (powerFactor < 0.90). Se recomienda conectar banco de capacitores.';
  } else if (pf < 0.95) {
    giant.className = 'text-6xl font-extrabold text-amber-400 font-mono tracking-tight';
    label.textContent = 'Estado: requiere corrección';
    label.className = 'text-xs sm:text-sm font-semibold text-amber-400 mt-1.5';
      dashSub.textContent = 'US-008 requiere corrección';
    dashSub.className = 'text-xs font-semibold text-amber-400 mt-1.5';
    banner.classList.add('hidden');
  } else {
    giant.className = 'text-6xl font-extrabold text-emerald-400 font-mono tracking-tight';
    label.textContent = 'Estado: óptimo (sin penalidad reactiva)';
    label.className = 'text-xs sm:text-sm font-semibold text-emerald-400 mt-1.5';
    dashSub.textContent = 'US-008 óptimo';
    dashSub.className = 'text-xs font-semibold text-emerald-400 mt-1.5';
    banner.classList.add('hidden');
  }
  if (simulated) showToast(`Factor de potencia simulado en ${pfStr}`);
}

// Histórico
function renderHistoryTable() {
  const filter = document.getElementById('historyFilterType')?.value || 'ALL';
  const tbody = document.getElementById('historyTableBody');
  const items = filter === 'ALL'
    ? state.historyEvents
    : state.historyEvents.filter(e => e.type === filter);

  tbody.innerHTML = items.map(ev => `
    <tr class="hover:bg-slate-800/40 transition">
      <td class="py-3.5 px-4 font-mono text-xs text-slate-300">${escapeHtml(ev.date)}</td>
      <td class="py-3.5 px-4 font-semibold text-slate-200">${escapeHtml(ev.type)}</td>
      <td class="py-3.5 px-4 text-slate-300">${escapeHtml(ev.detail)}</td>
      <td class="py-3.5 px-4 text-emerald-300 font-medium">${escapeHtml(ev.resolution)}</td>
    </tr>
  `).join('');
}

const readingRequests = new WeakMap();
const readingNumber = new Intl.NumberFormat('es-PE', { maximumFractionDigits: 4 });
let reportFilters = null;

async function loadReadingView(view) {
  readingRequests.get(view)?.abort();
  const request = new AbortController();
  readingRequests.set(view, request);

  const filters = new URLSearchParams();
  for (const [name, value] of new FormData(view.querySelector('form'))) {
    if (value.trim()) filters.set(name, value.trim());
  }

  const status = view.querySelector('[data-reading-status]');
  const isReport = view.id === 'view-reportes';
  const render = isReport ? renderReportSummary : renderMetricHistory;
  if (isReport) {
    reportFilters = null;
    document.getElementById('exportReport').disabled = true;
    document.getElementById('exportStatus').textContent = '';
  }
  render([]);
  if (filters.has('from') && filters.has('to')
      && Date.parse(filters.get('from') + 'Z') > Date.parse(filters.get('to') + 'Z')) {
    status.textContent = 'Desde debe ser anterior o igual a Hasta.';
    return;
  }

  status.textContent = 'Consultando mediciones…';
  try {
    const response = await fetch('/api/metrics/history?' + filters, {
      cache: 'no-store', signal: request.signal
    });
    if (!response.ok) throw new Error('HTTP ' + response.status);
    const readings = await response.json();
    if (request.signal.aborted) return;
    render(readings);
    status.textContent = readings.length
      ? readingNumber.format(readings.length) + ' lecturas en la selección.'
      : 'No hay lecturas para la selección.';
    if (isReport) {
      reportFilters = filters;
      document.getElementById('exportReport').disabled = false;
    }
  } catch (error) {
    if (!request.signal.aborted) status.textContent = 'No se pudieron consultar las mediciones. Vuelve a aplicar los filtros.';
  }
}

function renderMetricHistory(readings) {
  document.getElementById('metricHistoryRows').innerHTML = readings.map(reading => {
    const cells = [
      formatTimestamp(reading.timestamp, 19), reading.deviceId, reading.sector,
      ...[reading.voltage, reading.current, reading.power, reading.powerFactor]
        .map(value => value == null ? '—' : readingNumber.format(value)),
      reading.status
    ];
    return '<tr>' + cells.map(value => '<td class="px-4 py-3">' + escapeHtml(value) + '</td>').join('') + '</tr>';
  }).join('');
}

function renderReportSummary(readings) {
  const devices = new Set();
  let peak = 0;
  let factorSum = 0;
  let factorCount = 0;
  let lowFactorCount = 0;
  for (const reading of readings) {
    devices.add(reading.deviceId);
    peak = Math.max(peak, reading.power);
    if (reading.powerFactor != null) {
      factorSum += reading.powerFactor;
      factorCount++;
      if (reading.powerFactor < 0.9) lowFactorCount++;
    }
  }
  setStatusText('reportCount', readingNumber.format(readings.length));
  setStatusText('reportDevices', readingNumber.format(devices.size));
  setStatusText('reportPeak', readings.length ? readingNumber.format(peak) : '—');
  setStatusText('reportFactor', factorCount ? readingNumber.format(factorSum / factorCount) : '—');
  setStatusText('reportLowFactor', factorCount ? readingNumber.format(lowFactorCount) : '—');
}

async function downloadReport(event) {
  if (!reportFilters) return;
  const filters = reportFilters;
  const button = event.currentTarget;
  const status = document.getElementById('exportStatus');
  button.disabled = true;
  status.textContent = 'Preparando CSV…';
  try {
    const response = await fetch('/api/reports/export.csv?' + filters, { cache: 'no-store' });
    if (!response.ok) throw new Error('HTTP ' + response.status);
    const url = URL.createObjectURL(await response.blob());
    const link = document.createElement('a');
    link.href = url;
    link.download = 'ecoflow-metricas.csv';
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    if (reportFilters === filters) status.textContent = 'Descarga iniciada.';
  } catch (error) {
    if (reportFilters === filters) status.textContent = 'No se pudo descargar el CSV.';
  } finally {
    if (reportFilters === filters) button.disabled = false;
  }
}

// Probar conexión real al Backend Spring Boot
async function testBackendConnection() {
  const feedback = document.getElementById('apiTestFeedback');
  feedback.textContent = 'Consultando el backend…';
  const { metrics, alerts, devices } = await refreshBackend();
  feedback.textContent = [metrics, alerts, devices].every(result => result.status === 'fulfilled')
    ? `Backend conectado. ${metrics.value.length} mediciones, ${alerts.value.length} alertas y ${devices.value.length} dispositivos.`
    : 'No se pudieron consultar todos los datos del backend.';
}

// Reloj en tiempo real y telemetría automática
function updateClock() {
  const now = new Date();
  const formatted = now.toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit', hour12: true });
  document.getElementById('liveClock').textContent = formatted;
}

function toggleLiveSimulation(enabled) {
  state.liveSimulation = enabled;
  if (enabled) refreshLive();
  showToast(enabled ? 'Telemetría IoT en vivo activada' : 'Telemetría en pausa');
}

function refreshLive() {
  if (canRefreshLive()) void refreshBackend(true);
}

let toastTimer = null;
function showToast(msg) {
  const box = document.getElementById('toastBox');
  document.getElementById('toastMessage').textContent = msg;
  box.classList.remove('hidden');
  box.classList.add('flex');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => {
    box.classList.add('hidden');
    box.classList.remove('flex');
  }, 3000);
}

// Inicialización al cargar
window.addEventListener('DOMContentLoaded', () => {
  const filterTemplate = document.getElementById('readingFiltersTemplate');
  for (const container of document.querySelectorAll('[data-reading-filters]')) {
    container.append(filterTemplate.content.cloneNode(true));
    container.querySelector('form').addEventListener('submit', event => {
      event.preventDefault();
      void loadReadingView(container.closest('.view-section'));
    });
  }
  document.getElementById('exportReport').addEventListener('click', downloadReport);
  window.lucide?.createIcons();
  if (window.Chart) initCharts();
  for (const id of ['dashboardSector', 'dashboardDevice']) {
    document.getElementById(id).addEventListener('change', () => {
      renderDeviceData();
      renderAlerts();
      void refreshCostSummary();
      void refreshMetricCharts();
    });
  }
  document.getElementById('deviceForm').addEventListener('submit', async event => {
    event.preventDefault();
    const form = event.currentTarget;
    const payload = Object.fromEntries(new FormData(form));
    if (await saveDevice(devicesUrl, 'POST', payload, event.submitter)) form.reset();
  });
  renderSensorsTable();
  renderHistoryTable();
  updateClock();
  refreshLive();
  setInterval(updateClock, 15000);
  setInterval(refreshLive, 5000);
  document.addEventListener('visibilitychange', refreshLive);

  // Fluctuación sutil cada 4 segundos cuando la telemetría está activa
  setInterval(() => {
    if (!canRefreshLive() || state.loadSheddingActive || hasBackendDeviceData) return;
    const jitter = Math.floor(Math.random() * 9) - 4; // -4 a +4 kW
    state.currentLoadKw = 760 + jitter;
    updateLoadMetrics();
  }, 4000);
});
