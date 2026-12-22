import AzulejosRubro from './AzulejosRubro';
import GruposCategorias from './GruposCategorias';
import GruposMoviles from './GruposMoviles';
import ResultadosCategorias from './ResultadosCategorias';
import Subcategorias from './Subcategorias';
import { agrupar, subcategoriasDe } from '../../lib/filtros/arbol';
import { plural } from '../../lib/filtros/texto';

function DelRubro({ rama, nombre, movil, elegidas, onAlternar }) {
  const grupos = agrupar(rama.rubro, rama.categorias);
  if (movil) return <GruposMoviles key={rama.rubro} grupos={grupos} elegidas={elegidas} onAlternar={onAlternar} />;
  return (
    <>
      <div className="fil-rubro-titulo">
        <h3>{nombre}</h3>
        <span>{plural(rama.categorias.length, 'categoría', 'categorías')}</span>
      </div>
      <GruposCategorias key={rama.rubro} grupos={grupos} elegidas={elegidas} onAlternar={onAlternar} />
    </>
  );
}

export default function VistaCategorias({ arbol, rama, nombre, movil, consulta, S, elegir, alternar, onRubro, onConsulta }) {
  const unica = S.categorias.length === 1 ? S.categorias[0] : null;
  const alternarCategoria = v => alternar('TOGGLE_CAT', v);
  const alternarSub = v => alternar('TOGGLE_SUBCAT', v);
  const elegirSub = ({ categoria, valor }) => {
    if (unica === categoria) alternarSub(valor);
    else elegir({ categorias: [categoria], subCategoria: [valor] });
  };
  const subs = unica && (
    <Subcategorias categoria={unica} subs={subcategoriasDe(arbol, unica)} elegidas={S.subCategoria} onAlternar={alternarSub} />
  );

  if (consulta.trim()) {
    return (
      <ResultadosCategorias arbol={arbol} rubro={movil ? rama?.rubro : null} consulta={consulta}
        elegidas={S.categorias} subElegidas={S.subCategoria} onAlternar={alternarCategoria} onSub={elegirSub}
        onConsulta={onConsulta} />
    );
  }
  return (
    <>
      {subs}
      {rama
        ? <DelRubro rama={rama} nombre={nombre} movil={movil} elegidas={S.categorias} onAlternar={alternarCategoria} />
        : <AzulejosRubro arbol={arbol} elegidas={S.categorias} onRubro={onRubro} />}
    </>
  );
}
