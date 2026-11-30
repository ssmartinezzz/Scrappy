package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category classification")
@DisplayName("Phone accessories, Apple ecosystem, kitchenware, baby gear and collectibles — remaining branches")
class PhoneAndSpecialFamiliesBranchesTest {

    private static String run(FamiliaClassifier classifier, String nombre) {
        return classifier.clasificar(TextoClasificable.de(nombre));
    }

    private final AccesorioDeTelefonoClassifier phone = new AccesorioDeTelefonoClassifier();

    @Test
    void aMainsOrBatteryVoltageVetoesUnlessAPhoneConnectorIsNamed() {
        assertThat(run(phone, "Power Bank 12v Salida Auto Arranque 20000 mAh")).isEmpty();
        assertThat(run(phone, "Power Bank 12v Usb Celular 20000 mAh")).isEqualTo("Celular");
    }

    @Test
    void aWatchDockIsNotAPhoneChargerUnlessAPhoneIsNamedToo() {
        assertThat(run(phone, "Cargador Inalámbrico Magnético Qi Para Iwatch")).isEmpty();
        assertThat(run(phone, "Cargador Inalámbrico Magnético Qi Para Iwatch Y Iphone")).isEqualTo("Celular");
        assertThat(run(phone, "Cargador Inalámbrico Magnético Qi Para Iwatch Y Celular")).isEqualTo("Celular");
    }

    @Test
    void aChargerQuotedInMahIsAPowerBankEvenWithoutThePowerBankWords() {
        assertThat(run(phone, "Cargador Externo 10000 mAh Usb-C Slim")).isEqualTo("Celular");
        assertThat(run(phone, "Cargador Externo Slim")).isEmpty();
    }

    @Test
    void theNounThatComesFirstDecidesBetweenAChargerAndACable() {
        assertThat(run(phone, "Cargador Usb-C 25W Con Cable Samsung")).isEqualTo("Celular");
        assertThat(run(phone, "Cable Cargador Usb-C 25W Dehuka 2m")).isEmpty();
        assertThat(run(phone, "Cargador Con Cable Usb-C Power Bank 10000 mAh")).isEqualTo("Celular");
        assertThat(run(phone, "Power Bank Con Cable Y Cargador Usb-C 10000 mAh")).isEqualTo("Celular");
    }

    @Test
    void anAppleWatchStrapNeedsTheWatchNamedOrACaseSize() {
        EcosistemaAppleClassifier apple = new EcosistemaAppleClassifier();
        assertThat(run(apple, "Correa Silicona Apple Watch Series 9")).isEqualTo("Accesorio Apple");
        assertThat(run(apple, "Banda Elástica Deportiva Caja de 41mm")).isEqualTo("Accesorio Apple");
        assertThat(run(apple, "Correa De Cuero Para Reloj Casio")).isEmpty();
    }

    @Test
    void kitchenwareNeedsAKitchenSignal() {
        BazarCocinaClassifier bazar = new BazarCocinaClassifier();
        assertThat(run(bazar, "Recipiente Hermético De Vidrio 1 Litro")).isEqualTo("Bazar");
        assertThat(run(bazar, "Envase Plástico Industrial 20 Litros")).isEmpty();
        assertThat(run(bazar, "Set Tramontina Fuente Asadera 3 Piezas")).isEqualTo("Bazar");
        assertThat(run(bazar, "Fuente Asadera Rectangular Oxford")).isEqualTo("Bazar");
        assertThat(run(bazar, "Fuente De Agua Para Jardín Decorativa")).isEmpty();
    }

    @Test
    void aStrollerNeedsABabyWord() {
        BebeClassifier bebe = new BebeClassifier();
        assertThat(run(bebe, "Coche Paseo Bebé Plegable Reversible")).isEqualTo("Artículo de Bebé");
        assertThat(run(bebe, "Coche Deportivo A Escala Control Remoto")).isEmpty();
    }

    @Test
    void aFranchiseOnlyMakesATradingCardWithACardWord() {
        ColeccionablesClassifier c = new ColeccionablesClassifier();
        assertThat(run(c, "Pokemon Booster Pack Escarlata Y Violeta")).isEqualTo("TCG");
        assertThat(run(c, "Pokemon Starter Deck Fuego")).isEqualTo("TCG");
        assertThat(run(c, "Taza Pokemon Pikachu Cerámica")).isEmpty();
    }

    @Test
    void aConsoleModelNamedFirstIsAConsole() {
        GamingClassifier g = new GamingClassifier();
        assertThat(run(g, "Xbox Series X 1tb Negra Consola")).isEqualTo("Consola");
        assertThat(run(g, "Cable Hdmi Para Xbox Series X")).isEqualTo("Accesorio Gaming");
    }

    @Test
    void paintAndProfilesNeedTheirQualifier() {
        ConstruccionClassifier c = new ConstruccionClassifier();
        assertThat(run(c, "Aerosol Esmalte Sintético Brillante Negro 400 Ml")).isEqualTo("Pintura");
        assertThat(run(c, "Aerosol Lubricante Multiuso 400 Ml")).isEmpty();
        assertThat(run(c, "Solera Perfil Acero 35 x 3 mm 6 Metros")).isEqualTo("Perfilería");
        assertThat(run(c, "Solera Plato Ducha")).isEmpty();
    }

    @Test
    void aliasesAreExposedAndLookedUpCaseInsensitively() {
        assertThat(CategoryAliases.todos()).containsEntry("porta", "Otros");
        assertThat(CategoryAliases.canonical(" PORTA ")).isEqualTo("Otros");
        assertThat(CategoryAliases.canonical("")).isNull();
        assertThat(CategoryAliases.canonical("sin alias conocido")).isNull();
    }

    @Test
    void remainingBranchesOfOtherFamilies() {
        assertThat(run(new CalzadoClassifier(), "Timberland Premium 6 Inch Boot Hombre")).isEqualTo("Borcego");
        assertThat(run(new CalzadoPorModeloClassifier(), "Zapatillas Lifestyle Casual Mujer")).isEqualTo("Zapatilla Urbana");
        assertThat(run(new FitnessClassifier(), "Barra Atlética Hierro 1.80 Con Tope")).isEqualTo("Pesas");
        assertThat(run(new FitnessClassifier(), "Colchoneta Yoga Pilates 10mm Antideslizante")).isEqualTo("Accesorio de Fitness");
        assertThat(run(new FitnessClassifier(), "Colchoneta Inflable Camping Yoga")).isEmpty();
        assertThat(run(new TextilDecoClassifier(), "Reloj De Pared Decorativo Vintage Madera")).isEqualTo("Decoración");
        assertThat(new PackQuantityDetector().detectar("Ropa Interior 5 Prendas Hombre", "")).isEqualTo(5);
        assertThat(new PackQuantityDetector().detectar("Conjunto Deportivo 3 Piezas", "")).isEqualTo(3);
        assertThat(run(new TechClassifier(), "Conector Rj45 Cat6 Ficha Macho 10 Unidades")).isEqualTo("Networking");
    }
}
