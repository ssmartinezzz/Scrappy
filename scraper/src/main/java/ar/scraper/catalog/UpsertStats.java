package ar.scraper.catalog;

public record UpsertStats(int nuevos, int actualizados, int sinCambios, int desactivados) {

    public static final UpsertStats CERO = new UpsertStats(0, 0, 0, 0);

    public UpsertStats sumar(UpsertStats otra) {
        return new UpsertStats(nuevos + otra.nuevos, actualizados + otra.actualizados,
                sinCambios + otra.sinCambios, desactivados + otra.desactivados);
    }
}
