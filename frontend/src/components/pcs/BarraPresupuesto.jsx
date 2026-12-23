import { cn } from '@/lib/utils';
import { barraPresupuesto } from '../../lib/pcArmada';

export default function BarraPresupuesto({ total, presupuesto, className, animada }) {
  const barra = barraPresupuesto(total, presupuesto);
  if (!barra) return null;
  return (
    <div
      aria-hidden="true"
      data-testid="barra-presupuesto"
      className={cn('flex w-full overflow-hidden', barra.excedida ? 'bg-danger' : 'bg-s3', className)}
    >
      <div
        className={cn('h-full bg-success', animada && 'sup-barra w-full origin-left')}
        style={animada ? { transform: `scaleX(${barra.dentro / 100})` } : { width: `${barra.dentro}%` }}
      />
    </div>
  );
}
