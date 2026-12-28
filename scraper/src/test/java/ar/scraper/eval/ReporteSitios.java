package ar.scraper.eval;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

record ReporteSitios(List<CasoEval> casos, Map<Integer, String> salida) {

    private static final double MAXIMO_FALLOS = 0.10;
    private static final String SIN_CATEGORIA = "Otros";

    Map<String, List<CasoEval>> porSitio() {
        return casos.stream().filter(CasoEval::puntuable)
                .collect(Collectors.groupingBy(CasoEval::sitioKey, TreeMap::new, Collectors.toList()));
    }

    List<CasoEval> fallos(List<CasoEval> grupo) {
        return grupo.stream().filter(c -> !c.acepta(salida.get(c.id()))).toList();
    }

    boolean bajoMinimo(List<CasoEval> grupo) {
        return fallos(grupo).size() > Math.max(1, grupo.size() * MAXIMO_FALLOS);
    }

    String describir(CasoEval c) {
        return c.sitioKey() + " " + c.id() + " " + c.nombre() + ": esperaba " + c.etiqueta() + ", dio " + salida.get(c.id());
    }

    String markdown() {
        StringBuilder md = new StringBuilder("# Eval por sitio\n\n| Sitio | dev | test | total | `Otros` de más | Hojas sin mapear |\n|---|---|---|---|---|---|\n");
        porSitio().entrySet().stream()
                .sorted(Comparator.comparingDouble(e -> acierto(e.getValue())))
                .forEach(e -> md.append(fila(e.getKey(), e.getValue())));
        md.append("\n## Fallos en dev\n\n| Sitio | Id | Producto | Ruta | Esperada | Devuelta |\n|---|---|---|---|---|---|\n");
        porSitio().forEach((sitio, grupo) -> fallos(particion(grupo, "dev")).forEach(c -> md.append("| ")
                .append(String.join(" | ", sitio, String.valueOf(c.id()), celda(c.nombre()), celda(c.ruta()), c.etiqueta(), salida.get(c.id())))
                .append(" |\n")));
        return md.toString();
    }

    private String fila(String sitio, List<CasoEval> grupo) {
        long otros = fallos(grupo).stream().filter(c -> SIN_CATEGORIA.equals(salida.get(c.id()))).count();
        TreeSet<String> sinMapear = grupo.stream().filter(c -> c.hoja() != null && c.hojaCategoria() == null)
                .map(CasoEval::ruta).collect(Collectors.toCollection(TreeSet::new));
        return "| " + String.join(" | ", sitio, nota(particion(grupo, "dev")), nota(particion(grupo, "test")), nota(grupo),
                String.valueOf(otros), String.valueOf(sinMapear.size())) + " |\n";
    }

    private double acierto(List<CasoEval> grupo) {
        return 1 - (double) fallos(grupo).size() / grupo.size();
    }

    private String nota(List<CasoEval> grupo) {
        if (grupo.isEmpty()) return "-";
        return String.format(Locale.ROOT, "%.0f%% (%d/%d)", 100 * acierto(grupo), grupo.size() - fallos(grupo).size(), grupo.size());
    }

    private static List<CasoEval> particion(List<CasoEval> grupo, String particion) {
        return grupo.stream().filter(c -> particion.equals(c.particion())).toList();
    }

    private static String celda(String texto) {
        return texto == null ? "" : texto.replace("|", "/");
    }
}
