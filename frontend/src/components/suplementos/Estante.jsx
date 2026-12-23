import { forwardRef, useEffect, useRef } from 'react';
import { cn } from '@/lib/utils';
import { asomar } from '../../lib/suplementos';
import Envase from './Envase';

const MEDIDAS = {
  escritorio: {
    escala: 1.12,
    marco: 'rounded-[16px]',
    tira: 'overflow-x-scroll [scrollbar-width:thin] [scrollbar-color:var(--t4)_transparent]',
    lista: 'px-[12px]',
    lugar: 'w-[194px]',
    piso: 'h-[158px]',
    tabla: 'left-[32px] right-[32px] top-[158px]',
    nombre: 'mt-[20px] text-[.95rem]',
  },
  mobile: {
    escala: 0.76,
    marco: '',
    tira: 'overflow-x-auto [scrollbar-width:none]',
    lista: 'px-[6px]',
    lugar: 'w-[92px]',
    piso: 'h-[106px]',
    tabla: 'left-0 right-0 top-[106px]',
    nombre: 'mt-[18px] text-[.8rem]',
  },
};

const Lugar = forwardRef(function Lugar({ medidas, envase, children, ...props }, ref) {
  return (
    <li ref={ref} className={cn('flex shrink-0 flex-col items-center px-[4px] text-center', medidas.lugar)} {...props}>
      <div className={cn('flex items-end', medidas.piso)}>{envase}</div>
      {children}
    </li>
  );
});

export default function Estante({ elegidos, escritorio, onQuitar }) {
  const medidas = escritorio ? MEDIDAS.escritorio : MEDIDAS.mobile;
  const tiraRef = useRef(null);
  const lugaresRef = useRef(new Map());
  const botonesRef = useRef(new Map());
  const previosRef = useRef(elegidos);

  useEffect(() => {
    const nuevos = elegidos.filter(e => previosRef.current.every(p => p.tipo !== e.tipo));
    previosRef.current = elegidos;
    if (nuevos.length !== 1) return;
    const lugar = lugaresRef.current.get(nuevos[0].tipo);
    asomar(tiraRef.current, lugar.nextElementSibling ?? lugar);
  }, [elegidos]);

  function quitar(indice) {
    const vecino = elegidos[indice + 1] ?? elegidos[indice - 1];
    const destino = vecino ? botonesRef.current.get(vecino.tipo) : tiraRef.current;
    destino.focus({ preventScroll: true });
    if (vecino) asomar(tiraRef.current, destino);
    onQuitar(elegidos[indice].tipo);
  }

  const guardar = (mapa, tipo) => elemento => {
    if (elemento) mapa.current.set(tipo, elemento);
    else mapa.current.delete(tipo);
  };

  return (
    <div className={cn('min-w-0 overflow-hidden bg-s2', medidas.marco)}>
      <div ref={tiraRef} tabIndex={-1} data-testid="estante" className={cn('pt-[20px] outline-none', medidas.tira)}>
        <ul aria-label="Elegidos" className={cn('relative m-0 flex w-max min-w-full list-none pb-[16px]', medidas.lista)}>
          {elegidos.map(({ tipo, nombre, corto, envase, pastel }, indice) => (
            <Lugar
              key={tipo}
              ref={guardar(lugaresRef, tipo)}
              medidas={medidas}
              envase={<Envase tipo={envase} pastel={pastel} escala={medidas.escala} />}
            >
              <span className={cn('font-semibold leading-[1.25] text-t1', medidas.nombre)}>
                {escritorio ? nombre : corto}
              </span>
              {escritorio && (
                <button
                  type="button"
                  ref={guardar(botonesRef, tipo)}
                  onClick={() => quitar(indice)}
                  aria-label={`Quitar ${nombre}`}
                  className="mt-auto min-h-[40px] cursor-pointer px-[16px] text-[.82rem] text-t3 hover:text-t1 focus-visible:outline focus-visible:outline-2 focus-visible:outline-t1"
                >
                  Quitar
                </button>
              )}
            </Lugar>
          ))}
          <Lugar medidas={medidas} aria-hidden="true" envase={<Envase escala={medidas.escala} vacio />}>
            <span className={cn('leading-[1.25] text-t3', medidas.nombre)}>Sumá otro</span>
          </Lugar>
          <li aria-hidden="true" className={cn('pointer-events-none absolute h-[8px] rounded-[2px] bg-t1', medidas.tabla)} />
        </ul>
      </div>
    </div>
  );
}
