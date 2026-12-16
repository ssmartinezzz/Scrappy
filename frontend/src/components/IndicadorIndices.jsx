import { useLayoutEffect, useRef, useState } from 'react';
import * as DialogPrimitive from '@radix-ui/react-dialog';
import { ChevronDown } from 'lucide-react';
import { BarrasMini, LineaMini } from './GraficosIndices';
import { CuerpoPanel, tituloPanel } from './PanelIndices';
import { useMediaQuery } from '../hooks/useMediaQuery';
import {
  frasePrecioDolar, mesCorto, mesLargo, pesos, porcentaje, porcentajeConSigno, tieneDolar, tieneInflacion,
  variacionesMensuales,
} from '../lib/indices';

const ANCHO_PANEL = 380;
const MARGEN_PANTALLA = 8;
const SEPARACION = 8;
const MEDIA_ESCRITORIO = '(min-width: 768px)';

function esEstimada(ipc) {
  return ipc?.confianza === 'extrapolado';
}

function nombreAccesible(ipc, usd) {
  const partes = [];
  if (ipc) {
    const mes = mesLargo(ipc.ultimaFecha);
    const base = esEstimada(ipc) ? 'Inflación estimada' : 'Inflación';
    const periodo = mes ? ` de ${mes}` : '';
    partes.push(`${base}${periodo} ${porcentaje(ipc.variacionMensual)}%`);
  }
  if (usd) {
    partes.push([`dólar oficial ${pesos(usd.ultimoValor)}`, frasePrecioDolar(usd.variacionMensual)].filter(Boolean).join(', '));
  }
  const texto = partes.join(', ');
  return `${texto.charAt(0).toUpperCase()}${texto.slice(1)}. Ver detalle`;
}

function leyendaInflacion(ipc) {
  const mes = mesCorto(ipc.ultimaFecha);
  if (esEstimada(ipc)) return mes ? `Estimada ${mes}` : 'Estimada';
  return mes ? `Inflación ${mes}` : 'Inflación';
}

function ParteInflacion({ ipc }) {
  const variaciones = variacionesMensuales(ipc.ultimos);
  return (
    <span className="idx-parte idx-parte-ipc">
      {variaciones.length > 0 && <BarrasMini variaciones={variaciones} />}
      <span className="idx-cifra">
        <strong className="idx-valor-ipc">{esEstimada(ipc) ? '≈ ' : ''}{porcentaje(ipc.variacionMensual)}%</strong>
        <span className="idx-leyenda">{leyendaInflacion(ipc)}</span>
      </span>
    </span>
  );
}

function ParteDolar({ usd }) {
  const variacion = porcentajeConSigno(usd.variacionMensual);
  return (
    <span className="idx-parte idx-parte-usd">
      <span className="idx-cifra">
        <strong className="idx-valor-usd">{pesos(usd.ultimoValor)}</strong>
        <span className="idx-leyenda">{variacion ? `Dólar ${variacion}` : 'Dólar'}</span>
      </span>
      <LineaMini ultimos={usd.ultimos} />
    </span>
  );
}

function usePosicion(ancla, activo) {
  const [posicion, setPosicion] = useState(null);
  useLayoutEffect(() => {
    if (!activo) return undefined;
    function medir() {
      const caja = ancla.current?.getBoundingClientRect();
      if (!caja) return;
      const ancho = Math.min(ANCHO_PANEL, window.innerWidth - 2 * MARGEN_PANTALLA);
      const maximo = window.innerWidth - ancho - MARGEN_PANTALLA;
      const top = caja.bottom + SEPARACION;
      setPosicion({ top, maxHeight: window.innerHeight - top - MARGEN_PANTALLA, left: Math.max(MARGEN_PANTALLA, Math.min(caja.right - ancho, maximo)), width: ancho });
    }
    medir();
    window.addEventListener('resize', medir);
    return () => window.removeEventListener('resize', medir);
  }, [ancla, activo]);
  return posicion;
}

export default function IndicadorIndices({ indices }) {
  const escritorio = useMediaQuery(MEDIA_ESCRITORIO);
  const [abierto, setAbierto] = useState(false);
  const botonRef = useRef(null);
  const panelRef = useRef(null);
  const posicion = usePosicion(botonRef, abierto && escritorio);

  if (indices === undefined) return <span className="idx-esqueleto" aria-hidden="true" />;
  const ipc = tieneInflacion(indices?.ipc) ? indices.ipc : null;
  const usd = tieneDolar(indices?.usd) ? indices.usd : null;
  if (!ipc && !usd) return null;

  const sinDescripcion = tituloPanel(ipc) === null ? { 'aria-describedby': undefined } : {};
  const clases = ['idx-btn'];
  if (esEstimada(ipc)) clases.push('idx-estimado');
  if (!ipc) clases.push('idx-solo-usd');
  if (!usd) clases.push('idx-solo-ipc');

  return (
    <DialogPrimitive.Root open={abierto} onOpenChange={setAbierto} modal={!escritorio}>
      <DialogPrimitive.Trigger ref={botonRef} className={clases.join(' ')} aria-label={nombreAccesible(ipc, usd)}>
        {ipc && <ParteInflacion ipc={ipc} />}
        {ipc && usd && <span className="idx-sep" aria-hidden="true" />}
        {usd && <ParteDolar usd={usd} />}
        <ChevronDown className="idx-chevron" size={16} aria-hidden="true" />
      </DialogPrimitive.Trigger>
      <DialogPrimitive.Portal>
        {!escritorio && <DialogPrimitive.Overlay className="idx-fondo" />}
        <DialogPrimitive.Content
          ref={panelRef}
          className="idx-panel"
          data-modo={escritorio ? 'popover' : 'hoja'}
          style={escritorio && posicion ? posicion : undefined}
          {...sinDescripcion}
          onOpenAutoFocus={e => {
            e.preventDefault();
            panelRef.current?.focus({ preventScroll: true });
          }}
        >
          <CuerpoPanel ipc={ipc} usd={usd} panelRef={panelRef} sheet={!escritorio} onClose={() => setAbierto(false)} />
        </DialogPrimitive.Content>
      </DialogPrimitive.Portal>
    </DialogPrimitive.Root>
  );
}
