import { MoneyInput } from '@/components/ui/money-input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { pesos } from '../../lib/indices';
import { dominioDeCategoria, fraseDeEstaCaro, pieDeEstaCaro, posicionDePrecio } from '../../lib/mercado';
import CajaDePrecios from './CajaDePrecios';

function Resultado({ resultado, precio }) {
  const frase = fraseDeEstaCaro(resultado);
  const dominio = dominioDeCategoria(resultado.precios);
  const v = posicionDePrecio(precio, dominio).toFixed(3);
  return (
    <>
      <output className="mer-estaca-frase">
        {frase.antes}<span data-tono={frase.tono}>{frase.destacado}</span>{frase.despues}
      </output>
      <div className="mer-mini" style={{ '--v': v }}>
        <CajaDePrecios precios={resultado.precios} dominio={dominio}>
          <span className="mer-tu-precio">Tu precio</span>
          <span className="mer-caja-punto" />
        </CajaDePrecios>
      </div>
      <p className="mer-mini-pie">En el medio {pesos(resultado.precios.p50)}</p>
      <p className="mer-nota">{pieDeEstaCaro(resultado)}</p>
    </>
  );
}

function SinPrecio({ rango }) {
  if (!rango) return null;
  const dominio = dominioDeCategoria(rango.precios);
  return (
    <>
      <output className="mer-estaca-frase">
        La mitad de los productos de {rango.categoria} cuesta entre {pesos(rango.precios.p25)} y {pesos(rango.precios.p75)}
      </output>
      <div className="mer-mini">
        <CajaDePrecios precios={rango.precios} dominio={dominio} />
      </div>
      <p className="mer-mini-pie">En el medio {pesos(rango.precios.p50)}</p>
    </>
  );
}

function Estado({ consulta, rango }) {
  if (consulta.fallo) {
    return <output className="mer-estaca-frase">No pudimos calcular esto ahora. Probá de nuevo en un momento.</output>;
  }
  if (consulta.resultado) return <Resultado resultado={consulta.resultado} precio={consulta.fijo ?? consulta.resultado.precio} />;
  if (consulta.esperando) return <output className="mer-estaca-frase">Buscando dónde queda tu precio.</output>;
  return <SinPrecio rango={rango} />;
}

export default function EstaCaro({ categorias, categoria, onCategoria, digitos, onDigitos, rango, consulta }) {
  return (
    <div className="mer-estaca">
      <div className="mer-seccion-texto">
        <h3 className="mer-estaca-titulo">¿Está caro?</h3>
        <p className="mer-frase">Poné el precio que viste y lo ubicamos entre todos los que seguimos.</p>
      </div>
      <div className="mer-campos">
        <div className="mer-campo">
          <label htmlFor="mer-categoria">Categoría</label>
          <Select value={categoria} onValueChange={onCategoria}>
            <SelectTrigger id="mer-categoria" className="mer-select"><SelectValue /></SelectTrigger>
            <SelectContent>
              {categorias.map(c => <SelectItem key={c} value={c}>{c}</SelectItem>)}
            </SelectContent>
          </Select>
        </div>
        <div className="mer-campo">
          <label htmlFor="mer-precio">Precio</label>
          <MoneyInput id="mer-precio" value={digitos} onChange={onDigitos} placeholder="75.000" />
        </div>
      </div>
      <div className="mer-estaca-resultado" data-esperando={consulta.esperando}>
        <Estado consulta={consulta} rango={rango} />
      </div>
    </div>
  );
}
