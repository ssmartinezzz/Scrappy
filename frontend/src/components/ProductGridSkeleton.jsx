const PLACEHOLDER_COUNT = 8;

export default function ProductGridSkeleton({ etiqueta }) {
  return (
    <div className="grid grid-prods grid-skeleton" role={etiqueta ? 'status' : undefined} aria-hidden={etiqueta ? undefined : true}>
      {etiqueta && <span className="sr-only">{etiqueta}</span>}
      {Array.from({ length: PLACEHOLDER_COUNT }, (_, i) => (
        <div className="grid-skeleton-card" key={i} aria-hidden="true">
          <div className="grid-skeleton-img" />
          <div className="grid-skeleton-body">
            <div className="grid-skeleton-line grid-skeleton-line--sub" />
            <div className="grid-skeleton-line grid-skeleton-line--title" />
            <div className="grid-skeleton-line grid-skeleton-line--price" />
            <div className="grid-skeleton-line grid-skeleton-line--regla" />
            <div className="grid-skeleton-line grid-skeleton-line--veredicto" />
            <div className="grid-skeleton-line grid-skeleton-line--promo" />
          </div>
        </div>
      ))}
    </div>
  );
}
