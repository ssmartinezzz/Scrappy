import { useEffect, useLayoutEffect, useRef } from 'react';
import { cn } from '@/lib/utils';
import { asomar, nombreConCantidad } from '../../lib/suplementos';

function useFondoDeslizante(pestanasRef, activo, pastel) {
  const fondoRef = useRef(null);
  const puestoRef = useRef({});

  useLayoutEffect(() => {
    function colocar() {
      const pestana = pestanasRef.current.get(activo);
      const fondo = fondoRef.current;
      if (!pestana || !fondo) return;
      const lugar = [pestana.offsetLeft, pestana.offsetTop, pestana.offsetWidth, pestana.offsetHeight];
      const firma = `${activo}|${lugar.join()}`;
      if (puestoRef.current.firma === firma) return;
      const [x, y, ancho, alto] = lugar;
      fondo.toggleAttribute('data-anima', !!puestoRef.current.activo && puestoRef.current.activo !== activo);
      Object.assign(fondo.style, {
        transform: `translate(${x}px, ${y}px)`, width: `${ancho}px`, height: `${alto}px`, backgroundColor: pastel,
      });
      puestoRef.current = { activo, firma };
    }
    colocar();
    if (typeof ResizeObserver !== 'function') return undefined;
    const observador = new ResizeObserver(colocar);
    pestanasRef.current.forEach(pestana => observador.observe(pestana));
    return () => observador.disconnect();
  });

  return fondoRef;
}

export function PestanasDeGrupo({ grupos, activo, onIr }) {
  const tiraRef = useRef(null);
  const pestanasRef = useRef(new Map());
  const fondoRef = useFondoDeslizante(pestanasRef, activo, grupos.find(g => g.titulo === activo)?.pastel);

  useEffect(() => {
    const pestana = pestanasRef.current.get(activo);
    if (pestana) asomar(tiraRef.current, pestana);
  }, [activo]);

  return (
    <nav aria-label="Grupos">
      <div ref={tiraRef} className="relative flex gap-[8px] overflow-x-auto px-[16px] py-[16px] [scrollbar-width:none]">
        <span
          ref={fondoRef}
          aria-hidden="true"
          className="sup-pildora-fondo pointer-events-none absolute left-0 top-0 z-[1] rounded-full"
        />
        {grupos.map(({ titulo }) => {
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
              style={elegida ? { color: 'var(--tinta-pastel)' } : undefined}
              className={cn(
                'sup-pildora min-h-[44px] shrink-0 cursor-pointer whitespace-nowrap rounded-full border px-[16px] text-[.95rem]',
                'focus-visible:outline focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-t1',
                elegida ? 'border-transparent font-bold' : 'border-border bg-s1 text-t1'
              )}
            >
              <span className="relative z-[2]">{titulo}</span>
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
        'flex min-h-[52px] w-full scroll-mt-[var(--alto-fijo,0px)] cursor-pointer items-center gap-[14px] rounded-[10px] px-[12px] text-left text-[1rem]',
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
