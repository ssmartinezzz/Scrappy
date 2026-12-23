package ar.scraper.pcs.specs;

import ar.scraper.pcs.EjesTecnicos;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AlmacenamientoSpecsReader — new in pc-builder-gama T3b, phase 1 abstained this category entirely")
class AlmacenamientoSpecsReaderTest {

    private final AlmacenamientoSpecsReader reader = new AlmacenamientoSpecsReader();

    private TechSpecs leer(String nombre) {
        return reader.leer(Tokens.de(nombre));
    }

    @Test
    void categoriaEsAlmacenamiento() {
        assertThat(reader.categoria()).isEqualTo("Almacenamiento");
    }

    @Test
    void nvmePorPalabraExplicita() {
        var t = leer("HD SSD 1TB HIKSEMI WAVE M.2 NVME GEN3 3500MB/S 2280");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.NVME);
        assertThat(t.capacidadGb()).isEqualTo(1024);
    }

    @Test
    void nvmePorFormFactorM2SinLaPalabraNvme() {
        var t = leer("Disco Ssd M.2 Hiksemi 1024gb Future Lite Ar Pcie 4.0 7000 Mb/s");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.NVME);
        assertThat(t.capacidadGb()).isEqualTo(1024);
    }

    @Test
    void unNumeroDosSueltoNuncaEsM2() {
        var t = leer("Disco SSD Kingston NV2 480GB Gen4 x4");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.SSD);
    }

    @Test
    void ssdSinM2NiNvmeEsSsd() {
        var t = leer("Disco Solido SSD 960GB Lexar NQ100 SATA III");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.SSD);
        assertThat(t.capacidadGb()).isEqualTo(960);
    }

    @Test
    void hddPorPalabraExplicita() {
        var t = leer("Disco Interno Hdd Seagate 4TB Sata Iii Skyhawk Surveillance");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.HDD);
        assertThat(t.capacidadGb()).isEqualTo(4096);
    }

    @Test
    void discoDuroEsHdd() {
        var t = leer("Disco Duro HDD 2TB Western Digital WD Sata III Purple");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.HDD);
    }

    @Test
    void discoRigidoEsHdd() {
        var t = leer("Disco Rigido Interno Toshiba 1TB");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.HDD);
    }

    @Test
    void pendriveQuedaDesconocidoPeroLeeCapacidad() {
        var t = leer("Pendrive 256Gb Kingston USB 3.2 DTX");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
        assertThat(t.capacidadGb()).isEqualTo(256);
    }

    @Test
    void microSdQuedaDesconocidoPeroLeeCapacidad() {
        var t = leer("MEMORIA MICROSD 64GB KINGSTON CLASE 10 CANVAS SELECT PLUS G3");

        assertThat(t.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
        assertThat(t.capacidadGb()).isEqualTo(64);
    }

    @Test
    void velocidadDeTransferenciaNoSeLeeComoCapacidad() {
        var t = leer("HD SSD 1TB HIKSEMI WAVE M.2 NVME GEN3 3500MB/S 2280");

        assertThat(t.capacidadGb()).isEqualTo(1024);
    }

    @Test
    void modeloConDigitosNoSeLeeComoCapacidad() {
        var t = leer("SSD WD Black SN3000 2TB NVMe Gen4");

        assertThat(t.capacidadGb()).isEqualTo(2048);
    }

    @Test
    void formFactorNumericoNoSeLeeComoCapacidad() {
        var t = leer("SSD Generico M.2 2280 NVMe Sin Marca");

        assertThat(t.capacidadGb()).isZero();
    }

    @Test
    void unDiscoExternoUsbNoDeclaraLaTecnologiaDelDiscoDeUnaPc() {
        assertThat(leer("HD HDD EXTERNO 4TB SEAGATE PORTABLE USB 3.0").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
        assertThat(leer("HD SSD EXTERNO 2TB KINGSTON XS2000 USB 3.2 GEN2X2 GRIS").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
        assertThat(leer("SSD Externo Kingston XS2000 2TB USB-C 2000MB/s").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
    }

    @Test
    void laCapacidadDeUnDiscoExternoSeSigueLeyendo() {
        assertThat(leer("HD HDD EXTERNO 4TB SEAGATE PORTABLE USB 3.0").capacidadGb())
                .isEqualTo(4096);
    }

    @Test
    void unDiscoInternoNoSeVeAfectado() {
        assertThat(leer("Disco Solido Ssd 512gb M.2 Sata 2280 Oem").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.NVME);
        assertThat(leer("Disco Duro 2TB Seagate Barracuda 7200rpm").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.HDD);
    }

    @Test
    void capacidadDecimalEnTbSeLeeCorrectamente() {
        assertThat(leer("HD SSD 1.92TB KINGSTON DC600M SATA III 2.5\" P/SERVIDOR SEDC600M/1920G")
                .capacidadGb()).isEqualTo(1966);

        assertThat(leer("SSD Kingston DC600M 3.84TB Enterprise SATA III").capacidadGb())
                .isEqualTo(3932);

        assertThat(leer("SSD Kingston DC600M 7.68TB Enterprise SATA III").capacidadGb())
                .isEqualTo(7864);
    }

    @Test
    void capacidadEnteraNoSeVeAfectadaPorElFixDecimal() {
        assertThat(leer("HD SSD 1TB Kingston").capacidadGb()).isEqualTo(1024);
        assertThat(leer("HD HDD 4TB WD BLUE SATA III 3.5\"").capacidadGb()).isEqualTo(4096);
        assertThat(leer("Disco Ssd M.2 Hiksemi 512GB Sata").capacidadGb()).isEqualTo(512);
        assertThat(leer("Disco Ssd M.2 Hiksemi 1024gb Future Lite Ar Pcie 4.0 7000 Mb/s")
                .capacidadGb()).isEqualTo(1024);
    }

    @Test
    void unSsdInternoDe512gbLeGanaAUnExternoDe1tbEnElEjeDatos() {
        TechSpecs ssdInterno = leer("HD SSD 512GB LEXAR NQ100 SATA III 2.5\"");
        TechSpecs externo = leer("Disco Duro Externo 1Tb Seagate Portable Drive");

        assertThat(EjesTecnicos.ALMACENAMIENTO_DATOS.compare(ssdInterno, externo)).isLessThan(0);
    }

    @Test
    @DisplayName("a SAS disk abstains, even when the name also says HDD and SATA")
    void unDiscoSasAbstiene() {
        var constellation = leer("Disco Rigido HDD SAS 2TB Seagate Constellation (NO SON COMPATIBLES CON SATA)");
        var toshiba = leer("Disco Rigido Interno Toshiba Enterprise MG09 12TB SAS 12Gb/s 7200RPM 3.5");

        assertThat(constellation.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
        assertThat(constellation.capacidadGb()).isEqualTo(2048);
        assertThat(toshiba.tipoAlmacenamiento()).isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
        assertThat(leer("Disco Rigido HDD 8TB Seagate Exos 3.5 SATA III").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.HDD);
    }

    @Test
    @DisplayName("\"Disco Solido\" without the word SSD is still an SSD, unless it is external")
    void discoSolidoSinLaPalabraSsdEsSsd() {
        assertThat(leer("Disco Solido Interno Kingston 480GB A400 SATA3").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.SSD);
        assertThat(leer("Disco Sólido Interno Kingston 1920GB DC600M 2.5 SATA").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.SSD);
        assertThat(leer("Disco Solido Externo Kingston 1TB XS1000").tipoAlmacenamiento())
                .isEqualTo(TipoAlmacenamiento.DESCONOCIDO);
    }
}
