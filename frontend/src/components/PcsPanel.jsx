import { useEffect, useRef } from 'react';
import { useArmadorPc } from '../hooks/useArmadorPc';
import { useMediaQuery } from '../hooks/useMediaQuery';
import ElegirPc, { FormularioPresupuesto } from './pcs/ElegirPc';
import PcArmada from './pcs/PcArmada';

export default function PcsPanel({ onSavePc } = {}) {
  const armador = useArmadorPc(onSavePc);
  const escritorio = useMediaQuery('(min-width: 900px)');
  const { armada } = armador;
  const desplazamientoRef = useRef(null);
  const tituloRef = useRef(null);
  const armadaPrevia = useRef(armada);

  useEffect(() => {
    if (armadaPrevia.current === armada) return;
    armadaPrevia.current = armada;
    desplazamientoRef.current.scrollTop = 0;
    tituloRef.current.focus({ preventScroll: true });
  }, [armada]);

  return (
    <div className="flex h-full min-h-0 flex-col">
      <div ref={desplazamientoRef} className="min-h-0 flex-1 overflow-y-auto">
        {armada
          ? <PcArmada armador={armador} tituloRef={tituloRef} puedeGuardar={Boolean(onSavePc)} />
          : <ElegirPc armador={armador} escritorio={escritorio} tituloRef={tituloRef} />}
      </div>
      {!armada && !escritorio && <FormularioPresupuesto armador={armador} escritorio={false} />}
    </div>
  );
}
