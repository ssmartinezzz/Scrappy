package ar.scraper.pcs;

import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.Certificacion;

public final class EstimadorDeConsumo {

    private EstimadorDeConsumo() {
    }

    public static int wattsMinimos(Gama gamaPedida, boolean conGpu) {
        if (gamaPedida == Gama.ALTA) return conGpu ? 1000 : 750;
        if (gamaPedida == Gama.MEDIA) return conGpu ? 750 : 550;
        return conGpu ? 650 : 450;
    }

    public static Certificacion certificacionMinima(Gama gamaPedida) {
        if (gamaPedida == Gama.ALTA) return Certificacion.GOLD;
        if (gamaPedida == Gama.MEDIA) return Certificacion.BRONZE;
        return Certificacion.NINGUNA;
    }
}
