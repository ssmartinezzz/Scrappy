package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.AtributosCelular;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosDesodorante;
import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGabinete;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosJuguete;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosMiniPc;
import ar.scraper.model.atributos.AtributosMotherboard;
import ar.scraper.model.atributos.AtributosPerfume;
import ar.scraper.model.atributos.AtributosPintura;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.AtributosTelevisor;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class RasgosTipados {

    public static final String PREFIJO = "a:";
    private static final Set<String> CENTINELAS = Set.of("desconocida", "desconocido", "ninguna");

    private RasgosTipados() {}

    public static Map<Class<? extends Atributos>, ExtractorDeRasgos> porDefecto() {
        RasgosTecnologia tecnologia = new RasgosTecnologia();
        Map<Class<? extends Atributos>, ExtractorDeRasgos> mapa = new HashMap<>();
        for (Class<? extends Atributos> familia : List.of(AtributosCpu.class, AtributosMotherboard.class,
                AtributosRam.class, AtributosGpu.class, AtributosFuente.class, AtributosGabinete.class,
                AtributosCooler.class, AtributosAlmacenamiento.class, AtributosMiniPc.class)) {
            mapa.put(familia, tecnologia);
        }
        mapa.put(AtributosSuplemento.class, new RasgosSuplemento());
        mapa.put(AtributosPerfume.class, new RasgosPerfume());
        mapa.put(AtributosDesodorante.class, new RasgosDesodorante());
        mapa.put(AtributosCalzado.class, new RasgosCalzado());
        mapa.put(AtributosJuguete.class, new RasgosJuguete());
        mapa.put(AtributosCelular.class, new RasgosCelular());
        mapa.put(AtributosTelevisor.class, new RasgosTelevisor());
        mapa.put(AtributosHeladera.class, new RasgosHeladera());
        mapa.put(AtributosLavarropas.class, new RasgosLavarropas());
        mapa.put(AtributosElectro.class, new RasgosElectro());
        mapa.put(AtributosColchon.class, new RasgosColchon());
        mapa.put(AtributosPintura.class, new RasgosPintura());
        mapa.put(AtributosIluminacion.class, new RasgosIluminacion());
        return Map.copyOf(mapa);
    }

    static String categoria(Product p) {
        return slug(p.categoria());
    }

    static String slug(String valor) {
        return TextSimilarityIndex.normalizar(valor).trim().replaceAll("\\s+", "-");
    }

    static void categorico(String categoria, String atributo, String valor, Consumer<String> rasgos) {
        if (categoria.isEmpty()) return;
        String slug = slug(valor);
        if (slug.isEmpty() || CENTINELAS.contains(slug)) return;
        rasgos.accept(PREFIJO + categoria + ":" + atributo + ":" + slug);
    }

    static void enumerado(String categoria, String atributo, Enum<?> valor, Consumer<String> rasgos) {
        if (valor == null) return;
        categorico(categoria, atributo, valor.name().toLowerCase(Locale.ROOT).replace('_', '-'), rasgos);
    }

    static void numerico(String categoria, EscalaDeRasgos escala, double valor, Consumer<String> rasgos) {
        if (categoria.isEmpty()) return;
        escala.agregar(categoria, valor, rasgos);
    }
}
