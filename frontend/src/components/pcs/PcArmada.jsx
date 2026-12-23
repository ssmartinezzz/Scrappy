import { motion, useReducedMotion } from 'framer-motion';
import { Cpu, PackageSearch, Unplug } from 'lucide-react';
import { fmt } from '../../api';
import { cn } from '@/lib/utils';
import BenchmarkChart from '../BenchmarkChart';

const SLOT_LABELS = {
  mother: 'Motherboard',
  cpu: 'CPU',
  cooler: 'Cooler',
  ram: 'RAM',
  gabinete: 'Gabinete',
  fuente: 'Fuente',
  gpu: 'Placa de video',
  almacenamiento: 'Almacenamiento',
  sistema: 'Disco de sistema',
  datos: 'Disco de datos',
  minipc: 'Mini PC',
};

function slotLabel(slot) {
  return SLOT_LABELS[slot] ?? slot;
}

const TIER_CHIPSET_LABEL = { 1: 'X/Z', 2: 'B', 3: 'A/H' };
const TAMANIO_GABINETE_LABEL = { MINI: 'mini tower', MID: 'mid tower', FULL: 'full tower' };

function specsBasicos(specs, partes) {
  if (specs.socket) partes.push(specs.socket);
  if (specs.ddr) partes.push(specs.ddr);
  if (specs.formFactor) partes.push(specs.formFactor);
  if (specs.watts) partes.push(`${specs.watts} W`);
  if (specs.capacidadGb) partes.push(`${specs.capacidadGb} GB`);
  if (specs.tipoMemoria) partes.push(specs.tipoMemoria);
  if (specs.marcaChip) partes.push(specs.marcaChip);
}

function specsDeChip(specs, partes) {
  if (specs.generacion) {
    partes.push(specs.marcaChip === 'INTEL' ? `gen ${specs.generacion}` : `serie ${specs.generacion}000`);
  }
  if (specs.tierChipset) partes.push(TIER_CHIPSET_LABEL[specs.tierChipset]);
  if (specs.modulos) partes.push(`${specs.modulos}x`);
}

function specsFisicos(specs, partes) {
  if (specs.wifi) partes.push('WiFi');
  if (specs.tipoCooler === 'LIQUIDO') partes.push('AIO');
  if (specs.tipoCooler === 'AIRE') partes.push('aire');
  if (specs.radiadorMm) partes.push(`${specs.radiadorMm} mm`);
  if (TAMANIO_GABINETE_LABEL[specs.tamanioGabinete]) {
    partes.push(TAMANIO_GABINETE_LABEL[specs.tamanioGabinete]);
  }
}

function resumenSpecs(specs) {
  if (!specs) return '';
  const partes = [];
  specsBasicos(specs, partes);
  specsDeChip(specs, partes);
  specsFisicos(specs, partes);
  return partes.join(' · ');
}

function SlotVacio({ slot, Icono, estado, mensaje }) {
  return (
    <div className="flex min-h-[200px] flex-col items-center justify-center gap-[8px] rounded-card border-[1.5px] border-dashed border-s3 bg-s1 p-[20px] opacity-60">
      <Icono size={26} className="text-t4" aria-hidden="true" />
      <span className="rounded-full bg-s3 px-[9px] py-[3px] text-[.68rem] font-bold uppercase tracking-[.07em] text-t3">
        {slotLabel(slot)}
      </span>
      <span className="text-center text-[.78rem] text-t4">
        {estado}
      </span>
      {mensaje && (
        <span className="text-center text-[.7rem] text-t4">
          {mensaje}
        </span>
      )}
    </div>
  );
}

export default function PcArmada({ armador, tituloRef, puedeGuardar }) {
  const { data, cotizacionUsd, loading, saving, error, generar, guardar, volver } = armador;
  const reduceMotion = useReducedMotion();
  const picks = data.picks ?? [];
  const sinStock = data.sinStock ?? [];
  const sinCompatible = data.sinCompatible ?? [];
  const mensajes = data.mensajes ?? {};

  return (
    <div className="mx-auto max-w-[920px] px-[20px] py-[24px]">
      <h1 ref={tituloRef} tabIndex={-1} className="mb-[24px] text-display-2 text-t1 outline-none">Tu PC</h1>

      {error && (
        <div
          role="alert"
          className="mb-[20px] rounded-btn border border-warning bg-s1 px-[18px] py-[14px] text-[.88rem] text-warning"
        >
          {error}
        </div>
      )}

      {picks.length > 0 && (
        <div className="mb-[16px] flex flex-wrap items-baseline justify-end gap-[8px]">
          <span className="text-[.8rem] font-semibold text-t3">Total estimado</span>
          <span className="text-[1.3rem] font-extrabold tabular-nums text-primary" aria-live="polite">
            ${fmt(data.totalEstimado)}
          </span>
          {cotizacionUsd && (
            <span className="text-[.85rem] font-semibold tabular-nums text-t3">
              {`US$ ${Math.round(data.totalEstimado / cotizacionUsd).toLocaleString('es-AR')}`}
            </span>
          )}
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
                    <Cpu size={38} aria-hidden="true" />
                  </div>
                )}
                <span className="absolute left-[8px] top-[8px] rounded-full bg-primary px-[9px] py-[3px] text-[.68rem] font-bold uppercase tracking-[.07em] text-on-accent">
                  {slotLabel(pick.slot)}
                </span>
              </div>
              <div className="px-[16px] pb-[18px] pt-[14px]">
                <p className="mb-[4px] line-clamp-2 text-[.88rem] font-bold leading-[1.35] text-t1">
                  {pick.nombre}
                </p>
                <p className="mb-[6px] text-[.76rem] text-t3">
                  {pick.marca && pick.marca !== pick.sitio ? `${pick.marca} · ` : ''}
                  {pick.sitio}
                </p>
                {resumenSpecs(pick.specs) && (
                  <p className="mb-[10px] text-[.72rem] text-t4">
                    {resumenSpecs(pick.specs)}
                  </p>
                )}
                <p className="text-[1.05rem] font-extrabold tabular-nums text-primary">
                  ${fmt(pick.precio)}
                </p>
              </div>
            </div>
          </motion.a>
        ))}

        {sinStock.map(slot => (
          <SlotVacio
            key={`sin-stock-${slot}`}
            slot={slot}
            Icono={PackageSearch}
            estado="Sin stock"
            mensaje={mensajes[slot]}
          />
        ))}

        {sinCompatible.map(slot => (
          <SlotVacio
            key={`sin-compatible-${slot}`}
            slot={slot}
            Icono={Unplug}
            estado="Sin compatible"
            mensaje={mensajes[slot] || 'ninguna opción compatible con la mother elegida'}
          />
        ))}
      </div>

      <BenchmarkChart referencias={data.referencias} />

      <div className="flex flex-wrap items-center justify-center gap-[12px]">
        <button
          type="button"
          onClick={() => generar(true)}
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

        {picks.length > 0 && puedeGuardar && (
          <button
            type="button"
            onClick={guardar}
            disabled={saving}
            className={cn(
              'inline-flex min-h-[44px] items-center rounded-btn px-[26px]',
              'text-[.88rem] font-bold transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary',
              saving
                ? 'cursor-not-allowed bg-s3 text-t3'
                : 'cursor-pointer bg-primary text-on-accent hover:bg-primary2'
            )}
          >
            {saving ? 'Guardando...' : '⭐ Guardar PC'}
          </button>
        )}

        <button
          type="button"
          onClick={volver}
          disabled={loading}
          className={cn(
            'inline-flex min-h-[44px] items-center rounded-btn border border-border bg-s1 px-[26px]',
            'text-[.88rem] font-semibold text-t1 focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary',
            loading ? 'cursor-not-allowed opacity-60' : 'cursor-pointer hover:bg-s2'
          )}
        >
          Armar otra
        </button>
      </div>
    </div>
  );
}
