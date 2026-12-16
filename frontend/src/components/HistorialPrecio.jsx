import { useMemo } from 'react';
import { Area, AreaChart, ResponsiveContainer, XAxis, YAxis } from 'recharts';
import { Link } from 'react-router-dom';
import { dinero } from '../lib/precioProducto';
import { useVisibleUnaVez } from '../hooks/useVisibleUnaVez';
import { dominioPrecio, etiquetaDia, serieDiaria, serieEnRango } from '../lib/serieHistorial';

const ALTO = 72;
const ANCHO_INICIAL = 320;

function Sparkline({ hist }) {
  const trazo = useVisibleUnaVez();
  const puntos = hist?.puntos;
  const serie = useMemo(() => {
    if (!puntos?.length) return null;
    const s = serieEnRango(puntos, 'Todo');
    return s.hasta > s.desdeDatos ? { ...s, desde: s.desdeDatos } : null;
  }, [puntos]);
  if (!serie) return <div className="detail-vacio detail-tarde">Sin historial aún</div>;

  const filas = serieDiaria(serie);
  const { domain } = dominioPrecio(serie.stats.min, serie.stats.max);
  const delta = serie.stats.deltaPct;
  let tono = 'var(--t4)';
  if (delta !== 0) tono = delta < 0 ? 'var(--sem-positive)' : 'var(--sem-negative)';
  return (
    <div className="detail-historial-grafico detail-tarde">
      <div className="historial-trazo" ref={trazo.ref}>
        <ResponsiveContainer width="100%" height={ALTO} initialDimension={{ width: ANCHO_INICIAL, height: ALTO }}>
          <AreaChart data={filas} margin={{ top: 4, right: 4, bottom: 0, left: 4 }}>
            <defs><linearGradient id="sg" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="var(--p)" stopOpacity=".3"/>
              <stop offset="100%" stopColor="var(--p)" stopOpacity="0"/>
            </linearGradient></defs>
            <XAxis dataKey="t" type="number" domain={[serie.desde, serie.hasta]} hide/>
            <YAxis domain={domain} hide/>
            <Area type="monotone" dataKey="precio" connectNulls stroke="var(--p)" strokeWidth={2}
                  fill="url(#sg)" dot={false} isAnimationActive={false}/>
          </AreaChart>
        </ResponsiveContainer>
        {trazo.disponible && <span className={`historial-cubre${trazo.visto ? ' trazando' : ''}`} aria-hidden="true" />}
      </div>
      <div className="detail-historial-extremos">
        <span>{dinero(filas[0].vigente)} · {etiquetaDia(serie.desde)}</span>
        <span style={{ color: tono }}>{dinero(filas.at(-1).vigente)} · hoy</span>
      </div>
      {delta !== 0 && (
        <div className="detail-historial-delta" style={{ color: tono }}>
          {delta > 0 ? '+' : ''}{delta}% vs inicio
        </div>
      )}
    </div>
  );
}

export default function HistorialPrecio({ hist, productKey, onClose }) {
  return (
    <section className="detail-seccion">
      <div className="detail-seccion-cabecera">
        <h3 className="detail-h">Historial de precio</h3>
        {productKey && (
          <Link to={`/historial/${productKey}`} onClick={onClose} aria-label="Ver historial completo"
                className="detail-enlace">
            Ver completo
          </Link>
        )}
      </div>
      {hist === undefined
        ? <div className="detail-reserva detail-reserva-historial" aria-hidden="true" />
        : <Sparkline hist={hist} />}
    </section>
  );
}
