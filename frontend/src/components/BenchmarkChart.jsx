import { nombreModelo } from '../lib/pcArmada';

export { nombreModelo };

const SLOTS = [
  ['cpu', 'Procesador'],
  ['gpu', 'Placa de video'],
];

function Fila({ titulo, referencia }) {
  const { pick, mejorDelCatalogo } = referencia;
  const max = Math.max(pick.puntaje, mejorDelCatalogo?.puntaje ?? 0);

  return (
    <div className="flex items-center gap-[12px]">
      <span className="w-[100px] shrink-0 text-[.82rem] font-semibold text-t1">{titulo}</span>
      {pick.puntaje > 0 ? (
        <>
          <div
            role="meter"
            aria-label={`${titulo}: ${nombreModelo(pick.modelo)}`}
            aria-valuenow={pick.puntaje}
            aria-valuemin={0}
            aria-valuemax={max}
            className="h-[12px] min-w-0 flex-1 overflow-hidden rounded-full bg-s3"
          >
            <div className="h-full rounded-full bg-t1" style={{ width: `${(pick.puntaje / max) * 100}%` }} />
          </div>
          <span className="w-[88px] shrink-0 text-[.82rem] tabular-nums text-t2">{`${pick.puntaje} / ${max}`}</span>
        </>
      ) : (
        <span className="text-[.82rem] text-t3">Sin benchmark</span>
      )}
    </div>
  );
}

export default function BenchmarkChart({ referencias }) {
  const presentes = SLOTS.filter(([slot]) => referencias?.[slot]);
  if (presentes.length === 0) return null;

  return (
    <section aria-label="Rendimiento" className="flex flex-col gap-[12px] border-t border-border pt-[16px]">
      <h2 className="text-[1.15rem] font-extrabold text-t1">Rendimiento</h2>
      {presentes.map(([slot, titulo]) => <Fila key={slot} titulo={titulo} referencia={referencias[slot]} />)}
    </section>
  );
}
