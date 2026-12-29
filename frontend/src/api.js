import { authedFetch } from './lib/authedFetch';

export const BASE =
  (typeof window !== 'undefined' && window.__API_BASE__) ||
  import.meta.env.VITE_API_BASE_URL ||
  '';

export class ApiError extends Error {
  constructor({ code, message, details, status }) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
    this.details = details;
    this.status = status;
  }
}

async function readBody(response) {
  try { return await response.json(); } catch { return null; }
}

async function parse(response) {
  const body = await readBody(response);
  if (!response.ok) {
    const e = body?.error;
    throw new ApiError({
      code: e?.code ?? `http_${response.status}`,
      message: e?.message ?? `HTTP ${response.status}`,
      details: e?.details,
      status: response.status,
    });
  }
  return body;
}

export async function unwrap(response) {
  if (response.status === 204) return null;
  return (await parse(response))?.data ?? null;
}

export async function unwrapPage(response) {
  if (response.status === 204) return { data: null, page: null };
  const body = await parse(response);
  return { data: body?.data ?? null, page: body?.page ?? null };
}

async function softUnwrap(response, fallback = null) {
  try {
    return (await unwrap(response)) ?? fallback;
  } catch (e) {
    if (e instanceof ApiError) return fallback;
    throw e;
  }
}

async function opResult(response) {
  try {
    return { ok: true, ...(await unwrap(response)) };
  } catch (e) {
    return { ok: false, mensaje: e instanceof ApiError ? e.message : 'Error de red' };
  }
}

async function unwrapCatalogPage(response) {
  try {
    const { data, page } = await unwrapPage(response);
    return { data, page };
  } catch (e) {
    if (e instanceof ApiError) return { data: null, page: null };
    throw e;
  }
}

export async function fetchStatus() {
  const r = await authedFetch(`${BASE}/api/status`);
  return softUnwrap(r);
}

export function openEventStream(init) {
  return authedFetch(`${BASE}/api/events`, init);
}

export async function startScrape({ precioMin, precioMax, sitios = [], forceRetrain = false }) {
  const p = new URLSearchParams();
  if (precioMin !== undefined && precioMin !== null) p.set('precioMin', precioMin);
  if (precioMax !== undefined && precioMax !== null) p.set('precioMax', precioMax);
  sitios.forEach(s => p.append('sitios', s));
  if (forceRetrain) p.set('forceRetrain', 'true');
  const r = await authedFetch(`${BASE}/api/scrape?${p}`, { method: 'POST' });
  return softUnwrap(r);
}

export async function fetchInterrumpida() {
  const r = await authedFetch(`${BASE}/api/scrape/interrupted`);
  return softUnwrap(r);
}

export async function fetchUltimaCorridaFallida() {
  const r = await authedFetch(`${BASE}/api/scrape/last-run/failed`);
  return softUnwrap(r);
}

export async function retomarScrape() {
  const r = await authedFetch(`${BASE}/api/scrape/resume`, { method: 'POST' });
  return softUnwrap(r);
}

export async function descartarInterrumpida() {
  const r = await authedFetch(`${BASE}/api/scrape/discard`, { method: 'POST' });
  return softUnwrap(r);
}

export async function limpiarCatalogo() {
  return authedFetch(`${BASE}/api/db/productos`, { method: 'DELETE' });
}

export async function limpiarMl() {
  return authedFetch(`${BASE}/api/db/ml`, { method: 'DELETE' });
}

export async function fetchData(filters, { signal } = {}) {
  const p = new URLSearchParams();
  Object.entries(filters).forEach(([k, v]) => {
    if (Array.isArray(v)) v.forEach(vi => p.append(k, vi));
    else if (v !== '' && v !== null && v !== undefined) p.set(k, String(v));
  });
  const r = await authedFetch(`${BASE}/api/data?${p}`, signal ? { signal } : undefined);
  const { data, page } = await unwrapCatalogPage(r);
  if (!data) return null;
  return {
    ...data,
    meta: {
      ...data.meta,
      total: page?.total ?? 0,
      pagina: page?.number ?? 0,
      pageSize: page?.size ?? 0,
      totalPaginas: page?.totalPages ?? 0,
    },
  };
}

export async function deleteProducto(url) {
  const r = await authedFetch(`${BASE}/api/data?url=${encodeURIComponent(url)}`, { method: 'DELETE' });
  return r.ok;
}

export async function fetchFacets() {
  const r = await authedFetch(`${BASE}/api/facets`);
  return softUnwrap(r);
}

export async function fetchTendencias() {
  try {
    const r = await authedFetch(`${BASE}/api/tendencias`);
    if (r.status === 204) return { state: 'empty', data: null };
    if (r.status === 503) return { state: 'failed', data: null };
    if (r.ok) return { state: 'ok', data: await unwrap(r) };
    console.error('[fetchTendencias] respuesta inesperada:', r.status);
    return { state: 'failed', data: null };
  } catch (err) {
    console.error('[fetchTendencias] error de red:', err);
    return { state: 'error', data: null };
  }
}

export async function fetchMercado(dias) {
  try {
    const r = await authedFetch(`${BASE}/api/mercado?dias=${dias}`);
    if (r.status === 204) return { state: 'empty', data: null };
    if (r.status === 503) return { state: 'failed', data: null };
    if (r.ok) return { state: 'ok', data: await unwrap(r) };
    console.error('[fetchMercado] respuesta inesperada:', r.status);
    return { state: 'failed', data: null };
  } catch (err) {
    console.error('[fetchMercado] error de red:', err);
    return { state: 'error', data: null };
  }
}

export async function fetchPrecioDeMercado(categoria, precio) {
  const query = new URLSearchParams({ categoria, precio: String(precio) });
  const r = await authedFetch(`${BASE}/api/mercado/precio?${query}`);
  return unwrap(r);
}

export async function fetchHistorial(url) {
  const r = await authedFetch(`${BASE}/api/historial?url=${encodeURIComponent(url)}`);
  return softUnwrap(r);
}

export async function fetchProductoDetalle(key) {
  const r = await authedFetch(`${BASE}/api/producto/${encodeURIComponent(key)}`);
  return softUnwrap(r);
}

export async function fetchComparado(key) {
  const r = await authedFetch(`${BASE}/api/producto/${encodeURIComponent(key)}/comparado`);
  return softUnwrap(r);
}

export async function fetchIndices() {
  const r = await authedFetch(`${BASE}/api/indices`);
  return softUnwrap(r);
}

export async function fetchRecomendacion(url) {
  const r = await authedFetch(`${BASE}/api/recomendacion?url=${encodeURIComponent(url)}`);
  return softUnwrap(r);
}

export async function fetchSitios() {
  const r = await authedFetch(`${BASE}/api/sitios`);
  return softUnwrap(r);
}

export async function addSitio(body) {
  const r = await authedFetch(`${BASE}/api/sitios`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  });
  return r.ok;
}

export async function deleteSitio(nombre) {
  const r = await authedFetch(`${BASE}/api/sitios/${encodeURIComponent(nombre)}`, { method: 'DELETE' });
  return r.ok;
}

export async function updateConfig(cfg) {
  const r = await authedFetch(`${BASE}/api/config`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(cfg)
  });
  return r.ok;
}

export async function fetchFinanciacionPresets() {
  const r = await authedFetch(`${BASE}/api/financiacion/presets`);
  return softUnwrap(r);
}

export async function crearFinanciacionPreset({ label, recargoPct, cuotas }) {
  const r = await authedFetch(`${BASE}/api/financiacion/presets`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ label, recargoPct, cuotas }),
  });
  return opResult(r);
}

export async function editarFinanciacionPreset(id, { label, recargoPct, cuotas }) {
  const r = await authedFetch(`${BASE}/api/financiacion/presets/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ label, recargoPct, cuotas }),
  });
  return opResult(r);
}

export async function activarFinanciacionPreset(id) {
  const r = await authedFetch(`${BASE}/api/financiacion/presets/${id}/activar`, { method: 'PUT' });
  return opResult(r);
}

export async function eliminarFinanciacionPreset(id) {
  const r = await authedFetch(`${BASE}/api/financiacion/presets/${id}`, { method: 'DELETE' });
  return opResult(r);
}

const ENTERO_AR = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 0 });

export function fmt(n) {
  if (!n && n !== 0) return '—';
  return ENTERO_AR.format(Number(n));
}

export { BADGE_LABELS } from './lib/colors';

export async function buscarExterno(nombre, productoUrl) {
  const p = new URLSearchParams({ q: nombre });
  if (productoUrl) p.set('url', productoUrl);
  const r = await authedFetch(`${BASE}/api/buscar-externo?${p}`);
  const data = await softUnwrap(r);
  if (!data) return { resultados: [], searchUrl: EXTERNAL_SEARCH.mercadolibre(nombre), queryUsada: nombre };
  if (Array.isArray(data)) return { resultados: data, searchUrl: EXTERNAL_SEARCH.mercadolibre(nombre), queryUsada: nombre };
  return data;
}

export const EXTERNAL_SEARCH = {
  mercadolibre: q => `https://listado.mercadolibre.com.ar/${encodeURIComponent(q.toLowerCase().replace(/\s+/g,'-').replace(/[^a-z0-9-]/g,''))}`,
  amazon:       q => `https://www.amazon.com.ar/s?k=${encodeURIComponent(q)}`,
  google:       q => `https://www.google.com.ar/search?q=${encodeURIComponent(q)}+precio+argentina&tbm=shop`,
};

export async function fetchMejores(rubro = '', { gymrat = false, genero = '' } = {}) {
  const p = new URLSearchParams();
  if (rubro) p.set('rubro', rubro);
  if (gymrat) p.set('gymrat', 'true');
  if (genero) p.set('genero', genero);
  const r = await authedFetch(`${BASE}/api/mejores?${p}`);
  return softUnwrap(r, []);
}

export async function fetchMejoresPicks(categoria, { rubro = '', gymrat = false, genero = '', subCategoria = '', deporte = '', capacidad = '', cursor = null, limit = 24 } = {}) {
  const p = new URLSearchParams({ categoria, limit: String(limit) });
  if (rubro) p.set('rubro', rubro);
  if (gymrat) p.set('gymrat', 'true');
  if (genero) p.set('genero', genero);
  if (subCategoria) p.set('subCategoria', subCategoria);
  if (deporte) p.set('deporte', deporte);
  if (capacidad) p.set('capacidad', capacidad);
  if (cursor) p.set('cursor', cursor);
  const r = await authedFetch(`${BASE}/api/mejores/picks?${p}`);
  return softUnwrap(r, { picks: [], nextCursor: null, total: 0, capacidades: [] });
}

export async function fetchMarcasBrowser(params = {}) {
  const p = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => { if (v) p.set(k, v); });
  const r = await authedFetch(`${BASE}/api/marcas-browser?${p}`);
  return (await unwrap(r)) ?? { marcas: [], nextCursor: null, total: 0 };
}

export async function fetchMlEstado() {
  const r = await authedFetch(`${BASE}/api/ml/estado`);
  return softUnwrap(r);
}

export async function startMlTraining(images = false, epochs = 8) {
  const p = new URLSearchParams({ images, epochs });
  const r = await authedFetch(`${BASE}/api/ml/entrenar?${p}`, { method: 'POST' });
  return softUnwrap(r);
}

export async function fetchMlResultado() {
  const r = await authedFetch(`${BASE}/api/ml/resultado`);
  return softUnwrap(r);
}

export async function aplicarModeloML() {
  const r = await authedFetch(`${BASE}/api/ml/aplicar`, { method: 'POST' });
  return softUnwrap(r);
}

export async function renormalizarCatalogo() {
  const r = await authedFetch(`${BASE}/api/ml/renormalizar`, { method: 'POST' });
  return softUnwrap(r);
}

export async function fetchFavoritos() {
  const r = await authedFetch(`${BASE}/api/favoritos`);
  return softUnwrap(r, []);
}

export async function addFavorito({ url, sitio, nombre }) {
  const r = await authedFetch(`${BASE}/api/favoritos`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ url, sitio, nombre })
  });
  return r.ok;
}

export async function removeFavorito(url, { keepalive = false } = {}) {
  const r = await authedFetch(`${BASE}/api/favoritos?url=${encodeURIComponent(url)}`, { method: 'DELETE', keepalive });
  return r.ok;
}

export async function fetchOutfit(genero, presupuesto = 0, excluirUrls = [], presupuestoSuplementos = 0) {
  const p = new URLSearchParams();
  if (genero) p.set('genero', genero);
  if (presupuesto > 0) p.set('presupuesto', presupuesto);
  if (excluirUrls.length) p.set('excluir', excluirUrls.join(','));
  if (presupuestoSuplementos > 0) p.set('presupuestoSuplementos', presupuestoSuplementos);
  const r = await authedFetch(`${BASE}/api/outfits?${p}`);
  return softUnwrap(r);
}

export async function fetchOutfitBuilder({ categorias, presupuesto, genero, excluir = [], greedy = false, pin = [], estilo = 'gym' }) {
  const p = new URLSearchParams();
  if (categorias?.length) p.set('categorias', categorias.join(','));
  const budget = presupuesto > 0 ? presupuesto : 100_000_000;
  p.set('presupuesto', budget);
  if (genero) p.set('genero', genero);
  if (excluir?.length) p.set('excluir', excluir.join(','));
  if (pin?.length) p.set('pin', pin.join(','));
  if (greedy) p.set('greedy', 'true');
  if (estilo && estilo !== 'gym') p.set('estilo', estilo);
  const r = await authedFetch(`${BASE}/api/outfits/builder?${p}`);
  return softUnwrap(r);
}

export async function saveOutfit(body) {
  const r = await authedFetch(`${BASE}/api/outfits/save`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return softUnwrap(r);
}

export async function fetchSavedOutfits() {
  const r = await authedFetch(`${BASE}/api/outfits/saved`);
  return softUnwrap(r, []);
}

export async function deleteSavedOutfit(id, { keepalive = false } = {}) {
  const r = await authedFetch(`${BASE}/api/outfits/saved/${id}`, { method: 'DELETE', keepalive });
  return r.ok;
}

export async function renameOutfit(id, nombre) {
  const r = await authedFetch(`${BASE}/api/outfits/saved/${id}/nombre`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ nombre }),
  });
  return r.ok;
}

export async function resetOutfitFeedback(estilo = 'gym') {
  const p = new URLSearchParams();
  if (estilo) p.set('estilo', estilo);
  const r = await authedFetch(`${BASE}/api/outfits/feedback?${p}`, { method: 'DELETE' });
  return r.ok;
}

export async function sendOutfitFeedback(body) {
  const r = await authedFetch(`${BASE}/api/outfits/feedback`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  });
  return softUnwrap(r);
}

export async function fetchRecomendados(page = 0, size = 24, filters = {}) {
  const p = new URLSearchParams({ page, size });
  Object.entries(filters).forEach(([k, v]) => {
    if (v !== '' && v !== null && v !== undefined) p.set(k, String(v));
  });
  const r = await authedFetch(`${BASE}/api/recomendados?${p}`);
  const { data, page: meta } = await unwrapCatalogPage(r);
  if (!data) return null;
  return { items: data, total: meta?.total ?? 0, page: meta?.number ?? 0, size: meta?.size ?? 0 };
}

export async function sendRecomendadosFeedback(genero, items) {
  const r = await authedFetch(`${BASE}/api/recomendados/feedback`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ genero, items })
  });
  return softUnwrap(r);
}

export async function sendRecomendadosEventos(eventos, { keepalive = false } = {}) {
  const r = await authedFetch(`${BASE}/api/recomendados/eventos`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ eventos }),
    keepalive
  });
  return r.ok;
}

export async function dismissCategoria(categoria) {
  const r = await authedFetch(`${BASE}/api/recomendados/dismiss-categoria`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ categoria })
  });
  return softUnwrap(r);
}

export async function undismissCategoria(categoria) {
  const r = await authedFetch(`${BASE}/api/recomendados/dismiss-categoria?categoria=${encodeURIComponent(categoria)}`,
    { method: 'DELETE' });
  return softUnwrap(r);
}

export async function fetchSuplementosTipos() {
  const r = await authedFetch(`${BASE}/api/suplementos/tipos`);
  const body = await softUnwrap(r);
  return Array.isArray(body?.tipos) ? body.tipos : [];
}

export async function fetchSuplementosBuilder({ tipos, presupuesto = 0, excluir = [] }, { signal } = {}) {
  const p = new URLSearchParams();
  p.set('tipos', tipos.join(','));
  if (presupuesto > 0) p.set('presupuesto', presupuesto);
  if (excluir.length > 0) p.set('excluir', excluir.join(','));
  const r = await authedFetch(`${BASE}/api/suplementos/builder?${p}`, { signal });
  return softUnwrap(r);
}

export async function fetchPcsBuilder({
  presupuesto = 0, conGpu = false, excluir = [], gama = '',
  ddr = '', marcaCpu = '', marcaGpu = '', tipoAlmacenamiento = '', ramDual = false, wifi = false,
  capacidadMinimaGb = 0, tamanioGabinete = '', tipoCooler = '', wattsMinimos = 0,
  uso = '',
  ramMinimaGb = 0,
  modo = '',
  fijar = [],
  excluirSocket = '',
} = {}, { signal } = {}) {
  const campos = [
    ['presupuesto', presupuesto > 0, presupuesto],
    ['conGpu', conGpu, 'true'],
    ['excluir', excluir.length > 0, excluir.join(',')],
    ['gama', gama, gama],
    ['ddr', ddr, ddr],
    ['marcaCpu', marcaCpu, marcaCpu],
    ['marcaGpu', marcaGpu, marcaGpu],
    ['tipoAlmacenamiento', tipoAlmacenamiento, tipoAlmacenamiento],
    ['ramDual', ramDual, 'true'],
    ['wifi', wifi, 'true'],
    ['capacidadMinimaGb', capacidadMinimaGb > 0, capacidadMinimaGb],
    ['tamanioGabinete', tamanioGabinete, tamanioGabinete],
    ['tipoCooler', tipoCooler, tipoCooler],
    ['wattsMinimos', wattsMinimos > 0, wattsMinimos],
    ['uso', uso, uso],
    ['ramMinimaGb', ramMinimaGb > 0, ramMinimaGb],
    ['modo', modo, modo],
    ['fijar', fijar.length > 0, fijar.map(f => `${f.slot}:${f.url}`).join(',')],
    ['excluirSocket', excluirSocket, excluirSocket],
  ];
  const p = new URLSearchParams();
  for (const [param, viaja, valor] of campos) {
    if (viaja) p.set(param, valor);
  }
  const qs = p.toString();
  const sufijo = qs ? `?${qs}` : '';
  const r = await authedFetch(`${BASE}/api/pcs/builder${sufijo}`, signal ? { signal } : undefined);
  return softUnwrap(r);
}

export async function fetchPcPreferencia() {
  const r = await authedFetch(`${BASE}/api/pcs/preferencia`);
  return softUnwrap(r);
}

export async function savePcPreferencia(body) {
  const r = await authedFetch(`${BASE}/api/pcs/preferencia`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return softUnwrap(r);
}

export async function fetchPreferenciaAvisos() {
  const r = await authedFetch(`${BASE}/api/notificaciones/preferencia`);
  return softUnwrap(r);
}

export async function savePreferenciaAvisos(notificarBajasPrecio) {
  const r = await authedFetch(`${BASE}/api/notificaciones/preferencia`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ notificarBajasPrecio }),
  });
  return softUnwrap(r);
}

export async function savePc(body) {
  const r = await authedFetch(`${BASE}/api/pcs/save`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return softUnwrap(r);
}

export async function fetchSavedPcs() {
  const r = await authedFetch(`${BASE}/api/pcs/saved`);
  return softUnwrap(r, []);
}

export async function deleteSavedPc(id, { keepalive = false } = {}) {
  const r = await authedFetch(`${BASE}/api/pcs/saved/${id}`, { method: 'DELETE', keepalive });
  return r.ok;
}

export async function renamePc(id, nombre) {
  const r = await authedFetch(`${BASE}/api/pcs/saved/${id}/nombre`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ nombre }),
  });
  return r.ok;
}

export async function listCronJobs() {
  const r = await authedFetch(`${BASE}/api/cron`);
  return softUnwrap(r);
}

export async function getCronJob(id) {
  const r = await authedFetch(`${BASE}/api/cron/${id}`);
  return softUnwrap(r);
}

export async function createCronJob(job) {
  const r = await authedFetch(`${BASE}/api/cron`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(job),
  });
  return opResult(r);
}

export async function updateCronJob(id, job) {
  const r = await authedFetch(`${BASE}/api/cron/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(job),
  });
  return opResult(r);
}

export async function deleteCronJob(id) {
  const r = await authedFetch(`${BASE}/api/cron/${id}`, { method: 'DELETE' });
  return opResult(r);
}

export async function runCronNow(id) {
  const r = await authedFetch(`${BASE}/api/cron/${id}/run-now`, { method: 'POST' });
  return opResult(r);
}

export async function fetchCronExecutions(id, limit = 50) {
  const p = new URLSearchParams({ limit });
  const r = await authedFetch(`${BASE}/api/cron/${id}/executions?${p}`);
  return softUnwrap(r);
}

export async function fetchAgentModels() {
  const r = await authedFetch(`${BASE}/api/agent/models`);
  return softUnwrap(r);
}

export async function askAgent(messages, model) {
  const r = await authedFetch(`${BASE}/api/agent/chat`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(model ? { messages, model } : { messages }),
  });
  if (r.status === 409) return { scraping: true };
  try {
    return await unwrap(r);
  } catch (e) {
    if (!(e instanceof ApiError)) throw e;
    return { error: true, mensaje: e.message || 'No se pudo consultar al agente.', codigo: e.code };
  }
}

export async function applyProposal(proposal) {
  const r = await authedFetch(`${BASE}/api/agent/apply`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(proposal),
  });
  if (r.status === 409) return { scraping: true };
  try {
    return { ok: true, ...(await unwrap(r)) };
  } catch (e) {
    if (!(e instanceof ApiError)) throw e;
    return { ok: false, mensaje: e.message, codigo: e.code, actual: e.details?.actual };
  }
}

async function usuariosFetch(path, init) {
  const r = await authedFetch(`${BASE}/api/usuarios${path}`, init);
  try {
    return { ok: true, status: r.status, body: await unwrap(r) };
  } catch (e) {
    if (!(e instanceof ApiError)) throw e;
    return { ok: false, status: r.status, body: { error: e.code, mensaje: e.message } };
  }
}

const JSON_HEADERS = { 'Content-Type': 'application/json' };

export async function fetchUsuarios() {
  const { ok, body } = await usuariosFetch('', undefined);
  return ok && Array.isArray(body) ? body : null;
}

export function crearUsuario({ username, password, email, role }) {
  return usuariosFetch('', {
    method: 'POST',
    headers: JSON_HEADERS,
    body: JSON.stringify({ username, password, email, role }),
  });
}

export function cambiarRolUsuario(username, role) {
  return usuariosFetch(`/${encodeURIComponent(username)}/rol`, {
    method: 'PUT',
    headers: JSON_HEADERS,
    body: JSON.stringify({ role }),
  });
}

export function desactivarUsuario(username) {
  return usuariosFetch(`/${encodeURIComponent(username)}`, { method: 'DELETE' });
}

export function reactivarUsuario(username) {
  return usuariosFetch(`/${encodeURIComponent(username)}/activar`, { method: 'PUT' });
}

export function cambiarEmailUsuario(username, email) {
  return usuariosFetch(`/${encodeURIComponent(username)}/email`, {
    method: 'PUT',
    headers: JSON_HEADERS,
    body: JSON.stringify({ email }),
  });
}

export async function fetchEstadoSmtp() {
  const r = await authedFetch(`${BASE}/api/notificaciones/smtp`);
  return softUnwrap(r);
}

export async function enviarCorreoDePrueba(destino) {
  const r = await authedFetch(`${BASE}/api/notificaciones/correo-prueba`, {
    method: 'POST',
    headers: JSON_HEADERS,
    body: JSON.stringify(destino ? { destino } : {}),
  });
  try {
    const data = await unwrap(r);
    return { ok: true, status: r.status, body: { mensaje: data?.mensaje, pista: data?.pista } };
  } catch (e) {
    if (!(e instanceof ApiError)) throw e;
    return { ok: false, status: r.status, body: { error: e.code, mensaje: e.message, pista: e.details?.pista } };
  }
}
