import { fmt } from '../../api';
import AvisoDeError from '../armador/AvisoDeError';
import BarraPresupuesto from './BarraPresupuesto';
import BotonGuardar, { errorDeGuardado } from './BotonGuardar';
import { enDolares, resto } from './totales';

export default function BarraResultado({ armador, puedeGuardar }) {
  const { data, cotizacionUsd, error } = armador;
  const saldo = resto(data);
  const excedida = data.excedente > 0;

  return (
    <div className="shrink-0 border-t border-border bg-s1 pb-[env(safe-area-inset-bottom)]">
      <BarraPresupuesto total={data.totalEstimado} presupuesto={data.presupuesto} className="h-[4px]" />
      <div className="flex flex-col gap-[8px] px-[16px] py-[12px]">
        <AvisoDeError mensaje={error} />
        <AvisoDeError mensaje={errorDeGuardado(armador)} />
        <div className="flex items-center justify-between gap-[12px]">
          <div className="min-w-0">
            <p className="text-[1.4rem] font-extrabold tabular-nums text-t1" aria-live="polite">
              ${fmt(data.totalEstimado)}
            </p>
            <p className={excedida ? 'text-[.85rem] text-danger' : 'text-[.85rem] text-t3'}>
              {saldo || enDolares(data.totalEstimado, cotizacionUsd)}
            </p>
          </div>
          {puedeGuardar && <BotonGuardar armador={armador} texto="Guardar PC" className="min-h-[52px] min-w-[150px]" />}
        </div>
      </div>
    </div>
  );
}
