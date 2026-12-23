import { useEffect, useRef } from 'react';
import { useArmadorPc } from '../hooks/useArmadorPc';
import { useMediaQuery } from '../hooks/useMediaQuery';
import ElegirPc, { FormularioPresupuesto } from './pcs/ElegirPc';
import BarraResultado from './pcs/BarraResultado';
import PcArmada from './pcs/PcArmada';

export default function PcsPanel({ onSavePc } = {}) {
  const armador = useArmadorPc(onSavePc);
  const escritorio = useMediaQuery('(min-width: 900px)');
  const { armada, data } = armador;
  const puedeGuardar = Boolean(onSavePc);
  const conBarra = armada && !escritorio && data.picks?.length > 0;
  const desplazamientoRef = useRef(null);
  const tituloRef = useRef(null);
  const armadaPrevia = useRef(armada);
  if (!escritorio && armador.porEntrar.length > 0) armador.sinEntrada();

  useEffect(() => {
    if (armadaPrevia.current === armada) return;
    armadaPrevia.current = armada;
    desplazamientoRef.current.scrollTop = 0;
    tituloRef.current.focus({ preventScroll: true });
  }, [armada]);

  useEffect(() => {
    if (armada && document.activeElement === document.body) tituloRef.current.focus({ preventScroll: true });
  }, [armada, data]);

  return (
    <div className="flex h-full min-h-0 flex-col">
      <div ref={desplazamientoRef} className="min-h-0 flex-1 overflow-y-auto">
        {armada
          ? <PcArmada armador={armador} escritorio={escritorio} tituloRef={tituloRef} puedeGuardar={puedeGuardar} />
          : <ElegirPc armador={armador} escritorio={escritorio} tituloRef={tituloRef} />}
      </div>
      {!armada && !escritorio && <FormularioPresupuesto armador={armador} escritorio={false} />}
      {conBarra && <BarraResultado armador={armador} puedeGuardar={puedeGuardar} />}
    </div>
  );
}
