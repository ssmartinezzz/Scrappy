package ar.scraper.indices;

import java.util.List;

public interface IndicePort {

    void guardar(List<PuntoIndice> puntos);

    List<PuntoIndice> serie(Indice indice);
}
