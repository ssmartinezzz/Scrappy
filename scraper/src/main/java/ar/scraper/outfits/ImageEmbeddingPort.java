package ar.scraper.outfits;

public interface ImageEmbeddingPort {

    @FunctionalInterface
    interface Fila {
        void aceptar(String imageUrl, int dim, byte[] blob);
    }

    void leerIndumentariaActiva(String versionModelo, Fila fila);
}
