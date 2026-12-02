package ar.scraper.indices;

import java.util.function.UnaryOperator;

public final class DeflactorPorRubro {

    private final UnaryOperator<String> indiceDeCategoria;
    private final UnaryOperator<String> indiceDeRubro;

    public DeflactorPorRubro(UnaryOperator<String> indiceDeCategoria, UnaryOperator<String> indiceDeRubro) {
        this.indiceDeCategoria = indiceDeCategoria;
        this.indiceDeRubro = indiceDeRubro;
    }

    public Indice resolver(String rubro, String categoria) {
        String codigo = indiceDeCategoria.apply(categoria);
        if (codigo == null) codigo = indiceDeRubro.apply(rubro);
        return codigo == null ? Indice.IPC : Indice.valueOf(codigo);
    }
}
