import { useRef } from 'react';
import * as DialogPrimitive from '@radix-ui/react-dialog';
import { useArrastreCierre } from '../hooks/useArrastreCierre';
import { BarrasMensuales, LineaDolar } from './GraficosIndices';
import {
  costoHoy, diaBarraMes, diaYMesCorto, esHoy, extremoDeUltimaVariacion, frasePrecioDolar, mesLargo, pesos,
  porcentaje, porcentajeConSigno, variacionesMensuales,
} from '../lib/indices';

function Plazos({ trimestral, anual }) {
  const tres = porcentajeConSigno(trimestral);
  const doce = porcentajeConSigno(anual);
  if (!tres && !doce) return null;
  return (
    <p className="idx-plazos">
      {tres && <span>En 3 meses {tres}</span>}
      {doce && <span>En un año {doce}</span>}
    </p>
  );
}

function SeccionInflacion({ ipc }) {
  const estimada = ipc.confianza === 'extrapolado';
  const variaciones = variacionesMensuales(ipc.ultimos);
  const mes = mesLargo(ipc.ultimaFecha);
  const extremo = estimada ? null : extremoDeUltimaVariacion(variaciones);
  const preposicion = estimada ? 'para' : 'en';
  const periodo = mes ? `${preposicion} ${mes}` : null;
  const contexto = [estimada ? 'estimada' : null, periodo, extremo].filter(Boolean).join(', ');
  return (
    <section className="idx-seccion">
      <h3 className="idx-h">Inflación</h3>
      <p className="idx-fila-valor">
        <span className="idx-grande idx-grande-ipc">{estimada ? '≈ ' : ''}{porcentaje(ipc.variacionMensual)}%</span>
        {contexto && <span className="idx-contexto">{contexto}</span>}
      </p>
      {variaciones.length > 0 && <BarrasMensuales variaciones={variaciones} />}
      <Plazos trimestral={ipc.variacion3m} anual={ipc.variacionInteranual} />
    </section>
  );
}

function ExtremosDolar({ ultimos, ultimaFecha }) {
  const primero = ultimos?.[0];
  const ultimo = ultimos?.at(-1);
  if (!primero || !ultimo || ultimos.length < 2) return null;
  const desde = diaYMesCorto(primero.fecha);
  const hasta = esHoy(ultimo.fecha) ? 'hoy' : `el ${diaYMesCorto(ultimo.fecha ?? ultimaFecha)}`;
  return (
    <p className="idx-extremos">
      <span>{pesos(primero.valor)}{desde ? ` el ${desde}` : ''}</span>
      <span>{pesos(ultimo.valor)} {hasta}</span>
    </p>
  );
}

function SeccionDolar({ usd }) {
  const frase = frasePrecioDolar(usd.variacionMensual);
  return (
    <section className="idx-seccion">
      <h3 className="idx-h">Dólar oficial</h3>
      <p className="idx-fila-valor">
        <span className="idx-grande idx-grande-usd">{pesos(usd.ultimoValor)}</span>
        {frase && <span className="idx-contexto">{frase}</span>}
      </p>
      <LineaDolar ultimos={usd.ultimos} />
      <ExtremosDolar ultimos={usd.ultimos} ultimaFecha={usd.ultimaFecha} />
      <Plazos trimestral={usd.variacion3m} anual={usd.variacionInteranual} />
    </section>
  );
}

function pie(ipc, usd) {
  const partes = [];
  if (ipc) {
    const mes = mesLargo(ipc.ultimaFecha);
    const estado = ipc.confianza === 'extrapolado' ? 'estimada' : 'observada';
    const periodo = mes ? ` de ${mes}` : '';
    partes.push(`Inflación ${estado}${periodo}.`);
  }
  const dia = usd ? diaBarraMes(usd.ultimaFecha) : null;
  if (dia) partes.push(`Dólar del ${dia}.`);
  return partes.join(' ');
}

export function tituloPanel(ipc) {
  const costo = costoHoy(ipc?.variacionInteranual);
  if (costo === null) return null;
  return `Lo que hace un año costaba $100.000 hoy cuesta ${pesos(Math.round(costo))}`;
}

export function CuerpoPanel({ ipc, usd, panelRef, sheet, onClose }) {
  const scrollRef = useRef(null);
  const sinZona = useRef(null);
  useArrastreCierre({ zonaRef: sheet ? scrollRef : sinZona, panelRef, scrollRef, onClose });
  const encabezado = tituloPanel(ipc);
  const textoPie = pie(ipc, usd);
  return (
    <div className="idx-cuerpo" ref={scrollRef}>
      {sheet && <span className="idx-asa" aria-hidden="true" />}
      <DialogPrimitive.Title className="idx-titulo">{encabezado ?? 'Inflación y dólar'}</DialogPrimitive.Title>
      {encabezado && (
        <DialogPrimitive.Description className="idx-bajada">
          Es la inflación acumulada de los últimos 12 meses.
        </DialogPrimitive.Description>
      )}
      {ipc && <SeccionInflacion ipc={ipc} />}
      {usd && <SeccionDolar usd={usd} />}
      {textoPie && <p className="idx-pie">{textoPie}</p>}
    </div>
  );
}
