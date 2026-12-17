const FILAS = ['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h'];

export default function MercadoEsqueleto() {
  return (
    <div className="mer-esqueleto" aria-hidden="true">
      <div className="mer-esq-filas">
        {FILAS.map(f => (
          <div key={f} className="mer-esq-fila"><span /><span /><span /><span /></div>
        ))}
      </div>
      <div className="mer-esq-bloque mer-esq-semanas" />
      <div className="mer-esq-bloque mer-esq-movers" />
    </div>
  );
}
