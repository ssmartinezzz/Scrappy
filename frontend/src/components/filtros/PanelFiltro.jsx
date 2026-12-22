import { Suspense, useEffect, useRef, useState } from 'react';
import * as Dialog from '@radix-ui/react-dialog';
import { useArrastreCierre } from '../../hooks/useArrastreCierre';
import { useEscritorio } from './useFiltros';

const MARGEN = 16;
const SIN_SCROLL = { current: null };

function ubicar(nodo, ancho) {
  const caja = nodo.getBoundingClientRect();
  const medida = Math.min(ancho, window.innerWidth - MARGEN * 2);
  const izquierda = Math.max(MARGEN, Math.min(caja.left, window.innerWidth - medida - MARGEN));
  return {
    '--fil-x': `${izquierda}px`,
    '--fil-y': `${caja.bottom + 8}px`,
    '--fil-ancho': `${medida}px`,
    '--fil-origen': `${caja.left - izquierda + caja.width / 2}px`,
  };
}

function Asa({ panelRef, onCerrar }) {
  const zonaRef = useRef(null);
  useArrastreCierre({ zonaRef, panelRef, scrollRef: SIN_SCROLL, onClose: onCerrar });
  return <div ref={zonaRef} className="fil-asa" data-testid="asa" aria-hidden="true"><span /></div>;
}

export default function PanelFiltro({ disparador, titulo, variante, ancho, precargar, pastel, children }) {
  const [abierto, setAbierto] = useState(false);
  const [lugar, setLugar] = useState(null);
  const botonRef = useRef(null);
  const panelRef = useRef(null);
  const escritorio = useEscritorio();
  const modo = escritorio ? variante : 'hoja';

  const cambiar = valor => {
    if (valor && modo === 'popover') setLugar(ubicar(botonRef.current, ancho));
    setAbierto(valor);
  };

  useEffect(() => { setAbierto(false); }, [escritorio]);

  const enfocar = evento => {
    if (modo !== 'hoja') return;
    evento.preventDefault();
    panelRef.current?.focus();
  };

  return (
    <Dialog.Root open={abierto} onOpenChange={cambiar}>
      <Dialog.Trigger ref={botonRef} asChild onPointerEnter={precargar} onTouchStart={precargar} onFocus={precargar}>
        {disparador(abierto)}
      </Dialog.Trigger>
      <Dialog.Portal>
        <Dialog.Overlay className="fil-fondo" data-modo={modo} />
        <Dialog.Content
          ref={panelRef}
          className="fil-panel"
          data-modo={modo}
          data-variante={variante}
          style={{ ...(modo === 'popover' ? lugar : null), '--pastel': pastel }}
          aria-describedby={undefined}
          onOpenAutoFocus={enfocar}
        >
          {modo === 'hoja' && <Asa panelRef={panelRef} onCerrar={() => setAbierto(false)} />}
          <Suspense fallback={<Dialog.Title className="sr-only">{titulo}</Dialog.Title>}>
            {children({ modo, cerrar: () => setAbierto(false) })}
          </Suspense>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
