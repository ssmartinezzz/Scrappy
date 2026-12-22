import { useMemo, useRef, useState } from 'react';
import CabeceraPanel from './CabeceraPanel';
import CampoBusqueda from './CampoBusqueda';
import FilasMarcas from './FilasMarcas';
import MarcasContinuas from './MarcasContinuas';
import MarcasPorLetra from './MarcasPorLetra';
import PiePanel from './PiePanel';
import PlacasTop from './PlacasTop';
import SinCoincidencias from './SinCoincidencias';
import { useFiltros } from './useFiltros';
import { VACIO } from '../../lib/filtros/chips';
import { buscarMarcas, indiceDeMarcas, marcasTop } from '../../lib/filtros/marcas';
import { plural, sugerencias } from '../../lib/filtros/texto';

const PLACAS = { popover: 10, hoja: 6 };

export default function PanelMarca({ modo, cerrar }) {
  const { S, facets, elegir, alternar } = useFiltros();
  const [consulta, setConsulta] = useState('');
  const scrollRef = useRef(null);
  const movil = modo === 'hoja';
  const indice = useMemo(() => indiceDeMarcas(facets.marcas), [facets.marcas]);
  const nombres = Object.keys(facets.marcas ?? {});
  const buscando = consulta.trim() !== '';
  const halladas = buscando ? buscarMarcas(facets.marcas, consulta) : [];
  const alternarMarca = v => alternar('TOGGLE_MARCA', v);
  const Lista = movil ? MarcasContinuas : MarcasPorLetra;

  return (
    <>
      <CabeceraPanel titulo="Marca" modo={modo} />
      <div className="fil-cuerpo" ref={scrollRef}>
        <CampoBusqueda etiqueta={`Buscar entre ${nombres.length} marcas`} texto={consulta} onTexto={setConsulta} />
        {!buscando && (
          <>
            <PlacasTop marcas={marcasTop(facets.marcas, PLACAS[modo])} elegidas={S.marca} onAlternar={alternarMarca} />
            <Lista indice={indice} elegidas={S.marca} onAlternar={alternarMarca} scrollRef={scrollRef} />
          </>
        )}
        {buscando && halladas.length > 0 && (
          <>
            <output className="fil-cuenta">{plural(halladas.length, 'marca', 'marcas')}</output>
            <div className="fil-resultados">
              <FilasMarcas marcas={halladas} elegidas={S.marca} onAlternar={alternarMarca} />
            </div>
          </>
        )}
        {buscando && halladas.length === 0 && (
          <SinCoincidencias que="marcas" consulta={consulta} onSugerencia={setConsulta}
            sugeridas={sugerencias(nombres, consulta)} />
        )}
      </div>
      <PiePanel resumen={movil ? '' : plural(S.marca.length, 'marca elegida', 'marcas elegidas')}
        total={S.totalProds} puedeLimpiar={S.marca.length > 0}
        onLimpiar={() => elegir(VACIO.marca)} onVer={cerrar} />
    </>
  );
}
