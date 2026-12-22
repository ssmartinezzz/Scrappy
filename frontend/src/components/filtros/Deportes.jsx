import { useState } from 'react';
import { Opciones } from './Controles';
import { deporteLabel } from '../../lib/deportes';
import { sortByCountDesc } from '../../lib/utils';

const PRIMEROS = 5;

export default function Deportes({ cuentas, elegido, onElegir }) {
  const [todos, setTodos] = useState(false);
  const lista = sortByCountDesc(cuentas).map(([valor]) => ({ valor, etiqueta: deporteLabel(valor) }));
  const visibles = todos ? lista : lista.filter((o, i) => i < PRIMEROS || o.valor === elegido);
  return (
    <>
      <Opciones opciones={visibles} elegidas={[elegido]} onElegir={onElegir} />
      {visibles.length < lista.length && (
        <button type="button" className="fil-chip fil-ver-mas" onClick={() => setTodos(true)}>
          Ver {lista.length - visibles.length} más
        </button>
      )}
    </>
  );
}
