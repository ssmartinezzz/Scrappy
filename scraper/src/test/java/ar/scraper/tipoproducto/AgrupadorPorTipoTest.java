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
    @DisplayName("a store veto never turns an ambiguous entity into a match with the other cluster")
    void elVetoNoDesempata() {
        Product cuatroG = p("Naldo", CELULAR, "Celular Samsung Galaxy A16 4G 4 Gb 128 Gb", 600000);
        Product cincoG = p("Prestigio", CELULAR, "Celular Samsung Galaxy A16 5G 4 Gb 128 Gb", 446499);
        Product sinRed = p("Naldo", CELULAR, "Celular Samsung Galaxy A16 4/128 Gb", 399999);

        assertThat(juntos(sinRed, cincoG, cuatroG)).isFalse();
        assertThat(juntos(sinRed, cuatroG, cincoG)).isFalse();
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
        Product conRed = p("Oncity", CELULAR, S25_ULTRA + " 5G 256GB 12GB RAM", 2800000);
        Product sinRedCaro = p("Oncity", CELULAR, S25_ULTRA + " 12GB/256GB", 3500000);
        Product sinRedCercano = p("Oncity", CELULAR, S25_ULTRA + " 12GB/256GB Titanium Gray", 2850000);

        assertThat(juntos(conRed, sinRedCaro)).isFalse();
        assertThat(juntos(conRed, sinRedCercano)).isTrue();
    }

    @Test
    @DisplayName("offers of one entity spread over name groups move to the group that holds most of them, and nobody else moves")
    void reuneLaEntidadSinArrastrarAlResto() {
        Product venex = p("Venex", "Fuente", "Fuente Gigabyte P550SS 550W ICE 80 Plus Silver", 79990);
        Product maximus = p("Maximus", "Fuente", "Fuente 550W Gigabyte P550SS Ice 80 Plus Silver", 90400);
        Product gamer = p("Gamerfactory", "Fuente", "Fuente Gigabyte P550SS 550W ICE 80 Plus Silver", 82400);
        Product otra = p("Rockethard", "Fuente", "Fuente Gigabyte 550W 80 Plus Bronze P550B", 70000);

        List<List<Product>> reunidos = agrupador.reunir(List.of(List.of(venex, maximus), List.of(gamer, otra)));

        assertThat(venex.tipo()).isNotNull().isEqualTo(gamer.tipo()).isEqualTo(maximus.tipo());
        assertThat(reunidos).hasSize(2);
        assertThat(reunidos.get(0)).containsExactlyInAnyOrder(venex, maximus, gamer);
        assertThat(reunidos.get(1)).containsExactly(otra);
        assertThat(agrupador.reunir(reunidos)).isEqualTo(reunidos);
    }

    @Test
    @DisplayName("an entity leaves the group that holds an offer contradicting it and gathers in the clean one")
    void seReuneFueraDeLaContradiccion() {
        Product gt = p("Fullh4rd", "Fuente", "Fuente Thermaltake 750W Toughpower GT 80 Plus Gold", 180793);
        Product gf = p("Cetrogar", "Fuente", "Fuente Thermaltake 850W Toughpower GF A3 80 Plus Gold", 283299);
        Product otroGf = p("Rockethard", "Fuente", "Fuente Thermaltake 850W Toughpower GF A3 80 Plus Gold", 220522);

        assertThat(gf.tipo()).isNotNull().isEqualTo(otroGf.tipo()).isNotEqualTo(gt.tipo());
        assertThat(agrupador.reunir(List.of(List.of(gt, gf), List.of(otroGf)))).containsExactly(List.of(gt), List.of(otroGf, gf));
        assertThat(agrupador.reunir(List.of(List.of(gt, gf), List.of(gt, otroGf)))).containsExactly(List.of(gt, gf), List.of(gt, otroGf));
    }

    @Test
    @DisplayName("name groups without an entity are left as they are")
    void sinEntidadNoSeReune() {
        Product a = Product.builder().sitio("Venex").nombre("Remera lisa").precio(1).url("https://v/1").categoria("Remera").build();
        Product b = Product.builder().sitio("Equus").nombre("Remera lisa").precio(1).url("https://e/1").categoria("Remera").build();

        assertThat(agrupador.reunir(List.of(List.of(a), List.of(b)))).containsExactly(List.of(a), List.of(b));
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
