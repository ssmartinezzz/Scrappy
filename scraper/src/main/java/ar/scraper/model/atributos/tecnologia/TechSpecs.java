package ar.scraper.model.atributos.tecnologia;

import java.util.List;
import lombok.Builder;

@Builder(toBuilder = true)
public record TechSpecs(
        String socket,
        String ddr,
        String formFactor,
        int watts,
        int capacidadGb,
        String tipoMemoria,
        Gama gama,
        Certificacion certificacion,
        int velocidadMhz,
        TipoAlmacenamiento tipoAlmacenamiento,
        List<String> socketsSoportados,
        String marcaChip,
        int generacion,
        int tierChipset,
        int modulos,
        boolean wifi,
        TipoCooler tipoCooler,
        int nivel,
        TamanioGabinete tamanioGabinete,
        int radiadorMm,
        ClaseDisipador claseDisipador,
        int heatpipes,
        String modelo,
        int rendimiento,
        int latenciaCl,
        int anioChipset,
        int rendimientoGaming
) {
    public static final TechSpecs EMPTY = builder().build();

    public TechSpecs(String socket, String ddr, String formFactor, int watts, int capacidadGb, String tipoMemoria,
            Gama gama, Certificacion certificacion, int velocidadMhz, TipoAlmacenamiento tipoAlmacenamiento,
            List<String> socketsSoportados, String marcaChip, int generacion, int tierChipset, int modulos,
            boolean wifi, TipoCooler tipoCooler, int nivel, TamanioGabinete tamanioGabinete, int radiadorMm,
            ClaseDisipador claseDisipador, int heatpipes) {
        this(socket, ddr, formFactor, watts, capacidadGb, tipoMemoria, gama, certificacion, velocidadMhz,
                tipoAlmacenamiento, socketsSoportados, marcaChip, generacion, tierChipset, modulos, wifi, tipoCooler,
                nivel, tamanioGabinete, radiadorMm, claseDisipador, heatpipes, "", 0, 0, 0, 0);
    }

    public static TechSpecsBuilder builder() {
        return new TechSpecsBuilder()
                .socket("").ddr("").formFactor("").tipoMemoria("").marcaChip("")
                .gama(Gama.DESCONOCIDA).certificacion(Certificacion.NINGUNA)
                .tipoAlmacenamiento(TipoAlmacenamiento.DESCONOCIDO).socketsSoportados(List.of())
                .tipoCooler(TipoCooler.DESCONOCIDO).tamanioGabinete(TamanioGabinete.DESCONOCIDO)
                .claseDisipador(ClaseDisipador.DESCONOCIDA).modelo("");
    }
}
