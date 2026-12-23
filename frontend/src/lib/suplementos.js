import { PASTEL_GRUPO, pastelDeGrupo } from './pasteles';

export const TIPOS_INICIALES = Object.freeze(['Proteína en Polvo', 'Creatina', 'Magnesio']);

const SIN_GRUPO = 'Otros';

const ficha = (chip, envase, { corto = chip, nombre = chip, fila = chip } = {}) =>
  ({ chip, corto, nombre, fila, envase });

const FICHAS = {
  'Proteína en Polvo': ficha('En polvo', 'pote', { corto: 'Proteína', nombre: 'Proteína en polvo' }),
  'Proteína Vegana': ficha('Vegana', 'pote', { nombre: 'Proteína vegana' }),
  'Gainer': ficha('Ganador de peso', 'pote', { corto: 'Ganador' }),
  'Bebida Proteica': ficha('Lista para tomar', 'botella', { corto: 'Bebida', nombre: 'Proteína para tomar' }),
  'Creatina': ficha('Creatina', 'doypack'),
  'Óxido Nítrico': ficha('Óxido nítrico', 'frasco', { corto: 'Óxido' }),
  'Testosterona y ZMA': ficha('Testosterona y ZMA', 'frasco', { corto: 'ZMA' }),
  'Beta Alanina': ficha('Beta alanina', 'doypack'),
  'Pre-Workout': ficha('Preentreno', 'pote'),
  'Geles': ficha('Geles', 'doypack', { fila: 'Geles energéticos' }),
  'Cafeína': ficha('Cafeína', 'frasco'),
  'Carbohidratos': ficha('Carbohidratos', 'pote', { corto: 'Carbos' }),
  'BCAA': ficha('BCAA y aminoácidos', 'pote', { corto: 'BCAA' }),
  'Magnesio': ficha('Magnesio', 'frasco'),
  'Hidratación': ficha('Hidratación', 'doypack'),
  'Glutamina': ficha('Glutamina', 'pote'),
  'Descanso': ficha('Descanso', 'frasco'),
  'Quemador': ficha('Quemador', 'frasco'),
  'Carnitina': ficha('Carnitina', 'botella'),
  'Colágeno': ficha('Colágeno', 'pote'),
  'Omega 3': ficha('Omega 3', 'frasco'),
  'Antioxidantes': ficha('Antioxidantes', 'frasco'),
  'Complejo B': ficha('Complejo B', 'frasco'),
  'Vitamina D': ficha('Vitamina D', 'frasco'),
  'Vitamina C': ficha('Vitamina C', 'frasco'),
  'Multivitamínico': ficha('Multivitamínico', 'frasco', { corto: 'Multi' }),
  'Digestión': ficha('Digestión', 'frasco'),
  'Foco': ficha('Foco', 'frasco'),
  'Zinc': ficha('Zinc', 'frasco'),
  'Barra Proteica': ficha('Barras', 'barra'),
  'Alfajor Proteico': ficha('Alfajores', 'barra'),
  'Cupcakes y Budines': ficha('Cupcakes y budines', 'barra', { corto: 'Budines' }),
  'Cookies Proteicas': ficha('Cookies', 'barra'),
  'Omelette Proteico': ficha('Omelettes', 'doypack'),
  'Frutos Secos': ficha('Frutos secos', 'doypack'),
  'Pasta de Maní': ficha('Pasta de maní', 'pote'),
  'Miel / Endulzante': ficha('Miel y endulzantes', 'botella', { corto: 'Miel' }),
  'Salsas y Aderezos': ficha('Salsas y aderezos', 'botella', { corto: 'Salsas' }),
  'Maple / Sirope': ficha('Maple y siropes', 'botella', { corto: 'Maple' }),
  'Mermelada / Dulce': ficha('Dulces y mermeladas', 'pote', { corto: 'Dulces' }),
  'Pancake / Waffle': ficha('Panqueques', 'doypack'),
  'Fideos / Arroz': ficha('Arroz y fideos', 'doypack', { corto: 'Fideos' }),
  'Harinas y Granola': ficha('Harinas y granola', 'doypack', { corto: 'Granola' }),
};

export function presentacion(tipo) {
  return FICHAS[tipo] ?? ficha(tipo, 'pote');
}

export function ofrecidos(lista) {
  return lista.filter(t => t.cantidad !== 0);
}

export function agrupar(lista) {
  const grupos = new Map();
  for (const { tipo, grupo, cantidad = null } of ofrecidos(lista)) {
    const titulo = Object.hasOwn(PASTEL_GRUPO, grupo ?? '') ? grupo : SIN_GRUPO;
    const pastel = pastelDeGrupo(titulo);
    if (!grupos.has(titulo)) grupos.set(titulo, { titulo, pastel, tipos: [] });
    grupos.get(titulo).tipos.push({ tipo, cantidad, pastel, ...presentacion(tipo) });
  }
  const orden = [...grupos.values()];
  return [...orden.filter(g => g.titulo !== SIN_GRUPO), ...orden.filter(g => g.titulo === SIN_GRUPO)];
}

export function alternar(seleccion, tipo) {
  return seleccion.includes(tipo) ? seleccion.filter(t => t !== tipo) : [...seleccion, tipo];
}

export function nombreConCantidad({ nombre, cantidad }) {
  return cantidad == null ? nombre : `${nombre}, ${cantidad}`;
}

export function textoDeArmado(cuantos) {
  return cuantos > 0 ? `Armar stack con ${cuantos}` : 'Armar stack';
}

export function anotarVistos(previos, picks) {
  const siguientes = { ...previos };
  for (const { tipo, url } of picks) {
    if (!url) continue;
    const yaVistos = siguientes[tipo] ?? [];
    siguientes[tipo] = yaVistos.includes(url) ? [url] : [...yaVistos, url];
  }
  return siguientes;
}

export function asomar(contenedor, elemento) {
  const marco = contenedor.getBoundingClientRect();
  const caja = elemento.getBoundingClientRect();
  if (caja.left < marco.left) contenedor.scrollLeft -= marco.left - caja.left;
  else if (caja.right > marco.right) contenedor.scrollLeft += caja.right - marco.right;
}
