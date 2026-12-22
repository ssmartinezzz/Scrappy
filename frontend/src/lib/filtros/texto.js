export function normalizar(texto) {
  return String(texto ?? '')
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .trim();
}

export function numero(n) {
  return Number(n || 0).toLocaleString('es-AR');
}

export function pesos(n) {
  return `$${numero(n)}`;
}

export function capitalizar(texto) {
  return texto ? texto.charAt(0).toUpperCase() + texto.slice(1) : '';
}

export function plural(n, uno, varios) {
  return `${numero(n)} ${n === 1 ? uno : varios}`;
}

function bigramas(texto) {
  const t = ` ${normalizar(texto)} `;
  return new Set(Array.from({ length: t.length - 1 }, (_, i) => t.slice(i, i + 2)));
}

function parecido(a, b) {
  const [x, y] = [bigramas(a), bigramas(b)];
  const comunes = [...x].filter(g => y.has(g)).length;
  return (2 * comunes) / (x.size + y.size);
}

export function sugerencias(nombres, consulta, cuantas = 2) {
  return nombres
    .map(nombre => ({ nombre, puntos: parecido(nombre, consulta) }))
    .filter(s => s.puntos >= 0.35)
    .sort((a, b) => b.puntos - a.puntos)
    .slice(0, cuantas)
    .map(s => s.nombre);
}

export function coincide(nombre, consulta) {
  const texto = normalizar(nombre);
  return normalizar(consulta).split(/\s+/).every(p => texto.includes(p));
}
