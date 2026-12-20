export const API_BASE = '/api/v1';

let authToken = null;
let authRefreshToken = null;

export const setToken = (t) => { authToken = t; };
export const getToken = () => authToken;
export const setRefreshToken = (t) => { authRefreshToken = t; };
export const getRefreshToken = () => authRefreshToken;

// Public remediation endpoints — reached by an owner via a link, with no login/token.
// Kept separate from `api` so it never attaches the Authorization header or triggers
// the 401-refresh/logout path.
export const publicApi = {
  async stakeholderPortal(id, token) {
    const res = await fetch(`${API_BASE}/public/stakeholder/${encodeURIComponent(id)}/${encodeURIComponent(token)}`);
    if (!res.ok) {
      let message = 'This stakeholder link is not valid.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
  async departmentPortal(scope, id, token) {
    const seg = scope === 'unit' ? 'unit' : 'department';
    const res = await fetch(`${API_BASE}/public/${seg}/${encodeURIComponent(id)}/${encodeURIComponent(token)}`);
    if (!res.ok) {
      let message = 'This reporting link is not valid.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
  async remediationView(token) {
    const res = await fetch(`${API_BASE}/public/remediation/${encodeURIComponent(token)}`);
    if (!res.ok) {
      let message = 'This remediation link is not valid.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
  async remediationSubmit(token, { notes, files, evidenceName }) {
    const form = new FormData();
    if (notes) form.append('notes', notes);
    if (evidenceName) form.append('evidenceName', evidenceName);
    (files || []).forEach((f) => form.append('files', f));
    const res = await fetch(`${API_BASE}/public/remediation/${encodeURIComponent(token)}`, {
      method: 'POST', body: form,
    });
    if (!res.ok) {
      let message = 'Submission failed.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
  // Public control-test submission — no login; the token is the credential.
  async controlTestView(token) {
    const res = await fetch(`${API_BASE}/public/control-test/${encodeURIComponent(token)}`);
    if (!res.ok) {
      let message = 'This test link is not valid.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
  async controlTestSubmit(token, { testDate, result, notes, failureDetails, file, evidenceName }) {
    const form = new FormData();
    if (testDate) form.append('testDate', testDate);
    form.append('result', result);
    if (notes) form.append('notes', notes);
    if (failureDetails) form.append('failureDetails', failureDetails);
    if (file) form.append('file', file);
    if (evidenceName) form.append('evidenceName', evidenceName);
    const res = await fetch(`${API_BASE}/public/control-test/${encodeURIComponent(token)}`, {
      method: 'POST', body: form,
    });
    if (!res.ok) {
      let message = 'Submission failed.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
  // Public return event-filing upload — also no login; the token is the credential.
  async returnUploadView(token) {
    const res = await fetch(`${API_BASE}/public/returns/${encodeURIComponent(token)}`);
    if (!res.ok) {
      let message = 'This upload link is not valid.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
  async returnUploadSubmit(token, { triggerDate, reference, dueDate, file, evidenceName }) {
    const form = new FormData();
    if (triggerDate) form.append('triggerDate', triggerDate);
    if (reference) form.append('reference', reference);
    if (dueDate) form.append('dueDate', dueDate);
    if (file) form.append('file', file);
    if (evidenceName) form.append('evidenceName', evidenceName);
    const res = await fetch(`${API_BASE}/public/returns/${encodeURIComponent(token)}`, {
      method: 'POST', body: form,
    });
    if (!res.ok) {
      let message = 'Submission failed.';
      try { const d = await res.json(); message = d.message || d.error || message; } catch { /* keep default */ }
      throw new Error(message);
    }
    return res.json();
  },
};

// A PDF endpoint answers 404 with {error, message} when the record has no stored
// document (common: toolkit-imported instruments never carry one). Turn that into
// a message worth showing, and fall back to the generic one for real failures.
export async function pdfErrorMessage(res, fallback = 'Failed to load PDF.') {
  try {
    const body = await res.clone().json();
    const code = String(body?.error || '').toLowerCase();
    if (code === 'document_unavailable') return 'No document is available for this instrument.';
  } catch {
    // non-JSON body (proxy/network error) — fall through
  }
  return fallback;
}

const STORAGE_KEY_TOKEN = 'atheris_tenant_token';
const STORAGE_KEY_REFRESH = 'atheris_tenant_refresh_token';
const STORAGE_KEY_USER = 'atheris_tenant_user';
const FORBIDDEN_MESSAGE = 'You do not have permission to perform this action.';

// The refresh token rotates on every use, so concurrent 401s must share ONE refresh call:
// a second POST /auth/refresh with the already-rotated token answers 401 and would log the
// user out. `usedToken` is the access token the failed request carried — if another refresh
// has replaced it meanwhile, just retry with the current one.
let refreshInFlight = null;

function doRefresh(usedToken) {
  if (usedToken && authToken && usedToken !== authToken) return Promise.resolve(authToken);
  if (refreshInFlight) return refreshInFlight;
  if (!authRefreshToken) return Promise.resolve(null);
  refreshInFlight = (async () => {
    try {
      const res = await fetch(`${API_BASE}/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: authRefreshToken }),
      });
      if (!res.ok) return null;
      const data = await res.json();
      authToken = data.accessToken;
      authRefreshToken = data.refreshToken;
      try {
        localStorage.setItem(STORAGE_KEY_TOKEN, data.accessToken);
        localStorage.setItem(STORAGE_KEY_REFRESH, data.refreshToken);
      } catch {}
      return data.accessToken;
    } catch {
      return null;
    } finally {
      refreshInFlight = null;
    }
  })();
  return refreshInFlight;
}

function clearAuth() {
  authToken = null;
  authRefreshToken = null;
  try {
    localStorage.removeItem(STORAGE_KEY_TOKEN);
    localStorage.removeItem(STORAGE_KEY_REFRESH);
    localStorage.removeItem(STORAGE_KEY_USER);
  } catch {}
}

async function request(path, options = {}) {
  const { headers: optHeaders, signal, ...rest } = options;
  const headers = { 'Content-Type': 'application/json', ...optHeaders };
  const usedToken = authToken;
  if (usedToken) headers['Authorization'] = `Bearer ${usedToken}`;

  let res;
  try {
    res = await fetch(`${API_BASE}${path}`, { ...rest, headers, ...(signal ? { signal } : {}) });
  } catch (e) {
    if (e?.name === 'AbortError') throw e;
    throw new Error('Cannot connect to server. Please try again.');
  }

  if (res.status === 204) return null;

  // Only 401 means the session is gone (missing/expired/invalid token). A 403 is a real
  // denial — a role the user lacks, or license_blocked from LicenseFilter — and must
  // surface as an error, not log the user out.
  if (res.status === 401 && !path.startsWith('/auth/')) {
    if (authRefreshToken || refreshInFlight) {
      const refreshed = await doRefresh(usedToken);
      if (refreshed) {
        headers['Authorization'] = `Bearer ${refreshed}`;
        try {
          res = await fetch(`${API_BASE}${path}`, { ...options, headers });
        } catch {
          throw new Error('Cannot connect to server. Please try again.');
        }
      } else {
        clearAuth();
        sessionStorage.setItem('atheris_tenant_session_expired', '1');
        window.location.href = '/login';
        throw new Error('Session expired');
      }
    } else {
      clearAuth();
      sessionStorage.setItem('atheris_tenant_session_expired', '1');
      window.location.href = '/login';
      throw new Error('Session expired');
    }
  }

  let body = '';
  try {
    body = await res.text();
  } catch {
    throw new Error('Failed to read response');
  }

  if (!body) {
    if (res.status === 403) throw new Error(FORBIDDEN_MESSAGE);
    if (!res.ok) throw new Error(`Request failed (${res.status})`);
    return null;
  }

  let data;
  try {
    data = JSON.parse(body);
  } catch {
    throw new Error(`Unexpected response: ${body.substring(0, 100)}`);
  }

  if (!res.ok) {
    const fallback = res.status === 403 ? FORBIDDEN_MESSAGE : `Request failed (${res.status})`;
    // Keep the server's stable error code (e.g. secret_in_command, lint_errors) for callers that branch on it.
    const err = new Error(data.message || data.error || fallback);
    err.status = res.status;
    err.code = data.error;
    throw err;
  }
  return data;
}

function sessionExpired() {
  clearAuth();
  sessionStorage.setItem('atheris_tenant_session_expired', '1');
  window.location.href = '/login';
  throw new Error('Session expired');
}

// For bodies/responses request() cannot handle: multipart FormData (Content-Type is
// left unset so the browser adds the boundary) and binary downloads. Shares request()'s
// token handling: on 401 it refreshes once and retries, else ends the session; a 403
// (role denial / license_blocked) surfaces as an error like any other failure.
// `responseType: 'blob'` resolves to { blob, name } (name from Content-Disposition);
// otherwise the JSON body. Failures surface the server's {message}/{error}.
async function rawRequest(path, { responseType = 'json', fallbackName = 'download.bin', ...options } = {}) {
  let usedToken = null;
  const send = () => {
    const headers = { ...(options.headers || {}) };
    usedToken = authToken;
    if (usedToken) headers['Authorization'] = `Bearer ${usedToken}`;
    return fetch(`${API_BASE}${path}`, { ...options, headers });
  };

  let res;
  try {
    res = await send();
    if (res.status === 401 && !path.startsWith('/auth/')) {
      if (!authRefreshToken && !refreshInFlight) sessionExpired();
      const refreshed = await doRefresh(usedToken);
      if (!refreshed) sessionExpired();
      res = await send();
    }
  } catch (e) {
    if (e?.name === 'AbortError' || e?.message === 'Session expired') throw e;
    throw new Error('Cannot connect to server. Please try again.');
  }

  if (!res.ok) {
    let message = res.status === 403 ? FORBIDDEN_MESSAGE : `Request failed (${res.status})`;
    try {
      const data = JSON.parse(await res.text());
      message = data.message || data.error || message;
    } catch {
      // non-JSON error body — keep the generic message
    }
    throw new Error(message);
  }

  if (responseType === 'blob') {
    const blob = await res.blob();
    const disposition = res.headers.get('Content-Disposition') || '';
    const match = disposition.match(/filename\*?=(?:UTF-8'')?"?([^";]+)"?/i);
    const name = match ? decodeURIComponent(match[1]) : fallbackName;
    return { blob, name };
  }
  if (res.status === 204) return null;
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

// Builds "?a=1&b=2" from an object, dropping empty values ("" when nothing is left).
function toQuery(params = {}) {
  const qs = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
  const s = qs.toString();
  return s ? `?${s}` : '';
}

// Hands a Blob to the browser as a file download.
export function saveBlob({ blob, name }) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export const api = {
  auth: {
    login: (email, password) => request('/auth/login', {
      method: 'POST', body: JSON.stringify({ email, password }),
    }),
    validateInvite: (token, opts = {}) => request(`/auth/invite/validate?token=${encodeURIComponent(token)}`, { signal: opts.signal }),
    acceptInvite: (data) => request('/auth/invite/accept', { method: 'POST', body: JSON.stringify(data) }),
  },
  onboarding: {
    status: (opts = {}) => request('/onboarding/status', opts),
    activateLicense: (data) => request('/onboarding/activate-license', { method: 'POST', body: JSON.stringify(data) }),
    institution: (data) => request('/onboarding/institution', { method: 'POST', body: JSON.stringify(data) }),
    userSetup: (data) => request('/onboarding/user-setup', { method: 'POST', body: JSON.stringify(data) }),
    testLdap: (data) => request('/onboarding/ldap/test-connection', { method: 'POST', body: JSON.stringify(data) }),
    regulators: (data) => request('/onboarding/regulators', { method: 'POST', body: JSON.stringify(data) }),
    toolkitRegulators: (data) => request('/onboarding/toolkit-regulators', { method: 'POST', body: JSON.stringify(data) }),
    ldapUsers: (config, q) => request(`/onboarding/ldap/users${q ? `?q=${encodeURIComponent(q)}` : ''}`, {
      method: 'POST', body: JSON.stringify(config || {}),
    }),
    saveSmtp: (data) => request('/onboarding/smtp', { method: 'POST', body: JSON.stringify(data) }),
    testSmtp: (data) => request('/onboarding/smtp/test', { method: 'POST', body: JSON.stringify(data) }),
    documentTypes: (data) => request('/onboarding/document-types', { method: 'POST', body: JSON.stringify(data) }),
    confirm: (data) => request('/onboarding/confirm', { method: 'POST', body: JSON.stringify(data) }),
    seedStatus: (opts = {}) => request('/onboarding/seed-status', opts),
  },
  regulators: {
    list: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/subscriptions/regulators${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/subscriptions/regulators/stats', { signal: opts.signal }),
    get: (id, opts = {}) => request(`/subscriptions/regulators/${id}`, { signal: opts.signal }),
    create: (data) => request('/subscriptions/regulators', {
      method: 'POST', body: JSON.stringify(data),
    }),
    update: (id, data) => request(`/subscriptions/regulators/${id}`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    disable: (id) => request(`/subscriptions/regulators/${id}/disable`, { method: 'PUT' }),
    bulkDisable: (ids) => request('/subscriptions/regulators/bulk-disable', {
      method: 'PUT', body: JSON.stringify(ids),
    }),
  },
  uploads: {
    upload: (formData) => {
      const headers = {};
      if (authToken) headers['Authorization'] = `Bearer ${authToken}`;
      return fetch(`${API_BASE}/subscriptions/upload-document`, {
        method: 'POST', headers, body: formData,
      }).then(async (res) => {
        if (!res.ok) { const err = await res.json().catch(() => ({ message: res.statusText })); throw new Error(err.message); }
        return res.json();
      });
    },
    status: (id) => request(`/subscriptions/upload-status/${id}`),
    list: (page = 0, size = 20) => request(`/subscriptions/uploads?page=${page}&size=${size}`),
    review: (uploadId) => request(`/subscriptions/uploads/${uploadId}/review`),
    confirm: (uploadId, data) => request(`/subscriptions/uploads/${uploadId}/confirm`, { method: 'POST', body: JSON.stringify(data) }),
  },
  instruments: {
    list: (page = 0, size = 20, q = '', opts = {}) => request(`/subscriptions/instruments?page=${page}&size=${size}&q=${encodeURIComponent(q)}`, { signal: opts.signal }),
    get: (id, opts = {}) => request(`/subscriptions/instruments/${id}`, { signal: opts.signal }),
    universeStats: (opts = {}) => request('/subscriptions/instruments/universe-stats', { signal: opts.signal }),
    universe: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      return request(`/subscriptions/instruments/universe?${qs.toString()}`, { signal: opts.signal });
    },
  },
  inbox: {
    list: (page = 0, size = 20) => request(`/obligations/inbox?page=${page}&size=${size}`),
  },
  review: {
    list: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/review${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/review/stats', { signal: opts.signal }),
    get: (reviewId, opts = {}) => request(`/review/${reviewId}`, { signal: opts.signal }),
    save: (reviewId, data) => request(`/review/${reviewId}/save`, {
      method: 'POST', body: JSON.stringify(data),
    }),
    skip: (reviewId) => request(`/review/${reviewId}/skip`, { method: 'POST' }),
  },
  obligations: {
    create: (data) => request('/obligations', { method: 'POST', body: JSON.stringify(data) }),
    update: (obligationId, data) => request(`/obligations/obligation/${obligationId}`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    remove: (obligationId) => request(`/obligations/obligation/${obligationId}`, { method: 'DELETE' }),
    classify: (id, data) => request(`/obligations/${id}/classify`, {
      method: 'POST', body: JSON.stringify(data),
    }),
    register: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/obligations/register${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/obligations/stats', { signal: opts.signal }),
    obligationDetail: (obligationId, signal) => request(`/obligations/obligation/${obligationId}`, { signal }),
    linkReturns: (obligationId, linkedReturnIds) => request(`/obligations/obligation/${obligationId}/returns`, {
      method: 'PUT', body: JSON.stringify({ linkedReturnIds }),
    }),
    assignOwner: (obligationId, data) => request(`/obligations/${obligationId}/owner`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    updateRisk: (obligationId, data) => request(`/obligations/${obligationId}/risk`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    linkControls: (obligationId, data) => request(`/obligations/${obligationId}/controls`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    linkSanctions: (obligationId, linkedSanctionIds) => request(`/obligations/${obligationId}/sanctions`, {
      method: 'PUT', body: JSON.stringify({ linkedSanctionIds }),
    }),
    detail: (id) => request(`/obligations/${id}/detail`),
    history: (id) => request(`/obligations/${id}/history`),
    riskTypes: (opts = {}) => request('/obligations/risk-types', { signal: opts.signal }),
    linkedControls: (obligationIds, opts = {}) => {
      const qs = new URLSearchParams();
      (obligationIds || []).forEach((id) => qs.append('obligationIds', id));
      return request(`/obligations/linked-controls?${qs.toString()}`, { signal: opts.signal });
    },
    setActive: (obligationId, active, activateControlIds = []) => {
      const qs = new URLSearchParams({ active: String(active) });
      (activateControlIds || []).forEach((id) => qs.append('activateControlIds', id));
      return request(`/obligations/${obligationId}/active?${qs.toString()}`, { method: 'PUT' });
    },
    bulkActivation: (active, ids, activateControlIds = []) => request('/obligations/bulk-activation', {
      method: 'POST', body: JSON.stringify({ active, ids, activateControlIds }),
    }),
  },
  requirements: {
    forObligation: (obligationId, opts = {}) =>
      request(`/obligations/${obligationId}/requirements`, { signal: opts.signal }),
    detail: (requirementId, opts = {}) => request(`/requirements/${requirementId}`, { signal: opts.signal }),
    create: (data) => request('/requirements', { method: 'POST', body: JSON.stringify(data) }),
    update: (requirementId, data) =>
      request(`/requirements/${requirementId}`, { method: 'PUT', body: JSON.stringify(data) }),
    remove: (requirementId) => request(`/requirements/${requirementId}`, { method: 'DELETE' }),
    setControls: (requirementId, controlIds) =>
      request(`/requirements/${requirementId}/controls`, { method: 'PUT', body: JSON.stringify(controlIds) }),
    setState: (requirementId, data) =>
      request(`/requirements/${requirementId}/state`, { method: 'PUT', body: JSON.stringify(data) }),
  },
  acts: {
    list: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/acts${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/acts/stats', { signal: opts.signal }),
    detail: (id, opts = {}) => request(`/acts/${id}`, { signal: opts.signal }),
  },
  sources: {
    list: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/compliance-sources${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/compliance-sources/stats', { signal: opts.signal }),
    detail: (id, opts = {}) => request(`/compliance-sources/${id}`, { signal: opts.signal }),
    create: (data) => request('/compliance-sources', { method: 'POST', body: JSON.stringify(data) }),
    update: (id, data) => request(`/compliance-sources/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    remove: (id) => request(`/compliance-sources/${id}`, { method: 'DELETE' }),
  },
  findings: {
    register: (params = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/findings/register${s ? '?' + s : ''}`);
    },
    detail: (id) => request(`/findings/${id}/detail`),
    stats: (opts = {}) => request('/findings/stats', { signal: opts.signal }),
    raise: (data) => request('/findings', { method: 'POST', body: JSON.stringify(data) }),
    assign: (id, data) => request(`/findings/${id}/assign`, { method: 'PUT', body: JSON.stringify(data) }),
    remediate: (id, formData) => rawRequest(`/findings/${id}/remediate`, { method: 'PUT', body: formData }),
    review: (id, decision, notes) => {
      const qs = new URLSearchParams({ decision });
      if (notes) qs.set('notes', notes);
      return request(`/findings/${id}/review?${qs.toString()}`, { method: 'PUT' });
    },
    remediationLink: (id) => request(`/findings/${id}/remediation-link`, { method: 'POST' }),
    linkControl: (id, controlId) => request(`/findings/${id}/link-control?controlId=${controlId}`, { method: 'PUT' }),
    closeGap: (id) => request(`/findings/${id}/close-gap`, { method: 'PUT' }),
  },
  controlThemes: {
    list: (opts = {}) => request('/control-themes', { signal: opts.signal }),
    create: (data) => request('/control-themes', { method: 'POST', body: JSON.stringify(data) }),
    update: (id, data) => request(`/control-themes/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
  },
  controls: {
    list: (params = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/controls${s ? '?' + s : ''}`);
    },
    register: (params = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/controls/register${s ? '?' + s : ''}`);
    },
    stats: () => request('/controls/stats'),
    detail: (id) => request(`/controls/${id}/detail`),
    get: (id) => request(`/controls/${id}`),
    create: (data) => request('/controls', { method: 'POST', body: JSON.stringify(data) }),
    update: (id, data) => request(`/controls/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    assignTester: (id, testerOwnerId) => request(`/controls/${id}/tester`, {
      method: 'PUT', body: JSON.stringify({ testerOwnerId }),
    }),
    escalation: (id, opts = {}) => request(`/controls/${id}/escalation`, { signal: opts.signal }),
    updateEscalation: (id, data) => request(`/controls/${id}/escalation`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    recordTest: (id, formData) => rawRequest(`/controls/${id}/tests`, { method: 'POST', body: formData }),
    tests: (id, opts = {}) => request(`/controls/${id}/tests`, { signal: opts.signal }),
    testDetail: (testId, opts = {}) => request(`/control-tests/${testId}`, { signal: opts.signal }),
    reviewTest: (id, testId, decision, notes) => request(`/controls/${id}/tests/${testId}/review`, {
      method: 'PUT', body: JSON.stringify({ decision, notes }),
    }),
    tasks: (id, opts = {}) => request(`/controls/${id}/tasks`, { signal: opts.signal }),
    // Email the control's responsible person (tester) the deterministic link to record the test result.
    sendTestLink: (id) => request(`/controls/${id}/send-test-link`, { method: 'POST' }),
    pendingReviewTests: (opts = {}) => request('/tests/pending-review', { signal: opts.signal }),
    bulkActivation: (active, ids) => request('/controls/bulk-activation', {
      method: 'POST', body: JSON.stringify({ active, ids }),
    }),
  },
  tasks: {
    mine: (opts = {}) => request('/tasks', { signal: opts.signal }),
    overdue: (opts = {}) => request('/tasks/overdue', { signal: opts.signal }),
    center: (params = {}, opts = {}) => request(`/tasks/center${toQuery(params)}`, { signal: opts.signal }),
    centerStats: (params = {}, opts = {}) => request(`/tasks/center/stats${toQuery(params)}`, { signal: opts.signal }),
  },
  returns: {
    list: () => request('/returns/list'),
    calendar: (params = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/returns/calendar${s ? '?' + s : ''}`);
    },
    register: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/returns/register${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/returns/stats', { signal: opts.signal }),
    // One return's register row by id (the returns details page).
    get: (returnId, opts = {}) => request(`/returns/${returnId}`, { signal: opts.signal }),
    escalation: (returnId, opts = {}) => request(`/returns/${returnId}/escalation`, { signal: opts.signal }),
    detail: (id, opts = {}) => request(`/returns/instances/${id}/detail`, { signal: opts.signal }),
    advance: (id, data) => request(`/returns/instances/${id}/advance`, { method: 'PUT', body: JSON.stringify(data) }),
    // Attach the drafted report and send it to the CCO (Draft -> Review). Multipart: >=1 file + optional notes.
    submitDraft: (id, formData) => rawRequest(`/returns/instances/${id}/submit-draft`, { method: 'PUT', body: formData }),
    submitFiling: (id, formData) => rawRequest(`/returns/instances/${id}/submit`, { method: 'POST', body: formData }),
    // Review the data submitted by the responsible person at Data Gathering (analyst). ACCEPT → Draft; REJECT → re-send link.
    dataReview: (id, data) => request(`/returns/instances/${id}/data-review`, { method: 'PUT', body: JSON.stringify(data) }),
    // Review the drafted report at the Review stage (CCO). ACCEPT → Completed; REJECT → request changes (back to Draft).
    review: (id, data) => request(`/returns/instances/${id}/review`, { method: 'PUT', body: JSON.stringify(data) }),
    create: (data) => request('/returns', { method: 'POST', body: JSON.stringify(data) }),
    // Delete a return and its undisturbed periods/links (CCO, TENANT_ADMIN). 409 if a period has work.
    remove: (returnId) => request(`/returns/${returnId}`, { method: 'DELETE' }),
    setActive: (returnId, active) => request(`/returns/${returnId}/active?active=${active}`, { method: 'PUT' }),
    bulkActivation: (active, ids) => request('/returns/bulk-activation', {
      method: 'POST', body: JSON.stringify({ active, ids }),
    }),
    linkObligations: (returnId, linkedObligationIds) => request(`/returns/${returnId}/obligations`, {
      method: 'PUT', body: JSON.stringify({ linkedObligationIds }),
    }),
    linkedObligations: (returnId, opts = {}) => request(`/returns/${returnId}/obligations`, { signal: opts.signal }),
    // Set a return's filing schedule (CCO, TENANT_ADMIN). Returns the updated register item.
    updateSchedule: (returnId, body) => request(`/returns/${returnId}/schedule`, {
      method: 'PUT', body: JSON.stringify(body),
    }),
    updateEscalationPolicy: (returnId, escalationPolicyId) => request(`/returns/${returnId}/escalation-policy`, {
      method: 'PUT', body: JSON.stringify({ escalationPolicyId }),
    }),
    // Edit responsible person(s) + owner (analyst, CC'd on reminders).
    update: (returnId, body) => request(`/returns/${returnId}`, { method: 'PUT', body: JSON.stringify(body) }),
    // Set the return's escalation contact + reminder cadence (per-return policy).
    updateEscalation: (returnId, body) => request(`/returns/${returnId}/escalation`, {
      method: 'PUT', body: JSON.stringify(body),
    }),
    configureEventTrigger: (returnId, body, opts = {}) => request(`/returns/${returnId}/event-trigger`, {
      signal: opts.signal,
      method: 'PUT', body: JSON.stringify(body),
    }),
    recordEvent: (returnId, body, opts = {}) => request(`/returns/${returnId}/events`, {
      signal: opts.signal,
      method: 'POST', body: JSON.stringify(body),
    }),
    recordEventWithEvidence: (returnId, formData, opts = {}) => rawRequest(`/returns/${returnId}/events/upload`, {
      method: 'POST', body: formData, signal: opts.signal,
    }),
    eventFilings: (returnId, opts = {}) => request(`/returns/${returnId}/events`, { signal: opts.signal }),
    // One-off return schedule repair (TENANT_ADMIN only): GET is a dry run, POST applies it.
    frequencyRepairPreview: (opts = {}) => request('/returns/frequency-repair', { signal: opts.signal }),
    frequencyRepairApply: () => request('/returns/frequency-repair', { method: 'POST' }),
    // Email the responsible person the current period's filing link (same link the reminders use).
    sendFilingLink: (returnId) => request(`/returns/${returnId}/send-filing-link`, { method: 'POST' }),
    // Preview the filing-link email (recipients/subject/body) without sending it.
    filingLinkPreview: (returnId, opts = {}) => request(`/returns/${returnId}/filing-link-preview`, { signal: opts.signal }),
    // Create (and email) a public, account-less event-filing upload link for an event-driven return.
    createUploadLink: (returnId, body = {}) => request(`/returns/${returnId}/upload-link`, {
      method: 'POST', body: JSON.stringify(body),
    }),
  },
  sanctions: {
    list: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/sanctions${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/sanctions/stats', { signal: opts.signal }),
  },
  screening: {
    search: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/screening/search${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    entry: (id) => request(`/screening/entries/${id}`),
    stats: (opts = {}) => request('/screening/stats', { signal: opts.signal }),
    monitored: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/screening/monitored${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    createMonitored: (data) => request('/screening/monitored', { method: 'POST', body: JSON.stringify(data) }),
    updateMonitored: (id, data) => request(`/screening/monitored/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    deleteMonitored: (id) => request(`/screening/monitored/${id}`, { method: 'DELETE' }),
    rescreen: (id) => request(`/screening/monitored/${id}/rescreen`, { method: 'POST' }),
  },
  evidence: {
    list: (page = 0, size = 20) => request(`/evidence?page=${page}&size=${size}`),
    register: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/evidence/register${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    stats: (opts = {}) => request('/evidence/stats', { signal: opts.signal }),
    forObligation: (obligationId, opts = {}) => request(`/evidence/for-obligation/${obligationId}`, { signal: opts.signal }),
    bySource: (sourceType, sourceId, opts = {}) =>
      request(`/evidence/by-source?sourceType=${encodeURIComponent(sourceType)}&sourceId=${sourceId}`, { signal: opts.signal }),
    detail: (id, opts = {}) => request(`/evidence/${id}`, { signal: opts.signal }),
    upload: (formData, opts = {}) => rawRequest('/evidence/upload', {
      method: 'POST', body: formData, signal: opts.signal,
    }),
    download: (id) => {
      const headers = {};
      if (authToken) headers['Authorization'] = `Bearer ${authToken}`;
      return fetch(`${API_BASE}/evidence/${id}/download`, { headers })
        .then(async (res) => {
          if (!res.ok) throw new Error('Download failed');
          const blob = await res.blob();
          const disposition = res.headers.get('Content-Disposition');
          const match = disposition && disposition.match(/filename="?(.+?)"?$/);
          const name = match ? match[1] : 'evidence.bin';
          return { blob, name };
        });
    },
  },
  imports: {
    // Download helpers trigger the browser download and resolve to { blob, name }.
    template: (type, opts = {}) =>
      rawRequest(`/imports/${encodeURIComponent(type)}/template`, {
        responseType: 'blob', fallbackName: `${type}-import-template.xlsx`, signal: opts.signal,
      }).then((file) => { saveBlob(file); return file; }),
    preview: (type, file, opts = {}) => {
      const fd = new FormData();
      fd.append('file', file);
      return rawRequest(`/imports/${encodeURIComponent(type)}/preview`, {
        method: 'POST', body: fd, signal: opts.signal,
      });
    },
    commit: (batchId, opts = {}) =>
      rawRequest(`/imports/batches/${batchId}/commit`, { method: 'POST', signal: opts.signal }),
    errors: (batchId, opts = {}) =>
      rawRequest(`/imports/batches/${batchId}/errors`, {
        responseType: 'blob', fallbackName: `import-errors-${batchId}.xlsx`, signal: opts.signal,
      }).then((file) => { saveBlob(file); return file; }),
    batches: (type, opts = {}) =>
      rawRequest(`/imports/batches?type=${encodeURIComponent(type)}`, { signal: opts.signal }),
  },
  audit: {
    register: (params = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/audit/register${s ? '?' + s : ''}`);
    },
    verify: () => request('/audit/verify'),
  },
  notifications: {
    list: (status) => request(`/notifications${status ? `?status=${status}` : ''}`),
    count: () => request('/notifications/count'),
    markRead: (id) => request(`/notifications/${id}/read`, { method: 'PUT' }),
    acknowledge: (id) => request(`/notifications/${id}/acknowledge`, { method: 'PUT' }),
    markAllRead: () => request('/notifications/mark-all-read', { method: 'PUT' }),
  },
  reports: {
    list: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/reports/board-packs${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    get: (id, opts = {}) => request(`/reports/board-packs/${id}`, { signal: opts.signal }),
    preview: (from, to, sections, opts = {}) => {
      const qs = new URLSearchParams({ from, to });
      (sections || []).forEach(s => qs.append('sections', s));
      return request(`/reports/board-packs/preview?${qs.toString()}`, { signal: opts.signal });
    },
    generate: (data) => request('/reports/board-packs', { method: 'POST', body: JSON.stringify(data) }),
    signOff: (id, note) => request(`/reports/board-packs/${id}/sign-off`, {
      method: 'POST', body: JSON.stringify({ note }),
    }),
    download: (id, opts = {}) => rawRequest(`/reports/board-packs/${id}/download`, {
      responseType: 'blob', fallbackName: 'board-pack.pdf', signal: opts.signal,
    }).then((file) => { saveBlob(file); return file; }),
  },
  dashboard: {
    summary: () => request('/dashboard/summary'),
    trends: () => request('/dashboard/trends'),
    attentionItems: () => request('/dashboard/attention-items'),
    metrics: (from, to, opts = {}) => {
      const qs = new URLSearchParams();
      if (from) qs.set('from', from);
      if (to) qs.set('to', to);
      const s = qs.toString();
      return request(`/dashboard/metrics${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    refresh: () => request('/dashboard/refresh', { method: 'POST' }),
    scoreWeights: (opts = {}) => request('/dashboard/score-weights', { signal: opts.signal }),
    saveScoreWeights: (data) => request('/dashboard/score-weights', {
      method: 'PUT', body: JSON.stringify(data),
    }),
    v2: {
      riskHeatmap: (view = 'inherent', opts = {}) => request(`/dashboard/v2/risk-heatmap?view=${view}`, { signal: opts.signal }),
      controlCoverage: (by = 'areaOfFocus', opts = {}) => request(`/dashboard/v2/control-coverage?by=${by}`, { signal: opts.signal }),
      riskProfile: (opts = {}) => request('/dashboard/v2/risk-profile', { signal: opts.signal }),
      thresholds: (opts = {}) => request('/dashboard/v2/thresholds', { signal: opts.signal }),
      saveThresholds: (data) => request('/dashboard/v2/thresholds', {
        method: 'PUT', body: JSON.stringify(data),
      }),
    },
  },
  escalation: {
    policies: (subjectType, { defaultsOnly = false } = {}, opts = {}) => {
      const params = new URLSearchParams();
      if (subjectType) params.set('subjectType', subjectType);
      if (defaultsOnly) params.set('defaultsOnly', 'true');
      const qs = params.toString();
      return request(`/escalation/policies${qs ? `?${qs}` : ''}`, { signal: opts.signal });
    },
    policy: (id) => request(`/escalation/policies/${id}`),
    createPolicy: (data) => request('/escalation/policies', { method: 'POST', body: JSON.stringify(data) }),
    updatePolicy: (id, data) => request(`/escalation/policies/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    deletePolicy: (id) => request(`/escalation/policies/${id}`, { method: 'DELETE' }),
    instance: (subjectType, subjectId) => request(`/escalation/instances/${subjectType}/${subjectId}`),
    saveInstance: (subjectType, subjectId, data) => request(`/escalation/instances/${subjectType}/${subjectId}`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    deleteInstance: (subjectType, subjectId) => request(`/escalation/instances/${subjectType}/${subjectId}`, {
      method: 'DELETE',
    }),
    reapply: (subjectType, subjectId, policyId) => request(
      `/escalation/instances/${subjectType}/${subjectId}/reapply?policyId=${policyId}`, { method: 'POST' }),
  },
  settings: {
    polling: () => request('/settings/polling'),
    updatePolling: (data) => request('/settings/polling', {
      method: 'PUT', body: JSON.stringify(data),
    }),
    riskMatrix: () => request('/settings/risk-matrix'),
    updateRiskMatrix: (data) => request('/settings/risk-matrix', {
      method: 'PUT', body: JSON.stringify(data),
    }),
    taskCentre: (opts = {}) => request('/settings/task-centre', { signal: opts.signal }),
    saveTaskCentre: (data) => request('/settings/task-centre', {
      method: 'PUT', body: JSON.stringify(data),
    }),
    compliance: (opts = {}) => request('/settings/compliance', { signal: opts.signal }),
    saveCompliance: (data) => request('/settings/compliance', {
      method: 'PUT', body: JSON.stringify(data),
    }),
    smtp: () => request('/settings/smtp'),
    saveSmtp: (data) => request('/settings/smtp', { method: 'PUT', body: JSON.stringify(data) }),
    testSmtp: (data) => request('/settings/smtp/test', { method: 'POST', body: JSON.stringify(data) }),
    ldap: (opts = {}) => request('/ldap/settings', { signal: opts.signal }),
    notificationTemplates: (opts = {}) => request('/settings/notification-templates', { signal: opts.signal }),
    notificationTemplate: (key) => request(`/settings/notification-templates/${key}`),
    updateNotificationTemplate: (key, data) => request(`/settings/notification-templates/${key}`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
  },
  federalPublicHolidays: {
    list: (year, opts = {}) => {
      const qs = new URLSearchParams();
      if (year && year !== 'All') qs.set('year', year);
      const s = qs.toString();
      return request(`/federal-public-holidays${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    create: (data) => request('/federal-public-holidays', { method: 'POST', body: JSON.stringify(data) }),
    update: (id, data) => request(`/federal-public-holidays/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    remove: (id) => request(`/federal-public-holidays/${id}`, { method: 'DELETE' }),
  },
  federalPublicHolidays: {
    list: (year, opts = {}) => {
      const qs = new URLSearchParams();
      if (year && year !== 'All') qs.set('year', year);
      const s = qs.toString();
      return request(`/federal-public-holidays${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    create: (data) => request('/federal-public-holidays', { method: 'POST', body: JSON.stringify(data) }),
    update: (id, data) => request(`/federal-public-holidays/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    remove: (id) => request(`/federal-public-holidays/${id}`, { method: 'DELETE' }),
  },
  org: {
    tree: (opts = {}) => request('/org', { signal: opts.signal }),
    departments: (activeOnly = false, opts = {}) => request(`/org/departments?activeOnly=${activeOnly}`, { signal: opts.signal }),
    createDepartment: (data) => request('/org/departments', {
      method: 'POST', body: JSON.stringify(data),
    }),
    updateDepartment: (id, data) => request(`/org/departments/${id}`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    deleteDepartment: (id) => request(`/org/departments/${id}`, { method: 'DELETE' }),
    setDepartmentHead: (id, headOwnerId) => request(`/org/departments/${id}/head`, {
      method: 'PUT', body: JSON.stringify({ headOwnerId }),
    }),
    clearDepartmentHead: (id) => request(`/org/departments/${id}/head`, { method: 'DELETE' }),
    teams: (departmentId, opts = {}) => request(`/org/teams${departmentId ? `?departmentId=${departmentId}` : ''}`, { signal: opts.signal }),
    createTeam: (data) => request('/org/teams', {
      method: 'POST', body: JSON.stringify(data),
    }),
    updateTeam: (id, data) => request(`/org/teams/${id}`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    deleteTeam: (id) => request(`/org/teams/${id}`, { method: 'DELETE' }),
    setTeamHead: (id, headOwnerId) => request(`/org/teams/${id}/head`, {
      method: 'PUT', body: JSON.stringify({ headOwnerId }),
    }),
    clearTeamHead: (id) => request(`/org/teams/${id}/head`, { method: 'DELETE' }),
    departmentReportLink: (id) => request(`/org/departments/${id}/report-link`),
    unitReportLink: (id) => request(`/org/teams/${id}/report-link`),
    owners: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/org/owners${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    createOwner: (data) => request('/org/owners', {
      method: 'POST', body: JSON.stringify(data),
    }),
    updateOwner: (id, data) => request(`/org/owners/${id}`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    placeOwner: (id, data) => request(`/org/owners/${id}/placement`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
    deleteOwner: (id) => request(`/org/owners/${id}`, { method: 'DELETE' }),
  },

  stakeholders: {
    list: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/stakeholders${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    roles: () => request('/stakeholders/roles'),
    accessLink: (id) => request(`/stakeholders/${id}/access-link`),
    assignments: (id) => request(`/stakeholders/${id}/assignments`),
    assign: (id, data) => request(`/stakeholders/${id}/assignments`, { method: 'POST', body: JSON.stringify(data) }),
    unassign: (assignmentId) => request(`/stakeholders/assignments/${assignmentId}`, { method: 'DELETE' }),
    bulkImport: (formData) => rawRequest('/stakeholders/bulk-import', { method: 'POST', body: formData }),
    template: () => rawRequest('/stakeholders/bulk-import/template', { responseType: 'blob', fallbackName: 'stakeholders-template.xlsx' }).then((f) => { saveBlob(f); return f; }),
  },

  stakeholderTitles: {
    list: (opts = {}) => request('/stakeholder-titles', { signal: opts.signal }),
    create: (data) => request('/stakeholder-titles', { method: 'POST', body: JSON.stringify(data) }),
    update: (id, data) => request(`/stakeholder-titles/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
  },
  users: {
    me: () => request('/users/me'),
    // q narrows by name/email/job title; includeInactive also returns deactivated users (Settings)
    list: (q, opts = {}) => {
      const qs = new URLSearchParams();
      if (q) qs.set('q', q);
      if (opts.includeInactive) qs.set('includeInactive', 'true');
      const s = qs.toString();
      return request(`/users${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    invite: (data) => request('/users/invite', {
      method: 'POST', body: JSON.stringify(data),
    }),
    updateRole: (id, role) => request(`/users/${id}/role`, {
      method: 'PUT', body: JSON.stringify({ role }),
    }),
    deactivate: (id) => request(`/users/${id}/deactivate`, { method: 'PUT' }),
    reactivate: (id) => request(`/users/${id}/reactivate`, { method: 'PUT' }),
    updateManager: (id, managerUserId) => request(`/users/${id}/manager`, {
      method: 'PUT', body: JSON.stringify({ managerUserId }),
    }),
    permissions: (id, opts = {}) => request(`/users/${id}/permissions`, { signal: opts.signal }),
    updatePermissions: (id, data) => request(`/users/${id}/permissions`, {
      method: 'PUT', body: JSON.stringify(data),
    }),
  },
  rbac: {
    catalog: (opts = {}) => request('/rbac/catalog', { signal: opts.signal }),
    roles: (opts = {}) => request('/rbac/roles', { signal: opts.signal }),
    createRole: (data) => request('/rbac/roles', { method: 'POST', body: JSON.stringify(data) }),
    updateRole: (id, data) => request(`/rbac/roles/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    deleteRole: (id) => request(`/rbac/roles/${id}`, { method: 'DELETE' }),
  },
  ldap: {
    // Directory search for the person picker. Returns { enabled, users:[{email, fullName}] }.
    users: (q, opts = {}) => request(`/ldap/users${q ? `?q=${encodeURIComponent(q)}` : ''}`, { signal: opts.signal }),
  },
  assessments: {
    stats: (opts = {}) => request('/assessments/stats', { signal: opts.signal }),
    questions: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-questions${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    question: (id, opts = {}) => request(`/assessment-questions/${id}`, { signal: opts.signal }),
    createQuestion: (data) => request('/assessment-questions', { method: 'POST', body: JSON.stringify(data) }),
    updateQuestion: (id, data) => request(`/assessment-questions/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    archiveQuestion: (id) => request(`/assessment-questions/${id}/archive`, { method: 'PUT' }),
    themes: (activeOnly = false, opts = {}) => request(`/assessment-questions/themes?activeOnly=${activeOnly}`, { signal: opts.signal }),
    createTheme: (data) => request('/assessment-questions/themes', { method: 'POST', body: JSON.stringify(data) }),
    updateTheme: (id, data) => request(`/assessment-questions/themes/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    templates: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-templates${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    availableTemplates: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-templates/available${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    adoptedTemplates: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-templates/adopted${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    templateCategories: (opts = {}) => request('/assessment-templates/categories', { signal: opts.signal }),
    template: (id, opts = {}) => request(`/assessment-templates/${id}`, { signal: opts.signal }),
    templateQuestionnaire: (id, opts = {}) => request(`/assessment-templates/${id}/questionnaire`, { signal: opts.signal }),
    createTemplate: (data) => request('/assessment-templates', { method: 'POST', body: JSON.stringify(data) }),
    updateTemplate: (id, data) => request(`/assessment-templates/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    deleteTemplate: (id) => request(`/assessment-templates/${id}`, { method: 'DELETE' }),

    adoptions: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-adoptions${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    adoptionQueue: (opts = {}) => request('/assessment-adoptions/queue', { signal: opts.signal }),
    adoption: (id, opts = {}) => request(`/assessment-adoptions/${id}`, { signal: opts.signal }),
    submitAdoption: (data) => request('/assessment-adoptions', { method: 'POST', body: JSON.stringify(data) }),
    decideAdoption: (id, decision, notes) => request(`/assessment-adoptions/${id}/decide`, {
      method: 'PUT', body: JSON.stringify({ decision, notes }),
    }),
    completeAdoption: (id) => request(`/assessment-adoptions/${id}/complete`, { method: 'PUT' }),

    campaigns: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-campaigns${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    campaign: (id, opts = {}) => request(`/assessment-campaigns/${id}`, { signal: opts.signal }),
    createCampaign: (data) => request('/assessment-campaigns', { method: 'POST', body: JSON.stringify(data) }),
    updateCampaign: (id, data) => request(`/assessment-campaigns/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
    submitCampaign: (id) => request(`/assessment-campaigns/${id}/submit`, { method: 'PUT' }),
    decideCampaign: (id, decision, notes) => request(`/assessment-campaigns/${id}/decide`, {
      method: 'PUT', body: JSON.stringify({ decision, notes }),
    }),
    launchCampaign: (id) => request(`/assessment-campaigns/${id}/launch`, { method: 'PUT' }),

    instances: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-instances${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    instance: (id, opts = {}) => request(`/assessment-instances/${id}`, { signal: opts.signal }),
    startInstance: (id) => request(`/assessment-instances/${id}/start`, { method: 'PUT' }),
    saveInstanceResponses: (id, responses) => request(`/assessment-instances/${id}/responses`, {
      method: 'PUT', body: JSON.stringify({ responses }),
    }),
    submitInstance: (id) => request(`/assessment-instances/${id}/submit`, { method: 'PUT' }),
    reviewQueue: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-instances/review-queue${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    instanceHistory: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessment-instances/history${s ? '?' + s : ''}`, { signal: opts.signal });
    },
    reviewInstance: (id, data) => request(`/assessment-instances/${id}/review`, { method: 'PUT', body: JSON.stringify(data) }),
    decideInstance: (id, data) => request(`/assessment-instances/${id}/final-decision`, { method: 'PUT', body: JSON.stringify(data) }),
    convertAssessmentGap: (responseId) => request(`/assessment-instances/responses/${responseId}/convert-gap`, { method: 'POST' }),
    reports: (params = {}, opts = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      const s = qs.toString();
      return request(`/assessments/reports${s ? '?' + s : ''}`, { signal: opts.signal });
    },
  },
};
