import { useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useOportunidades } from '../hooks/useOportunidades';
import { useRetraso } from '../hooks/useRetraso';
import { ESPERA_ESQUELETO_MS } from '../lib/motion';
import { SENALES_POSITIVAS, armarFila, elegirDestacados, rubroDeQuery } from '../lib/oportunidades';
import { rubroLabel } from '../lib/rubros';
import RubroChips from './RubroChips';
import OportunidadesDestacados from './OportunidadesDestacados';
import OportunidadesSeccion from './OportunidadesSeccion';
import OportunidadesOtras from './OportunidadesOtras';
import OportunidadesEsqueleto from './OportunidadesEsqueleto';

const SIN_FAVORITOS = [];
const SIN_COMPARAR = [];
const MAX_DESTACADOS = 5;

function Aviso({ titulo, texto, accion, alAccionar }) {
  return (
    <div className="opo-aviso">
      <h2 className="opo-aviso-titulo">{titulo}</h2>
      <p className="opo-aviso-texto">{texto}</p>
      {accion && <button type="button" className="opo-boton" onClick={alAccionar}>{accion}</button>}
    </div>
  );
}

function SinOportunidades({ rubro, onElegirRubro }) {
  if (!rubro) {
    return <Aviso titulo="Todavía no hay oportunidades" texto="Cuando haya precios para comparar, las vas a ver acá." />;
  }
  return (
    <Aviso
      titulo={`${rubroLabel(rubro)} no tiene oportunidades hoy`}
      texto="Probá con otro rubro o mirá todo el catálogo."
      accion="Ver todos los rubros"
      alAccionar={() => onElegirRubro('')}
    />
  );
}

function mensajeDeEstado(principal, cargando, rubro) {
  if (principal?.error) return 'No pudimos cargar las oportunidades.';
  if (cargando) return 'Cargando oportunidades.';
  return `Oportunidades de ${rubro ? rubroLabel(rubro) : 'todos los rubros'} actualizadas.`;
}

function armarSecciones(principal) {
  const todos = SENALES_POSITIVAS.flatMap(s => principal.listas[s.badge]);
  const destacados = elegirDestacados(todos, MAX_DESTACADOS);
  const yaMostrados = [];
  const secciones = [];
  for (const senal of SENALES_POSITIVAS) {
    const productos = armarFila(principal.listas[senal.badge], { excluir: destacados, yaMostrados });
    if (!productos.length) continue;
    yaMostrados.push(...productos);
    secciones.push({ senal, total: principal.totales[senal.badge], productos });
  }
  return { destacados, secciones };
}

function Contenido({
  principal, contenido, extra, cargando, rubro, favoritoUrls, comparaUrls, acciones,
}) {
  return (
    <div className={`opo-contenido${cargando ? ' opo-recargando' : ''}`} aria-busy={cargando || undefined}>
      <OportunidadesDestacados
        productos={contenido.destacados}
        segmentosStats={principal.segmentosStats}
        favoritoUrls={favoritoUrls}
        onOpenDetail={acciones.onProductClick}
        onToggleFavorito={acciones.onToggleFavorito}
      />
      {contenido.secciones.map(s => (
        <OportunidadesSeccion
          key={s.senal.badge}
          senal={s.senal}
          productos={s.productos}
          total={s.total}
          rubro={rubro}
          segmentosStats={principal.segmentosStats}
          favoritoUrls={favoritoUrls}
          comparaUrls={comparaUrls}
          onOpenDetail={acciones.onProductClick}
          onToggleComparar={acciones.onToggleComparar}
          onToggleFavorito={acciones.onToggleFavorito}
        />
      ))}
      <OportunidadesOtras extra={extra} rubro={rubro} />
    </div>
  );
}

function Cuerpo({ estado, onElegirRubro, onReintentar, ...resto }) {
  const { principal, contenido, extra, esqueleto, rubro } = estado;
  if (!principal) return esqueleto ? <OportunidadesEsqueleto /> : <div className="opo-reserva" />;
  if (principal.error) {
    return (
      <Aviso
        titulo="No pudimos cargar las oportunidades"
        texto="El servidor no respondió. Los filtros que elegiste siguen puestos."
        accion="Reintentar"
        alAccionar={onReintentar}
      />
    );
  }
  if (contenido.secciones.length > 0) {
    return <Contenido principal={principal} contenido={contenido} extra={extra} cargando={estado.cargando} rubro={rubro} {...resto} />;
  }
  if (extra.total === 0) {
    return <Aviso titulo="Sin productos en este rubro" texto="Ejecutá un scraping para ver las oportunidades del catálogo." />;
  }
  return <SinOportunidades rubro={rubro} onElegirRubro={onElegirRubro} />;
}

export default function OportunidadesPanel({
  onProductClick, favoritos = SIN_FAVORITOS, comparar = SIN_COMPARAR, onToggleFavorito, onToggleComparar,
}) {
  const [searchParams, setSearchParams] = useSearchParams();
  const rubro = rubroDeQuery(searchParams);
  const { principal, extra, cargando, reintentar } = useOportunidades(rubro);
  const esqueleto = useRetraso(cargando && !principal, ESPERA_ESQUELETO_MS);

  const elegirRubro = useCallback(
    key => setSearchParams(key ? { rubro: key } : {}, { replace: true }),
    [setSearchParams],
  );
  const favoritoUrls = useMemo(() => new Set(favoritos.map(f => f.url)), [favoritos]);
  const comparaUrls = useMemo(() => new Set(comparar.map(c => c.url)), [comparar]);
  const contenido = useMemo(
    () => (principal && !principal.error ? armarSecciones(principal) : null),
    [principal],
  );
  const acciones = { onProductClick, onToggleFavorito, onToggleComparar };

  return (
    <div className="picks-scroll">
      <div className="opo">
        <header className="opo-cabecera">
          <h1 className="opo-h1">Oportunidades</h1>
          <p className="opo-sub">{extra.total > 0 ? `Revisamos ${extra.total.toLocaleString('es-AR')} productos.` : ' '}</p>
        </header>
        <RubroChips rubro={rubro} onElegir={elegirRubro} />
        <output className="sr-only">{mensajeDeEstado(principal, cargando, rubro)}</output>
        <Cuerpo
          estado={{ principal, contenido, extra, esqueleto, cargando, rubro }}
          favoritoUrls={favoritoUrls}
          comparaUrls={comparaUrls}
          acciones={acciones}
          onElegirRubro={elegirRubro}
          onReintentar={reintentar}
        />
      </div>
    </div>
  );
}
