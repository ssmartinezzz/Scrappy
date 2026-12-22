import { useState } from 'react';
import CabeceraPanel from './CabeceraPanel';
import CampoBusqueda from './CampoBusqueda';
import VistaCategorias from './VistaCategorias';
import PiePanel from './PiePanel';
import RielRubros from './RielRubros';
import { useFiltros } from './useFiltros';
import { nombresDeCategorias } from '../../lib/filtros/arbol';
import { VACIO } from '../../lib/filtros/chips';
import { capitalizar, plural } from '../../lib/filtros/texto';
import { pastelDeRubro } from '../../lib/pasteles';
import { rubroLabel } from '../../lib/rubros';

function etiquetaDeBusqueda(movil, rubroAbierto, total) {
  if (rubroAbierto) return `Buscar en ${rubroAbierto}`;
  const articulo = movil ? '' : 'las ';
  return `Buscar en ${articulo}${total} categorías`;
}

export default function PanelCategoria({ modo, cerrar }) {
  const { S, arbol, elegir, alternar, rubroActivo } = useFiltros();
  const movil = modo === 'hoja';
  const [rubro, setRubro] = useState(movil ? null : rubroActivo);
  const [consulta, setConsulta] = useState('');
  const porDefecto = movil ? null : arbol[0];
  const rama = arbol.find(r => r.rubro === rubro) ?? porDefecto;
  const nombre = rama ? capitalizar(rubroLabel(rama.rubro)) : '';
  const enRubro = movil && !!rama;
  const elegirRubro = siguiente => { setRubro(siguiente); setConsulta(''); };
  const etiqueta = etiquetaDeBusqueda(movil, enRubro && nombre, nombresDeCategorias(arbol).length);

  return (
    <>
      <div className={enRubro ? 'fil-tema' : 'fil-tema-neutro'} style={rama ? { '--pastel': pastelDeRubro(rama.rubro) } : undefined}>
        <CabeceraPanel titulo={enRubro ? nombre : 'Categoría'} modo={modo}
          onVolver={enRubro ? () => elegirRubro(null) : undefined} />
        <div className={movil ? 'fil-cuerpo' : 'fil-cat'}>
          {!movil && <RielRubros arbol={arbol} activo={rama?.rubro} onRubro={elegirRubro} />}
          <div className={movil ? 'fil-cat-movil' : 'fil-lienzo fil-tema'}>
            <CampoBusqueda etiqueta={etiqueta} texto={consulta} onTexto={setConsulta} />
            <VistaCategorias arbol={arbol} rama={rama} nombre={nombre} movil={movil} consulta={consulta}
              S={S} elegir={elegir} alternar={alternar} onRubro={elegirRubro} onConsulta={setConsulta} />
          </div>
        </div>
      </div>
      <PiePanel
        resumen={movil ? '' : plural(S.categorias.length, 'categoría elegida', 'categorías elegidas')}
        total={S.totalProds} puedeLimpiar={S.categorias.length > 0}
        onLimpiar={() => elegir(VACIO.categoria)} onVer={cerrar} />
    </>
  );
}
