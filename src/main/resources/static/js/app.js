/* MealBridge - shared helpers used by every page. */

/** Calls the Spring Boot API. Throws Error(message) using the server's {"error": "..."} text. */
async function api(path, opts) {
  const o = Object.assign({ credentials: 'same-origin' }, opts || {});
  if (o.body && !(o.body instanceof FormData)) {
    o.headers = Object.assign({ 'Content-Type': 'application/json' }, o.headers || {});
    o.body = JSON.stringify(o.body);
  }
  const res = await fetch(path, o);
  let data = null;
  try { data = await res.json(); } catch (e) { /* empty body */ }
  if (!res.ok) {
    const err = new Error((data && data.error) || ('Something went wrong (' + res.status + ')'));
    err.status = res.status;
    throw err;
  }
  return data;
}

/** Escapes text before it goes into innerHTML, so user input such as <b>x</b> is shown literally (no XSS). */
function esc(s) {
  return String(s === null || s === undefined ? '' : s).replace(/[&<>"']/g, function (c) {
    return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
  });
}

/** Small pop-up message in the top-right corner. type: success | danger | warning | info */
function toast(message, type) {
  type = type || 'success';
  let box = document.getElementById('toastBox');
  if (!box) {
    box = document.createElement('div');
    box.id = 'toastBox';
    box.className = 'toast-container position-fixed top-0 end-0 p-3';
    box.style.zIndex = 2000;
    document.body.appendChild(box);
  }
  const el = document.createElement('div');
  el.className = 'alert alert-' + type + ' shadow-sm toast-msg';
  el.setAttribute('role', 'alert');
  el.textContent = message;               // textContent: never interpreted as HTML
  box.appendChild(el);
  setTimeout(function () { el.remove(); }, type === 'danger' ? 6000 : 3500);
}

/** Guard for role pages: redirect to login unless the right role is signed in. */
async function requireRole(role) {
  try {
    const u = await api('/api/auth/me');
    if (u.role !== role) { location.href = 'index.html'; return null; }
    const nameEl = document.getElementById('userName');
    if (nameEl) nameEl.textContent = u.name;
    return u;
  } catch (e) {
    location.href = 'index.html';
    return null;
  }
}

async function logout() {
  try { await api('/api/auth/logout', { method: 'POST' }); } catch (e) { /* ignore */ }
  location.href = 'index.html';
}

/** Browser Geolocation API -> {lat, lng}. No external service needed. */
function getLocation() {
  return new Promise(function (resolve, reject) {
    if (!navigator.geolocation) { reject(new Error('This browser does not support location.')); return; }
    navigator.geolocation.getCurrentPosition(
      function (p) { resolve({ lat: p.coords.latitude, lng: p.coords.longitude }); },
      function (err) {
        const msg = err.code === 1 ? 'Location permission was denied. Allow it in the browser address bar and try again.'
                  : 'Could not detect your location.';
        reject(new Error(msg));
      },
      { enableHighAccuracy: true, timeout: 10000, maximumAge: 60000 }
    );
  });
}

function fmtDateTime(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  return isNaN(d) ? esc(iso) : d.toLocaleString([], { dateStyle: 'medium', timeStyle: 'short' });
}

/** "2h 15m left" / "Expired" */
function timeLeft(iso) {
  const ms = new Date(iso).getTime() - Date.now();
  if (isNaN(ms)) return '';
  if (ms <= 0) return 'Expired';
  const mins = Math.floor(ms / 60000);
  const d = Math.floor(mins / 1440), h = Math.floor((mins % 1440) / 60), m = mins % 60;
  if (d > 0) return d + 'd ' + h + 'h left';
  if (h > 0) return h + 'h ' + m + 'm left';
  return m + 'm left';
}

/** Any element with data-expiry="ISO time" keeps counting down every 30 s. */
function refreshCountdowns() {
  document.querySelectorAll('[data-expiry]').forEach(function (el) {
    const t = timeLeft(el.getAttribute('data-expiry'));
    el.textContent = t;
    el.classList.toggle('text-danger', t === 'Expired' || /^[0-9]+m left$/.test(t));
  });
}
setInterval(refreshCountdowns, 30000);

const FOOD_TYPE_LABEL = {
  COOKED_MEAL: 'Cooked meal', BAKERY: 'Bakery', PACKAGED: 'Packaged food',
  FRUITS_VEGETABLES: 'Fruits & vegetables', OTHER: 'Other'
};

function riskBadge(risk) {
  const map = { LOW: ['success', 'Low risk'], MEDIUM: ['warning', 'Medium risk'], HIGH: ['danger', 'High risk'] };
  const m = map[risk];
  return m ? '<span class="badge text-bg-' + m[0] + '">' + m[1] + '</span>' : '';
}

function statusBadge(status) {
  const colors = {
    AVAILABLE: 'success', REQUESTED: 'info', APPROVED: 'primary', PICKED_UP: 'warning', DELIVERED: 'secondary',
    COMPLETED: 'success', EXPIRED: 'dark', PENDING: 'info', REJECTED: 'danger', CANCELLED: 'dark', ASSIGNED: 'primary'
  };
  return '<span class="badge text-bg-' + (colors[status] || 'secondary') + '">' + esc(String(status).replace('_', ' ')) + '</span>';
}

function mapsLink(lat, lng, label) {
  if (lat === null || lat === undefined || lng === null || lng === undefined) return '';
  return ' <a href="https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(lat + ',' + lng) +
         '" target="_blank" rel="noopener">' + esc(label || 'Map') + '</a>';
}

/** Runs fn, shows any error as a red toast. Keeps buttons from throwing unhandled promise errors. */
async function guarded(fn) {
  try { return await fn(); }
  catch (e) {
    if (e.status === 401) { location.href = 'index.html'; return; }
    toast(e.message, 'danger');
  }
}

function emptyState(text) {
  return '<div class="text-center text-muted py-4">' + esc(text) + '</div>';
}
