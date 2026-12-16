import { useState } from 'react';
import { mesCorto, mesYAnio, porcentaje, puntosDeLinea } from '../lib/indices';

const ANCHO_MINI = 48;
const SALTO_ETIQUETA = 3;

function alturaRelativa(pct, maximo) {
  if (!(maximo > 0) || !(pct > 0)) return 4;
  return Math.max(4, (pct / maximo) * 100);
}

export function BarrasMini({ variaciones }) {
  const maximo = Math.max(...variaciones.map(v => v.pct));
  const ultima = variaciones.length - 1;
  return (
    <svg className="idx-barras" viewBox={`0 0 ${ANCHO_MINI} 20`} preserveAspectRatio="none" aria-hidden="true" focusable="false">
      {variaciones.map((v, i) => {
        const alto = Math.max(1, (alturaRelativa(v.pct, maximo) / 100) * 20);
        return (
          <rect
            key={v.fecha}
            className={i === ultima ? 'idx-barra idx-barra-ultima' : 'idx-barra'}
            style={{ '--i': i }}
            x={i * 4}
            y={20 - alto}
            width="3"
            height={alto}
            rx="0.6"
          />
        );
      })}
    </svg>
  );
}

export function LineaMini({ ultimos }) {
  const puntos = puntosDeLinea(ultimos);
  if (!puntos.length) return null;
  const escalados = puntos.map(p => ({ x: 2 + p.x * 0.36, y: 3 + p.y * 0.14 }));
  const fin = escalados.at(-1);
  return (
    <svg className="idx-linea-mini" viewBox="0 0 40 20" aria-hidden="true" focusable="false">
      <polyline className="idx-trazo" points={escalados.map(p => `${p.x},${p.y}`).join(' ')} />
      <circle className="idx-fin" cx={fin.x} cy={fin.y} r="2" />
    </svg>
  );
}

function etiquetaDeMes(i, ultimo, fecha) {
  return i % SALTO_ETIQUETA === 0 || i === ultimo ? mesCorto(fecha) : null;
}

function siguienteIndice(tecla, i, total) {
  if (tecla === 'ArrowRight') return Math.min(total - 1, i + 1);
  if (tecla === 'ArrowLeft') return Math.max(0, i - 1);
  if (tecla === 'Home') return 0;
  if (tecla === 'End') return total - 1;
  return null;
}

export function BarrasMensuales({ variaciones }) {
  const [activo, setActivo] = useState(null);
  const [foco, setFoco] = useState(variaciones.length - 1);
  const maximo = Math.max(...variaciones.map(v => v.pct));
  const indiceMaximo = variaciones.findIndex(v => v.pct === maximo);
  const visible = activo ?? indiceMaximo;
  const ultimo = variaciones.length - 1;

  function alTeclear(e, i) {
    const destino = siguienteIndice(e.key, i, variaciones.length);
    if (destino === null) return;
    e.preventDefault();
    e.currentTarget.parentElement.children[destino].focus();
  }

  return (
    <fieldset className="idx-mensual" aria-label="Inflación mensual de los últimos 12 meses">
      {variaciones.map((v, i) => {
        const etiqueta = etiquetaDeMes(i, ultimo, v.fecha);
        const clases = ['idx-col'];
        if (i === ultimo) clases.push('idx-col-ultima');
        if (i === activo) clases.push('idx-col-activa');
        return (
          <button
            key={v.fecha}
            type="button"
            className={clases.join(' ')}
            tabIndex={i === foco ? 0 : -1}
            aria-label={`${mesYAnio(v.fecha)}: ${porcentaje(v.pct)}%`}
            onFocus={() => { setFoco(i); setActivo(i); }}
            onBlur={() => setActivo(null)}
            onMouseEnter={() => setActivo(i)}
            onMouseLeave={() => setActivo(null)}
            onClick={() => setActivo(i)}
            onKeyDown={e => alTeclear(e, i)}
          >
            {i === visible && (
              <span className="idx-valor" style={{ bottom: `calc(${alturaRelativa(v.pct, maximo)}% + 4px)` }} aria-hidden="true">
                {porcentaje(v.pct)}%
              </span>
            )}
            <span className="idx-relleno" style={{ height: `${alturaRelativa(v.pct, maximo)}%`, '--i': i }} aria-hidden="true" />
            {etiqueta && <span className="idx-mes" aria-hidden="true">{etiqueta}</span>}
          </button>
        );
      })}
    </fieldset>
  );
}

const ALTO_LINEA = 60;
const LARGO_LINEA = 340;

export function LineaDolar({ ultimos }) {
  const puntos = puntosDeLinea(ultimos).map(p => ({ x: p.x, y: 3 + p.y * 0.54 }));
  if (!puntos.length) return null;
  const fin = puntos.at(-1);
  return (
    <div className="idx-linea">
      <svg viewBox={`0 0 ${LARGO_LINEA} ${ALTO_LINEA}`} preserveAspectRatio="none" aria-hidden="true" focusable="false">
        <polyline className="idx-trazo idx-trazo-dibuja" pathLength="1" points={puntos.map(p => `${(p.x * LARGO_LINEA) / 100},${p.y}`).join(' ')} />
      </svg>
      <span className="idx-linea-punto" style={{ left: `${fin.x}%`, top: `${(fin.y / ALTO_LINEA) * 100}%` }} aria-hidden="true" />
    </div>
  );
}
