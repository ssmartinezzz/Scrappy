const ML_CUATRO = ['all_time_low', 'below_market', 'verified_deal', 'price_dropping'];

export const CAMISA = {
  key: 'k-camisa', url: 'https://www.equus.com.ar/4000612-097-camisa-sport-mc-emilio/p', sitio: 'Equus',
  nombre: 'Camisa relaxed fibrana', precio: 19900, precioOrig: 66900, categoria: 'Camisa', img: '',
  ml: { badges: [...ML_CUATRO, 'trending'], ofertaReal: true, segmento: 'camisa' },
};

export const ALMOHADON = {
  key: 'k-almohadon', url: 'https://www.easy.com.ar/cojin-peluche-blanco-nav26/p', sitio: 'Easy',
  nombre: 'Almohadón Decorativo Peluche Blanco 40X40 Cm', precio: 5998.5, precioOrig: 19995, categoria: 'Almohadón', img: '',
  ml: { badges: [...ML_CUATRO, 'trending'], ofertaReal: true, segmento: 'almohadon' },
};

export const HORNO = {
  key: 'k-horno', url: 'https://www.oncity.com/horno-electrico-tramontina-glass-cook-negro-25l-161472/p', sitio: 'Oncity',
  nombre: 'Horno Eléctrico Tramontina Glass Cook Negro 25L', precio: 199999, precioOrig: null, categoria: 'Cocina y Horno', img: '',
  ml: { badges: ['all_time_low'], ofertaReal: false, segmento: 'cocina-y-horno/horno' },
};

export const BOTINES = {
  key: 'k-botines', url: 'https://www.dexter.com.ar/botines-lotto-stadio-8-sg/p', sitio: 'Dexter',
  nombre: 'Botines Lotto Stadio 8 Sg', precio: 19999, precioOrig: 99999, categoria: 'Botines', img: '',
  ml: { badges: ['all_time_low'], ofertaReal: false, segmento: 'botines' },
};

export const CAMISA_LINO = {
  key: 'k-lino', url: 'https://www.equus.com.ar/camisa-relaxed-lino-sebastian/p', sitio: 'Equus',
  nombre: 'Camisa relaxed lino', precio: 39900, precioOrig: 69900, categoria: 'Camisa', img: '',
  ml: { badges: ['all_time_low', 'below_market'], ofertaReal: false, segmento: 'camisa' },
};

export const VESTIDO = {
  key: 'k-vestido', url: 'https://www.moov.com.ar/vestido-adidas-originals-mujer/p', sitio: 'Moov',
  nombre: 'Vestido adidas Originals Mujer', precio: 19999, precioOrig: 69999, categoria: 'Vestido', img: '',
  ml: { badges: ['verified_deal'], ofertaReal: true, segmento: 'vestido' },
};

export const BALLERINAS = {
  key: 'k-ballerinas', url: 'https://www.dexter.com.ar/ballerinas-puma-catch-soleil-mujer/p', sitio: 'Dexter',
  nombre: 'Ballerinas Puma Catch Soleil Mujer', precio: 64999, precioOrig: 69999, categoria: 'Ballerinas', img: '',
  ml: { badges: ['below_market'], ofertaReal: false, segmento: 'ballerinas' },
};

export const ADORNO = {
  key: 'k-adorno', url: 'https://www.easy.com.ar/adorno-copo-de-nieve/p', sitio: 'Easy',
  nombre: 'Adorno Luminoso Copo de Nieve Blanco 20X17 Cm', precio: 4498, precioOrig: 14995, categoria: 'Adorno', img: '',
  ml: { badges: ['price_dropping'], ofertaReal: true, segmento: 'adorno' },
};

export const LISTAS = {
  all_time_low: [CAMISA, ALMOHADON, HORNO, BOTINES, CAMISA_LINO],
  verified_deal: [CAMISA, ALMOHADON, VESTIDO],
  below_market: [CAMISA, CAMISA_LINO, BALLERINAS],
  price_dropping: [CAMISA, ALMOHADON, ADORNO],
};

export const TOTALES = {
  all_time_low: 5866, verified_deal: 2867, below_market: 280, price_dropping: 1779,
  trending: 93221, above_market: 23201, fake_discount: 10995,
};

export const BASE = 166328;

export const STATS = {
  camisa: { etiqueta: 'Camisa', n: 398, q1: 54922, q3: 87550 },
  almohadon: { etiqueta: 'Almohadón', n: 379, q1: 24995, q3: 43320 },
};

export function respuesta(filtros) {
  if (filtros.size === 1) return { productos: [], meta: { total: filtros.badge ? TOTALES[filtros.badge] : BASE } };
  return { productos: LISTAS[filtros.badge] ?? [], meta: { total: TOTALES[filtros.badge], segmentosStats: STATS } };
}
