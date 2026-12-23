import { useId } from 'react';
import { cn } from '@/lib/utils';

export function Etiqueta({ texto, nombre, cantidad, elegida, separada, ocupada, onTocar, pastel }) {
  return (
    <button
      type="button"
      onClick={onTocar}
      aria-pressed={elegida}
      aria-label={nombre}
      aria-busy={ocupada}
      aria-disabled={ocupada}
      style={elegida ? { background: pastel, color: 'var(--tinta-pastel)' } : undefined}
      className={cn(
        'inline-flex min-h-[44px] cursor-pointer items-center rounded-full border px-[16px] text-[.9rem]',
        'min-[900px]:min-h-[40px] [touch-action:manipulation]',
        'focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-t1',
        elegida ? 'border-transparent font-bold' : 'border-border bg-s1 text-t1',
        separada && 'min-[900px]:ml-[16px]'
      )}
    >
      {elegida && <span aria-hidden="true" className="mr-[6px]">✓</span>}
      {texto}
      {cantidad != null && (
        <span className={cn('ml-[8px] text-[.8rem] font-normal tabular-nums', !elegida && 'text-t3')}>{cantidad}</span>
      )}
    </button>
  );
}

function marco(escritorio, destacado) {
  if (!escritorio) return 'flex-col gap-[10px]';
  return cn('items-start py-[11px]', destacado ? 'border-t-2 border-t1' : 'border-t border-border');
}

export default function GrupoEtiquetas({ titulo, pastel, filas, escritorio, destacado, claseTitulo }) {
  const id = useId();
  return (
    <fieldset aria-labelledby={id} className={cn('m-0 flex min-w-0 border-0 p-0', marco(escritorio, destacado))}>
      <p id={id} className={cn('text-[.95rem] font-bold text-t1', escritorio && cn('w-[148px] shrink-0 pt-[9px]', claseTitulo))}>
        {titulo}
      </p>
      <div className="flex min-w-0 flex-1 flex-col gap-[8px]">
        {filas.map(fila => (
          <div key={fila[0].clave} className="flex flex-wrap gap-[8px]">
            {fila.map(({ clave, ...etiqueta }) => (
              <Etiqueta key={clave} pastel={pastel} {...etiqueta} />
            ))}
          </div>
        ))}
      </div>
    </fieldset>
  );
}
