package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category")
@Story("Taxonomy derivation guard")
@DisplayName("GarmentTaxonomy — flat keyword derivation guard")
class GarmentTaxonomyFlatDerivationGuardTest {

    private static final String[][] TORSO_COMPOSING_ARRAYS = {
        {"puffer","plumon"," pluma "," plumas ","down jacket","down coat",
         "campera inflable","chaleco inflable","abrigo inflable","parka inflable",
         "acolchada","acolchado","anorak termico"},
        {"piloto","impermeable","lluvia","rain jacket","waterproof jacket",
         "chubasquero","k-way","kway","raincoat"},
        {" saco "," sacos ","americana","sport coat","tuxedo"},
        {" blazer "," blazers "},
        {"chaleco","gilet"," vest ","waistcoat","chaleco de abrigo",
         "chaleco inflable","chaleco pluma","chaleco polar",
         "chaleco tejido","chaleco cuero"},
        {"campera","jacket","chaqueta","cortaviento","rompeviento",
         "windbreaker","anorak","softshell","shell",
         " bomber ","track jacket","tricota"},
        {"sweater","pulover","pullover","jersey","tejido",
         "tricot","cardigan"," lana","merino","crochet"},
        {" buzo "," buzos ","hoodie","hoody","sweatshirt","sudadera",
         "fleece","polar","zip hoodie","full zip","half zip","canguro"},
        {"casaca","camiseta de futbol","camiseta futbol","jersey futbol",
         "camiseta seleccion","camiseta club","replica","kit futbol",
         "camiseta oficial","camiseta de juego","camiseta deportiva",
         "casaca deportiva","camiseta nba","jersey nba"},
        {"chomba","polo shirt","rugby shirt",
         "pique polo","lacoste polo","fred perry polo"},
        {"musculosa","muscle tee","tank top","camiseta de tirantes","sin mangas"},
        {"top deportivo","sports bra","corpino deportivo"},
        {" top "},
        {"camisa","camisaco","oxford","flannel","chambray","denim shirt",
         "dress shirt","lumberjack","camisa lenador","button down","overshirt",
         "over shirt"},
        {"remera","remeron","t-shirt","t shirt","tshirt"," shirt ","tee","camiseta",
         "top cuello","manga corta","basic tee"}
    };

    private static final String[][] PIERNAS_COMPOSING_ARRAYS = {
        {"calza ","calzas","calza-","calza/","calza,","legging","leggin","tight","malla deportiva","capri","culote"},
        {"baggy","wide leg","pierna ancha","balloon","paperbag",
         "oversize jean","oversized jean","barrel","loose fit",
         "baggy pant","wide pant","cargo pant","pantalon carpintero","jean carpintero",
         "parachute pant","jogger baggy"},
        {"jean","denim","jeans","vaquero","skinny jean",
         "slim jean","bootcut","straight jean"},
        {"jogging","pantalon deportivo","sweatpant",
         "jogger","pantalon de buzo","pantalon de entrenamiento",
         "bottoms","track pant","training pant"},
        {"bermuda","bermudas","short largo","short 3/4","walk short"},
        {"short","cargo short","swim short","boxer deportivo"},
        {"vestido","dress ","playero","maxidress","midi dress",
         "vestido largo","vestido corto","vestido de noche"},
        {"enterito"," mono ","jumpsuit","overol","romper","mameluco",
         "enterito largo","catsuit"},
        {"pollera","falda","skirt","minifalda","midi skirt",
         "maxi falda","falda plisada","mini pollera"},
        {"pantalon","pant ","trouser","cargo "," chino ","formal pant"}
    };

    private static String[] flatten(String[][] groups) {
        List<String> flat = new ArrayList<>();
        for (String[] group : groups) flat.addAll(Arrays.asList(group));
        return flat.toArray(new String[0]);
    }

    @Test
    void torsoKeywordsFlatIsByteIdenticalToFrozenSnapshot() {
        assertThat(GarmentTaxonomy.torsoFlat()).containsExactly(flatten(TORSO_COMPOSING_ARRAYS));
    }

    @Test
    void piernasKeywordsFlatIsByteIdenticalToFrozenSnapshot() {
        assertThat(GarmentTaxonomy.piernasFlat()).containsExactly(flatten(PIERNAS_COMPOSING_ARRAYS));
    }
}
