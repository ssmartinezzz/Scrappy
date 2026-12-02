export function normCat(raw) {
  if (!raw) return 'general';
  return String(raw)
    .toLowerCase()
    .trim()
    .replaceAll('á', 'a').replaceAll('é', 'e').replaceAll('í', 'i')
    .replaceAll('ó', 'o').replaceAll('ú', 'u').replaceAll('ü', 'u')
    .replaceAll('ñ', 'n')
    .trim();
}

export function slugify(raw) {
  return normCat(raw)
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '');
}

export function canonicalFromSlug(slug, cats) {
  if (!slug || !Array.isArray(cats)) return null;
  const matches = cats.filter(cat => slugify(cat.categoria) === slug);
  if (matches.length > 1) {
    console.warn(`canonicalFromSlug: slug "${slug}" matches multiple categories — using first match ("${matches[0].categoria}")`);
  }
  return matches[0] || null;
}
