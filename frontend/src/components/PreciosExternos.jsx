import { useState } from 'react';
import { ExternalLink } from 'lucide-react';
import { buscarExterno, EXTERNAL_SEARCH } from '../api';
import { dinero } from '../lib/precioProducto';

const TIENDAS = [
  { nombre: 'MercadoLibre', href: EXTERNAL_SEARCH.mercadolibre },
  { nombre: 'Google Shopping', href: EXTERNAL_SEARCH.google },
  { nombre: 'Amazon', href: EXTERNAL_SEARCH.amazon },
];

function ExternalCue() {
  return <span aria-hidden="true" className="text-[.85em]">↗</span>;
}

function PreciosExternos({ product }) {
  const [data,    setData]    = useState(null);
  const [loading, setLoading] = useState(false);
  const { nombre, precio, url } = product;

  async function cargar() {
    setLoading(true);
    const res = await buscarExterno(nombre, url);
    setData(res);
    setLoading(false);
  }

  const delta = (mlPrecio) => {
    if (!precio || !mlPrecio) return null;
    const d = ((mlPrecio - precio) / precio * 100).toFixed(1);
    let color = 'var(--t3)';
    if (+d < 0) color = 'var(--g)';
    else if (+d > 5) color = 'var(--r)';
    return { d, color };
  };

  const items     = data?.resultados || [];
  const searchUrl = data?.searchUrl  || EXTERNAL_SEARCH.mercadolibre(nombre);
  const queryUsada = data?.queryUsada;

  return (
    <section className="detail-seccion">
      <h3 className="detail-h">Buscarlo en otras tiendas</h3>

      {data === null && !loading && (
        <button type="button" className="tienda-externa tienda-externa-principal" onClick={cargar}>
          Comparar precios en MercadoLibre
        </button>
      )}

      {loading && (
        <div className="py-[.5rem] text-center text-[12px] text-t4">
          Buscando precios...
        </div>
      )}

      {data !== null && (
        <div className="flex flex-col gap-1.5">
          {queryUsada && (
            <div className="mb-0.5 text-[12px] text-t4">
              Búsqueda usada: <em className="text-t3">{queryUsada}</em>
            </div>
          )}

          {items.length === 0 && (
            <div className="flex flex-col gap-1.5 rounded-lg border border-border bg-s2 p-2.5 text-[12px] text-t3">
              <span>Sin resultados automáticos. Buscá directamente:</span>
              <a href={searchUrl} target="_blank" rel="noopener noreferrer"
                 aria-label="Ver resultados en MercadoLibre (se abre en una pestaña nueva)"
                 className="flex items-center gap-1 font-bold text-primary2 no-underline">
                Ver resultados en MercadoLibre <ExternalCue />
              </a>
            </div>
          )}

          {items.length > 0 && (
            <>
              <div className="flex items-center justify-between rounded-lg border border-border bg-s2 px-[.75rem] py-[.5rem] text-[12px]">
                <span className="text-t4">Precio en este sitio</span>
                <strong className="text-t1">{dinero(precio)}</strong>
              </div>

              {items.map(item => {
                const d = delta(item.precio);
                return (
                  <a key={item.url} href={item.url} target="_blank" rel="noopener noreferrer"
                     aria-label={`Ver "${item.titulo}" en MercadoLibre (se abre en una pestaña nueva)`}
                     className="flex items-center gap-2.5 rounded-lg border border-border bg-s2 px-[.75rem] py-[.5rem] no-underline">
                    {item.thumbnail && (
                      <img src={item.thumbnail.replace('http://','https://')}
                           alt="" width="36" height="36"
                           className="flex-shrink-0 rounded object-cover"
                           onError={e=>e.target.style.display='none'} />
                    )}
                    <div className="min-w-0 flex-1">
                      <div className="overflow-hidden whitespace-nowrap text-ellipsis text-[12px] text-t2">
                        {item.titulo}
                      </div>
                      <div className="mt-0.5 text-[12px] text-t4">
                        {item.condicion === 'new' ? 'Nuevo' : 'Usado'} · MercadoLibre
                      </div>
                    </div>
                    <div className="flex-shrink-0 text-right">
                      <div className="text-[14px] font-bold text-t1">
                        {dinero(item.precio)}
                      </div>
                      {d && (
                        <div style={{ color: d.color }} className="text-[12px]">
                          {+d.d > 0 ? '+' : ''}{d.d}%
                        </div>
                      )}
                    </div>
                  </a>
                );
              })}

              <a href={searchUrl} target="_blank" rel="noopener noreferrer"
                 aria-label="Ver todos los resultados en MercadoLibre (se abre en una pestaña nueva)"
                 className="flex items-center justify-end gap-1 text-right text-[12px] text-primary2 no-underline">
                Ver todos los resultados en MercadoLibre <ExternalCue />
              </a>
            </>
          )}
        </div>
      )}

      <div className="tiendas-externas">
        {TIENDAS.map(t => (
          <a key={t.nombre} href={t.href(nombre)} target="_blank" rel="noopener noreferrer"
             aria-label={`Buscar en ${t.nombre} (se abre en una pestaña nueva)`} className="tienda-externa">
            {t.nombre} <ExternalLink size={16} aria-hidden="true" />
          </a>
        ))}
      </div>
    </section>
  );
}

export default PreciosExternos;
