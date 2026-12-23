import { useId } from 'react';
import { Etiqueta } from '../armador/GrupoEtiquetas';

export default function Sumar({ armador }) {
  const { sugeridos, enCurso, aviso, sumar } = armador;
  const id = useId();
  if (sugeridos.length === 0) return null;

  return (
    <section aria-labelledby={id} className="flex flex-col gap-[12px] border-t border-border pt-[16px]">
      <h2 id={id} className="text-[1.1rem] font-bold text-t1">Sumar</h2>
      <div className="flex flex-wrap gap-[8px]">
        {sugeridos.map(({ tipo, nombre, cantidad }) => {
          const ocupada = enCurso?.accion === 'sumar' && enCurso.tipo === tipo;
          return (
            <Etiqueta
              key={tipo}
              texto={ocupada ? 'Buscando...' : nombre}
              nombre={ocupada ? undefined : `Sumar ${nombre}`}
              cantidad={ocupada ? null : cantidad}
              ocupada={ocupada || undefined}
              onTocar={ocupada ? undefined : () => sumar(tipo)}
            />
          );
        })}
      </div>
      {aviso?.accion === 'sumar' && <output className="block pc-funde text-[.85rem] text-warning">Sin stock</output>}
    </section>
  );
}
