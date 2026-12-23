const PALABRAS = {
  ryzen: 'Ryzen', core: 'Core', ultra: 'Ultra', pro: 'PRO', rtx: 'RTX', gtx: 'GTX', rx: 'RX', arc: 'Arc',
  ti: 'Ti', super: 'Super', xt: 'XT', xtx: 'XTX', gre: 'GRE',
};

export function nombreModelo(clave) {
  const tokens = clave.split('-').map(t => PALABRAS[t] ?? (/\d/.test(t) && !/^i\d$/.test(t) ? t.toUpperCase() : t));
  if (tokens[0] === 'Core' && /^i\d$/.test(tokens[1])) {
    return `Core ${tokens[1]}-${tokens.slice(2).join(' ')}`;
  }
  return tokens.join(' ');
}

const SLOTS = {
  minipc: { etiqueta: 'Mini PC', parte: null, otra: 'otra Mini PC' },
  cpu: { etiqueta: 'Procesador', parte: 'cpu', otra: 'otro procesador' },
  cooler: { etiqueta: 'Cooler', parte: 'cooler', otra: 'otro cooler' },
  mother: { etiqueta: 'Mother', parte: 'mother', otra: 'otra mother' },
  ram: { etiqueta: 'Memoria', parte: 'ram', otra: 'otra memoria' },
  gpu: { etiqueta: 'Placa de video', parte: 'gpu', otra: 'otra placa de video' },
  almacenamiento: { etiqueta: 'Disco', parte: 'disco', otra: 'otro disco' },
  sistema: { etiqueta: 'Disco de sistema', parte: 'disco', otra: 'otro disco de sistema' },
  datos: { etiqueta: 'Disco de datos', parte: 'disco', otra: 'otro disco de datos' },
  fuente: { etiqueta: 'Fuente', parte: 'fuente', otra: 'otra fuente' },
  gabinete: { etiqueta: 'Gabinete', parte: 'gabinete', otra: 'otro gabinete' },
};
const ORDEN = Object.keys(SLOTS);
const DISCOS = new Set(['almacenamiento', 'sistema', 'datos']);
const CON_CAPACIDAD = new Set(['ram', ...DISCOS]);

export function etiquetaSlot(slot) {
  return SLOTS[slot]?.etiqueta ?? slot;
}

export function parteDeSlot(slot) {
  return SLOTS[slot]?.parte ?? null;
}

export function tituloFaltante(slot) {
  const etiqueta = etiquetaSlot(slot);
  return `Sin ${slot === 'minipc' ? etiqueta : etiqueta.toLowerCase()}`;
}

function posicion(slot) {
  const i = ORDEN.indexOf(slot);
  return i < 0 ? ORDEN.length : i;
}

function frase(texto) {
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}

export function filasArmado({ picks = [], sinStock = [], sinCompatible = [], mensajes = {} }) {
  return [
    ...picks.map(pick => ({ clave: `${pick.slot}-${pick.url}`, slot: pick.slot, pick })),
    ...sinStock.map(slot => ({ clave: `sin-stock-${slot}`, slot, mensaje: frase(mensajes[slot] || 'Sin stock') })),
    ...sinCompatible.map(slot => ({
      clave: `sin-compatible-${slot}`,
      slot,
      mensaje: frase(mensajes[slot] || 'ninguna opción compatible con la mother elegida'),
    })),
  ].sort((a, b) => posicion(a.slot) - posicion(b.slot));
}

export function partesElegidas(picks) {
  return [...new Set(picks.map(p => parteDeSlot(p.slot)).filter(Boolean))];
}

export function capacidad(gb) {
  if (!gb) return '';
  if (gb >= 1000 && gb % 1024 === 0) return `${gb / 1024} TB`;
  if (gb >= 1000 && gb % 1000 === 0) return `${gb / 1000} TB`;
  return `${gb} GB`;
}

const COOLERS = { LIQUIDO: 'Líquida', AIRE: 'Aire' };
const DISCO_TECNOLOGIAS = { NVME: 'NVMe', SSD: 'SSD', HDD: 'HDD' };
const TAMANIOS = { MINI: 'mini', MID: 'mediano', FULL: 'grande' };

function watts(valor) {
  return valor ? `${valor} W` : '';
}

function certificacion(valor) {
  if (!valor || valor === 'NINGUNA') return '';
  return `80 Plus ${valor.charAt(0)}${valor.slice(1).toLowerCase()}`;
}

function generacion({ marcaChip, generacion: numero }) {
  if (!numero) return '';
  return marcaChip === 'INTEL' ? `gen ${numero}` : `serie ${numero}000`;
}

function modulos(cantidad) {
  if (!cantidad) return '';
  return cantidad === 1 ? '1 módulo' : `${cantidad} módulos`;
}

function cooler({ tipoCooler, radiadorMm }) {
  if (!COOLERS[tipoCooler]) return '';
  const radiador = tipoCooler === 'LIQUIDO' && radiadorMm ? ` ${radiadorMm} mm` : '';
  return `${COOLERS[tipoCooler]}${radiador}`;
}

function disco(specs) {
  return [DISCO_TECNOLOGIAS[specs.tipoAlmacenamiento], capacidad(specs.capacidadGb)];
}

const SPECS = {
  cpu: s => [s.socket, generacion(s)],
  cooler: s => [cooler(s)],
  mother: s => [s.socket, s.ddr, s.formFactor, s.wifi && 'WiFi'],
  ram: s => [
    s.ddr,
    capacidad(s.capacidadGb),
    modulos(s.modulos),
    s.velocidadMhz && `${s.velocidadMhz} MHz`,
    s.latenciaCl && `CL${s.latenciaCl}`,
  ],
  gpu: s => [s.marcaChip, capacidad(s.capacidadGb), s.tipoMemoria],
  almacenamiento: disco,
  sistema: disco,
  datos: disco,
  fuente: s => [watts(s.watts), certificacion(s.certificacion)],
  gabinete: s => [s.formFactor, TAMANIOS[s.tamanioGabinete]],
  minipc: (s, pick) => [pick.marca, capacidad(s.capacidadGb)],
};

export function specsDe(pick) {
  if (!pick.specs) return [];
  return (SPECS[pick.slot]?.(pick.specs, pick) ?? []).filter(v => v && v !== 'DESCONOCIDO' && v !== 'DESCONOCIDA');
}

export function compatibilidad(picks) {
  const specs = Object.fromEntries(picks.map(p => [p.slot, p.specs ?? {}]));
  const { mother = {}, cpu = {}, ram = {}, fuente = {} } = specs;
  return [
    mother.socket && mother.socket === cpu.socket && { titulo: 'Mother y procesador', valor: mother.socket },
    mother.ddr && mother.ddr === ram.ddr && { titulo: 'Mother y memoria', valor: mother.ddr },
    fuente.watts && { titulo: 'Fuente', valor: watts(fuente.watts) },
  ].filter(Boolean);
}

export function barraPresupuesto(total, presupuesto) {
  if ((presupuesto ?? 0) <= 0) return null;
  const excedida = total > presupuesto;
  const dentro = excedida ? (presupuesto / total) * 100 : (total / presupuesto) * 100;
  return { dentro, excedida };
}

function datoDelCambio(nuevo, actual) {
  const specs = nuevo.specs ?? {};
  const previas = actual?.specs ?? {};
  if (CON_CAPACIDAD.has(nuevo.slot) && specs.capacidadGb && specs.capacidadGb !== previas.capacidadGb) {
    return capacidad(specs.capacidadGb);
  }
  if (nuevo.slot === 'fuente' && specs.watts && specs.watts !== previas.watts) return watts(specs.watts);
  if ((nuevo.slot === 'cpu' || nuevo.slot === 'gpu') && specs.modelo) return nombreModelo(specs.modelo);
  return '';
}

export function propuesta(data) {
  const cambio = data.cambioMasBarato;
  if (!cambio) return null;
  const { pick, total } = cambio;
  const dato = datoDelCambio(pick, data.picks.find(p => p.slot === pick.slot));
  return {
    nombre: dato || pick.nombre,
    total,
    accion: `Usar ${dato || SLOTS[pick.slot]?.otra || 'otra parte'}`,
  };
}

function referenciasCon(referencias, nuevo, previo) {
  const referencia = referencias?.[nuevo.slot];
  if (!referencia || !nuevo.specs) return referencias;
  const { modelo = '', gama, rendimiento, rendimientoGaming } = nuevo.specs;
  const gamaPrevia = referencia.pick?.gama ?? previo?.specs?.gama;
  return {
    ...referencias,
    [nuevo.slot]: {
      ...referencia,
      pick: { modelo, gama, puntaje: (referencia.escala === 'gaming' ? rendimientoGaming : rendimiento) ?? 0 },
      mejorDeGama: gama === gamaPrevia ? referencia.mejorDeGama : null,
    },
  };
}

export function aplicarCambio(data) {
  const { pick, total } = data.cambioMasBarato;
  const previo = data.picks.find(p => p.slot === pick.slot);
  return {
    ...data,
    picks: data.picks.map(p => (p.slot === pick.slot ? pick : p)),
    totalEstimado: total,
    excedente: data.presupuesto > 0 ? Math.max(0, total - data.presupuesto) : 0,
    cambioMasBarato: null,
    referencias: referenciasCon(data.referencias, pick, previo),
  };
}

const SIN_DISCO = { tipoAlmacenamiento: '', capacidadMinimaGb: 0 };
const DISCO_PEDIDO = {
  accion: 'Sacar los filtros',
  pedido: e => e.tipoAlmacenamiento || e.capacidadMinimaGb,
  limpio: SIN_DISCO,
};
const QUITABLES = {
  gabinete: { accion: 'Sacar el tamaño', pedido: e => e.tamanioGabinete, limpio: { tamanioGabinete: '' } },
  fuente: { accion: 'Sacar los watts', pedido: e => e.wattsMinimos, limpio: { wattsMinimos: 0 } },
  cooler: { accion: 'Sacar el tipo', pedido: e => e.tipoCooler, limpio: { tipoCooler: '' } },
  cpu: { accion: 'Sacar la marca', pedido: e => e.marcaCpu, limpio: { marcaCpu: '' } },
  gpu: { accion: 'Sacar la marca', pedido: e => e.uso === '' && e.marcaGpu, limpio: { marcaGpu: '' } },
  ram: {
    accion: 'Sacar los filtros',
    pedido: e => e.ddr || e.ramMinimaGb || e.ramDual,
    limpio: { ddr: '', ramMinimaGb: 0, ramDual: false },
  },
  mother: {
    accion: 'Sacar los filtros',
    pedido: e => e.wifi || e.ddr || e.marcaCpu,
    limpio: { wifi: false, ddr: '', marcaCpu: '' },
  },
  almacenamiento: DISCO_PEDIDO,
  sistema: DISCO_PEDIDO,
  datos: DISCO_PEDIDO,
};
const CON_POTENCIA = new Set(['cpu', 'gpu', 'mother', 'minipc']);

export function quitar(slot, eleccion) {
  const visible = eleccion.uso !== 'minipc' || DISCOS.has(slot);
  const quitable = visible ? QUITABLES[slot] : undefined;
  if (quitable?.pedido(eleccion)) {
    return { accion: quitable.accion, eleccion: { ...eleccion, ...quitable.limpio } };
  }
  if (eleccion.gama && CON_POTENCIA.has(slot)) {
    return { accion: 'Sacar la potencia', eleccion: { ...eleccion, gama: '' } };
  }
  return null;
}
