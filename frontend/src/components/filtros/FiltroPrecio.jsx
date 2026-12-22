import { useEffect, useState } from 'react';
import { PASOS, franjaElegida, leerPrecio, posicionDe, precioEn } from '../../lib/filtros/precio';
import { numero, pesos } from '../../lib/filtros/texto';

const formatear = precio => (precio === undefined ? '' : `$ ${numero(precio)}`);

function CampoPrecio({ etiqueta, valor, ejemplo, onConfirmar }) {
  const [texto, setTexto] = useState(formatear(valor));
  useEffect(() => { setTexto(formatear(valor)); }, [valor]);
  return (
    <label className="fil-precio-campo">
      <span>{etiqueta}</span>
      <input inputMode="numeric" value={texto} placeholder={ejemplo}
        onChange={e => setTexto(e.target.value)}
        onBlur={() => onConfirmar(leerPrecio(texto))}
        onKeyDown={e => { if (e.key === 'Enter') onConfirmar(leerPrecio(texto)); }} />
    </label>
  );
}

const desdeElBorde = posicion => `calc(20px + (100% - 40px) * ${posicion / PASOS})`;

function Deslizador({ franjas, desde, hasta, onCambiar }) {
  const [posiciones, setPosiciones] = useState([0, PASOS]);
  useEffect(() => {
    setPosiciones([posicionDe(desde, franjas, 0), posicionDe(hasta, franjas, PASOS)]);
  }, [desde, hasta, franjas]);
  const [inicio, fin] = posiciones;
  const previo = [precioEn(inicio, franjas), precioEn(fin, franjas)];
  const mayor = Math.max(1, ...franjas.map(f => f.n));

  const confirmar = indice => () => {
    const actuales = [posicionDe(desde, franjas, 0), posicionDe(hasta, franjas, PASOS)];
    if (posiciones[indice] !== actuales[indice]) {
      onCambiar(indice === 0 ? { precioMin: previo[0] } : { precioMax: previo[1] });
    }
  };
  const arriba = inicio > PASOS / 2 ? 0 : 1;
  const manija = (indice, etiqueta, mover) => (
    <input type="range" min={0} max={PASOS} value={posiciones[indice]} aria-label={etiqueta}
      style={{ zIndex: indice === arriba ? 2 : 1 }}
      aria-valuetext={previo[indice] === undefined ? 'Sin límite' : pesos(previo[indice])}
      onChange={e => mover(Number(e.target.value))}
      onPointerUp={confirmar(indice)} onKeyUp={confirmar(indice)} onBlur={confirmar(indice)} />
  );

  return (
    <div className="fil-deslizador">
      <div className="fil-histograma" aria-hidden="true">
        {franjas.map(f => (
          <span key={f.desde} className={franjaElegida(f, previo[0], previo[1]) ? 'fil-barra fil-barra-elegida' : 'fil-barra'}
            style={{ height: `${Math.max(6, (f.n / mayor) * 100)}%` }} />
        ))}
      </div>
      <div className="fil-rango">
        <span className="fil-rango-tramo" style={{ left: desdeElBorde(inicio), right: desdeElBorde(PASOS - fin) }} />
        {manija(0, 'Precio mínimo', v => setPosiciones([Math.min(v, fin), fin]))}
        {manija(1, 'Precio máximo', v => setPosiciones([inicio, Math.max(v, inicio)]))}
      </div>
    </div>
  );
}

const SIN_FRANJAS = [];

export default function FiltroPrecio({ franjas = SIN_FRANJAS, desde, hasta, minimo, maximo, onCambiar }) {
  const cambiar = cambio => {
    const actual = { precioMin: desde, precioMax: hasta };
    if (Object.entries(cambio).some(([campo, valor]) => actual[campo] !== valor)) onCambiar(cambio);
  };
  return (
    <>
      {franjas.length > 0 && <Deslizador franjas={franjas} desde={desde} hasta={hasta} onCambiar={cambiar} />}
      <div className="fil-precio-campos">
        <CampoPrecio etiqueta="Desde" valor={desde} ejemplo={formatear(minimo)} onConfirmar={v => cambiar({ precioMin: v })} />
        <CampoPrecio etiqueta="Hasta" valor={hasta} ejemplo={formatear(maximo)} onConfirmar={v => cambiar({ precioMax: v })} />
      </div>
    </>
  );
}
