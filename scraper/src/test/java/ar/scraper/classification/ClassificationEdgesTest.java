package ar.scraper.classification;

import ar.scraper.classification.RubroCatalogo.CategoriaRubro;
import ar.scraper.classification.RubroCatalogo.Rubro;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ClassificationEdgesTest {

    private static final List<Rubro> RUBROS = List.of(
            new Rubro("tecnologia", "Tecnología", 2, "USD_OFICIAL", 2, 0),
            new Rubro("indumentaria", "Indumentaria", 1, "IPC", 0, 3));
    private static final List<CategoriaRubro> FILAS = List.of(
            new CategoriaRubro("Remera", "", "indumentaria", false),
            new CategoriaRubro("Remera", "lisa", "indumentaria", false));

    @Test
    void footwearCategories() {
        for (String c : List.of("Zapatilla", "Zapatillas Running", "Botines", "Borcego", "Botas", "Ojotas",
                "Sneaker", "Sandalia", "Mocasin", "Zapato", "Pantufla")) {
            assertThat(CategoryGroups.esCalzado(c)).as(c).isTrue();
        }
        for (String c : List.of("Remera", "Bota", "Botin", "", "Pantalon")) {
            assertThat(CategoryGroups.esCalzado(c)).as(c).isFalse();
        }
        assertThat(CategoryGroups.esCalzado(null)).isFalse();
    }

    @Test
    void siteRegistryExposesTheDefaultRubro() {
        SiteRegistry r = SiteRegistry.forTesting(Map.of("s", new SiteRegistry.Sitio(
                "s", "s", "tiendanube", false, null, "config", false, "hogar")));
        assertThat(r.rubroPorDefecto("s")).isEqualTo("hogar");
    }

    @Test
    void catalogExposesItsTables() {
        RubroCatalogo c = new RubroCatalogo(RUBROS, FILAS, Map.of("Remera", "IPC"));

        assertThat(c.rubros()).extracting(Rubro::clave).containsExactly("indumentaria", "tecnologia");
        assertThat(c.filas()).containsExactlyInAnyOrderElementsOf(FILAS);
        assertThat(c.indicesPorCategoria()).containsExactly(Map.entry("Remera", "IPC"));
    }

    @Test
    void aForcedSiteStaysEvenWhenTheCategoryIsUnknownAndAStoredRubroExists() {
        SiteRegistry r = SiteRegistry.forTesting(Map.of("s", new SiteRegistry.Sitio(
                "s", "s", "tiendanube", false, "tecnologia", "config", false, null)));
        RubroResolver resolver = new RubroResolver(r, new RubroCatalogo(RUBROS, FILAS, Map.of()));

        assertThat(resolver.resolver("s", "Desconocida", "indumentaria")).isEqualTo("tecnologia");
        assertThat(resolver.resolver("s", "Remera", "")).as("category weight 3 beats forced 2").isEqualTo("indumentaria");
    }
}
