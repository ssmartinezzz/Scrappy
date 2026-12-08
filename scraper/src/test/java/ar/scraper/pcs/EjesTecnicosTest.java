package ar.scraper.pcs;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;

@DisplayName("EjesTecnicos — technical-quality axes, abstention always ranks last")
class EjesTecnicosTest {

    private static TechSpecs conGama(Gama gama) {
        return TechSpecs.builder().gama(gama).build();
    }

    private static TechSpecs conCertificacion(Certificacion cert) {
        return TechSpecs.builder().certificacion(cert).build();
    }

    private static TechSpecs conTipoAlmacenamiento(TipoAlmacenamiento tipo, int gb) {
        return TechSpecs.builder().capacidadGb(gb).tipoAlmacenamiento(tipo).build();
    }

    private static TechSpecs conRam(String ddr, int mhz, int gb) {
        return TechSpecs.builder().ddr(ddr).capacidadGb(gb).velocidadMhz(mhz).build();
    }

    private static TechSpecs conRamModulos(String ddr, int modulos, int mhz, int gb) {
        return TechSpecs.builder()
                .ddr(ddr)
                .capacidadGb(gb)
                .velocidadMhz(mhz)
                .socketsSoportados(java.util.List.of())
                .modulos(modulos)
                .build();
    }

    private static TechSpecs conMother(String socket, String ddr) {
        return TechSpecs.builder().socket(socket).ddr(ddr).build();
    }

    private static TechSpecs conMotherTier(String ddr, int tierChipset) {
        return TechSpecs.builder().ddr(ddr).socketsSoportados(java.util.List.of()).tierChipset(tierChipset).build();
    }

    private static TechSpecs conCpuGeneracion(Gama gama, int generacion) {
        return conCpuChip(gama, 0, "INTEL", generacion);
    }

    private static TechSpecs conCpuChip(Gama gama, int nivel, String marcaChip, int generacion) {
        return TechSpecs.builder()
                .gama(gama)
                .socketsSoportados(java.util.List.of())
                .marcaChip(marcaChip)
                .generacion(generacion)
                .nivel(nivel)
                .build();
    }

    private static TechSpecs conGpu(Gama gama, int generacion, int vramGb) {
        return conGpuChip(gama, 0, "NVIDIA", generacion, vramGb);
    }

    private static TechSpecs conGpuChip(Gama gama, int nivel, String marcaChip, int generacion, int vramGb) {
        return TechSpecs.builder()
                .capacidadGb(vramGb)
                .gama(gama)
                .socketsSoportados(java.util.List.of())
                .marcaChip(marcaChip)
                .generacion(generacion)
                .nivel(nivel)
                .build();
    }

    private static TechSpecs conCpuNivel(Gama gama, int nivel, int generacion) {
        return TechSpecs.builder()
                .gama(gama)
                .socketsSoportados(java.util.List.of())
                .generacion(generacion)
                .nivel(nivel)
                .build();
    }

    private static TechSpecs conGpuNivel(Gama gama, int nivel, int generacion, int vramGb) {
        return TechSpecs.builder()
                .capacidadGb(vramGb)
                .gama(gama)
                .socketsSoportados(java.util.List.of())
                .generacion(generacion)
                .nivel(nivel)
                .build();
    }

    @Test
    void cpuPrefiereAltaSobreMedia() {
        assertThat(EjesTecnicos.CPU.compare(conGama(Gama.ALTA), conGama(Gama.MEDIA))).isNegative();
    }

    @Test
    void cpuPrefiereMediaSobreBaja() {
        assertThat(EjesTecnicos.CPU.compare(conGama(Gama.MEDIA), conGama(Gama.BAJA))).isNegative();
    }

    @Test
    void cpuLaGamaDesconocidaSiempreVaUltima() {
        assertThat(EjesTecnicos.CPU.compare(conGama(Gama.BAJA), conGama(Gama.DESCONOCIDA))).isNegative();
        assertThat(EjesTecnicos.CPU.compare(conGama(Gama.DESCONOCIDA), conGama(Gama.ALTA))).isPositive();
    }

    @Test
    void gpuUsaElMismoOrdenQueCpu() {
        assertThat(EjesTecnicos.GPU.compare(conGama(Gama.ALTA), conGama(Gama.DESCONOCIDA))).isNegative();
    }

    @Test
    void cpuEmpataGamaDesempataPorGeneracionDesc() {
        assertThat(EjesTecnicos.CPU.compare(conCpuGeneracion(Gama.ALTA, 14), conCpuGeneracion(Gama.ALTA, 12)))
                .isNegative();
    }

    @Test
    void cpuSinGeneracionVaUltimaEnEseEjeAunqueLaGamaEmpate() {
        assertThat(EjesTecnicos.CPU.compare(conCpuGeneracion(Gama.ALTA, 12), conCpuGeneracion(Gama.ALTA, 0)))
                .isNegative();
    }

    @Test
    void cpuLaGamaSigueGanandoleALaGeneracion() {
        assertThat(EjesTecnicos.CPU.compare(conCpuGeneracion(Gama.ALTA, 9), conCpuGeneracion(Gama.MEDIA, 14)))
                .isNegative();
    }

    @Test
    void gpuEmpataGamaDesempataPorGeneracionDesc() {
        assertThat(EjesTecnicos.GPU.compare(conGpu(Gama.ALTA, 5, 16), conGpu(Gama.ALTA, 4, 16))).isNegative();
    }

    @Test
    void gpuEmpataGamaYGeneracionDesempataPorVramDesc() {
        assertThat(EjesTecnicos.GPU.compare(conGpu(Gama.ALTA, 5, 16), conGpu(Gama.ALTA, 5, 8))).isNegative();
    }

    @Test
    void gpuSinGeneracionVaUltimaEnEseEjeAunqueLaGamaEmpate() {
        assertThat(EjesTecnicos.GPU.compare(conGpu(Gama.ALTA, 5, 8), conGpu(Gama.ALTA, 0, 24))).isNegative();
    }

    @Test
    void cpuEmpataGamaDesempataPorNivelDesc() {
        assertThat(EjesTecnicos.CPU.compare(conCpuNivel(Gama.ALTA, 9, 9), conCpuNivel(Gama.ALTA, 7, 14)))
                .isNegative();
    }

    @Test
    void cpuElNivelLeGanaALaGeneracion() {
        assertThat(EjesTecnicos.CPU.compare(conCpuNivel(Gama.ALTA, 9, 9), conCpuNivel(Gama.ALTA, 7, 14)))
                .isNegative();
    }

    @Test
    void cpuSinNivelVaUltimoEnEseEjeAunqueLaGamaEmpate() {
        assertThat(EjesTecnicos.CPU.compare(conCpuNivel(Gama.ALTA, 3, 0), conCpuNivel(Gama.ALTA, 0, 14)))
                .isNegative();
    }

    @Test
    void cpuLaGamaSigueGanandoleAlNivel() {
        assertThat(EjesTecnicos.CPU.compare(conCpuNivel(Gama.ALTA, 3, 0), conCpuNivel(Gama.MEDIA, 9, 0)))
                .isNegative();
    }

    @Test
    void gpuEmpataGamaDesempataPorNivelDesc() {
        assertThat(EjesTecnicos.GPU.compare(conGpuNivel(Gama.ALTA, 80, 5, 16), conGpuNivel(Gama.ALTA, 70, 9, 16)))
                .isNegative();
    }

    @Test
    void gpuSinNivelVaUltimoEnEseEjeAunqueLaGamaEmpate() {
        assertThat(EjesTecnicos.GPU.compare(conGpuNivel(Gama.ALTA, 50, 3, 8), conGpuNivel(Gama.ALTA, 0, 5, 24)))
                .isNegative();
    }

    @Test
    void ramDdr2VaDebajoDeDdr3PeroPorEncimaDeLaAbstencion() {
        assertThat(EjesTecnicos.RAM.compare(conRam("DDR3", 0, 8), conRam("DDR2", 0, 8))).isNegative();
        assertThat(EjesTecnicos.RAM.compare(conRam("DDR2", 0, 8), conRam("", 0, 8))).isNegative();
    }

    @Test
    void cpuComparaGeneracionesDeMarcasDistintasPorRecencia() {
        TechSpecs ryzen9 = conCpuChip(Gama.ALTA, 9, "AMD", 9);
        TechSpecs i9 = conCpuChip(Gama.ALTA, 9, "INTEL", 14);
        assertThat(EjesTecnicos.CPU.compare(ryzen9, i9)).isNegative();
    }

    @Test
    void cpuElNivelLeGanaALaRecencia() {
        TechSpecs i9 = conCpuChip(Gama.ALTA, 9, "INTEL", 14);
        TechSpecs ryzen7 = conCpuChip(Gama.ALTA, 7, "AMD", 9);
        assertThat(EjesTecnicos.CPU.compare(i9, ryzen7)).isNegative();
    }

    @Test
    void cpuSinMarcaLaGeneracionAbstiene() {
        TechSpecs sinMarca = conCpuChip(Gama.ALTA, 9, "", 14);
        TechSpecs conMarca = conCpuChip(Gama.ALTA, 9, "AMD", 3);
        assertThat(EjesTecnicos.CPU.compare(conMarca, sinMarca)).isNegative();
    }

    @Test
    void gpuLaRecenciaLeGanaAlNivel() {
        TechSpecs rtx5080 = conGpuChip(Gama.ALTA, 80, "NVIDIA", 5, 16);
        TechSpecs rx6900 = conGpuChip(Gama.ALTA, 90, "AMD", 6, 16);
        assertThat(EjesTecnicos.GPU.compare(rtx5080, rx6900)).isNegative();
    }

    @Test
    void gpuEmpataElAnioDesempataPorNivel() {
        TechSpecs rtx5080 = conGpuChip(Gama.ALTA, 80, "NVIDIA", 5, 16);
        TechSpecs rx9070 = conGpuChip(Gama.ALTA, 70, "AMD", 9, 16);
        assertThat(EjesTecnicos.GPU.compare(rtx5080, rx9070)).isNegative();
    }

    @Test
    void gpuSinMarcaLaGeneracionAbstiene() {
        TechSpecs sinMarca = conGpuChip(Gama.ALTA, 90, "", 9, 16);
        TechSpecs conMarca = conGpuChip(Gama.ALTA, 50, "NVIDIA", 2, 8);
        assertThat(EjesTecnicos.GPU.compare(conMarca, sinMarca)).isNegative();
    }

    @Test
    void fuentePrefiereGoldSobreBronze() {
        assertThat(EjesTecnicos.FUENTE.compare(conCertificacion(Certificacion.GOLD), conCertificacion(Certificacion.BRONZE)))
                .isNegative();
    }

    @Test
    void fuenteSinCertificacionVaUltima() {
        assertThat(EjesTecnicos.FUENTE.compare(conCertificacion(Certificacion.WHITE), conCertificacion(Certificacion.NINGUNA)))
                .isNegative();
    }

    @Test
    void gabineteSiempreEmpata() {
        TechSpecs a = TechSpecs.builder().formFactor("ATX").build();
        TechSpecs b = TechSpecs.builder().formFactor("ITX").build();

        assertThat(EjesTecnicos.GABINETE.compare(a, b)).isZero();
    }

    private static TechSpecs conTipoCooler(TipoCooler tipo) {
        return TechSpecs.builder().socketsSoportados(java.util.List.of()).tipoCooler(tipo).build();
    }

    @Test
    void coolerPrefiereLiquidoSobreAire() {
        assertThat(EjesTecnicos.COOLER.compare(conTipoCooler(TipoCooler.LIQUIDO), conTipoCooler(TipoCooler.AIRE)))
                .isNegative();
    }

    @Test
    void coolerDesconocidoSiempreVaUltimo() {
        assertThat(EjesTecnicos.COOLER.compare(conTipoCooler(TipoCooler.AIRE), conTipoCooler(TipoCooler.DESCONOCIDO)))
                .isNegative();
        assertThat(EjesTecnicos.COOLER.compare(conTipoCooler(TipoCooler.DESCONOCIDO), conTipoCooler(TipoCooler.LIQUIDO)))
                .isPositive();
    }

    @Test
    void almacenamientoPrefiereNvmeSobreSsd() {
        assertThat(EjesTecnicos.ALMACENAMIENTO.compare(
                conTipoAlmacenamiento(TipoAlmacenamiento.NVME, 500),
                conTipoAlmacenamiento(TipoAlmacenamiento.SSD, 500))).isNegative();
    }

    @Test
    void almacenamientoPrefiereSsdSobreHdd() {
        assertThat(EjesTecnicos.ALMACENAMIENTO.compare(
                conTipoAlmacenamiento(TipoAlmacenamiento.SSD, 500),
                conTipoAlmacenamiento(TipoAlmacenamiento.HDD, 500))).isNegative();
    }

    @Test
    void almacenamientoDesconocidoSiempreVaUltimoAunConMasCapacidad() {
        assertThat(EjesTecnicos.ALMACENAMIENTO.compare(
                conTipoAlmacenamiento(TipoAlmacenamiento.HDD, 100),
                conTipoAlmacenamiento(TipoAlmacenamiento.DESCONOCIDO, 4096))).isNegative();
    }

    @Test
    void almacenamientoDesempataPorGbDescDentroDelMismoTipo() {
        assertThat(EjesTecnicos.ALMACENAMIENTO.compare(
                conTipoAlmacenamiento(TipoAlmacenamiento.SSD, 1000),
                conTipoAlmacenamiento(TipoAlmacenamiento.SSD, 500))).isNegative();
    }

    @Test
    void ramPrefiereDdr5SobreDdr4() {
        assertThat(EjesTecnicos.RAM.compare(conRam("DDR5", 0, 16), conRam("DDR4", 0, 16))).isNegative();
    }

    @Test
    void ramDdrDesconocidaVaUltimaAunConMasGb() {
        assertThat(EjesTecnicos.RAM.compare(conRam("DDR4", 0, 16), conRam("", 0, 64))).isNegative();
    }

    @Test
    void ramEmpataDdrDesempataPorMhz() {
        assertThat(EjesTecnicos.RAM.compare(conRam("DDR4", 6000, 16), conRam("DDR4", 3200, 16))).isNegative();
    }

    @Test
    void ramSinMhzVaUltimaEnEseEjeAunqueLaOtraTengaMenosGb() {
        assertThat(EjesTecnicos.RAM.compare(conRam("DDR4", 3200, 8), conRam("DDR4", 0, 64))).isNegative();
    }

    @Test
    void ramEmpataDdrYMhzDesempataPorGb() {
        assertThat(EjesTecnicos.RAM.compare(conRam("DDR4", 3200, 32), conRam("DDR4", 3200, 16))).isNegative();
    }

    @Test
    void ramPrefiereMasModulosSobreMenosAunqueLaOtraTengaMasMhz() {
        assertThat(EjesTecnicos.RAM.compare(
                conRamModulos("DDR5", 2, 3200, 16),
                conRamModulos("DDR5", 1, 6000, 16))).isNegative();
    }

    @Test
    void ramSinModulosVaUltimaEnEseEjeAunqueLaOtraTengaMenosMhz() {
        assertThat(EjesTecnicos.RAM.compare(
                conRamModulos("DDR5", 2, 3200, 16),
                conRamModulos("DDR5", 0, 6000, 16))).isNegative();
    }

    @Test
    void ramEmpataModulosDesempataPorMhz() {
        assertThat(EjesTecnicos.RAM.compare(
                conRamModulos("DDR5", 2, 6000, 16),
                conRamModulos("DDR5", 2, 3200, 16))).isNegative();
    }

    @Test
    void motherUsaLaDdrDeclarada() {
        assertThat(EjesTecnicos.MOTHER.compare(conMother("", "DDR5"), conMother("", "DDR4"))).isNegative();
    }

    @Test
    void motherDerivaLaDdrDelSocketCuandoNoLaDeclara() {
        assertThat(EjesTecnicos.MOTHER.compare(conMother("AM5", ""), conMother("AM4", ""))).isNegative();
    }

    @Test
    void motherConDdrIndeterminadaVaUltima() {
        assertThat(EjesTecnicos.MOTHER.compare(conMother("AM4", ""), conMother("LGA1700", ""))).isNegative();
    }

    @Test
    void motherEmpataDdrDesempataPorTierChipset() {
        assertThat(EjesTecnicos.MOTHER.compare(conMotherTier("DDR5", 1), conMotherTier("DDR5", 2))).isNegative();
    }

    @Test
    void motherTierBLeGanaATierAyH() {
        assertThat(EjesTecnicos.MOTHER.compare(conMotherTier("DDR5", 2), conMotherTier("DDR5", 3))).isNegative();
    }

    @Test
    void motherSinChipsetLegibleVaUltimaEnEseEjeAunqueLaDdrEmpate() {
        assertThat(EjesTecnicos.MOTHER.compare(conMotherTier("DDR5", 1), conMotherTier("DDR5", 0))).isNegative();
    }

    @Test
    void motherLaDdrSigueGanandoleAlTierDeChipset() {
        assertThat(EjesTecnicos.MOTHER.compare(conMotherTier("DDR5", 3), conMotherTier("DDR4", 1))).isNegative();
    }

    @Test
    void motherConGamaMediaPrefiereBSobreXZ() {
        assertThat(EjesTecnicos.mother(Gama.MEDIA).compare(conMotherTier("DDR5", 2), conMotherTier("DDR5", 1)))
                .isNegative();
    }

    @Test
    void motherConGamaMediaPrefiereBSobreAyH() {
        assertThat(EjesTecnicos.mother(Gama.MEDIA).compare(conMotherTier("DDR5", 2), conMotherTier("DDR5", 3)))
                .isNegative();
    }

    @Test
    void motherConGamaBajaPrefiereAyHSobreB() {
        assertThat(EjesTecnicos.mother(Gama.BAJA).compare(conMotherTier("DDR5", 3), conMotherTier("DDR5", 2)))
                .isNegative();
    }

    @Test
    void motherSinGamaPedidaMantieneElOrdenAbsolutoDeT3() {
        assertThat(EjesTecnicos.mother(null).compare(conMotherTier("DDR5", 1), conMotherTier("DDR5", 2)))
                .isNegative();
    }

    @Test
    void motherAbstencionSigueUltimaConGamaPedida() {
        assertThat(EjesTecnicos.mother(Gama.MEDIA).compare(conMotherTier("DDR5", 2), conMotherTier("DDR5", 0)))
                .isNegative();
    }

    @Test
    void motherConGamaMediaLaDdrSigueGanandoleAlTierDeChipset() {
        assertThat(EjesTecnicos.mother(Gama.MEDIA).compare(conMotherTier("DDR5", 1), conMotherTier("DDR4", 2)))
                .isNegative();
    }
}
