export const PASTEL_RUBRO = {
  indumentaria: '#DDD3F0',
  tecnologia: '#CFE0F3',
  suplementos: '#CDE8D6',
  oficina: '#F0E7B9',
  construccion: '#DAD9D5',
  hogar: '#F3D5DE',
  deporte: '#C8E7E8',
  juguetes: '#F6EFA9',
  libros: '#D3D6F4',
  belleza: '#F1D3EC',
  electrodomesticos: '#D2E3E0',
  celulares: '#DDE9C2',
  gymrat: '#EBCDD1',
};

export const PASTEL_PARTE = {
  mother: '#DDD3F0',
  cpu: '#F6EFA9',
  cooler: '#C8E7E8',
  ram: '#CFE0F3',
  gpu: '#F3D5DE',
  disco: '#DDE9C2',
  fuente: '#F0E7B9',
  gabinete: '#DAD9D5',
};

export const PASTEL_EXCEDENTE = PASTEL_PARTE.gpu;

const PASTEL_NEUTRO = PASTEL_RUBRO.construccion;

const PASTEL_TIPO = {
  valor: '#CDE8D6',
  top: '#CDE8D6',
  premium: '#F0E7B9',
  histLow: '#DDD3F0',
  oferta: '#F3D5DE',
};

export const PASTEL_GRUPO = {
  'Proteína': PASTEL_RUBRO.suplementos,
  'Fuerza': PASTEL_RUBRO.tecnologia,
  'Energía': PASTEL_RUBRO.juguetes,
  'Recuperación': PASTEL_RUBRO.deporte,
  'Definición': PASTEL_RUBRO.hogar,
  'Salud': PASTEL_RUBRO.indumentaria,
  'Snacks': PASTEL_RUBRO.gymrat,
  'Siropes y untables': PASTEL_RUBRO.oficina,
  'Cocina': PASTEL_RUBRO.celulares,
};

export function pastelDeGrupo(grupo) {
  return PASTEL_GRUPO[grupo] ?? PASTEL_NEUTRO;
}

export function pastelDeParte(parte) {
  return PASTEL_PARTE[parte] ?? PASTEL_NEUTRO;
}

export function pastelDeRubro(rubro) {
  return PASTEL_RUBRO[rubro] ?? PASTEL_NEUTRO;
}

export function pastelDeTipo(tipo) {
  return PASTEL_TIPO[tipo] ?? PASTEL_NEUTRO;
}
