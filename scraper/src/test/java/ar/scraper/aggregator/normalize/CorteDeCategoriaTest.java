package ar.scraper.aggregator.normalize;

import ar.scraper.classification.CategoriasPartidas;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Categorías partidas")
@DisplayName("CorteDeCategoria — a mixed categoria is cut by the sub its rows already carry")
class CorteDeCategoriaTest {

    private static CorteDeCategoria.Resultado corte(String categoria, String sub, String nombre) {
        return CorteDeCategoria.aplicar(categoria, sub, nombre);
    }

    @Test
    @DisplayName("Celular keeps the phones and every accessory sub, or no sub, moves to Accesorio de Celular keeping its sub")
    void celular() {
        assertThat(corte("Celular", "Smartphone", "Samsung Galaxy A15 128GB").categoria()).isEqualTo("Celular");
        for (String sub : new String[]{"Funda", "Cargador", "Soporte", "Batería Externa", "Protector", "Cable", "Repuesto", ""}) {
            CorteDeCategoria.Resultado r = corte("Celular", sub, "Accesorio");
            assertThat(r.categoria()).as(sub).isEqualTo("Accesorio de Celular");
            assertThat(r.subCategoria()).isEqualTo(sub);
        }
    }

    @Test
    @DisplayName("Impresión: ink, toner and filament leave with their sub; printers and a row with no sub stay")
    void impresion() {
        for (String sub : new String[]{"tinta", "toner", "filamento"}) {
            CorteDeCategoria.Resultado r = corte("Impresión", sub, "Insumo");
            assertThat(r.categoria()).as(sub).isEqualTo("Insumo de Impresión");
            assertThat(r.subCategoria()).isEqualTo(sub);
        }
        for (String sub : new String[]{"impresora", "impresora 3d", ""}) {
            assertThat(corte("Impresión", sub, "Impresora").categoria()).as(sub).isEqualTo("Impresión");
        }
    }

    @Test
    @DisplayName("Reloj malla, Cooler pasta and Pequeño Electrodoméstico Accesorio y Repuesto move with an empty sub; their siblings stay")
    void singleKindCategories() {
        assertThat(corte("Reloj", "malla", "Correa Maledan Galaxy Watch")).isEqualTo(new CorteDeCategoria.Resultado("Correa de Reloj", ""));
        assertThat(corte("Reloj", "smartwatch", "Smartwatch Xiaomi").categoria()).isEqualTo("Reloj");
        assertThat(corte("Cooler", "pasta", "Pasta Térmica Corsair XTM60")).isEqualTo(new CorteDeCategoria.Resultado("Pasta Térmica", ""));
        assertThat(corte("Cooler", "líquida", "Cooler Líquido 240").categoria()).isEqualTo("Cooler");
        assertThat(corte("Pequeño Electrodoméstico", "Accesorio y Repuesto", "Repuesto Jarra")).isEqualTo(
                new CorteDeCategoria.Resultado("Repuesto de Electrodoméstico", ""));
        assertThat(corte("Pequeño Electrodoméstico", "Cafetera", "Cafetera Oster").categoria()).isEqualTo("Pequeño Electrodoméstico");
    }

    @Test
    @DisplayName("TV y Audio Soporte moves only when the name says TV; a microphone arm or a Starlink stand stays")
    void soporteTv() {
        assertThat(corte("TV y Audio", "Soporte", "Soporte para TV de 32-70\" fijo en pared").categoria()).isEqualTo("Soporte TV");
        assertThat(corte("TV y Audio", "Soporte", "Soporte Tv Led Movil Tagwood").categoria()).isEqualTo("Soporte TV");
        assertThat(corte("TV y Audio", "Soporte", "Soporte de pared para televisor Samsung").categoria()).isEqualTo("Soporte TV");
        assertThat(corte("TV y Audio", "Soporte", "Soporte para Antena Starlink V4").categoria()).isEqualTo("TV y Audio");
        assertThat(corte("TV y Audio", "Soporte", "Bandeja para DVD o TVBOX en la pared").categoria()).isEqualTo("TV y Audio");
        assertThat(corte("TV y Audio", "Soporte", "Brazo soporte p/microfono").categoria()).isEqualTo("TV y Audio");
        assertThat(corte("TV y Audio", "Televisor", "Smart TV 50 pulgadas").categoria()).isEqualTo("TV y Audio");
    }

    @Test
    @DisplayName("a category outside the six, a null sub and a null name pass through untouched")
    void passThrough() {
        assertThat(corte("Cable", "usb", "Cable USB")).isEqualTo(new CorteDeCategoria.Resultado("Cable", "usb"));
        assertThat(corte("Celular", null, null).categoria()).isEqualTo("Accesorio de Celular");
        assertThat(corte("TV y Audio", "Soporte", null).categoria()).isEqualTo("TV y Audio");
        assertThat(corte(null, null, "x").categoria()).isNull();
    }

    @Test
    @DisplayName("every destination has an origin the model must not send it back to, and none is its own origin")
    void guardMapIsCompleteAndOneWay() {
        assertThat(CategoriasPartidas.destinos()).hasSize(49);
        for (String destino : CategoriasPartidas.destinos()) {
            assertThat(CategoriasPartidas.esDestino(destino)).isTrue();
            assertThat(CategoriasPartidas.volveriaAlOrigen(destino, destino)).isFalse();
        }
        assertThat(CategoriasPartidas.volveriaAlOrigen("Accesorio de Celular", "Celular")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Celular", "Accesorio de Celular")).isFalse();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Funda", "Celular")).isFalse();
        assertThat(CategoriasPartidas.volveriaAlOrigen(null, null)).isFalse();
    }
}
