import { useState } from 'react';
import FilaCheck from './FilaCheck';
import { numero } from '../../lib/filtros/texto';

const EN_CHIPS = ['Accesorios', 'Otras'];
const FILAS = 7;
const CHIPS = 4;
const FILAS_SIN_GRUPOS = 21;

function visibles(categorias, tope, elegidas, todas) {
  return todas ? categorias : categorias.filter((c, i) => i < tope || elegidas.includes(c.categoria));
}

function Chips({ categorias, elegidas, onAlternar }) {
  return (
    <div className="fil-chips">
      {categorias.map(c => (
        <button key={c.categoria} type="button" className="fil-chip fil-chip-blanco"
          aria-pressed={elegidas.includes(c.categoria)} onClick={() => onAlternar(c.categoria)}>
          {c.categoria} <span className="fil-fila-n">{numero(c.n)}</span>
        </button>
      ))}
    </div>
  );
}

function Filas({ categorias, elegidas, onAlternar }) {
  return categorias.map(c => (
    <FilaCheck key={c.categoria} nombre={c.categoria} n={c.n} marcada={elegidas.includes(c.categoria)}
      onAlternar={() => onAlternar(c.categoria)} />
  ));
}

export default function GruposCategorias({ grupos, elegidas, onAlternar }) {
  const [todas, setTodas] = useState(false);
  const total = grupos.reduce((suma, g) => suma + g.categorias.length, 0);
  const unico = grupos.length === 1;
  const columnas = grupos.filter(g => !EN_CHIPS.includes(g.grupo));
  const sueltas = grupos.filter(g => EN_CHIPS.includes(g.grupo));
  const tope = unico ? FILAS_SIN_GRUPOS : FILAS;
  const mostradas = columnas.map(g => ({ ...g, visibles: visibles(g.categorias, tope, elegidas, todas) }));
  const chips = sueltas.map(g => ({ ...g, visibles: visibles(g.categorias, CHIPS, elegidas, todas) }));
  const hayMas = [...mostradas, ...chips].some(g => g.visibles.length < g.categorias.length);

  return (
    <>
      <div className={unico ? 'fil-grupos fil-grupos-unico' : 'fil-grupos'}>
        {mostradas.map(g => (
          <section key={g.grupo} className="fil-grupo">
            {!unico && <h4>{g.grupo}</h4>}
            <div className="fil-grupo-filas">
              <Filas categorias={g.visibles} elegidas={elegidas} onAlternar={onAlternar} />
            </div>
          </section>
        ))}
      </div>
      {chips.map(g => (
        <section key={g.grupo} className="fil-grupo">
          <h4>{g.grupo}</h4>
          <Chips categorias={g.visibles} elegidas={elegidas} onAlternar={onAlternar} />
        </section>
      ))}
      {hayMas && (
        <button type="button" className="fil-chip fil-ver-mas" onClick={() => setTodas(true)}>
          Ver las {numero(total)}
        </button>
      )}
    </>
  );
}
