import { Check } from 'lucide-react';
import PlacaMarca from '../marcas/PlacaMarca';
import { numero } from '../../lib/filtros/texto';

export default function PlacasTop({ marcas, elegidas, onAlternar }) {
  return (
    <section className="fil-grupo">
      <h4>Las que más productos tienen</h4>
      <div className="fil-placas">
        {marcas.map(({ nombre, n }) => {
          const marcada = elegidas.includes(nombre);
          return (
            <button key={nombre} type="button" className={marcada ? 'fil-placa fil-pastel' : 'fil-placa'}
              aria-pressed={marcada} aria-label={`${nombre}, ${numero(n)} productos`} onClick={() => onAlternar(nombre)}>
              <PlacaMarca nombre={nombre} className="fil-placa-logo" />
              <span className="fil-placa-nombre">{nombre}</span>
              <span className="fil-placa-n">{numero(n)}</span>
              {marcada && <span className="fil-placa-tilde"><Check size={14} strokeWidth={3} aria-hidden="true" /></span>}
            </button>
          );
        })}
      </div>
    </section>
  );
}
