package ar.scraper.pcs;

import ar.scraper.model.atributos.tecnologia.TipoCooler;
import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;

public record PreferenciasDeArmado(
        String ddr,
        String marcaCpu,
        String marcaGpu,
        TipoAlmacenamiento tipoAlmacenamiento,
        Boolean ramDual,
        Boolean wifi,
        Integer capacidadMinimaGb,
        TamanioGabinete tamanioGabinete,
        TipoCooler tipoCooler,
        Integer wattsMinimos,
        Integer ramMinimaGb
) {
    public static final PreferenciasDeArmado NINGUNA =
            new PreferenciasDeArmado(null, null, null, null, null, null, null, null, null, null, null);

    public PreferenciasDeArmado {
        if (ddr != null && !ddr.equals("DDR4") && !ddr.equals("DDR5")) {
            throw new IllegalArgumentException("ddr invalida: " + ddr);
        }
        if (marcaCpu != null && !marcaCpu.equals("INTEL") && !marcaCpu.equals("AMD")) {
            throw new IllegalArgumentException("marcaCpu invalida: " + marcaCpu);
        }
        if (marcaGpu != null && !marcaGpu.equals("NVIDIA") && !marcaGpu.equals("AMD")) {
            throw new IllegalArgumentException("marcaGpu invalida: " + marcaGpu);
        }
        if (tipoAlmacenamiento == TipoAlmacenamiento.DESCONOCIDO) {
            throw new IllegalArgumentException(
                    "tipoAlmacenamiento no puede ser DESCONOCIDO: es un centinela de abstención, no un valor pedible");
        }
        if (tamanioGabinete == TamanioGabinete.DESCONOCIDO) {
            throw new IllegalArgumentException(
                    "tamanioGabinete no puede ser DESCONOCIDO: es un centinela de abstención, no un valor pedible");
        }
        if (tipoCooler == TipoCooler.DESCONOCIDO) {
            throw new IllegalArgumentException(
                    "tipoCooler no puede ser DESCONOCIDO: es un centinela de abstención, no un valor pedible");
        }
        if (capacidadMinimaGb != null && capacidadMinimaGb <= 0) {
            throw new IllegalArgumentException("capacidadMinimaGb tiene que ser > 0: " + capacidadMinimaGb);
        }
        if (wattsMinimos != null && wattsMinimos <= 0) {
            throw new IllegalArgumentException("wattsMinimos tiene que ser > 0: " + wattsMinimos);
        }
        if (ramMinimaGb != null && ramMinimaGb <= 0) {
            throw new IllegalArgumentException("ramMinimaGb tiene que ser > 0: " + ramMinimaGb);
        }
    }

    public PreferenciasDeArmado(String ddr, String marcaCpu, String marcaGpu,
            TipoAlmacenamiento tipoAlmacenamiento, Boolean ramDual, Boolean wifi,
            Integer capacidadMinimaGb, TamanioGabinete tamanioGabinete, TipoCooler tipoCooler,
            Integer wattsMinimos) {
        this(ddr, marcaCpu, marcaGpu, tipoAlmacenamiento, ramDual, wifi, capacidadMinimaGb, tamanioGabinete,
                tipoCooler, wattsMinimos, null);
    }

    public PreferenciasDeArmado(String ddr, String marcaCpu, String marcaGpu,
            TipoAlmacenamiento tipoAlmacenamiento, Boolean ramDual, Boolean wifi) {
        this(ddr, marcaCpu, marcaGpu, tipoAlmacenamiento, ramDual, wifi, null, null, null, null, null);
    }
}
