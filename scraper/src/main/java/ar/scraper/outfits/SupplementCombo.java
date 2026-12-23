package ar.scraper.outfits;

import ar.scraper.atributos.SupplementSizeParser;
import ar.scraper.atributos.TaxonomiaDeSuplementos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public class SupplementCombo {

    private final RecommendationService recommendationService;

    public static final Set<String> TIPOS_COMBO_OUTFIT = TaxonomiaDeSuplementos.TIPOS_COMBO_OUTFIT;

    private static String normalizar(String s) {
        return TaxonomiaDeSuplementos.normalizar(s);
    }

    private static final List<String> SUPLEMENTO_CATEGORIA_PRIORIDAD =
            List.of("Proteína Isolada");

    private static final Set<String> SUPLEMENTO_MARCAS_PREFERIDAS =
            Set.of("ENA", "Gold Nutrition", "Star Nutrition", "BSN", "Xtrenght", "Integralmedica");

    private static final Set<String> SUPLEMENTO_MARCAS_PRIORITARIAS = Set.of("BSN", "Integralmedica");

    private static final String MARCA_DE_LINEAS_PREFERIDAS = "BSN";

    private static final String[] SUPLEMENTO_LINEAS_PREFERIDAS = {
        " syntha 6 "
    };

    private static final int CADA_CIEN = 100;

    private static final Set<String> SUBTIPOS_CON_ROTACION_DE_MARCA =
            Set.of("Proteína en Polvo", "Creatina");

    public static List<OutfitService.SupplementTipo> tiposDisponibles() {
        return TaxonomiaDeSuplementos.SUPLEMENTO_SUBTIPOS.stream()
                .map(s -> new OutfitService.SupplementTipo(s.tipo(), s.grupo()))
                .collect(Collectors.toList());
    }

    List<OutfitService.SupplementPick> armarComboSuplementos(List<Product> productos) {
        return armarComboSuplementos(productos, 0);
    }

    List<OutfitService.SupplementPick> armarComboSuplementos(List<Product> productos, double presupuesto) {
        return armarComboSuplementos(productos, presupuesto, null);
    }

    List<OutfitService.SupplementPick> armarComboSuplementos(List<Product> productos, double presupuesto, Set<String> tipos) {
        return armarComboSuplementos(productos, presupuesto, tipos, null);
    }

    List<OutfitService.SupplementPick> armarComboSuplementos(
            List<Product> productos, double presupuesto, Set<String> tipos, Set<String> excluirUrls) {
        if (productos == null) productos = List.of();
        final Set<String> excluir = excluirUrls != null ? excluirUrls : Set.of();
        List<Product> suplementos = productos.stream()
                .filter(p -> AtributosSuplemento.aplicaA(p.categoria(), p.rubro()))
                .collect(Collectors.toList());

        Map<String, List<Product>> porTipo = clasificarPorSubtipo(suplementos);

        List<OutfitService.SupplementPick> combo = new ArrayList<>();
        double remainingBudget = presupuesto;
        for (TaxonomiaDeSuplementos.SubtipoSuplemento subtipo : TaxonomiaDeSuplementos.SUPLEMENTO_SUBTIPOS) {
            if (tipos != null && !tipos.isEmpty() && !tipos.contains(subtipo.tipo())) continue;
            List<Product> candidatos = porTipo.getOrDefault(subtipo.tipo(), List.of());
            if (candidatos.isEmpty()) continue;

            Map<String, Integer> vistasPorMarca = SUBTIPOS_CON_ROTACION_DE_MARCA.contains(subtipo.tipo())
                    ? contarVistasPorMarca(candidatos, excluir) : null;

            if (!excluir.isEmpty()) {
                List<Product> frescos = candidatos.stream()
                        .filter(p -> !excluir.contains(p.url()))
                        .collect(Collectors.toList());
                if (!frescos.isEmpty()) candidatos = frescos;
            }

            Product elegido;
            if (presupuesto > 0) {
                final double rem = remainingBudget;
                List<Product> affordable = candidatos.stream()
                        .filter(p -> p.precio() <= rem)
                        .collect(Collectors.toList());
                if (!affordable.isEmpty()) {
                    elegido = elegirPick(affordable, vistasPorMarca);
                } else {
                    elegido = candidatos.stream()
                            .min(Comparator.comparingDouble(Product::precio))
                            .orElse(candidatos.get(0));
                }
                remainingBudget = Math.max(0, remainingBudget - elegido.precio());
            } else {
                elegido = elegirPick(candidatos, vistasPorMarca);
            }
            combo.add(toSupplementPick(subtipo.tipo(), elegido));
        }
        return combo;
    }

    private Map<String, List<Product>> clasificarPorSubtipo(List<Product> suplementos) {
        Map<String, List<Product>> porTipo = new HashMap<>();
        for (Product p : suplementos) {
            if (p.atributos() instanceof AtributosSuplemento a && a.conSubtipo()) {
                porTipo.computeIfAbsent(a.subtipo(), k -> new ArrayList<>()).add(p);
            }
        }
        return porTipo;
    }

    private Product elegirPick(List<Product> candidatos, Map<String, Integer> vistasPorMarca) {
        List<Product> porCategoria = mejorGrupoDeCategoria(candidatos);
        if (vistasPorMarca != null) {
            List<Product> enRotacion = siguienteEnRotacion(porCategoria, vistasPorMarca);
            if (!enRotacion.isEmpty()) return mejorValor(enRotacion);
        }
        return mejorValor(mejorGrupoDeMarca(porCategoria));
    }

    private List<Product> siguienteEnRotacion(List<Product> candidatos, Map<String, Integer> vistasPorMarca) {
        Map<String, List<Product>> porMarca = new HashMap<>();
        for (Product p : candidatos) {
            String marca = marcaDeRotacion(p);
            if (marca != null) porMarca.computeIfAbsent(marca, k -> new ArrayList<>()).add(p);
        }
        if (porMarca.isEmpty()) return List.of();

        int menosVista = porMarca.keySet().stream()
                .mapToInt(m -> vistasPorMarca.getOrDefault(m, 0)).min().orElseThrow();
        List<String> turno = porMarca.keySet().stream()
                .filter(m -> vistasPorMarca.getOrDefault(m, 0) == menosVista)
                .collect(Collectors.toList());
        List<String> prioritarias = turno.stream()
                .filter(SUPLEMENTO_MARCAS_PRIORITARIAS::contains)
                .collect(Collectors.toList());
        List<String> compiten = prioritarias.isEmpty() ? turno : prioritarias;
        return compiten.stream().flatMap(m -> porMarca.get(m).stream()).collect(Collectors.toList());
    }

    private Map<String, Integer> contarVistasPorMarca(List<Product> candidatos, Set<String> excluir) {
        Map<String, Integer> vistas = new HashMap<>();
        for (Product p : candidatos) {
            if (!excluir.contains(p.url())) continue;
            String marca = marcaDeRotacion(p);
            if (marca != null) vistas.merge(marca, 1, Integer::sum);
        }
        return vistas;
    }

    private String marcaDeRotacion(Product p) {
        if (tieneLineaPreferida(p)) return MARCA_DE_LINEAS_PREFERIDAS;
        if (p.marca() == null) return null;
        return SUPLEMENTO_MARCAS_PREFERIDAS.stream()
                .filter(m -> m.equalsIgnoreCase(p.marca()))
                .findFirst().orElse(null);
    }

    private List<Product> mejorGrupoDeCategoria(List<Product> candidatos) {
        for (String categoria : SUPLEMENTO_CATEGORIA_PRIORIDAD) {
            List<Product> delGrupo = candidatos.stream()
                    .filter(p -> categoria.equals(p.categoria()))
                    .collect(Collectors.toList());
            if (!delGrupo.isEmpty()) return delGrupo;
        }
        return candidatos;
    }

    private List<Product> mejorGrupoDeMarca(List<Product> candidatos) {
        List<Product> prioritarios = candidatos.stream()
                .filter(this::esPrioritario)
                .collect(Collectors.toList());
        if (!prioritarios.isEmpty()) return prioritarios;
        List<Product> preferidos = candidatos.stream()
                .filter(this::esPreferido)
                .collect(Collectors.toList());
        return preferidos.isEmpty() ? candidatos : preferidos;
    }

    private boolean esPrioritario(Product p) {
        if (p.marca() != null && SUPLEMENTO_MARCAS_PRIORITARIAS.stream()
                .anyMatch(m -> m.equalsIgnoreCase(p.marca()))) {
            return true;
        }
        return tieneLineaPreferida(p);
    }

    private boolean esPreferido(Product p) {
        if (p.marca() != null && SUPLEMENTO_MARCAS_PREFERIDAS.stream()
                .anyMatch(m -> m.equalsIgnoreCase(p.marca()))) {
            return true;
        }
        return tieneLineaPreferida(p);
    }

    private boolean tieneLineaPreferida(Product p) {
        String nombre = normalizar(p.nombre() == null ? "" : p.nombre());
        for (String linea : SUPLEMENTO_LINEAS_PREFERIDAS) {
            if (nombre.contains(linea)) return true;
        }
        return false;
    }

    private Product mejorValor(List<Product> candidatos) {
        List<Medido> medidos = candidatos.stream()
                .map(p -> new Medido(p, tamanioDe(p)))
                .collect(Collectors.toList());

        FamiliaDeTamanio dominante = familiaDominante(medidos);
        List<Medido> comparables = medidos.stream()
                .filter(m -> m.tamano().familia() == dominante)
                .collect(Collectors.toList());

        if (!comparables.isEmpty()) {
            return comparables.stream()
                    .min(Comparator
                            .comparingDouble((Medido m) -> m.producto().precio() / m.tamano().magnitud())
                            .thenComparingDouble(m -> -recommendationService.baseMlScore(m.producto()))
                            .thenComparing(m -> urlDe(m.producto())))
                    .map(Medido::producto)
                    .orElseThrow();
        }

        return candidatos.stream()
                .min(Comparator
                        .comparingDouble((Product p) -> -recommendationService.baseMlScore(p))
                        .thenComparingDouble(Product::precio)
                        .thenComparing(SupplementCombo::urlDe))
                .orElseThrow();
    }

    private record Medido(Product producto, SupplementSizeParser.Tamano tamano) { }

    private static SupplementSizeParser.Tamano tamanioDe(Product p) {
        return p.atributos() instanceof AtributosSuplemento a
                ? new SupplementSizeParser.Tamano(a.tamanioFamilia(), a.tamanioValor())
                : SupplementSizeParser.Tamano.DESCONOCIDO;
    }

    private static FamiliaDeTamanio familiaDominante(List<Medido> medidos) {
        Map<FamiliaDeTamanio, Integer> conteo = new HashMap<>();
        for (Medido m : medidos) {
            if (m.tamano().conocido()) conteo.merge(m.tamano().familia(), 1, Integer::sum);
        }
        FamiliaDeTamanio mejor = FamiliaDeTamanio.DESCONOCIDA;
        int mejorConteo = 0;
        for (FamiliaDeTamanio f : List.of(FamiliaDeTamanio.MASA,
                FamiliaDeTamanio.VOLUMEN, FamiliaDeTamanio.CONTEO)) {
            int c = conteo.getOrDefault(f, 0);
            if (c > mejorConteo) {
                mejor = f;
                mejorConteo = c;
            }
        }
        return mejor;
    }

    private static String urlDe(Product p) {
        return StringUtils.defaultString(p.url());
    }

    private OutfitService.SupplementPick toSupplementPick(String tipo, Product p) {
        String img = StringUtils.defaultString(p.imagenUrl());
        if (img.startsWith("//")) img = "https:" + img;
        return new OutfitService.SupplementPick(
                tipo,
                StringUtils.defaultString(p.sitio()),
                StringUtils.defaultString(p.nombre()),
                p.precio(),
                StringUtils.defaultString(p.url()),
                img,
                StringUtils.defaultString(p.marca()),
                medidaDe(p));
    }

    private static OutfitService.Medida medidaDe(Product p) {
        SupplementSizeParser.Tamano tamano = tamanioDe(p);
        return switch (tamano.familia()) {
            case MASA -> new OutfitService.Medida(tamano.magnitud(), "g", CADA_CIEN);
            case VOLUMEN -> new OutfitService.Medida(tamano.magnitud(), "ml", CADA_CIEN);
            case CONTEO -> new OutfitService.Medida(tamano.magnitud(), SupplementSizeParser.sustantivo(p.nombre()), 1);
            case DESCONOCIDA -> null;
        };
    }
}
