package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import ar.scraper.model.AgrupadorDeOfertas;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation")
@Feature("Grouping")
@Story("Entities that only omit what the other states are grouped together")
@DisplayName("AgrupadorPorTipo - absorcion de entidades compatibles")
class AgrupadorPorTipoTest {

    private static final RegistroDeResolutoresDeTipo REGISTRO = RegistroDeResolutoresDeTipo.porDefecto();
    private static final String CELULAR = "Celular";
    private static final String S25_ULTRA = "Celular Samsung Galaxy S25 Ultra";

    private final AgrupadorPorTipo agrupador = new AgrupadorPorTipo();

    private static Product p(String sitio, String categoria, String nombre, double precio) {
        return REGISTRO.conTipo(Product.builder()
                .sitio(sitio).nombre(nombre).precio(precio).url("https://" + sitio + "/" + nombre)
                .categoria(categoria).subCategoria(categoria.equals(CELULAR) ? "Smartphone" : "").marca(nombre.contains("Samsung") ? "Samsung" : "").rubro("tecnologia").build());
    }

    private Set<Set<String>> particion(List<Product> productos) {
        return agrupador.repartir(productos).porTipo().stream()
                .map(g -> g.stream().map(Product::url).collect(Collectors.toSet()))
                .collect(Collectors.toSet());
    }

    private boolean juntos(Product a, Product b, Product... resto) {
        List<Product> todos = new ArrayList<>(List.of(a, b));
        todos.addAll(List.of(resto));
        return particion(todos).stream().anyMatch(g -> g.contains(a.url()) && g.contains(b.url()));
    }

    @Test
    @DisplayName("joins an offer that omits the network with the one that states it")
    void unaOmisionSeUne() {
        Product conRed = p("Oncity", CELULAR, S25_ULTRA + " 6.9 5G 256GB 12GB RAM", 2849999);
        Product sinRed = p("Cetrogar", CELULAR, S25_ULTRA + " 12/256GB Titanium Gray", 2799999);

        assertThat(juntos(conRed, sinRed)).isTrue();
    }

    @Test
    @DisplayName("never joins two entities that state different values of the same facet")
    void unaContradiccionNuncaSeUne() {
        Product cuatroG = p("Oncity", CELULAR, "Celular Samsung Galaxy A16 4G 4 Gb 128 Gb", 379999);
        Product cincoG = p("Cetrogar", CELULAR, "Celular Samsung Galaxy A16 5G 4 Gb 128 Gb", 399999);

        assertThat(juntos(cuatroG, cincoG)).isFalse();
    }

    @Test
    @DisplayName("never joins across a variant word, even when the rest is shared")
    void unaPalabraDeVarianteNuncaSeUne() {
        Product pro = p("Venex", "Mouse", "Mouse Razer Viper V3 PRO Wireless Black", 280100);
        Product comun = p("Compragamer", "Mouse", "Mouse Razer Viper V3 Wireless Black", 124999);

        assertThat(juntos(pro, comun)).isFalse();
    }

    @Test
    @DisplayName("an entity compatible with two clusters stays alone")
    void unaAmbiguaSeQuedaSola() {
        Product cuatroG = p("Oncity", CELULAR, "Celular Samsung Galaxy A16 4G 4 Gb 128 Gb", 379999);
        Product cincoG = p("Cetrogar", CELULAR, "Celular Samsung Galaxy A16 5G 4 Gb 128 Gb", 399999);
        Product sinRed = p("Fravega", CELULAR, "Celular Samsung Galaxy A16 4GB 128GB", 389999);

        assertThat(juntos(sinRed, cuatroG, cincoG)).isFalse();
        assertThat(juntos(sinRed, cincoG, cuatroG)).isFalse();
    }

    @Test
    @DisplayName("the partition does not depend on the input order")
    void invarianteAlOrden() {
        List<Product> productos = new ArrayList<>(List.of(
                p("Oncity", CELULAR, S25_ULTRA + " 6.9 5G 256GB 12GB RAM", 2849999),
                p("Cetrogar", CELULAR, S25_ULTRA + " 12/256GB Titanium Gray", 2799999),
                p("Fravega", CELULAR, S25_ULTRA + " 256GB NEGRO", 2799999),
                p("Oncity", CELULAR, "Celular Samsung Galaxy A16 4G 4 Gb 128 Gb", 379999),
                p("Cetrogar", CELULAR, "Celular Samsung Galaxy A16 5G 4 Gb 128 Gb", 399999),
                p("Fravega", CELULAR, "Celular Samsung Galaxy A16 4GB 128GB", 389999),
                p("Venex", "Mouse", "Mouse Razer Viper V3 PRO Wireless Black", 280100),
                p("Compragamer", "Mouse", "Mouse Razer Viper V3 Wireless Black", 124999)));
        Set<Set<String>> esperado = particion(productos);

        Set<Set<Set<String>>> distintas = new HashSet<>();
        for (long semilla = 1; semilla <= 25; semilla++) {
            List<Product> barajados = new ArrayList<>(productos);
            Collections.shuffle(barajados, new Random(semilla));
            distintas.add(particion(barajados));
        }

        assertThat(distintas).containsExactly(esperado);
    }

    @Test
    @DisplayName("a store listing both entities at very different prices vetoes the join")
    void laMismaTiendaVeta() {
        Product conRgb = p("Venex", "RAM", "Memoria RAM Kingston Fury Beast DDR4 32GB 3200MHz Black RGB CL16", 200000);
        Product sinRgb = p("Venex", "RAM", "Memoria RAM Kingston Fury Beast DDR4 32GB 3200MHz Negra CL16", 100000);
        Product conRgbCercano = p("Venex", "RAM", "Memoria RAM Kingston Fury Beast DDR4 32GB 3200MHz Black RGB", 105000);

        assertThat(juntos(conRgb, sinRgb)).isFalse();
        assertThat(juntos(conRgbCercano, sinRgb)).isTrue();
    }

    @Test
    @DisplayName("a family that opted out keeps the old path and produces no entity group")
    void unaFamiliaSinAgrupacionVaPorElCaminoViejo() {
        Product a = p("Venex", "Teclado", "Teclado Logitech G213 Prodigy Espanol RGB", 68999);
        Product b = p("Fullh4rd", "Teclado", "TECLADO GAMER LOGITECH G213 PRODIGY 920-008084", 70000);

        AgrupadorDeOfertas.Reparto reparto = agrupador.repartir(List.of(a, b));

        assertThat(reparto.porTipo()).isEmpty();
        assertThat(reparto.sinTipo()).containsExactlyInAnyOrder(a, b);
    }

    @Test
    @DisplayName("an offer without entity goes to the old path")
    void sinEntidadVaPorElCaminoViejo() {
        Product sinTipo = Product.builder().sitio("Venex").nombre("Algo raro").precio(1).url("https://v/x")
                .categoria("Mouse").rubro("tecnologia").build();

        AgrupadorDeOfertas.Reparto reparto = agrupador.repartir(List.of(sinTipo));

        assertThat(reparto.porTipo()).isEmpty();
        assertThat(reparto.sinTipo()).containsExactly(sinTipo);
    }
}
