export const USOS = [
  { value: '', label: 'Jugar' },
  { value: 'homelab', label: 'Servidor en casa' },
  { value: 'minipc', label: 'Mini PC' },
];
export const POTENCIAS = [
  { value: 'economica', label: 'Económica' },
  { value: 'media', label: 'Media' },
  { value: 'alta', label: 'Alta' },
];
export const SOBRANTES = [
  { value: '', label: 'Ahorrarla' },
  { value: 'gastar', label: 'Mejorar la mother' },
];
export const PROCESADORES = [
  { value: 'amd', label: 'AMD' },
  { value: 'intel', label: 'Intel' },
];
export const PLACAS = [
  { value: '', label: 'Sumar placa' },
  { value: 'nvidia', label: 'NVIDIA' },
  { value: 'amd', label: 'AMD Radeon', corta: 'Radeon' },
];
export const DDRS = [
  { value: 'ddr4', label: 'DDR4' },
  { value: 'ddr5', label: 'DDR5' },
];
export const RAM_MINIMAS = [
  { value: 8, label: '8 GB' },
  { value: 16, label: '16 GB' },
  { value: 32, label: '32 GB' },
  { value: 64, label: '64 GB' },
];
export const DISCOS = [
  { value: 'nvme', label: 'NVMe' },
  { value: 'sata', label: 'SATA' },
  { value: 'hdd', label: 'HDD' },
];
export const CAPACIDADES = [
  { value: 240, label: '240 GB' },
  { value: 500, label: '500 GB' },
  { value: 1024, label: '1 TB' },
  { value: 2048, label: '2 TB' },
];
export const REFRIGERACIONES = [
  { value: 'liquido', label: 'Líquida', pedido: 'Refrigeración líquida' },
  { value: 'aire', label: 'Aire', pedido: 'Refrigeración por aire' },
];
export const FUENTES = [550, 650, 750, 850, 1000].map(value => ({ value, label: `${value} W` }));
export const GABINETES = [
  { value: 'mini', label: 'Mini', pedido: 'Gabinete mini' },
  { value: 'mid', label: 'Mediano', pedido: 'Gabinete mediano' },
  { value: 'full', label: 'Grande', pedido: 'Gabinete grande' },
];

export const ELECCION_INICIAL = Object.freeze({
  presupuesto: '',
  uso: '',
  gama: '',
  modo: '',
  marcaCpu: '',
  conGpu: false,
  marcaGpu: '',
  ddr: '',
  ramMinimaGb: 0,
  ramDual: false,
  tipoAlmacenamiento: '',
  capacidadMinimaGb: 0,
  wifi: false,
  tipoCooler: '',
  wattsMinimos: 0,
  tamanioGabinete: '',
});

function usoDesdePreferencia(pref) {
  if (pref.uso !== 'homelab') return '';
  return pref.tamanioGabinete === 'mini' ? 'minipc' : 'homelab';
}

export function desdePreferencia(pref) {
  const uso = usoDesdePreferencia(pref);
  const conGpu = Boolean(pref.conGpu);
  return {
    presupuesto: pref.presupuesto != null ? String(pref.presupuesto) : '',
    uso,
    gama: pref.gama ?? '',
    modo: pref.gastarTodo ? 'gastar' : '',
    marcaCpu: pref.marcaCpu ?? '',
    conGpu,
    marcaGpu: conGpu ? pref.marcaGpu ?? '' : '',
    ddr: pref.ddr ?? '',
    ramMinimaGb: pref.ramMinimaGb ?? 0,
    ramDual: Boolean(pref.ramDual),
    tipoAlmacenamiento: pref.tipoAlmacenamiento ?? '',
    capacidadMinimaGb: pref.capacidadMinimaGb ?? 0,
    wifi: Boolean(pref.wifi),
    tipoCooler: pref.tipoCooler ?? '',
    wattsMinimos: pref.wattsMinimos ?? 0,
    tamanioGabinete: uso === 'minipc' ? '' : pref.tamanioGabinete ?? '',
  };
}

function cableado({ uso, tamanioGabinete, conGpu, marcaGpu }) {
  const esMiniPc = uso === 'minipc';
  const admitePlaca = uso === '';
  return {
    uso: esMiniPc ? 'homelab' : uso,
    tamanioGabinete: esMiniPc ? 'mini' : tamanioGabinete,
    conGpu: admitePlaca && conGpu,
    marcaGpu: admitePlaca ? marcaGpu : '',
  };
}

export function aPreferencia(eleccion) {
  const wire = cableado(eleccion);
  return {
    gama: eleccion.gama,
    presupuesto: eleccion.presupuesto ? Number(eleccion.presupuesto) : null,
    conGpu: wire.conGpu,
    ddr: eleccion.ddr || null,
    marcaCpu: eleccion.marcaCpu || null,
    marcaGpu: wire.marcaGpu || null,
    tipoAlmacenamiento: eleccion.tipoAlmacenamiento || null,
    ramDual: eleccion.ramDual,
    wifi: eleccion.wifi,
    tamanioGabinete: wire.tamanioGabinete || null,
    tipoCooler: eleccion.tipoCooler || null,
    capacidadMinimaGb: eleccion.capacidadMinimaGb || null,
    wattsMinimos: eleccion.wattsMinimos || null,
    ...(wire.uso === 'homelab' ? { uso: wire.uso } : {}),
    ...(eleccion.ramMinimaGb ? { ramMinimaGb: eleccion.ramMinimaGb } : {}),
    ...(eleccion.modo === 'gastar' ? { gastarTodo: true } : {}),
  };
}

export function aPeticion(eleccion) {
  return {
    ...eleccion,
    ...cableado(eleccion),
    presupuesto: eleccion.presupuesto ? Number(eleccion.presupuesto) : 0,
  };
}

export function fijar(campo, valor) {
  return eleccion => ({ ...eleccion, [campo]: valor });
}

export function alternar(campo, valor) {
  return eleccion => ({ ...eleccion, [campo]: eleccion[campo] === valor ? ELECCION_INICIAL[campo] : valor });
}

export function elegirUso(uso) {
  return eleccion => {
    const sinMini = uso === 'homelab' && eleccion.tamanioGabinete === 'mini';
    return { ...eleccion, uso, tamanioGabinete: sinMini ? '' : eleccion.tamanioGabinete };
  };
}

export function elegirPlaca(marcaGpu) {
  return eleccion => {
    const activa = eleccion.conGpu && eleccion.marcaGpu === marcaGpu;
    return { ...eleccion, conGpu: !activa, marcaGpu: activa ? '' : marcaGpu };
  };
}

function opcion(opciones, valor) {
  return opciones.find(o => o.value === valor);
}

function minimo(opciones, valor, unidad) {
  if (!valor) return '';
  const etiqueta = opcion(opciones, valor)?.label ?? `${valor} ${unidad}`;
  return `${etiqueta} o más`;
}

function unir(partes) {
  return partes.filter(Boolean).join(', ');
}

function textoPlaca({ uso, conGpu, marcaGpu }) {
  if (uso !== '' || !conGpu) return '';
  return marcaGpu ? opcion(PLACAS, marcaGpu)?.label : 'Placa de video';
}

export function resumenPedido(eleccion) {
  const pedidos = [
    ['cpu', opcion(PROCESADORES, eleccion.marcaCpu)?.label],
    ['gpu', textoPlaca(eleccion)],
    ['ram', unir([
      opcion(DDRS, eleccion.ddr)?.label,
      minimo(RAM_MINIMAS, eleccion.ramMinimaGb, 'GB'),
      eleccion.ramDual && 'dos módulos',
    ])],
    ['disco', unir([
      opcion(DISCOS, eleccion.tipoAlmacenamiento)?.label,
      minimo(CAPACIDADES, eleccion.capacidadMinimaGb, 'GB'),
    ])],
    ['mother', eleccion.wifi && 'WiFi'],
    ['cooler', opcion(REFRIGERACIONES, eleccion.tipoCooler)?.pedido],
    ['fuente', minimo(FUENTES, eleccion.wattsMinimos, 'W')],
    ['gabinete', opcion(GABINETES, eleccion.tamanioGabinete)?.pedido],
  ];
  const esMiniPc = eleccion.uso === 'minipc';
  return pedidos
    .filter(([parte, texto]) => texto && (!esMiniPc || parte === 'disco'))
    .map(([parte, texto]) => ({ parte, texto }));
}

export function partesPedidas(eleccion) {
  return resumenPedido(eleccion).map(pedido => pedido.parte);
}
