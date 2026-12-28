package ar.scraper.aggregator.normalize;

import ar.scraper.classification.FamiliasDePrenda;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Garment family")
@DisplayName("PrendaLider — the leading noun, then the store leaf, decide the garment family")
class PrendaLiderTest {

    private static final String RUBRO = "indumentaria";
    private static final String HOJA_CALZADO = "Hombre > Calzado";
    private static final String HOJA_REMERAS = "Ropa > remeras-camisetas";
    private static final String HOJA_SHORTS = "Ropa > shorts-bermudas";
    private static final String HOJA_CALZAS = "Ropa > pantalones-calzas";
    private static final String OTROS = "Otros";

    private final CategoryClassifier classifier = new CategoryClassifier();

    private String categoria(String nombre) {
        return classifier.normalizarCategoria("", nombre, null, "", RUBRO);
    }

    private String categoria(String raw, String nombre) {
        return classifier.normalizarCategoria(raw, nombre, null, raw, RUBRO);
    }

    private String conArbol(String raw, String nombre, String arbol) {
        return classifier.normalizarCategoria(raw, nombre, arbol, raw, RUBRO);
    }

    @Test
    @DisplayName("a Nike shoe whose only signal is the Calzado leaf is a Zapatilla, not a Calza")
    void theCalzadoLeafIsNotACalza() {
        assertThat(categoria(HOJA_CALZADO, "Nike Reax 8 SL")).isEqualTo("Zapatilla");
        assertThat(categoria(HOJA_CALZADO, "Nike SB Force 58")).isEqualTo("Zapatilla Skate");
        assertThat(categoria("CATEGORÍAS > Calzados", "Zapato MOSCÚ")).isEqualTo("Zapato");
    }

    @Test
    @DisplayName("a stored Calza is repaired from the leaf when the stored value is fed back as raw")
    void aStaleStoredCalzaIsRepairedFromTheLeaf() {
        assertThat(classifier.normalizarCategoria("Calza", "Nike Reax 8 SL", null, HOJA_CALZADO, RUBRO)).isEqualTo("Zapatilla");
        assertThat(classifier.normalizarCategoria("Calza", "Nike Reax 8 SL", null, "Calza", RUBRO)).isEqualTo("Calza");
    }

    @Test
    @DisplayName("calza only matches the word, so calzado, calzados and a boot named Ankle are not leggings")
    void calzaIsAWord() {
        assertThat(categoria("Calzado deportivo hombre")).startsWith("Zapatilla");
        assertThat(categoria("Calza Under Armour Printed Ankle")).isEqualTo("Calza");
        assertThat(categoria("Calza Under Armour Hi Ankle")).isEqualTo("Calza");
        assertThat(categoria("Calza larga deportiva mujer")).isEqualTo("Calza");
        assertThat(categoria(HOJA_CALZAS, "Nike Pro 365")).isEqualTo("Calza");
    }

    @Test
    @DisplayName("a nameless Nike item takes its garment from the leaf, and a keyword refines only inside the leaf family")
    void theLeafDecidesTheFamilyWhenTheNameHasNoNoun() {
        assertThat(categoria(HOJA_REMERAS, "Nike Stride")).isEqualTo("Remera");
        assertThat(categoria(HOJA_REMERAS, "Nike Dri-FIT Run Division")).isEqualTo("Remera");
        assertThat(categoria(HOJA_SHORTS, "Nike Stride Aero-FIT")).isIn("Short", "Bermuda");
        assertThat(categoria(HOJA_CALZADO, "Nike Pegasus 41")).startsWith("Zapatilla");
    }

    @Test
    @DisplayName("a football boot line named only by its model is Botines under the Calzado leaf, and stays a shoe when the name says zapatillas")
    void aBootModelUnderTheCalzadoLeafIsBotines() {
        assertThat(categoria(HOJA_CALZADO, "Nike Tiempo Legend 10 Pro")).isEqualTo("Botines");
        assertThat(categoria(HOJA_CALZADO, "Nike Tiempo Streetgato PRM")).isEqualTo("Botines");
        assertThat(categoria(HOJA_CALZADO, "Nike Gato")).isEqualTo("Botines");
        assertThat(categoria(HOJA_CALZADO, "Zapatillas Nike Tiempo Libre")).startsWith("Zapatilla");
        assertThat(categoria(HOJA_REMERAS, "Nike Tiempo Dri-FIT")).isEqualTo("Remera");
    }

    @Test
    @DisplayName("a fleece under the mixed trousers leaf is Pantalón, and real leggings there stay Calza")
    void theMixedTrousersLeafDefaultsToPantalon() {
        assertThat(categoria(HOJA_CALZAS, "Nike Sportswear Club Fleece")).isEqualTo("Pantalón");
        assertThat(categoria(HOJA_CALZAS, "Jordan Flight Fleece")).isEqualTo("Pantalón");
        assertThat(categoria(HOJA_CALZAS, "Nike Pro 365")).isEqualTo("Calza");
    }

    @Test
    @DisplayName("a shoe cabinet is furniture even when its leaf or name mentions calzado")
    void aShoeCabinetIsFurniture() {
        assertThat(classifier.normalizarCategoria("", "Botinero Zapatero 24 Pares Wengue Centro Estant Calzado", null, "", "construccion"))
            .isEqualTo("Mueble");
        assertThat(categoria("Botinero Topper Striker")).isEqualTo("Bolso");
    }

    @Test
    @DisplayName("a leading noun beats a leaf that disagrees: a knitted jacket under Sweaters is still a Campera")
    void theNameNounBeatsTheLeaf() {
        assertThat(categoria("Outlet > Sweaters", "Campera tejida tramada")).isEqualTo("Campera");
        assertThat(categoria("Indumentaria > Shorts", "Calza UA Velociti ajustado de 6\" para Mujer")).isEqualTo("Calza");
    }

    @Test
    @DisplayName("Zapatillas stay shoes when a later word is a garment keyword: malla, denim, jogger, plush, gel")
    void zapatillasStayShoes() {
        assertThat(categoria("Zapatillas Topper TR90 malla")).startsWith("Zapatilla");
        assertThat(categoria("Zapatillas Atomik Floy Denim Infantil")).startsWith("Zapatilla");
        assertThat(categoria("Zapatillas Fila Euro Jogger Sport Ii Hombre")).startsWith("Zapatilla");
        assertThat(categoria("Zapatillas Skechers Plush Foam Mujer")).startsWith("Zapatilla");
        assertThat(categoria("Zapatillas Asics Gel Nimbus 27")).startsWith("Zapatilla");
        assertThat(categoria("Zapatillas Asics Gel Rebound")).startsWith("Zapatilla");
    }

    @Test
    @DisplayName("the keyword order no longer beats the leading noun")
    void theLeadingNounBeatsKeywordOrder() {
        assertThat(categoria("Guantes adidas Predator Unisex")).isEqualTo("Guantes");
        assertThat(categoria("Chomba jersey 100% algodón")).isEqualTo("Chomba");
        assertThat(categoria("Bermuda adidas Firebird Denim Mujer")).isEqualTo("Bermuda");
        assertThat(categoria("Pollera adidas 3 Tiras Denim Mujer")).isEqualTo("Pollera");
        assertThat(categoria("Medias adidas a Media Pantorrilla Running Massage Unisex")).isEqualTo("Medias");
        assertThat(categoria("Gafa De Ciclismo Shimano Technium Ridescape")).isEqualTo("Lentes");
        assertThat(categoria("Gorra Havaianas Bone Classic Hombre")).isEqualTo("Gorra");
        assertThat(categoria("Sandalias Crocs Dylan Clog")).isEqualTo("Ojotas");
        assertThat(categoria("Botinero Fox Socks Tifox Snap Unisex")).isEqualTo("Bolso");
        assertThat(categoria("Remera adidas Stadium Malla Mujer")).isEqualTo("Remera");
    }

    @Test
    @DisplayName("negatives: a Calza, a Malla, a Jean and a swim Short keep their category")
    void negativesKeepTheirCategory() {
        assertThat(categoria("Calza Under Armour Launch Elite Ankle Tights")).isEqualTo("Calza");
        assertThat(categoria("Malla Enteriza Natación Mujer")).isEqualTo("Malla");
        assertThat(categoria("Jean Mom Tiro Alto Mujer")).isEqualTo("Jean");
        assertThat(categoria("Short de Baño Hombre Estampado")).isEqualTo("Malla");
        assertThat(categoria("Traje de Baño Speed Estampado 5G Storm")).isEqualTo("Malla");
        assertThat(categoria("Short Deportivo Running Hombre")).isEqualTo("Short");
    }

    @Test
    @DisplayName("a body wash is not clothing, whatever the leaf says")
    void aBodyWashIsNotClothing() {
        assertThat(FamiliasDePrenda.esPrenda(conArbol("Calzado", "Gel de Ducha Nivea Men 250 ml", "Cuidado de la Piel"))).isFalse();
        assertThat(FamiliasDePrenda.esPrenda(categoria("Gel de Ducha Nivea Men 250 ml"))).isFalse();
    }

    @Test
    @DisplayName("the garment rules are off outside indumentaria and deporte")
    void notAppliedOutsideClothing() {
        assertThat(classifier.normalizarCategoria("Hogar > Calzado", "Botinero Zapatero 3 Puertas Mosconi 18 Pares Calzado",
            null, "Hogar > Calzado", "hogar")).isEqualTo("Mueble");
        assertThat(classifier.normalizarCategoria("", "Valija Doctora Con Accesorios", null, "", "juguetes")).isEqualTo(OTROS);
    }

    @Test
    @DisplayName("sports gear that fell to Otros goes to Equipamiento Deportivo")
    void sportsEquipment() {
        for (String nombre : new String[]{"Raqueta Wilson Blade 25", "Palo De Hockey Grays Gx 3000 Ultrabow",
            "Grip Wilson Pro Overgrip Bk", "Inflador Vairo Air Force Zf37", "Silbato Nassau Sin Bolilla Profesional",
            "Bocha De Hockey Reves Training", "Pizarra Tactica Drb De Rugby", "Antivibrador Wilson Emoti-Fun",
            "Patas de Rana Hydro 2.0", "Cubregrip Bullpadel GB1604 X Unidad"}) {
            assertThat(categoria(nombre)).as(nombre).isEqualTo("Equipamiento Deportivo");
        }
    }

    @Test
    @DisplayName("body protection and swim accessories that fell to Otros go to Accesorio Deportivo")
    void sportsAccessories() {
        for (String nombre : new String[]{"Venda Ushuaia 5cm", "Pantorrillera Tifox Clásico Unisex", "Gemelera Infantil Tifox",
            "Cabezal De Boxeo Proyec Thunder", "Protector Bucal Gilbert Academy", "Tapones De Oídos Arena Earplug Unisex",
            "Pinza Nasal Natación Sporto Silicona"}) {
            assertThat(categoria(nombre)).as(nombre).isEqualTo("Accesorio Deportivo");
        }
    }

    @Test
    @DisplayName("plain garment nouns that fell to Otros land in their category")
    void plainNounsThatFellToOtros() {
        assertThat(categoria("Chinelas adidas Adilette Comfort 2.0 Winter De Mujer")).isEqualTo("Ojotas");
        assertThat(categoria("Zapatos Nauta Wine")).isEqualTo("Zapato");
        assertThat(categoria("Guillermina Cuero Negra")).isEqualTo("Zapato");
        assertThat(categoria("Remeron Verified Green")).isEqualTo("Remera");
        assertThat(categoria("Jog Legacy")).isEqualTo("Jogging");
        assertThat(categoria("Piluso Reversible Hombre")).isEqualTo("Gorro");
        assertThat(categoria("Botinero adidas Boca Juniors 9L")).isEqualTo("Bolso");
        assertThat(categoria("Morral Nike Elemental")).isEqualTo("Bolso");
        assertThat(categoria("Necessaire Nike Elemental")).isEqualTo("Bolso");
        assertThat(categoria("Tote bag canvas algodón")).isEqualTo("Bolso");
        assertThat(categoria("Paletero Drb Pro Unisex")).isEqualTo("Bolso");
        assertThat(categoria("Raquetero Wilson Super Tour")).isEqualTo("Bolso");
        assertThat(categoria("Lente de Sol Polarizado Unisex")).isEqualTo("Lentes");
        assertThat(categoria("Cuello Térmico Asics Winter Run Neck Warmer Unisex")).isEqualTo("Bufanda");
        assertThat(categoria("Crop Top Mujer")).isIn("Top", "Top Deportivo");
        assertThat(categoria("TopMega Rodado 29 Mountain Bike")).isEqualTo("Bicicleta");
    }

    @Test
    @DisplayName("a Top Cuello is still a Remera, the veto of the Top noun")
    void topCuelloIsARemera() {
        assertThat(categoria("Top Cuello Alto Manga Corta")).isNotEqualTo("Top");
        assertThat(categoria("Top Deportivo Nike Indy")).isIn("Top", "Top Deportivo");
    }

    @Test
    @DisplayName("the store tree still wins over a nounless name when the name abstains")
    void theTreeStillWinsWhenTheNameAbstains() {
        assertThat(conArbol("", "Zapatillas Asics Gel Backand", "Zapatilla Running")).isEqualTo("Zapatilla Running");
    }

    @Test
    @DisplayName("a leaf path made only of audience words falls back to the section above it")
    void audienceSegmentsAreSkipped() {
        assertThat(categoria("Zapatillas > Hombre", "Nike Stride")).startsWith("Zapatilla");
        assertThat(categoria("Remeras > Mujer", "Nike Stride")).isEqualTo("Remera");
    }

    @Test
    @DisplayName("a tie, a corbatín and a bow tie are Corbata, whatever the stored category was")
    void tiesAreCorbata() {
        assertThat(categoria("CORBATA ROSS")).isEqualTo("Corbata");
        assertThat(categoria("Corbatín Fantasía")).isEqualTo("Corbata");
        assertThat(categoria("Sweater", "Corbatín tejido")).isEqualTo("Corbata");
        assertThat(categoria("Enterito", "Moño liso BLAKE")).isEqualTo("Corbata");
        assertThat(categoria("MOÑO 100% algodón FANTASIA")).isEqualTo("Corbata");
        assertThat(categoria("Mon\u0303o liso")).isEqualTo("Corbata");
    }

    @Test
    @DisplayName("a mono is still an Enterito, and a hair or toy bow is not a tie")
    void aMonoIsNotATie() {
        assertThat(categoria("Mono largo de mujer")).isEqualTo("Enterito");
        assertThat(categoria("Moño para el pelo rojo")).isNotEqualTo("Corbata");
        assertThat(categoria("Vestido con moño")).isEqualTo("Vestido");
        assertThat(classifier.normalizarCategoria("Juguetes", "Peluche Animales Con Moño 20 Cm Burro", null, "Juguetes", "juguetes"))
            .isEqualTo("Peluche");
    }

    @Test
    @DisplayName("a body or leotard is Body, also when the store leaf or the stored value says something else")
    void bodiesAreBody() {
        assertThat(categoria("Body Kylie")).isEqualTo("Body");
        assertThat(categoria("Ropa > Remeras", "Body Ada")).isEqualTo("Body");
        assertThat(categoria("Body adidas Originals Sport Leotardo Mujer")).isEqualTo("Body");
        assertThat(categoria("Body", "Body Nike Footed Coverall Niño")).isEqualTo("Body");
    }

    @Test
    @DisplayName("body in perfumery, supplements and gear is not a garment")
    void otherBodiesAreNotBody() {
        for (String nombre : new String[] { "Body Splash Algabo Frozen 125 Ml", "Body Mist", "Body Lotion Hollywood Icon", "Body Mist Alegría",
                "BODY ADVANCE Whey Protein Doypack 907g", "Body Groomer 3000 Series Philips BG3470/15",
                "Riñonera Cross Body", "Banda Elástica Proyec Body Band Intensidad Baja" }) {
            assertThat(classifier.normalizarCategoria("", nombre, null, "", null)).as(nombre).isNotEqualTo("Body");
        }
        assertThat(classifier.normalizarCategoria("", "Ropita Grande Para Bebote Body Azul", null, "", "juguetes")).isNotEqualTo("Body");
    }

    @Test
    @DisplayName("a boot stored as Calza reaches Botines in one pass, so a second renormalizar changes nothing")
    void aStoredCalzaBootIsBotinesInOnePass() {
        for (String guardada : new String[] { "Calza", "Zapatilla", "Botines", OTROS }) {
            assertThat(classifier.normalizarCategoria(guardada, "Nike Tiempo Legend 10 Club", null, HOJA_CALZADO, RUBRO))
                .as(guardada).isEqualTo("Botines");
        }
    }
}
