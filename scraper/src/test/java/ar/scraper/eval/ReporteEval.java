package ar.scraper.eval;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

record ReporteEval(List<CasoEval> casos, Map<String, Map<Integer, String>> salidas) {

    private static final int MINIMO_POR_CATEGORIA = 8;

    private record Nota(int aciertos, int total) {
        double valor() {
            return total == 0 ? 0 : (double) aciertos / total;
        }

        String texto() {
            return String.format(Locale.ROOT, "%.1f%% (%d/%d)", 100 * valor(), aciertos, total);
        }
    }

    List<CasoEval> fallos(String etapa) {
        return fallosDe(etapa, casos);
    }

    private boolean acierta(String etapa, CasoEval c) {
        return c.acepta(salidas.get(etapa).get(c.id()));
    }

    private Nota nota(String etapa, List<CasoEval> grupo) {
        List<CasoEval> puntuables = grupo.stream().filter(CasoEval::puntuable).toList();
        return new Nota((int) puntuables.stream().filter(c -> acierta(etapa, c)).count(), puntuables.size());
    }

    private double ponderada(String etapa, List<CasoEval> grupo) {
        Map<String, List<CasoEval>> estratos = grupo.stream().filter(CasoEval::puntuable)
                .collect(Collectors.groupingBy(CasoEval::estrato));
        double peso = estratos.values().stream().mapToInt(e -> e.get(0).nEstrato()).sum();
        return estratos.values().stream()
                .mapToDouble(e -> e.get(0).nEstrato() * nota(etapa, e).valor()).sum() / peso;
    }

    String markdown() {
        StringBuilder md = new StringBuilder("# Eval de categorías\n");
        List<String> etapas = List.copyOf(salidas.keySet());
        tabla(md, "Global", "Partición", etapas, "particion");
        tabla(md, "Por rubro", "Rubro", etapas, "estrato");
        String ultima = "renormalizado";
        List<CasoEval> dev = casos.stream().filter(c -> "dev".equals(c.particion())).toList();
        md.append("\n## Por categoría, `").append(ultima).append("` (mínimo ")
                .append(MINIMO_POR_CATEGORIA).append(" casos)\n\n| Categoría | Precisión | Recall |\n|---|---|---|\n");
        porCategoria(md, ultima);
        md.append("\n## Confusiones en dev, `").append(ultima).append("`\n\n| Esperada | Devuelta | Casos |\n|---|---|---|\n");
        fallosDe(ultima, dev).stream()
                .collect(Collectors.groupingBy(c -> c.etiqueta() + " | " + salidas.get(ultima).get(c.id()),
                        TreeMap::new, Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()))
                .forEach(e -> md.append("| ").append(e.getKey()).append(" | ").append(e.getValue()).append(" |\n"));
        return md.toString();
    }

    private List<CasoEval> fallosDe(String etapa, List<CasoEval> grupo) {
        return grupo.stream().filter(CasoEval::puntuable).filter(c -> !acierta(etapa, c)).toList();
    }

    private void tabla(StringBuilder md, String titulo, String columna, List<String> etapas, String eje) {
        boolean global = "particion".equals(eje);
        Function<CasoEval, String> clave = global ? CasoEval::particion : CasoEval::estrato;
        md.append("\n## ").append(titulo).append("\n\n| ").append(columna).append(" | ")
                .append(String.join(" | ", etapas)).append(" |\n|---").append("|---".repeat(etapas.size())).append("|\n");
        Map<String, List<CasoEval>> grupos = casos.stream().collect(Collectors.groupingBy(clave, TreeMap::new, Collectors.toList()));
        if (global) grupos.put("total", casos);
        grupos.forEach((nombre, grupo) -> {
            md.append("| ").append(nombre);
            etapas.forEach(etapa -> {
                md.append(" | ").append(nota(etapa, grupo).texto());
                if (global) md.append(String.format(Locale.ROOT, ", ponderada %.1f%%", 100 * ponderada(etapa, grupo)));
            });
            md.append(" |\n");
        });
    }

    private void porCategoria(StringBuilder md, String etapa) {
        Map<Integer, String> salida = salidas.get(etapa);
        TreeSet<String> categorias = new TreeSet<>(salida.values());
        casos.stream().filter(CasoEval::puntuable).map(CasoEval::etiqueta).forEach(categorias::add);
        for (String categoria : categorias) {
            Nota precision = nota(etapa, casos.stream().filter(c -> categoria.equals(salida.get(c.id()))).toList());
            Nota recall = nota(etapa, casos.stream().filter(c -> categoria.equals(c.etiqueta())).toList());
            if (Math.max(precision.total(), recall.total()) < MINIMO_POR_CATEGORIA) continue;
            md.append("| ").append(categoria).append(" | ").append(precision.texto()).append(" | ")
                    .append(recall.texto()).append(" |\n");
        }
    }
}
