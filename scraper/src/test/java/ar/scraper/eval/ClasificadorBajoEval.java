package ar.scraper.eval;

import ar.scraper.aggregator.NormalizerService;
import ar.scraper.aggregator.normalize.CategoryClassifier;
import ar.scraper.aggregator.normalize.GenderResolver;
import ar.scraper.aggregator.normalize.GymratTagger;
import ar.scraper.aggregator.normalize.PackQuantityDetector;
import ar.scraper.aggregator.normalize.SizeNormalizer;
import ar.scraper.aggregator.normalize.SportResolver;
import ar.scraper.aggregator.normalize.SubcategoryResolver;
import ar.scraper.catalog.SitioCategoriaPort;
import ar.scraper.classification.BrandExtractor;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.model.Product;
import ar.scraper.model.SitioCategoriaNodo;
import ar.scraper.testsupport.TestRubros;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class ClasificadorBajoEval {

    private final NormalizerService normalizer;

    ClasificadorBajoEval(List<CasoEval> casos) {
        Map<String, SiteRegistry.Sitio> sitios = new HashMap<>();
        casos.forEach(c -> sitios.put(c.sitioKey(), new SiteRegistry.Sitio(c.sitio(), c.sitioKey(), "tiendanube",
                false, c.rubroForzado(), "config", false, c.rubroPorDefecto())));
        SiteRegistry registry = SiteRegistry.forTesting(sitios);
        normalizer = new NormalizerService(new PackQuantityDetector(), new CategoryClassifier(), new BrandExtractor(),
                new GenderResolver(), new SizeNormalizer(), new SubcategoryResolver(), TestRubros.resolver(registry),
                new GymratTagger(), new SportResolver(), registry, new ArbolCongelado(casos));
    }

    List<Product> comoScrape(List<CasoEval> casos) {
        return normalizer.normalizar(casos.stream()
                .map(c -> Product.builder().sitio(c.sitio()).nombre(c.nombre()).url(c.url())
                        .categoria(StringUtils.defaultString(c.hoja())).sitioCategoriaOrigenId(c.origenId()).build())
                .toList());
    }

    List<Product> renormalizar(List<Product> guardados) {
        return normalizer.normalizar(guardados);
    }

    private record ArbolCongelado(List<CasoEval> casos) implements SitioCategoriaPort {

        @Override
        public int upsertArbol(String sitio, List<SitioCategoriaNodo> arbol) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<Integer, String> categoriaPorOrigen(String sitio) {
            return porOrigen(sitio, CasoEval::hojaCategoria);
        }

        @Override
        public Map<Integer, String> subCategoriaPorOrigen(String sitio) {
            return porOrigen(sitio, CasoEval::hojaSub);
        }

        @Override
        public Map<Integer, String> rutaPorOrigen(String sitio) {
            return porOrigen(sitio, CasoEval::ruta);
        }

        private Map<Integer, String> porOrigen(String sitio, Function<CasoEval, String> campo) {
            Map<Integer, String> valores = new HashMap<>();
            casos.stream()
                    .filter(c -> sitio.equals(c.sitio()) && c.origenId() != null && campo.apply(c) != null)
                    .forEach(c -> valores.put(c.origenId(), campo.apply(c)));
            return valores;
        }
    }
}
