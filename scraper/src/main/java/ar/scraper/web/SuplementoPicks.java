package ar.scraper.web;

import ar.scraper.outfits.OutfitService;
import ar.scraper.web.dto.OutfitsDtos;

import java.util.ArrayList;
import java.util.List;

final class SuplementoPicks {

    private SuplementoPicks() {}

    static List<OutfitsDtos.SuplementoPick> desde(List<OutfitService.SupplementPick> picks) {
        List<OutfitsDtos.SuplementoPick> out = new ArrayList<>();
        for (var pick : picks) {
            out.add(new OutfitsDtos.SuplementoPick(pick.tipo(), seguro(pick.sitio()), seguro(pick.nombre()),
                    pick.precio(), seguro(pick.url()), seguro(pick.img()), seguro(pick.marca()),
                    tamanio(pick.medida()), precioUnitario(pick.precio(), pick.medida())));
        }
        return out;
    }

    private static OutfitsDtos.Tamanio tamanio(OutfitService.Medida medida) {
        if (medida == null) return null;
        return new OutfitsDtos.Tamanio((double) Math.round(medida.valor()), medida.unidad());
    }

    private static OutfitsDtos.PrecioUnitario precioUnitario(double precio, OutfitService.Medida medida) {
        if (medida == null) return null;
        double valor = Math.round(precio * medida.cada() * 100 / medida.valor()) / 100.0;
        return new OutfitsDtos.PrecioUnitario(valor, medida.cada(), medida.unidad());
    }

    private static String seguro(String s) { return s != null ? s : ""; }
}
