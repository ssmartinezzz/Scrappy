import { useEffect, useRef } from 'react';
import { cn } from '@/lib/utils';
import { asomar, nombreConCantidad } from '../../lib/suplementos';

export function PestanasDeGrupo({ grupos, activo, onIr }) {
  const tiraRef = useRef(null);
  const pestanasRef = useRef(new Map());

  useEffect(() => {
    const pestana = pestanasRef.current.get(activo);
    if (pestana) asomar(tiraRef.current, pestana);
  }, [activo]);

  return (
    <nav aria-label="Grupos">
      <div ref={tiraRef} className="flex gap-[8px] overflow-x-auto px-[16px] py-[16px] [scrollbar-width:none]">
        {grupos.map(({ titulo, pastel }) => {
          const elegida = titulo === activo;
          return (
            <button
              key={titulo}
              type="button"
              ref={elemento => {
                if (elemento) pestanasRef.current.set(titulo, elemento);
                else pestanasRef.current.delete(titulo);
              }}
              onClick={() => onIr(titulo)}
              aria-current={elegida ? 'true' : undefined}
              style={elegida ? { background: pastel, color: 'var(--tinta-pastel)' } : undefined}
              className={cn(
                'min-h-[44px] shrink-0 cursor-pointer whitespace-nowrap rounded-full border px-[16px] text-[.95rem]',
                'focus-visible:outline focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-t1',
                elegida ? 'border-transparent font-bold' : 'border-border bg-s1 text-t1'
              )}
            >
              {titulo}
            </button>
          );
        })}
      </div>
    </nav>
  );
}

function Fila({ entrada, elegida, onTocar }) {
  return (
    <button
      type="button"
      onClick={() => onTocar(entrada.tipo)}
      aria-pressed={elegida}
      aria-label={nombreConCantidad(entrada)}
      style={elegida ? { background: entrada.pastel, color: 'var(--tinta-pastel)' } : undefined}
      className={cn(
        'flex min-h-[52px] w-full cursor-pointer items-center gap-[14px] rounded-[10px] px-[12px] text-left text-[1rem]',
        '[touch-action:manipulation]',
        'focus-visible:outline focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-t1',
        elegida ? 'font-bold' : 'text-t1'
      )}
    >
      <span
        aria-hidden="true"
        className={cn(
          'flex h-[22px] w-[22px] shrink-0 items-center justify-center rounded-[6px] border-[1.5px] text-[.85rem]',
          elegida ? 'border-[var(--tinta-pastel)] bg-[var(--tinta-pastel)] text-[#FFFFFF]' : 'border-t3'
        )}
      >
        {elegida && '✓'}
      </span>
      <span className="min-w-0 flex-1">{entrada.fila}</span>
      {entrada.cantidad != null && (
        <span className={cn('text-[.9rem] font-normal tabular-nums', !elegida && 'text-t3')}>{entrada.cantidad}</span>
      )}
    </button>
  );
}

export default function ListaDeTipos({ grupos, elegidos, onTocar, registrar }) {
  const marcados = new Set(elegidos.map(e => e.tipo));
  return (
    <div className="flex flex-col gap-[16px] px-[8px] pb-[16px]">
      {grupos.map(({ titulo, tipos }) => (
        <section key={titulo} ref={registrar(titulo)} aria-label={titulo} className="flex flex-col gap-[4px]">
          <h2 className="px-[12px] py-[8px] text-[1.1rem] font-bold text-t1">{titulo}</h2>
          {tipos.map(entrada => (
            <Fila key={entrada.tipo} entrada={entrada} elegida={marcados.has(entrada.tipo)} onTocar={onTocar} />
          ))}
        </section>
      ))}
    </div>
  );
}
