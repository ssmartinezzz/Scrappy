package ar.scraper.atributos;

import ar.scraper.aggregator.normalize.GarmentTaxonomy;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosJuguete;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosJuguete — franchise named in the product name, one vocabulary with the TCG list")
class ExtractorDeAtributosJugueteTest {

    private final ExtractorDeAtributosJuguete extractor = new ExtractorDeAtributosJuguete();

    private Object extraer(String categoria, String nombre) {
        return extractor.extraer(Product.builder().sitio("Sitio").nombre(nombre)
                .url("https://x.test/" + nombre).categoria(categoria).rubro("juguetes").build());
    }

    @Test
    @DisplayName("covers the six toy categorias only")
    void categorias() {
        assertThat(extractor.categorias()).isEqualTo(AtributosJuguete.CATEGORIAS);
    }

    @Test
    @DisplayName("a franchise named in the name is extracted, with and without accents")
    void franquiciaDelNombre() {
        assertThat(extraer("TCG", "Pokémon TCG Booster Pack")).isEqualTo(new AtributosJuguete("Pokémon"));
        assertThat(extraer("Figura Coleccionable", "Funko Pop! Star Wars Darth Vader"))
                .isEqualTo(new AtributosJuguete("Star Wars"));
        assertThat(extraer("Peluche", "Peluche Stitch 30 cm")).isEqualTo(new AtributosJuguete("Disney"));
        assertThat(extraer("Juguete", "Pista Patrulla Canina")).isEqualTo(new AtributosJuguete("Paw Patrol"));
        assertThat(extraer("Juguete", "El Señor de los Anillos Figura")).isEqualTo(new AtributosJuguete("El Señor de los Anillos"));
    }

    @Test
    @DisplayName("a character maps to its franchise only when the name says the character")
    void personajes() {
        assertThat(FranquiciaDeJuguete.de("Muñeco Spiderman Articulado")).isEqualTo("Marvel");
        assertThat(FranquiciaDeJuguete.de("Batman Auto")).isEqualTo("DC Comics");
        assertThat(FranquiciaDeJuguete.de("Muñeca Elsa Cantora")).isEmpty();
        assertThat(FranquiciaDeJuguete.de("Muñeco Woody Vaquero")).isEmpty();
    }

    @Test
    @DisplayName("a word that merely starts with a keyword does not match")
    void limitesDePalabra() {
        assertThat(FranquiciaDeJuguete.de("Muñeco Mariano 30 cm")).isEmpty();
        assertThat(FranquiciaDeJuguete.de("Dolce Bambino Piano")).isEmpty();
        assertThat(FranquiciaDeJuguete.de("Auto Sonico Control Remoto")).isEmpty();
    }

    @Test
    @DisplayName("a toy with no franchise, a blank name and a null name abstain")
    void abstencion() {
        assertThat(extraer("Juguete", "Pelota Inflable Rayada")).isEqualTo(new AtributosJuguete(""));
        assertThat(FranquiciaDeJuguete.de("   ")).isEmpty();
        assertThat(FranquiciaDeJuguete.de(null)).isEmpty();
    }

    @Test
    @DisplayName("every KW_TCG_FRANQUICIA keyword resolves to a franchise name: the TCG list stays the single owner")
    void tcgSigueSiendoLaFuente() {
        Arrays.stream(GarmentTaxonomy.KW_TCG_FRANQUICIA).forEach(keyword ->
                assertThat(FranquiciaDeJuguete.de(keyword.strip() + " cartas")).as(keyword).isNotEmpty());
        assertThat(FranquiciaDeJuguete.vocabularioCompleto()).contains("Pokémon", "Dragon Ball", "Magic: The Gathering",
                "Lorcana", "Yu-Gi-Oh!", "One Piece", "Digimon");
    }
}
