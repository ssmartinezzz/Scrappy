import { useCallback, useEffect, useRef } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMercado } from '../../hooks/useMercado';
import { useRetraso } from '../../hooks/useRetraso';
import { ESPERA_ESQUELETO_MS } from '../../lib/motion';
import {
  UMBRALES, anuncioDeMercado, armarQuery, diasDeQuery, lineaDeFuentes, rubroDeMercado, semanasDeVista,
  subtituloDeMercado, textoDeHistorialCorto, tituloDeMercado, vistaDe,
} from '../../lib/mercado';
import CabeceraMercado from './CabeceraMercado';
import CienProductos from './CienProductos';
import CuantoSale from './CuantoSale';
import DescuentosMercado from './DescuentosMercado';
import GraficoRubros from './GraficoRubros';
import MercadoEsqueleto from './MercadoEsqueleto';
import MovedoresMercado from './MovedoresMercado';
import SemanasMercado from './SemanasMercado';

const SIN_TEXTO = { cifra: '', despues: '' };
const AVISOS = {
  error: {
    titulo: 'No pudimos leer los precios',
    texto: 'El servidor no respondió. Los filtros que elegiste siguen puestos.',
  },
  failed: {
    titulo: 'No pudimos leer los precios',
    texto: 'El servidor no respondió. Los filtros que elegiste siguen puestos.',
  },
  empty: {
    titulo: 'Todavía no hay análisis',
    texto: 'Ejecutá un scraping para ver el análisis de mercado. Si ya lo hiciste, lo estamos calculando: volvé en un minuto.',
  },
};

function armarTitular({ datos, vista, rubro, otro }) {
  if (vista.historialSuficiente) {
    return {
      titulo: tituloDeMercado({ rubro, cambioPct: vista.cambioPct, dias: datos.dias }),
      texto: subtituloDeMercado({ rubro, vista, datos, dias: datos.dias }),
      alternativa: false,
    };
  }
  const alternativa = datos.dias === 30 && Boolean(vistaDe(otro, rubro)?.historialSuficiente);
  return {
    titulo: { antes: 'Faltan días para comparar', ...SIN_TEXTO },
    texto: textoDeHistorialCorto({ rubro, dias: datos.dias, hayAlternativa: alternativa }),
    alternativa,
  };
}

function Historial({ datos, vista, rubro, entrada, onElegirRubro }) {
  const semanas = semanasDeVista(vista);
  const hayCien = Number.isFinite(vista.subenPct) && Number.isFinite(vista.bajanPct);
  const haySemanas = semanas.length >= UMBRALES.semanasMinimas;
  return (
    <>
      {vista.filas.length > 0 && (
        <GraficoRubros
          key={`grafico-${rubro}`}
          filas={vista.filas}
          inflacion={datos.inflacion}
          dolar={datos.dolar}
          dias={datos.dias}
          rubro={rubro}
          sinHistorial={datos.rubrosSinHistorial}
          entrada={entrada}
          onElegir={onElegirRubro}
        />
      )}
      {(hayCien || haySemanas) && (
        <div className={`mer-par${hayCien && haySemanas ? '' : ' mer-par-solo'}`}>
          {hayCien && <CienProductos vista={vista} dias={datos.dias} />}
          {haySemanas && <SemanasMercado semanas={semanas} />}
        </div>
      )}
      <MovedoresMercado key={`movers-${rubro}`} vista={vista} dias={datos.dias} />
    </>
  );
}

function Cuerpo({ datos, vista, rubro, titular, cargando, entrada, onDias, onElegirRubro }) {
  return (
    <div className={`mer-contenido${cargando ? ' mer-recargando' : ''}`} aria-busy={cargando || undefined}>
      {titular.alternativa && (
        <button type="button" className="mer-boton mer-aviso-accion" onClick={() => onDias(7)}>Ver 7 días</button>
      )}
      {vista.historialSuficiente && <Historial datos={datos} vista={vista} rubro={rubro} entrada={entrada} onElegirRubro={onElegirRubro} />}
      <CuantoSale key={rubro} datos={datos} rubro={rubro} />
      <DescuentosMercado vista={vista} rubro={rubro} />
      <p className="mer-fuente">{lineaDeFuentes(datos)}</p>
    </div>
  );
}

function Pie({ aviso, datos, vista, esqueleto, ...resto }) {
  if (aviso) return null;
  if (!datos || !vista) return esqueleto ? <MercadoEsqueleto /> : <div className="mer-reserva" />;
  return <Cuerpo datos={datos} vista={vista} {...resto} />;
}

const FOCOS = {
  chip: '.mer-chip',
  titulo: 'h1.mer-titulo',
  periodo: '.mer-periodo button[aria-pressed="true"]',
};

function enfocar(raiz, objetivo) {
  const selector = objetivo.startsWith('fila:') ? `[data-clave="${objetivo.slice(5)}"]` : FOCOS[objetivo];
  const nodo = raiz?.querySelector(selector) ?? raiz?.querySelector(FOCOS.titulo);
  nodo?.focus({ preventScroll: true });
}

export default function MercadoPanel() {
  const [params, setParams] = useSearchParams();
  const dias = diasDeQuery(params);
  const { datos, otro, estado, cargando, reintentar } = useMercado(dias);
  const rubro = rubroDeMercado(params, datos);
  const esqueleto = useRetraso(cargando && !datos, ESPERA_ESQUELETO_MS);
  const raiz = useRef(null);
  const entrada = useRef(true);
  const foco = useRef(null);
  const cambiar = useCallback(
    (cambio, objetivo) => {
      foco.current = objetivo ?? null;
      setParams(previo => armarQuery(previo, cambio), { replace: true });
    },
    [setParams],
  );
  useEffect(() => {
    if (!foco.current) return;
    enfocar(raiz.current, foco.current);
    foco.current = null;
  }, [rubro, dias, estado, datos]);
  const aviso = AVISOS[estado] ?? null;
  const vista = vistaDe(datos, rubro);
  const titular = datos && vista ? armarTitular({ datos, vista, rubro, otro }) : null;
  const cabecera = aviso ? { titulo: { antes: aviso.titulo, ...SIN_TEXTO }, texto: aviso.texto } : titular;
  const diasAnunciados = datos?.dias ?? dias;

  return (
    <div className="picks-scroll">
      <div className="mer" ref={raiz}>
        <CabeceraMercado
          rubro={rubro}
          dias={dias}
          onDias={d => cambiar({ dias: d })}
          onQuitarRubro={() => cambiar({ rubro: '' }, `fila:${rubro}`)}
          titulo={cabecera?.titulo}
          texto={cabecera?.texto}
          esqueleto={esqueleto}
          atenuado={cargando && Boolean(datos)}
        />
        <output className="sr-only">{anuncioDeMercado({ dias: diasAnunciados, rubro, cargando: cargando && !datos, error: Boolean(aviso) })}</output>
        {aviso && <button type="button" className="mer-boton mer-aviso-accion" onClick={() => { foco.current = 'periodo'; reintentar(); }}>Reintentar</button>}
        <Pie
          aviso={aviso}
          datos={datos}
          vista={vista}
          esqueleto={esqueleto}
          rubro={rubro}
          titular={titular}
          cargando={cargando}
          entrada={entrada}
          onDias={d => cambiar({ dias: d }, 'titulo')}
          onElegirRubro={r => cambiar({ rubro: r }, 'chip')}
        />
      </div>
    </div>
  );
}
