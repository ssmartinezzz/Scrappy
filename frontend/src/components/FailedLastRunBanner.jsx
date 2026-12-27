import { ChevronDown, LoaderCircle, RotateCw, X } from 'lucide-react';
import { useId, useState } from 'react';

import { useSalidaDiferida } from '../hooks/useSalidaDiferida';
import { agruparPorCausa, motivoCorto } from '../lib/blockedSites';
import { fechaHoraCercana } from '../lib/fechas';
import { sitioLabel } from '../lib/sitios';

const ESCALONADO_MS = 360;
const PASO_MS = 30;
const MARCAS_DENSAS = 20;

function Marcas({ grupos, total }) {
  const paso = Math.min(PASO_MS, ESCALONADO_MS / total);
  const marcas = grupos.flatMap(g => g.sitios.map(f => ({ causa: g.causa, sitio: f.sitio })));
  return (
    <div className="cf-marcas" data-densas={total > MARCAS_DENSAS} aria-hidden="true">
      {marcas.map((m, i) => (
        <span
          key={m.sitio} className="cf-marca" data-causa={m.causa}
          style={{ '--cf-espera': `${Math.round(i * paso)}ms` }}
        />
      ))}
    </div>
  );
}

function ListaDeSitios({ id, grupos, abierta }) {
  return (
    <div id={id} className="cf-plegable" data-abierto={abierta} aria-hidden={!abierta}>
      <div className="cf-recorte">
        <div className="cf-lista">
          {grupos.map(g => (
            <section key={g.causa}>
              <h3 className="cf-grupo">
                <span className="cf-color" data-causa={g.causa} aria-hidden="true" />
                {g.nombre}
                {g.nota && <span className="cf-nota">{g.nota}</span>}
              </h3>
              <ul>
                {g.sitios.map(f => (
                  <li key={f.sitio} className="cf-sitio">
                    <span>{sitioLabel(f.sitio)}</span>
                    {g.causa !== 'tiempo' && f.error && (
                      <span className="cf-motivo" title={f.error}>{motivoCorto(f.error)}</span>
                    )}
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </div>
      </div>
    </div>
  );
}

function Cartel({ run, busy, error, saliendo, onSalida, onRetry, onDismiss }) {
  const [abierta, setAbierta] = useState(false);
  const idLista = useId();
  const grupos = agruparPorCausa(run.fallidos);
  const total = grupos.reduce((n, g) => n + g.sitios.length, 0);
  const reintentables = grupos
    .filter(g => g.causa !== 'bloqueado')
    .reduce((n, g) => n + g.sitios.length, 0);
  const cuando = fechaHoraCercana(run.finishedAt);
  const inactivo = busy || saliendo;

  return (
    <div
      className="cf-entrada" data-state={saliendo ? 'closed' : 'open'}
      onAnimationEnd={e => { if (saliendo && e.target === e.currentTarget) onSalida(); }}
    >
      <div className="cf-recorte">
        <div role="alert" className="cf-cartel" data-ocupado={busy}>
          <div className="cf-cabecera">
            <Marcas grupos={grupos} total={total} />
            <div className="cf-titulo">
              <h2>{total === 1 ? '1 sitio sin completar' : `${total} sitios sin completar`}</h2>
              {cuando && <time dateTime={run.finishedAt}>{cuando}</time>}
            </div>
            <div className="cf-detalle">
              <ul className="cf-causas">
                {grupos.map(g => (
                  <li key={g.causa}>
                    <span className="cf-color" data-causa={g.causa} aria-hidden="true" />
                    <b>{g.sitios.length}</b> {g.nombre}
                  </li>
                ))}
              </ul>
              {error && <p className="cf-falla">{error}</p>}
            </div>
            <div className="cf-acciones">
              <button
                type="button" className="cf-boton cf-ver" onClick={() => setAbierta(!abierta)}
                aria-expanded={abierta} aria-controls={idLista}
              >
                Sitios
                <ChevronDown size={16} aria-hidden="true" />
              </button>
              {reintentables > 0 && (
                <button type="button" className="cf-boton cf-reintentar" onClick={onRetry} disabled={inactivo}>
                  {busy
                    ? <LoaderCircle size={16} className="cf-girando" aria-hidden="true" />
                    : <RotateCw size={16} aria-hidden="true" />}
                  {busy ? 'Reintentando' : `Reintentar ${reintentables}`}
                </button>
              )}
            </div>
            <button type="button" className="cf-boton cf-ocultar" onClick={onDismiss} disabled={inactivo}>
              <span>Ocultar</span>
              <X size={18} aria-hidden="true" />
            </button>
          </div>
          <ListaDeSitios id={idLista} grupos={grupos} abierta={abierta} />
        </div>
      </div>
    </div>
  );
}

export default function FailedLastRunBanner({ run, busy = false, error = '', onRetry, onDismiss }) {
  const { valor, saliendo, aperturas, terminar } = useSalidaDiferida(run || null);
  if (!valor) return null;
  return (
    <Cartel
      key={aperturas} run={valor} busy={busy} error={error} saliendo={saliendo}
      onSalida={terminar} onRetry={onRetry} onDismiss={onDismiss}
    />
  );
}
