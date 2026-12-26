package ar.scraper.atributos;

import ar.scraper.atributos.TaxonomiaDeSuplementos.SubtipoSuplemento;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TaxonomiaDeSuplementos — one subtype or none, from real catalog names")
class TaxonomiaDeSuplementosTest {

    private static final String RUBRO = "suplementos";

    @Test
    @DisplayName("nine groups in the builder order, no type name carries a comma")
    void gruposYOrden() {
        assertThat(TaxonomiaDeSuplementos.SUPLEMENTO_SUBTIPOS).extracting(SubtipoSuplemento::grupo)
                .doesNotContainNull()
                .containsSubsequence("Proteína", "Fuerza", "Energía", "Recuperación", "Definición", "Salud",
                        "Snacks", "Siropes y untables", "Cocina");
        assertThat(TaxonomiaDeSuplementos.subtipos()).hasSize(43)
                .startsWith("Proteína en Polvo", "Proteína Vegana", "Gainer", "Bebida Proteica")
                .endsWith("Pancake / Waffle", "Fideos / Arroz", "Harinas y Granola")
                .allSatisfy(tipo -> assertThat(tipo).doesNotContain(","));
    }

    @Test
    @DisplayName("the outfit combo keeps the surviving slots it had and gains none")
    void tiposDelOutfit() {
        assertThat(TaxonomiaDeSuplementos.TIPOS_COMBO_OUTFIT).containsExactlyInAnyOrder(
                "Proteína en Polvo", "Barra Proteica", "Pancake / Waffle", "Creatina", "BCAA", "Pre-Workout",
                "Gainer", "Colágeno", "Quemador", "Vitamina C", "Multivitamínico", "Vitamina D", "Omega 3",
                "Complejo B", "Zinc", "Magnesio", "Maple / Sirope");
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource(delimiter = '|', textBlock = """
            Proteína en Polvo|Proteína|ENA Whey Protein TrueMade 1 LB
            Proteína Vegana|Proteína Vegetal|STAR NUTRITION JUST PLANT 2 LBS
            Gainer|Gainer|XTRENGHT Nitrogain 1.5 KG
            Gainer|Proteína|Suplemento En Polvo Bsn True-mass 1200 Proteína En Bolsa De 4.65kg
            Bebida Proteica|Proteína|OPTIMUM NUTRITION Gold Protein Shake 1 unid de 325ml
            Creatina|Creatina|ENA Creatina Micronizada 300 GRS
            Óxido Nítrico|Suplemento|STAR NUTRITION L-Citrulline x 300grs
            Testosterona y ZMA|Suplemento|ENA ZMA 60 CAPS
            Beta Alanina|Suplemento|ENA Beta Alanine 60 Tabs
            Pre-Workout|Otros|Ena Pre War Energizante Pre Entrenamiento 400g - Lemonade
            Geles|Suplemento|GENTECH Iron Gel 6 Unidades 20g c/u
            Cafeína|Suplemento|ENA Cafeina 60 CAPS
            Carbohidratos|Otros|STAR NUTRITION Just Carbs 1kg
            BCAA|BCAA|OPTIMUM NUTRITION Amino Energy 270g
            Magnesio|Magnesio|FLINT Citrato de Magnesio 60 Cápsulas - Máxima Absorción
            Hidratación|Alimentos|NUTREMAX Hydromax Sport Drink 600 gr
            Glutamina|Suplemento|ENA Glutamina 300 GRS
            Descanso|Suplemento|DIABLA Blend Calm 200g
            Quemador|Quemadores|MuscleTech Hydroxycut Hardcore Elite 110 Cápsulas
            Carnitina|Otros|XTRENGHT L-Carnitine 90 CAPS
            Colágeno|Colágeno|ENA Truemade Pure Collagen 360 GRS
            Omega 3|Suplemento|FRAMINGHAM PHARMA Caps Krill Aceite de krill 40 Cápsulas blandas
            Antioxidantes|Suplemento|ENA Resveratrol 250mg 60 cápsulas
            Complejo B|Vitaminas|GOLD NUTRITION Complex B 60 Cápsulas
            Vitamina D|Vitaminas|NATULIV Vitamina D 60 cápsulas
            Vitamina C|Vitaminas|STAR NUTRITION Vitamin C 60 Caps
            Multivitamínico|Otros|UNIVERSAL Animal Pak Powder 383GR
            Digestión|Otros|NATURE'S BOUNTY Probióticos Acidophilus 120 Tabletas
            Foco|Suplemento|LEGUILAB Brain Focus 60 Cápsulas
            Zinc|Suplemento|LEGUILAB Bisglicinato de Zinc 60 Cápsulas
            Barra Proteica|Barra Proteica|GENTECH Iron Bar 12 Unidades
            Alfajor Proteico|Alimentos|Alfajor Proteico Day By Day Sin Azúcar Negro X12 U.
            Cupcakes y Budines|Proteína|GRANGER Cupcake Proteico 360g
            Cookies Proteicas|Alimentos|GRANGER Cookies Proteica con Chips Chocolate 220g Sin Gluten
            Omelette Proteico|Alimentos|GRANGER Omelette Proteico 350g
            Frutos Secos|Alimentos|BLUE DIAMOND Almendras Ahumadas 454g
            Pasta de Maní|Alimentos|HARDY Pasta de Maní 380g
            Miel / Endulzante|Alimentos|PURE VIA Stevia 250g
            Salsas y Aderezos|Alimentos|MRS TASTE Mayonesa Zero Calorías 350 g
            Salsas y Aderezos|Alimentos|MRS TASTE Ketchup Zero Calorías 350 g
            Maple / Sirope|Alimentos|MRS TASTE Caramelo Zero Calorías 335 g
            Mermelada / Dulce|Alimentos|MRS TASTE Dulce de Leche Zero Calorías 335 g
            Pancake / Waffle|Pancake Proteico|GRANGER Pancake Keto & Waffles 200g
            Fideos / Arroz|Alimentos|MASSA FIT Arroz cero calorías - Konjac x 200 grs
            Harinas y Granola|Alimentos|BLUE DIAMOND Harina de Almendras
            """)
    @DisplayName("each type is read from a real name")
    void unNombrePorTipo(String tipo, String categoria, String nombre) {
        assertThat(clasificar(categoria, nombre)).isEqualTo(tipo);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Guitarra Electrica Newen St White Strato Blanco Mango Roaested Maple F0941333071",
            "Cable Cargador Pudding Series Baseus 100w Usb-c a Usb-c 2m",
            "Keycaps HyperX Pudding PBT Doble Disparo 104",
            "Cartuchera Skora Escolar Canopla de Dos Pisos Kawaii Muffin",
            "Botella Mezcladora Dehuka 650ml Fucsia - Shaker Para Proteínas - Gym Y Suplementos Deportivos",
            "Vaso Shaker Gold Nutrition Blanco",
            "Super Mario Taza Térmica - Heat Change Mug - 350ml",
            "COOKIES THE BEATLES APPLE RECORDS COOKIE JAR - Jarrón para Galletitas",
            "Bowl Porta Cereal Para Snack Antivuelco Rosa Loopi",
            "Dispensador De Cereal Doble M+Design",
            "Plancha Dos Quemadores Nordic Ware 10230AMZ Aluminio Antiadherente Negro",
            "Kevingston nomade  EDT de 50 + Deo 160 ML",
            "Princesas Carroza Encantada Muñeca con Carroza con Luces y Sonidos",
            "PRO TAN Overnight Color Spray 250cc + Esponja. Tinte Competicion - Fisicoculturismo"
    })
    @DisplayName("merchandise and household goods get no type")
    void vetos(String nombre) {
        assertThat(clasificar("Alimentos", nombre)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Combo Creatina ON 300grs + Proteina Bsn Syntha-6 1.4lbs",
            "Combo ON Creatina Sin Sabor 300grs +  Glutamina Powder 300grs",
            "Suplemento ON Whey Protein Double Rich Chocolate  1.5lb + Creatina Micrized 300gr",
            "Combo GSW 1.5 lb + Creatina + Amino  Energy",
            "Suplemento Natier Citrato de Magnesio 50 u.+ Citrato de Potasio 50 u."
    })
    @DisplayName("combos of different products get no type")
    void combos(String nombre) {
        assertThat(clasificar("Creatina", nombre)).isEmpty();
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource(delimiter = '|', textBlock = """
            Creatina|Creatina|Combo ON Creatinas180 servs  3 unid
            BCAA|BCAA|Combo x2 Amino Energy ON - Aminoácidos 270 Grs
            Proteína en Polvo|Proteína|Combo Gold Standard 100% Whey  1.5 lb 2 unid
            Creatina|Creatina|Creatina + Magnesio Ena X 225grs Sabor Limón Sin Gluten Con Scoop Limonada
            Colágeno|Colágeno|GOLD NUTRITION Collagen Hidrolized + Ac. Hialurónico + Q10 + Vit C 20
            Creatina|Creatina|BULL BAR Creatina monohidrato 300g + Scoop 5g
            """)
    @DisplayName("multipacks and single tubs with mixed ingredients keep their type")
    void multipacks(String tipo, String categoria, String nombre) {
        assertThat(clasificar(categoria, nombre)).isEqualTo(tipo);
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource(delimiter = '|', textBlock = """
            Proteína Vegana|Proteína Vegetal|Vegetal Protein Isolate 2lbs 100% B12 Gold Nutrition Vegan Sabor Coco
            Proteína en Polvo|Proteína|Mervick Whey Protein 80% Proteína + BCAA + Glutamina 5LB (75 Dosis)
            Proteína en Polvo|Alimentos|Nutrex Muscle Infusion Blend X 2 Lb Sabor Vainilla Vainilla
            Proteína en Polvo|Proteína|DULCE DE LECHE BUT FOR REAL - PROTEIN 2 LB
            Mermelada / Dulce|Proteína|Dulce de Leche Protein Zero 400 g
            Barra Proteica|Proteína|B3ST Barras Proteicas 60g Alta Fibra Pack x10 unid 20G PROTEINA
            Barra Proteica|Barra Proteica|Barras Proteicas Entrenuts X10 Unidades Sabor Chocolate Mani
            Magnesio|Magnesio|NATULIV Magnesio Plus Zinc Vitamina B6 30 Capsulas Sin Tacc
            Geles|Suplemento|Iron Gel BCAA AFA x 6
            """)
    @DisplayName("the leading noun wins over flavours and secondary ingredients")
    void sustantivoLider(String tipo, String categoria, String nombre) {
        assertThat(clasificar(categoria, nombre)).isEqualTo(tipo);
    }

    @Test
    @DisplayName("categoria Otros is read only for the supplement rubro")
    void otrosSoloConRubroSuplementos() {
        String nombre = "ENA Ultra Mass 1500 GRS";
        assertThat(TaxonomiaDeSuplementos.clasificar(nombre, "Otros", RUBRO)).isEqualTo("Gainer");
        assertThat(TaxonomiaDeSuplementos.clasificar(nombre, "Otros", "indumentaria")).isEmpty();
        assertThat(TaxonomiaDeSuplementos.clasificar(nombre, "Otros", null)).isEmpty();
    }

    private static String clasificar(String categoria, String nombre) {
        return TaxonomiaDeSuplementos.clasificar(nombre, categoria, RUBRO);
    }
}
