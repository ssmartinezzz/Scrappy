import { useState } from 'react';
import { Segmentado } from './Controles';
import { esTalleAdulto, separarTalles } from '../../lib/filtros/talles';
import { numero } from '../../lib/filtros/texto';

const TIPOS = [{ valor: 'calzado', etiqueta: 'Calzado' }, { valor: 'ropa', etiqueta: 'Ropa' }];

function Grilla({ talles, elegidos, onAlternar }) {
  return (
    <div className="fil-talles">
      {talles.map(talle => (
        <button key={talle} type="button" className="fil-talle" aria-pressed={elegidos.includes(talle)}
          onClick={() => onAlternar(talle)}>{talle}</button>
      ))}
    </div>
  );
}

export default function FiltroTalle({ talles, elegidos, onAlternar }) {
  const grupos = separarTalles(talles);
  const tipos = TIPOS.filter(t => grupos[t.valor].length > 0);
  const [tipo, setTipo] = useState(null);
  const [completo, setCompleto] = useState(false);
  const [otros, setOtros] = useState(false);
  const activo = tipo ?? tipos[0]?.valor;
  const lista = activo ? grupos[activo] : [];
  const comunes = activo === 'calzado' ? lista.filter(t => esTalleAdulto(t) || elegidos.includes(t)) : lista;
  const mostrados = completo || comunes.length === 0 ? lista : comunes;
  const otrosVisibles = otros ? grupos.otros : grupos.otros.filter(t => elegidos.includes(t));

  return (
    <>
      {tipos.length > 1 && <Segmentado etiqueta="Tipo de talle" opciones={tipos} valor={activo} onElegir={setTipo} />}
      <Grilla talles={mostrados} elegidos={elegidos} onAlternar={onAlternar} />
      {mostrados.length < lista.length && (
        <button type="button" className="fil-chip fil-ver-mas" onClick={() => setCompleto(true)}>
          Ver los {numero(lista.length)} talles
        </button>
      )}
      {otrosVisibles.length > 0 && <Grilla talles={otrosVisibles} elegidos={elegidos} onAlternar={onAlternar} />}
      {otrosVisibles.length < grupos.otros.length && (
        <button type="button" className="fil-chip fil-ver-mas" onClick={() => setOtros(true)}>
          Ver otros talles ({numero(grupos.otros.length)})
        </button>
      )}
    </>
  );
}
