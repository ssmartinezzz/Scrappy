import { useMemo, useState } from 'react';
import { useMediaQuery } from '../../hooks/useMediaQuery';
import { usePrecioDeMercado } from '../../hooks/usePrecioDeMercado';
import {
  categoriaInicial, categoriasOrdenadas, dominioDePrecios, filasDeRangos, rangosDeFiltro,
} from '../../lib/mercado';
import EstaCaro from './EstaCaro';
import RangosDePrecio from './RangosDePrecio';
import Seccion from './Seccion';

const FILAS_ESCRITORIO = 9;
const FILAS_MOVIL = 6;

export default function CuantoSale({ datos, rubro }) {
  const rangos = useMemo(() => rangosDeFiltro(datos, rubro), [datos, rubro]);
  const movil = useMediaQuery('(max-width: 767px)', false);
  const [todas, setTodas] = useState(false);
  const [elegida, setElegida] = useState('');
  const [digitos, setDigitos] = useState('');
  const categoria = rangos.some(r => r.categoria === elegida) ? elegida : categoriaInicial(rangos);
  const consulta = usePrecioDeMercado(categoria, digitos);
  const filas = useMemo(
    () => filasDeRangos({ rangos, rubro, cantidad: movil ? FILAS_MOVIL : FILAS_ESCRITORIO, todas }),
    [rangos, rubro, movil, todas],
  );
  const dominio = useMemo(() => dominioDePrecios(filas), [filas]);
  const categorias = useMemo(() => categoriasOrdenadas(rangos), [rangos]);
  if (!rangos.length) return null;

  return (
    <Seccion
      id="mer-cuanto"
      titulo="Cuánto sale lo normal"
      texto="La barra junta a la mitad de los productos y la marca es el precio del medio. La línea fina, 8 de cada 10."
    >
      <div className="mer-cuanto">
        <RangosDePrecio
          filas={filas}
          dominio={dominio}
          seleccionada={categoria}
          hayMas={rangos.length > filas.length || todas}
          todas={todas}
          onTodas={() => setTodas(v => !v)}
        />
        <div className="mer-cuanto-lado">
          <EstaCaro
            categorias={categorias}
            categoria={categoria}
            onCategoria={setElegida}
            digitos={digitos}
            onDigitos={setDigitos}
            rango={rangos.find(r => r.categoria === categoria)}
            consulta={consulta}
          />
        </div>
      </div>
    </Seccion>
  );
}
