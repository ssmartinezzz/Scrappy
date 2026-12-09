const LABELS = {
  futbol: 'Fútbol',
  natacion: 'Natación',
  snowboard: 'Snowboard',
  hockey: 'Hockey',
  rugby: 'Rugby',
  tenis: 'Tenis y pádel',
  basquet: 'Básquet',
  voley: 'Vóley',
  ciclismo: 'Ciclismo',
  golf: 'Golf',
  combate: 'Combate',
  running: 'Running',
  handball: 'Handball',
  escalada: 'Escalada',
};

export const deporteLabel = (code) => LABELS[code] || code;
