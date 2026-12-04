import { slugify } from './cat';

export function subChipsDe(cat) {
  return (cat?.subCategorias ?? []).map(({ valor, etiqueta }) => ({ value: valor, label: etiqueta }));
}

export function chipPorSlug(chips, slug) {
  return (chips || []).find(chip => slugify(chip.value ?? chip) === slug);
}
