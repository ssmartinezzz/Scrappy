import { useArmadorPc } from '../hooks/useArmadorPc';
import { useCambioDeVista } from '../hooks/useCambioDeVista';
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
  const { desplazamientoRef, tituloRef } = useCambioDeVista(armada, data);
  if (!escritorio && armador.porEntrar.length > 0) armador.sinEntrada();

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
