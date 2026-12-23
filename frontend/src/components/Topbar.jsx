import { useState, useEffect } from 'react';
import { useMlStatus } from '../hooks/EventStreamProvider';
import { fetchMlResultado, fetchIndices } from '../api';
import { cn } from '@/lib/utils';
import { RUBROS } from '../lib/rubros';
import IndicadorIndices from './IndicadorIndices';
import UserMenu from './UserMenu';
import ThemeToggle from './ThemeToggle';
import { BrandLockup } from './brand/Brand';


function mlBannerText(mlBanner) {
  const textMeta = mlBanner.ml?.textMeta;
  if (!mlBanner.ml?.hasTextModel || !textMeta) return '🧠 ML estadístico';
  const acc = textMeta.accuracy == null ? '?' : (textMeta.accuracy * 100).toFixed(1);
  return `🧠 ML ${acc}% acc · ${mlBanner.st?.mlRefinadas || 0} ref.`;
}

export default function Topbar({
  meta, facets, rubroFiltro,
  onRubroChange, onReScrape,
  canScrape = false,
  mlBanner = null,
  menu = null,
}) {
  const rubrosMap = facets?.rubros      || {};
  const total     = meta?.total         || 0;

  const rubros = RUBROS.filter(r =>
    r.key === '' || (rubrosMap[r.key] || 0) > 0
  );

  const [firstRead, setFirstRead] = useState(null);
  useEffect(() => {
    let alive = true;
    void fetchMlResultado().catch(() => null).then(r => { if (alive) setFirstRead(r); });
    return () => { alive = false; };
  }, []);
  const mlStatus = useMlStatus().resultado ?? firstRead;

  const [indices, setIndices] = useState(undefined);
  useEffect(() => {
    let alive = true;
    fetchIndices()
      .then(d => { if (alive) setIndices(d ?? null); })
      .catch(() => { if (alive) setIndices(null); });
    return () => { alive = false; };
  }, []);

  return (
    <div className="topbar-root flex-shrink-0 bg-s1 border-b border-border">
      <div className="flex items-center gap-1 px-2 py-[.45rem]">
        {menu}
        <BrandLockup className="mr-2 hidden shrink-0 sm:flex" />

        <div className="flex min-w-0 flex-1 gap-[3px] overflow-x-auto [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
          {rubros.map(r => {
            const count = r.key ? rubrosMap[r.key] || 0 : total;
            const active = rubroFiltro === r.key;
            return (
              <button key={r.key} onClick={() => onRubroChange(r.key)}
                className={cn(
                  'flex shrink-0 items-center gap-[4px] whitespace-nowrap rounded-full border-none px-[10px] py-[4px]',
                  'cursor-pointer text-[.72rem] font-bold transition-all duration-150',
                  active ? 'bg-primary text-on-accent' : 'bg-transparent text-t4'
                )}>
                {r.icon} {r.label}
                {count > 0 && (
                  <span className="opacity-70 text-[.62rem]">
                    {count.toLocaleString('es-AR')}
                  </span>
                )}
              </button>
            );
          })}
        </div>

        {mlStatus?.running && (
          <div className="topbar-meta items-center gap-[5px] ml-1 rounded-full px-[10px] py-[3px]
                          bg-[color-mix(in_srgb,var(--p)_18%,transparent)] border border-[color-mix(in_srgb,var(--p)_40%,transparent)]
                          text-[.68rem] text-primary animate-[mlpulse_1.5s_ease-in-out_infinite]">
            <span className="text-[.75rem]">🤖</span>
            {' '}Entrenando ML...
          </div>
        )}
        {mlStatus?.done && !mlStatus?.running && (
          <div className="topbar-meta items-center gap-[5px] ml-1 rounded-full px-[10px] py-[3px]
                          bg-[color-mix(in_srgb,var(--sem-positive)_15%,transparent)] border border-[color-mix(in_srgb,var(--sem-positive)_40%,transparent)]
                          text-[.68rem] text-success cursor-default"
            title='Modelo ML entrenado y activo'>
            🤖 Modelo actualizado
          </div>
        )}
        {meta?.mlModeloActivo && !mlStatus?.running && !mlStatus?.done && (
          <div className="topbar-meta items-center gap-[4px] ml-1 rounded-full px-[10px] py-[3px]
                          bg-[color-mix(in_srgb,var(--sem-positive)_10%,transparent)] border border-[color-mix(in_srgb,var(--sem-positive)_25%,transparent)]
                          text-[.65rem] text-success"
            title={`Categorías refinadas por ML: ${(meta?.mlRefinadas||0).toLocaleString('es-AR')}`}>
            🤖 ML {(meta?.mlRefinadas||0) > 0 ? `·${meta.mlRefinadas} refinadas` : 'activo'}
          </div>
        )}
        <style>{`@keyframes mlpulse{0%,100%{opacity:1}50%{opacity:.55}}`}</style>

        <IndicadorIndices indices={indices} />

        {mlBanner && (
          <div className="ml-banner topbar-meta">
            {mlBannerText(mlBanner)}
          </div>
        )}

        <div className="ml-auto flex shrink-0 items-center gap-[6px] pl-1">
          {canScrape && (
            <button onClick={onReScrape}
              title="Nuevo scraping"
              className="shrink-0 whitespace-nowrap rounded-full border-[1.5px] border-border bg-transparent
                         px-[10px] py-[4px] text-[.7rem] text-t4 cursor-pointer">
              ↺<span className="hidden sm:inline"> Nuevo scraping</span>
            </button>
          )}
          <ThemeToggle />
          <UserMenu />
        </div>
      </div>
    </div>
  );
}
