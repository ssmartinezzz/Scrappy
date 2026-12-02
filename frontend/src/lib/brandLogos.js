import { LOGO_FILES_BY_NAME } from './brandLogos.generated.js';

export const BRAND_LOGO_FILES = {
  "adidas": "adidas.svg",
  "puma": "puma.svg",
  "nike": "nike.svg",
  "under armour": "under-armour.svg",
  "fila": "fila.svg",
  "reebok": "reebok.svg",
  "new balance": "new-balance.svg",
  "salomon": "salomon.svg",
  "topper": "topper.svg",
  "vans": "vans.svg",
  "kappa": "kappa.svg",
  "umbro": "umbro.svg",
  "converse": "converse.svg",
  "mizuno": "mizuno.svg",
  "lacoste": "lacoste.svg",
  "brooks": "brooks.svg",
  "le coq sportif": "le-coq-sportif.svg",
  "cellucor": "cellucor.png",
  "saucony": "saucony.png",
  "dc": "dc.png",
  "columbia": "columbia.png",
  "crocs": "crocs.png",
  "champion": "champion.png",
  "quiksilver": "quiksilver.png",
  "timberland": "timberland.png",
  "star nutrition": "star-nutrition.png",
  "gold nutrition": "gold-nutrition.png",
  "gentech": "gentech.png",
  "optimum nutrition": "optimum-nutrition.svg",
  "crudda": "crudda.png",
  "labs nutrition": "labs-nutrition.png",
  "natuliv": "natuliv.svg",
  "innovanaturals": "innovanaturals.png",
  "muecas": "muecas.png",
  "universal nutrition": "universal-nutrition.svg",
  "entrenuts": "entrenuts.png",
  "asics": "asics.svg",
  "ena": "ena.svg",
  "leguilab": "leguilab.png",
  "nutrex": "nutrex.svg",
  "grosz nutrition": "grosz-nutrition.png",
  "mervick": "mervick.png",
  "penalty": "penalty.svg",
  "freres": "freres.svg",
  "fuark": "fuark.png",
  "mmartinez": "mmartinez.png",
  "monkyforce": "monkyforce.png",
  "harvey": "harvey.png",
  "bulks": "bulks.png",
  "bullbenny": "bullbenny.png",
  "batuk": "batuk.png",
  "tussy": "tussy.png",
  "foreverbstrd": "foreverbstrd.png",
  "forever": "forever.png",
  "fursten": "fursten.png",
  "barnes": "barnes.png",
  "vcp": "vcp.png",
  "eldon": "eldon.png",
  "midway": "midway.png",
  "inpro": "inpro.svg",
  "flowin": "flowin.png",
  "vayzenhome": "vayzenhome.png",
  "mrplacadeco": "mrplacadeco.png",
  "ambiancedeco": "ambiancedeco.png",
};

export const SITIO_LOGO_MARCA = { underarmour: 'under armour', dcshoes: 'dc' };

export const LOGOS_SOBRE_OSCURO = new Set([
  'barnes', 'bulks', 'crudda', 'foreverbstrd', 'labs nutrition', 'mervick', 'mrplacadeco', 'vayzenhome',
  'armytech', 'ayrun', 'entreno', 'equus', 'hadriatica', 'macstation', 'notebookspro', 'oneplaceworld', 'prestigio', 'sommiercenter', 'sporting', 'vaypol',
]);

const clave = marca => (marca || '').trim().toLowerCase().replace(/\s+/g, ' ');

export function brandLogoFile(marca) {
  const k = clave(marca);
  return BRAND_LOGO_FILES[k] ?? LOGO_FILES_BY_NAME[k];
}

export function getBrandLogoUrl(marca) {
  const file = brandLogoFile(marca);
  return file ? `${import.meta.env.BASE_URL}brand-logos/${file}` : null;
}

export function logoSobreOscuro(marca) {
  return LOGOS_SOBRE_OSCURO.has(clave(marca));
}

export function getBrandInitials(marca) {
  if (!marca) return '?';
  const words = marca.trim().split(/\s+/).filter(Boolean);
  return words
    .slice(0, 3)
    .map(w => w[0].toUpperCase())
    .join('');
}

export function getBrandColor(marca) {
  const str = marca || '';
  let hash = 0;
  for (let i = 0; i < str.length; i++) {
    hash = (hash * 31 + str.codePointAt(i)) >>> 0;
  }
  const hue = hash % 360;
  return `hsl(${hue}, 58%, 38%)`;
}
