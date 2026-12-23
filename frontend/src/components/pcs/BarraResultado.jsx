import BarraInferior from '../armador/BarraInferior';
import AvisoDeError from '../armador/AvisoDeError';
import BotonGuardar, { errorDeGuardado } from './BotonGuardar';
import { enDolares, resto } from './totales';

export default function BarraResultado({ armador, puedeGuardar }) {
  const { data, cotizacionUsd, error } = armador;

  return (
    <BarraInferior
      total={data.totalEstimado}
      presupuesto={data.presupuesto}
      excedida={data.excedente > 0}
      detalle={resto(data) || enDolares(data.totalEstimado, cotizacionUsd)}
      avisos={(
        <>
          <AvisoDeError mensaje={error} />
          <AvisoDeError mensaje={errorDeGuardado(armador)} />
        </>
      )}
    >
      {puedeGuardar && <BotonGuardar armador={armador} texto="Guardar PC" className="min-h-[52px] min-w-[150px]" />}
    </BarraInferior>
  );
}
