const VIGENCIA_MS = 800;

let origen = null;

export function recordarFoto(tarjeta) {
  const foto = tarjeta.querySelector('[data-card-foto]');
  const img = foto?.querySelector('img');
  if (!img?.currentSrc || !img.complete || img.naturalWidth === 0) {
    origen = null;
    return;
  }
  const { left, top, width } = foto.getBoundingClientRect();
  origen = { left, top, ancho: width, src: img.currentSrc, t: performance.now() };
}

export function leerFoto() {
  if (!origen || performance.now() - origen.t > VIGENCIA_MS) return null;
  return origen;
}

export function olvidarFoto() {
  origen = null;
}
