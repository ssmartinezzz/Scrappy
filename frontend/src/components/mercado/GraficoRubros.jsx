import { useEffect, useMemo, useRef, useState } from 'react';
import { useReordenar } from '../../hooks/useReordenar';
import { rubroLabel } from '../../lib/rubros';
import { UMBRALES, modeloDeGrafico, notaDeRubrosSinHistorial, rubroEnGrafico } from '../../lib/mercado';

function Marca({ clase, marca, lado, nombre, visible }) {
  return (
    <span className={`mer-linea ${clase}`} data-lado={lado} data-visible={visible} style={{ '--x': marca.pos.toFixed(3) }}>
      <span className="mer-marca">{nombre}<br />{marca.texto}</span>
    </span>
  );
}

function Capa({ modelo, inflacion }) {
  return (
    <div className="mer-capa" aria-hidden="true">
      <span className="mer-area" style={{ '--w': modelo.referencia.toFixed(3) }} />
      <span className="mer-linea mer-linea-cero" style={{ '--x': modelo.cero.toFixed(3) }} />
      {inflacion && (
        <Marca clase="mer-linea-ipc" marca={inflacion} lado={modelo.etiquetas.inflacion} nombre="Inflación" visible={Boolean(modelo.inflacion)} />
      )}
      {modelo.dolar && <Marca clase="mer-linea-usd" marca={modelo.dolar} lado={modelo.etiquetas.dolar} nombre="Dólar" visible />}
      <span className="mer-igual" style={{ '--x': modelo.cero.toFixed(3) }}>Igual</span>
    </div>
  );
}

function Fila({ fila, indice, etiqueta, boton, onElegir }) {
  const estilo = { '--i': Math.min(indice, UMBRALES.escalonesMaximos) };
  const contenido = (
    <>
      <span className="mer-nombre">{etiqueta}</span>
      <span className="mer-valor">{fila.cambio}</span>
      <span className="mer-pista" data-tono={fila.tono} aria-hidden="true">
        <span className="mer-barra" style={{ '--a': fila.barra.a.toFixed(3), '--w': fila.barra.w.toFixed(3) }} />
        <span className="mer-punto" style={{ '--v': fila.punto.toFixed(3) }} />
      </span>
      <span className="mer-suben" aria-hidden="true">
        <span className="mer-suben-n">{fila.suben}</span>
        <span className="mer-suben-pista"><span className="mer-suben-barra" style={{ '--w': fila.subenPct.toFixed(1) }} /></span>
      </span>
    </>
  );
  if (!boton) return <div className="mer-fila" data-clave={fila.clave} style={estilo}>{contenido}</div>;
  return (
    <button
      type="button"
      className="mer-fila"
      data-clave={fila.clave}
      style={estilo}
      onClick={() => onElegir(fila.clave)}
      aria-label={`Ver sólo ${rubroLabel(fila.clave)}`}
    >
      {contenido}
    </button>
  );
}

function TablaDeTexto({ modelo, titulo }) {
  return (
    <div className="sr-only">
      <table>
        <caption>{titulo}</caption>
        <thead>
          <tr><th scope="col">Nombre</th><th scope="col">Cambio de precio</th><th scope="col">Productos que subieron</th></tr>
        </thead>
        <tbody>
          {modelo.filas.map(f => (
            <tr key={f.clave}>
              <th scope="row">{rubroLabel(f.clave)}</th>
              <td>{f.cambio}</td>
              <td>{f.suben}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function useInflacionRecordada(inflacion) {
  const [recordada, setRecordada] = useState(inflacion);
  useEffect(() => {
    if (inflacion) setRecordada(inflacion);
  }, [inflacion]);
  return inflacion ?? recordada;
}

function useEntradaUnaVez(entrada) {
  const [conEntrada] = useState(() => entrada.current);
  useEffect(() => {
    entrada.current = false;
  }, [entrada]);
  return conEntrada;
}

export default function GraficoRubros({ filas, inflacion, dolar, dias, rubro, sinHistorial, entrada, onElegir }) {
  const [todas, setTodas] = useState(false);
  const raiz = useRef(null);
  const conEntrada = useEntradaUnaVez(entrada);
  const modelo = useMemo(() => modeloDeGrafico({ filas, inflacion, dolar, dias }), [filas, inflacion, dolar, dias]);
  const inflacionVisible = useInflacionRecordada(modelo.inflacion);
  useReordenar(raiz);
  const total = !rubro;
  const hayMas = !total && modelo.filas.length > UMBRALES.filasIniciales;
  const visibles = hayMas && !todas ? modelo.filas.slice(0, UMBRALES.filasIniciales) : modelo.filas;
  const nota = total ? notaDeRubrosSinHistorial(sinHistorial, dias) : null;
  const titulo = total ? 'Cambio de precio por rubro' : `Cambio de precio por categoría de ${rubroLabel(rubro)}`;

  return (
    <section aria-label={titulo}>
      <div className="mer-grafico" data-entra={conEntrada}>
        <span className="mer-suben-cab" aria-hidden="true">Productos que subieron</span>
        <div className="mer-filas" ref={raiz} style={{ '--z': modelo.cero.toFixed(3) }}>
          <Capa modelo={modelo} inflacion={inflacionVisible} />
          {visibles.map((f, i) => (
            <Fila key={f.clave} fila={f} indice={i} etiqueta={total ? rubroEnGrafico(f.clave) : f.clave} boton={total} onElegir={onElegir} />
          ))}
        </div>
      </div>
      <TablaDeTexto modelo={modelo} titulo={titulo} />
      <div className="mer-grafico-pie">
        {total && <p className="mer-nota mer-nota-movil">Tocá un rubro para ver sólo sus números.</p>}
        {nota && <p className="mer-nota">{nota}</p>}
        {hayMas && (
          <button type="button" className="mer-enlace" aria-expanded={todas} onClick={() => setTodas(v => !v)}>
            {todas ? 'Ver menos categorías' : 'Ver todas las categorías'}
          </button>
        )}
      </div>
    </section>
  );
}
