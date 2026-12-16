package ar.scraper.tipoproducto;

import ar.scraper.atributos.ExtractorDeAtributosCelular;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosCelular;
import ar.scraper.model.atributos.SinAtributos;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class TipoDeCelular extends ResolutorPorModelo {

    private static final ExtractorDeAtributosCelular EXTRACTOR = new ExtractorDeAtributosCelular();
    private static final Set<String> RUIDO = palabras(
            "celular celulares smartphone telefono movil liberado libre dual sim android pulgadas gb ram rom camara mp "
                    + "mah nuevo pantalla amoled lcd hd fhd s c p x mb tipo version con sin");
    private static final Set<String> EXCLUIDAS = palabras(
            "outlet usado combo kit funda vidrio protector cargador cable soporte auricular repuesto reacondicionado "
                    + "pop");

    public TipoDeCelular() {
        super("Celular");
    }

    @Override
    protected Set<String> ruido() {
        return RUIDO;
    }

    @Override
    protected Set<String> excluidas() {
        return EXCLUIDAS;
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        Atributos atributos = p.atributos() instanceof SinAtributos ? EXTRACTOR.extraer(p) : p.atributos();
        if (!(atributos instanceof AtributosCelular celular)) return Optional.empty();
        String almacenamiento = celular.almacenamientoGb() > 0 ? celular.almacenamientoGb() + "gb" : "";
        String ram = celular.ramGb() > 0 ? celular.ramGb() + "gbram" : "";
        return Optional.of(List.of(almacenamiento, ram));
    }
}
