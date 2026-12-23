import { motion, useReducedMotion } from 'framer-motion';
import { Pill, PackageSearch } from 'lucide-react';
import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import AvisoDeError from '../armador/AvisoDeError';
import { BOTON_NEUTRO } from '../pcs/botones';

export default function StackArmado({ armador, tituloRef }) {
  const { resultado, loading, error, volver } = armador;
  const { picks, sinStock } = resultado;
  const reduceMotion = useReducedMotion();

  return (
    <div className="mx-auto max-w-[920px] px-[20px] py-[24px]">
      <div className="mb-[24px] flex flex-wrap items-center justify-between gap-[12px]">
        <h1 ref={tituloRef} tabIndex={-1} className="text-display-2 text-t1 outline-none">Stack de suplementos</h1>
        <button type="button" onClick={volver} className={BOTON_NEUTRO}>Editar la lista</button>
      </div>

      {error && (
        <div className="mb-[20px]">
          <AvisoDeError mensaje={error} />
        </div>
      )}

      {picks.length > 0 && (
        <div className="mb-[16px] flex items-baseline justify-end gap-[8px]">
          <span className="text-[.8rem] font-semibold text-t3">Total stack</span>
          <span className="text-[1.3rem] font-extrabold tabular-nums text-primary" aria-live="polite">
            ${fmt(picks.reduce((acc, p) => acc + p.precio, 0))}
          </span>
        </div>
      )}

      <div className="mb-[24px] grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-[16px]">
        {picks.map((pick, i) => (
          <motion.a
            key={pick.url}
            href={pick.url}
            target="_blank"
            rel="noopener noreferrer"
            className="block no-underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary"
            initial={reduceMotion ? false : { opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={
              reduceMotion
                ? { duration: 0 }
                : { duration: 0.22, delay: Math.min(i, 8) * 0.03, ease: 'easeOut' }
            }
          >
            <div className="h-full overflow-hidden rounded-card border-[1.5px] border-s2 bg-s1 transition-shadow hover:shadow-[0_10px_30px_rgba(0,0,0,0.12)]">
              <div className="relative h-[160px] overflow-hidden bg-s2">
                {pick.img ? (
                  <img
                    src={pick.img}
                    alt={pick.nombre}
                    loading="lazy"
                    className="h-full w-full object-cover"
                    onError={e => { e.currentTarget.style.display = 'none'; }}
                  />
                ) : (
                  <div className="flex h-full w-full items-center justify-center text-t4">
                    <Pill size={38} aria-hidden="true" />
                  </div>
                )}
                <span className="absolute left-[8px] top-[8px] rounded-full bg-primary px-[9px] py-[3px] text-[.68rem] font-bold uppercase tracking-[.07em] text-on-accent">
                  {pick.tipo}
                </span>
              </div>
              <div className="px-[16px] pb-[18px] pt-[14px]">
                <p className="mb-[4px] line-clamp-2 text-[.88rem] font-bold leading-[1.35] text-t1">
                  {pick.nombre}
                </p>
                <p className="mb-[10px] text-[.76rem] text-t3">
                  {pick.marca && pick.marca !== pick.sitio ? `${pick.marca} · ` : ''}
                  {pick.sitio}
                </p>
                <p className="text-[1.05rem] font-extrabold tabular-nums text-primary">
                  ${fmt(pick.precio)}
                </p>
              </div>
            </div>
          </motion.a>
        ))}

        {sinStock.map(tipo => (
          <div
            key={tipo}
            className="flex min-h-[200px] flex-col items-center justify-center gap-[8px] rounded-card border-[1.5px] border-dashed border-s3 bg-s1 p-[20px] opacity-60"
          >
            <PackageSearch size={26} className="text-t4" aria-hidden="true" />
            <span className="rounded-full bg-s3 px-[9px] py-[3px] text-[.68rem] font-bold uppercase tracking-[.07em] text-t3">
              {tipo}
            </span>
            <span className="text-center text-[.78rem] text-t4">
              Sin stock en tu catálogo
            </span>
          </div>
        ))}
      </div>

      <div className="text-center">
        <button
          onClick={armador.regenerar}
          disabled={loading}
          className={cn(
            'inline-flex min-h-[44px] items-center rounded-btn border-[1.5px] border-primary bg-transparent px-[26px]',
            'text-[.88rem] font-semibold text-primary transition-colors',
            'hover:bg-primary hover:text-on-accent focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary',
            loading ? 'cursor-not-allowed opacity-60 hover:bg-transparent hover:text-primary' : 'cursor-pointer'
          )}
        >
          {loading ? 'Buscando...' : 'Regenerar'}
        </button>
      </div>
    </div>
  );
}
