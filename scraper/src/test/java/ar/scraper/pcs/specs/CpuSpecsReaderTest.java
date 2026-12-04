package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CpuSpecsReader — gama scale, socket kept from phase 1")
class CpuSpecsReaderTest {

    private final CpuSpecsReader reader = new CpuSpecsReader();

    private TechSpecs leer(String nombre) {
        return reader.leer(Tokens.de(nombre));
    }

    @Test
    void categoriaEsCpu() {
        assertThat(reader.categoria()).isEqualTo("CPU");
    }

    @Test
    void socketPegadoALaSLeeElNumero() {
        assertThat(leer("Micro Intel I5-14400F 4.7Ghz S1700").socket()).isEqualTo("LGA1700");
        assertThat(leer("Micro Intel Celeron G5925 3.56 Ghz S.1200").socket()).isEqualTo("LGA1200");
        assertThat(leer("Procesador Intel Core Ultra 5 245K S1851").socket()).isEqualTo("LGA1851");
    }

    @Test
    void socketPorModeloIntelAnterior() {
        assertThat(leer("Procesador Intel Core i5 8400 Coffee Lake").socket()).isEqualTo("LGA1151");
        assertThat(leer("Procesador Intel Core i5 10400F").socket()).isEqualTo("LGA1200");
        assertThat(leer("Procesador Intel Pentium Gold G5400 3.7GHz").socket()).isEqualTo("LGA1151");
        assertThat(leer("Procesador Intel Pentium Gold G6400").socket()).isEqualTo("LGA1200");
        assertThat(leer("Procesador Intel Xeon E5-2699 V3 Oem").socket()).isEqualTo("LGA2011-3");
    }

    @Test
    void intelI9EsAlta() {
        assertThat(leer("Procesador Intel Core i9 14900K").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void intelI7EsAlta() {
        assertThat(leer("Procesador Intel Core i7 14700F").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void ryzen9EsAlta() {
        assertThat(leer("Procesador Amd Ryzen 9 7900 Am5").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void ryzen7EsAlta() {
        assertThat(leer("Procesador AMD Ryzen 7 8700G").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void ultra9EsAlta() {
        assertThat(leer("Procesador Intel Core Ultra 9 285K").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void ultra7EsAlta() {
        assertThat(leer("Procesador Intel Core Ultra 7 Socket 1851").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void x3dEsAltaAunqueLaFamiliaSeaRyzen5() {
        assertThat(leer("Procesador AMD Ryzen 5 5600X3D").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void ryzen7800X3dEsAlta() {
        assertThat(leer("Procesador AMD Ryzen 7 7800X3D").gama()).isEqualTo(Gama.ALTA);
    }

    @Test
    void intelI5EsMedia() {
        assertThat(leer("Procesador Intel Core i5 14400F").gama()).isEqualTo(Gama.MEDIA);
    }

    @Test
    void ryzen5EsMedia() {
        assertThat(leer("Procesador AMD Ryzen 5 5600").gama()).isEqualTo(Gama.MEDIA);
    }

    @Test
    void ultra5EsMedia() {
        assertThat(leer("Procesador Intel Core Ultra 5 245K").gama()).isEqualTo(Gama.MEDIA);
    }

    @Test
    void intelI3EsBaja() {
        assertThat(leer("Procesador Intel Core i3 12100F").gama()).isEqualTo(Gama.BAJA);
    }

    @Test
    void ryzen3EsBaja() {
        assertThat(leer("Procesador AMD Ryzen 3 4100").gama()).isEqualTo(Gama.BAJA);
    }

    @Test
    void ultra3EsBaja() {
        assertThat(leer("Procesador Intel Core Ultra 3 Socket 1851").gama()).isEqualTo(Gama.BAJA);
    }

    @Test
    void athlonEsBaja() {
        assertThat(leer("Procesador AMD Athlon 3000G").gama()).isEqualTo(Gama.BAJA);
    }

    @Test
    void celeronEsBaja() {
        assertThat(leer("Procesador Intel Celeron G5905").gama()).isEqualTo(Gama.BAJA);
    }

    @Test
    void pentiumEsBaja() {
        assertThat(leer("Procesador Intel Pentium G6400").gama()).isEqualTo(Gama.BAJA);
    }

    @Test
    void xeonEsDesconocida() {
        assertThat(leer("Procesador Intel Xeon E5-2670").gama()).isEqualTo(Gama.DESCONOCIDA);
    }

    @Test
    void nombreSinTierReconocibleEsDesconocida() {
        assertThat(leer("Procesador Generico Sin Modelo").gama()).isEqualTo(Gama.DESCONOCIDA);
    }

    @Test
    void laBarraDeSCollerNoRompeElResto() {
        TechSpecs t = leer("Procesador AMD Ryzen 5 5600 S/coller Am4");

        assertThat(t.socket()).isEqualTo("AM4");
        assertThat(t.gama()).isEqualTo(Gama.MEDIA);
    }

    @Test
    void athlon3000gSinSocketExplicitoSeDerivaAAm4() {
        assertThat(leer("Outlet Procesador Amd Athlon 3000g").socket()).isEqualTo("AM4");
    }

    @Test
    void athlonGeDeEscritorioSeDerivaAAm4() {
        assertThat(leer("Procesador AMD Athlon 200GE").socket()).isEqualTo("AM4");
        assertThat(leer("Procesador AMD Athlon 220GE").socket()).isEqualTo("AM4");
        assertThat(leer("Procesador AMD Athlon 240GE").socket()).isEqualTo("AM4");
        assertThat(leer("Procesador AMD Athlon 300GE").socket()).isEqualTo("AM4");
        assertThat(leer("Procesador AMD Athlon 320GE").socket()).isEqualTo("AM4");
    }

    @Test
    void unSocketExplicitoLeGanaALaDerivacionDeAthlon() {
        assertThat(leer("Procesador AMD Athlon 3000G AM4").socket()).isEqualTo("AM4");
    }

    @Test
    void athlonMovilNoSeDerivaSocket() {
        assertThat(leer("Notebook Amd Athlon Silver 3050U").socket()).isEmpty();
    }

    @Test
    void xeonNoSeDerivaSocket() {
        assertThat(leer("Procesador Intel Xeon E5-2670").socket()).isEmpty();
    }

    @Test
    void xeonE5V3SinSocketExplicitoSeDerivaALga20113() {
        assertThat(leer("Procesador Intel Xeon  E5-2699 V3 Oem").socket()).isEqualTo("LGA2011-3");
    }

    @Test
    void xeonE5V4SinSocketExplicitoSeDerivaALga20113() {
        assertThat(leer("Procesador Intel Xeon E5-2680 V4").socket()).isEqualTo("LGA2011-3");
    }

    @Test
    void xeonE5SinV3NiV4NoSeDeriva() {
        assertThat(leer("Procesador Intel Xeon E5-2670 V2").socket()).isEmpty();
    }

    @Test
    void xeonSinE5NoSeDeriva() {
        assertThat(leer("Procesador Intel Xeon Gold 6248 V3").socket()).isEmpty();
    }

    @Test
    void cpuLlenaSocketGamaMarcaChipYGeneracionYAbstieneElResto() {
        TechSpecs t = leer("Procesador Amd Ryzen 9 7900 Am5");

        assertThat(t.marcaChip()).isEqualTo("AMD");
        assertThat(t.generacion()).isEqualTo(7);
        assertThat(t.ddr()).isEmpty();
        assertThat(t.formFactor()).isEmpty();
        assertThat(t.watts()).isZero();
        assertThat(t.capacidadGb()).isZero();
        assertThat(t.tipoMemoria()).isEmpty();
        assertThat(t.certificacion()).isEqualTo(ar.scraper.model.atributos.tecnologia.Certificacion.NINGUNA);
    }

    @Test
    void marcaChipIntel() {
        assertThat(leer("Procesador Intel Core i5 14400F").marcaChip()).isEqualTo("INTEL");
    }

    @Test
    void marcaChipAmd() {
        assertThat(leer("Procesador AMD Ryzen 5 5600").marcaChip()).isEqualTo("AMD");
    }

    @Test
    void marcaChipVacioCuandoNoHayMarcaLegible() {
        assertThat(leer("Procesador Generico Sin Modelo").marcaChip()).isEmpty();
    }

    @Test
    void generacionRyzenEsElMilesDelModelo() {
        assertThat(leer("Micro AMD Ryzen 7 5700X 4.9GHz AM5").generacion()).isEqualTo(5);
        assertThat(leer("Micro AMD Ryzen 9 9950X3D2 Dual Edition 5.6 GHz AM5").generacion()).isEqualTo(9);
        assertThat(leer("Procesador AMD Ryzen 5 8500G").generacion()).isEqualTo(8);
    }

    @Test
    void generacionCoreIDoceATreceCatorceEsElPrimerDosDigitos() {
        assertThat(leer("Micro Intel i7-12700 4.9GHz 25MB S.1700").generacion()).isEqualTo(12);
        assertThat(leer("Procesador Intel Core i5 14600K").generacion()).isEqualTo(14);
        assertThat(leer("Procesador Intel Core i7 14700 5.4GHz Turbo Socket 1700 Raptor Lake").generacion())
                .isEqualTo(14);
    }

    @Test
    void generacionCoreIOchoNueveEsUnDigito() {
        assertThat(leer("Procesador Intel Core i5 9400").generacion()).isEqualTo(9);
    }

    @Test
    void generacionCoreUltraDoscientosEsQuince() {
        assertThat(leer("Procesador Intel Core Ultra 9 285K").generacion()).isEqualTo(15);
    }

    @Test
    void generacionVaciaCuandoNoHayModeloLegible() {
        assertThat(leer("Procesador Generico Sin Modelo").generacion()).isZero();
    }

    @Test
    void intelI9EsNivel9() {
        assertThat(leer("Procesador Intel Core i9 14900K").nivel()).isEqualTo(9);
    }

    @Test
    void ryzen9EsNivel9() {
        assertThat(leer("Procesador AMD Ryzen 9 9950X3D 5.7GHz Turbo AM5").nivel()).isEqualTo(9);
    }

    @Test
    void ultra9EsNivel9() {
        assertThat(leer("Procesador Intel Core Ultra 9 285K").nivel()).isEqualTo(9);
    }

    @Test
    void intelI7EsNivel7() {
        assertThat(leer("Procesador Intel Core i7 14700F 5.4GHz Turbo Socket 1700").nivel()).isEqualTo(7);
    }

    @Test
    void ryzen5EsNivel5() {
        assertThat(leer("Procesador AMD Ryzen 5 9600 6/12 5.2GHz AM5").nivel()).isEqualTo(5);
    }

    @Test
    void ryzen3EsNivel3() {
        assertThat(leer("Procesador AMD Ryzen 3 3200G").nivel()).isEqualTo(3);
    }

    @Test
    void athlonNoTieneNivelDeFamilia() {
        assertThat(leer("Outlet Procesador Amd Athlon 3000g").nivel()).isZero();
    }

    @Test
    void unNombreSinFamiliaAbstiene() {
        assertThat(leer("Procesador Intel Xeon E5-2650").nivel()).isZero();
    }
}
