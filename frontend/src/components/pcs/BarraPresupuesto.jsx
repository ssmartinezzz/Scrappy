import { cn } from '@/lib/utils';
import { barraPresupuesto } from '../../lib/pcArmada';

export default function BarraPresupuesto({ total, presupuesto, className }) {
  const barra = barraPresupuesto(total, presupuesto);
  if (!barra) return null;
  return (
    <div
      aria-hidden="true"
      data-testid="barra-presupuesto"
      className={cn('flex w-full overflow-hidden', barra.excedida ? 'bg-danger' : 'bg-s3', className)}
    >
      <div className="h-full bg-success" style={{ width: `${barra.dentro}%` }} />
    </div>
  );
}
