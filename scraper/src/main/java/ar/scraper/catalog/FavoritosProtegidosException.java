package ar.scraper.catalog;

import ar.scraper.model.PersistenciaException;

public class FavoritosProtegidosException extends PersistenciaException {

    private final long favoritosBloqueantes;

    public FavoritosProtegidosException(long favoritosBloqueantes) {
        super("No se puede vaciar el catálogo: " + favoritosBloqueantes
                + " producto(s) favorito(s) todavía existen.");
        this.favoritosBloqueantes = favoritosBloqueantes;
    }

    public long getFavoritosBloqueantes() {
        return favoritosBloqueantes;
    }
}
