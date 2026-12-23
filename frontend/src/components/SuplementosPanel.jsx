import { useArmadorSuplementos } from '../hooks/useArmadorSuplementos';
import { useCambioDeVista } from '../hooks/useCambioDeVista';
import { useMediaQuery } from '../hooks/useMediaQuery';
import ElegirStack, { FormularioDeStack } from './suplementos/ElegirStack';
import StackArmado from './suplementos/StackArmado';

export default function SuplementosPanel() {
  const armador = useArmadorSuplementos();
  const escritorio = useMediaQuery('(min-width: 900px)');
  const { armado, resultado } = armador;
  const { desplazamientoRef, tituloRef } = useCambioDeVista(armado, resultado);

  return (
    <div className="flex h-full min-h-0 flex-col">
      <div ref={desplazamientoRef} className="min-h-0 flex-1 overflow-y-auto">
        {armado
          ? <StackArmado armador={armador} tituloRef={tituloRef} />
          : (
            <ElegirStack
              armador={armador}
              escritorio={escritorio}
              tituloRef={tituloRef}
              desplazamientoRef={desplazamientoRef}
            />
          )}
      </div>
      {!armado && !escritorio && <FormularioDeStack armador={armador} escritorio={false} />}
    </div>
  );
}
