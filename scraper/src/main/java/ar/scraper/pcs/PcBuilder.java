package ar.scraper.pcs;

import ar.scraper.model.Product;
import ar.scraper.pcs.reglas.ReglaCapacidadMinima;
import ar.scraper.pcs.reglas.ReglaCertificacion;
import ar.scraper.pcs.reglas.ReglaCompatibilidad;
import ar.scraper.pcs.reglas.ReglaCoolerDeCpu;
import ar.scraper.pcs.reglas.ReglaDdr;
import ar.scraper.pcs.reglas.ReglaDdrPedidaMother;
import ar.scraper.pcs.reglas.ReglaDdrPedidaRam;
import ar.scraper.pcs.reglas.ReglaDiscoInterno;
import ar.scraper.pcs.reglas.ReglaFormFactor;
import ar.scraper.pcs.reglas.ReglaGama;
import ar.scraper.pcs.reglas.ReglaMarcaChip;
import ar.scraper.pcs.reglas.ReglaPlataformaConCpu;
import ar.scraper.pcs.reglas.ReglaRamDual;
import ar.scraper.pcs.reglas.ReglaRamMinimaGb;
import ar.scraper.pcs.reglas.ReglaSocket;
import ar.scraper.pcs.reglas.ReglaSocketCooler;
import ar.scraper.pcs.reglas.ReglaSodimm;
import ar.scraper.pcs.reglas.ReglaTamanioGabinete;
import ar.scraper.pcs.reglas.ReglaTipoAlmacenamiento;
import ar.scraper.pcs.reglas.ReglaTipoCoolerPedido;
import ar.scraper.pcs.reglas.ReglaWatts;
import ar.scraper.pcs.reglas.ReglaWifi;
import ar.scraper.pcs.specs.CpuSpecsReader;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TamanioGabinete;

public class PcBuilder {

    private static final double MEDIO_CENTAVO = 0.005;

    private static SlotDeArmado slotCooler(PreferenciasDeArmado prefs) {
        return new SlotDeArmado("cooler", "Cooler",
                List.of(new ReglaCoolerDeCpu(), new ReglaSocketCooler(), new ReglaTipoCoolerPedido(prefs.tipoCooler())),
                new CriterioPorEjesTecnicos(EjesTecnicos.COOLER));
    }

    public PcBuilder() {
    }

    public static void soltarMemo() {
        MemoDeCatalogo.soltar();
    }

    private static final java.util.regex.Pattern COMBO = java.util.regex.Pattern.compile(
            "\\bcombo\\b|\\+\\s*(kit|procesador|micro|cpu|mother|motherboard|memoria|ram|monitor|fuente|teclado|mouse|auricular)\\b",
            java.util.regex.Pattern.CASE_INSENSITIVE);

    private static final java.util.regex.Pattern OUTLET = java.util.regex.Pattern.compile(
            "\\boutlet\\b", java.util.regex.Pattern.CASE_INSENSITIVE);

    static boolean esOutlet(String nombre) {
        return nombre != null && OUTLET.matcher(nombre).find();
    }

    static boolean esCombo(String nombre) {
        return nombre != null && COMBO.matcher(nombre).find();
    }

    public PcBuild armar(List<Product> productos, double presupuesto, boolean conGpu, Set<String> excluirUrls) {
        return armar(productos, presupuesto, conGpu, excluirUrls, null);
    }

    public PcBuild armar(List<Product> productos, double presupuesto, boolean conGpu, Set<String> excluirUrls,
            Gama gamaPedida) {
        return armar(productos, presupuesto, conGpu, excluirUrls, gamaPedida, PreferenciasDeArmado.NINGUNA);
    }

    public PcBuild armar(List<Product> productos, double presupuesto, boolean conGpu, Set<String> excluirUrls,
            Gama gamaPedida, PreferenciasDeArmado prefs) {
        return armar(productos, presupuesto, conGpu, excluirUrls, gamaPedida, prefs, Uso.GAMING);
    }

    public PcBuild armar(List<Product> productos, double presupuesto, boolean conGpu, Set<String> excluirUrls,
            Gama gamaPedida, PreferenciasDeArmado prefs, Uso uso) {
        return armar(productos, presupuesto, conGpu, excluirUrls, gamaPedida, prefs, uso, ModoPresupuesto.AHORRAR);
    }

    public PcBuild armar(List<Product> productos, double presupuesto, boolean conGpu, Set<String> excluirUrls,
            Gama gamaPedida, PreferenciasDeArmado prefs, Uso uso, ModoPresupuesto modo) {
        return armar(productos, presupuesto, conGpu, excluirUrls, gamaPedida, prefs, uso, modo,
                CambioDeParte.NINGUNO);
    }

    public PcBuild armar(List<Product> productos, double presupuesto, boolean conGpu, Set<String> excluirUrls,
            Gama gamaPedida, PreferenciasDeArmado prefs, Uso uso, ModoPresupuesto modo, CambioDeParte cambio) {
        if (productos == null) productos = List.of();
        final Set<String> excluir = excluirUrls != null ? excluirUrls : Set.of();
        final PreferenciasDeArmado preferencias = prefs != null ? prefs : PreferenciasDeArmado.NINGUNA;
        final Uso usoResuelto = uso != null ? uso : Uso.GAMING;
        final boolean gastarTodo = modo == ModoPresupuesto.GASTAR_TODO && presupuesto > 0;

        final List<Product> catalogo = productos;
        final MemoDeCatalogo memo = MemoDeCatalogo.de(catalogo);

        List<SlotDeArmado> slots;
        if (usoResuelto == Uso.HOMELAB && preferencias.tamanioGabinete() == TamanioGabinete.MINI) {
            slots = new ArrayList<>(slotsMiniPc(preferencias));
        } else if (usoResuelto == Uso.HOMELAB) {
            slots = new ArrayList<>(slotsFijosHomelab(preferencias));
            insertarCoolerYGpu(slots, gamaPedida, conGpu || cambio.fija("gpu"), preferencias);
        } else {
            slots = new ArrayList<>(slotsFijos(preferencias));
            insertarCoolerYGpu(slots, gamaPedida, conGpu || cambio.fija("gpu"), preferencias);
        }

        abrirCoolerPorLoFijado(slots, cambio, memo.todos(catalogo, "CPU"), preferencias);
        final Map<String, Product> fijados = fijados(slots, cambio, c -> memo.todos(catalogo, c));

        Map<String, List<Product>> poolsDisponibles = new HashMap<>();
        Function<String, List<Product>> poolsSinFijar = categoria -> poolsDisponibles.computeIfAbsent(categoria,
                c -> cambio.pedido()
                        ? paraElCambio(memo.pool(catalogo, c, excluir), excluir, cambio, memo::specsDe)
                        : memo.pool(catalogo, c, excluir));
        Map<String, List<Product>> soloLoFijado = soloLoFijado(slots, fijados);
        Function<String, List<Product>> pools = categoria -> {
            List<Product> fijado = soloLoFijado.get(categoria);
            return fijado != null ? fijado : poolsSinFijar.apply(categoria);
        };

        List<PcPick> picks = new ArrayList<>();
        List<String> sinStock = new ArrayList<>();
        List<String> sinCompatible = new ArrayList<>();
        Map<String, String> mensajes = new LinkedHashMap<>();
        informarFijadosImposibles(slots, cambio, fijados, sinStock, sinCompatible, mensajes);
        CuotasDePresupuesto cuotas = CuotasDePresupuesto.para(slots, usoResuelto)
                .conFijados(preciosDe(fijados), presupuesto);
        double arrastre = 0;
        int wattsMin = Math.max(EstimadorDeConsumo.wattsMinimos(gamaPedida, conGpu),
                preferencias.wattsMinimos() != null ? preferencias.wattsMinimos() : 0);
        Certificacion certMin = EstimadorDeConsumo.certificacionMinima(gamaPedida);
        ContextoDeArmado contexto =
                ContextoDeArmado.inicial(wattsMin, gamaPedida, certMin, preferencias, Set.of(),
                        presupuesto <= 0, memo::specsDe);
        if (gamaPedida != null && indiceDeSiExiste(slots, "cpu") >= 0) {
            contexto = contexto.conSocketsConCpuElegible(
                    socketsConCpuElegible(memo.todos(catalogo, "CPU"), excluir, gamaPedida, preferencias, contexto));
        }
        int iCpu = indiceDeSiExiste(slots, "cpu");
        Map<String, Product> cpuObjetivo = Map.of();
        if (iCpu >= 0) {
            Map<String, Double> techos = presupuesto > 0
                    ? techoCpuPorSocket(pools, slots, cuotas, presupuesto, contexto)
                    : Map.of();
            double techoSinMother = presupuesto > 0 ? cuotas.cuota("cpu", presupuesto) : Double.MAX_VALUE;
            cpuObjetivo = cpuObjetivoPorSocket(pools, slots.get(iCpu), techos, techoSinMother,
                    contexto, EjesTecnicos.cpu(usoResuelto));
            Map<String, TechSpecs> mejorCpu = new LinkedHashMap<>();
            for (Map.Entry<String, Product> e : cpuObjetivo.entrySet()) {
                mejorCpu.put(e.getKey(), contexto.specsDe(e.getValue()));
            }
            contexto = contexto.conMejorCpuPorSocket(mejorCpu);
        }
        final Map<String, Product> cpuObjetivoFinal = cpuObjetivo;
        final ContextoDeArmado contextoPrevioAMother = contexto;
        Map<String, Product> elegidos = new LinkedHashMap<>();

        SlotDeArmado coolerAgregado = null;
        for (int i = 0; i < slots.size(); i++) {
            SlotDeArmado slot = slots.get(i);
            if (cambio.fija(slot.nombre()) && !fijados.containsKey(slot.nombre())) continue;
            List<Product> pool = fijados.containsKey(slot.nombre())
                    ? List.of(fijados.get(slot.nombre())) : pools.apply(slot.categoria());
            if (!picks.isEmpty() || !fijados.isEmpty()) {
                Set<String> yaElegidos = urlsDeOtros(slot.nombre(), picks, fijados);
                pool = pool.stream().filter(p -> !yaElegidos.contains(p.url())).collect(Collectors.toList());
            }
            if (pool.isEmpty()) {
                sinStock.add(slot.nombre());
                mensajes.put(slot.nombre(), cambio.pedido()
                        ? "no quedan otras opciones en la categoría " + slot.categoria()
                        : "no hay productos en la categoría " + slot.categoria());
                continue;
            }

            final ContextoDeArmado contextoActual = contexto;
            List<Product> compatibles = pool.stream()
                    .filter(p -> primeraQueVeta(slot, p, contextoActual).isEmpty())
                    .collect(Collectors.toList());
            if (compatibles.isEmpty()) {
                sinCompatible.add(slot.nombre());
                mensajes.put(slot.nombre(), mensajeSinCompatible(slot, pool, contextoActual));
                continue;
            }
            if ("mother".equals(slot.nombre()) && !fijados.isEmpty() && !cambio.fija("mother")) {
                compatibles = compatibles.stream()
                        .filter(p -> aceptaLoFijado(p, fijados, slots, contextoActual))
                        .collect(Collectors.toList());
                if (compatibles.isEmpty()) {
                    sinCompatible.add(slot.nombre());
                    mensajes.put(slot.nombre(), "ninguna motherboard es compatible con las partes fijadas");
                    continue;
                }
            }

            Product elegido;
            if (presupuesto > 0) {
                final double reservado = slot == coolerAgregado ? arrastre : 0;
                final double disponible = cuotas.cuota(slot.nombre(), presupuesto) + arrastre - reservado;
                final double cuotaCpu = cuotas.cuota("cpu", presupuesto);
                List<Product> affordable = compatibles.stream()
                        .filter(p -> p.precio() <= disponible + MEDIO_CENTAVO)
                        .filter(p -> !"mother".equals(slot.nombre())
                                || dejaLugarAlCpu(p, cpuObjetivoFinal, disponible + cuotaCpu, contextoActual))
                        .collect(Collectors.toList());
                if (!affordable.isEmpty()) {
                    elegido = slot.criterio().elegir(affordable, contextoActual);
                } else {
                    elegido = compatibles.stream()
                            .min(Comparator.comparingDouble(Product::precio))
                            .orElseThrow();
                }
                arrastre = Math.max(0, disponible + reservado - elegido.precio());
            } else {
                elegido = slot.criterio().elegir(compatibles, contextoActual);
            }

            TechSpecs specs = contexto.specsDe(elegido);
            if ("mother".equals(slot.nombre())) {
                contexto = contexto.conMother(specs);
            }
            picks.add(toPick(slot.nombre(), elegido, specs));
            elegidos.put(slot.nombre(), elegido);
            if ("cpu".equals(slot.nombre()) && CpuSpecsReader.diceSinCooler(elegido.nombre())
                    && indiceDeSiExiste(slots, "cooler") < 0) {
                coolerAgregado = slotCooler(preferencias);
                slots.add(i + 1, coolerAgregado);
                cuotas = cuotas.agregando("cooler", resueltosAlElegirCpu(fijados));
            }
        }

        double totalEstimado = picks.stream().mapToDouble(PcPick::precio).sum();
        if (gastarTodo && !cambio.fija("mother") && elegidos.containsKey("mother") && presupuesto > totalEstimado) {
            Product mejorada = motherConElSobrante(elegidos, slots, pools, contextoPrevioAMother,
                    presupuesto - totalEstimado);
            if (mejorada != elegidos.get("mother")) {
                TechSpecs specs = contexto.specsDe(mejorada);
                contexto = contextoPrevioAMother.conMother(specs);
                picks.set(indiceDePick(picks, "mother"), toPick("mother", mejorada, specs));
                totalEstimado = picks.stream().mapToDouble(PcPick::precio).sum();
            }
        }
        return new PcBuild(picks, sinStock, sinCompatible, presupuesto, totalEstimado, mensajes,
                referencias(picks, excluir.isEmpty() && !cambio.pedido() ? pools : c -> memo.pool(catalogo, c, Set.of()),
                        contexto, usoResuelto),
                presupuesto > 0 && totalEstimado > presupuesto
                        ? cambioMasBarato(elegidos, slots, poolsSinFijar, contextoPrevioAMother, contexto,
                                totalEstimado, presupuesto)
                        : Optional.empty());
    }

    private static void abrirCoolerPorLoFijado(List<SlotDeArmado> slots, CambioDeParte cambio, List<Product> cpus,
            PreferenciasDeArmado preferencias) {
        int iCpu = indiceDeSiExiste(slots, "cpu");
        if (iCpu < 0 || indiceDeSiExiste(slots, "cooler") >= 0) return;
        boolean cpuFijadaSinCooler = cpus.stream()
                .filter(p -> p.url().equals(cambio.fijar().get("cpu")))
                .anyMatch(p -> CpuSpecsReader.diceSinCooler(p.nombre()));
        if (cambio.fija("cooler") || cpuFijadaSinCooler) slots.add(iCpu + 1, slotCooler(preferencias));
    }

    private static Map<String, Product> fijados(List<SlotDeArmado> slots, CambioDeParte cambio,
            Function<String, List<Product>> catalogo) {
        Map<String, Product> fijados = new LinkedHashMap<>();
        for (SlotDeArmado slot : slots) {
            if (!cambio.fija(slot.nombre())) continue;
            catalogo.apply(slot.categoria()).stream()
                    .filter(p -> p.url().equals(cambio.fijar().get(slot.nombre()))).findFirst()
                    .ifPresent(p -> fijados.put(slot.nombre(), p));
        }
        return fijados;
    }

    private static Map<String, List<Product>> soloLoFijado(List<SlotDeArmado> slots, Map<String, Product> fijados) {
        Map<String, List<Product>> porCategoria = new HashMap<>();
        for (SlotDeArmado slot : slots) {
            Product fijado = fijados.get(slot.nombre());
            boolean unico = slots.stream().filter(s -> s.categoria().equals(slot.categoria())).count() == 1;
            if (fijado != null && unico) porCategoria.put(slot.categoria(), List.of(fijado));
        }
        return porCategoria;
    }

    private static List<Product> paraElCambio(List<Product> pool, Set<String> excluir, CambioDeParte cambio,
            Function<Product, TechSpecs> specs) {
        return pool.stream()
                .filter(p -> !excluir.contains(p.url()))
                .filter(p -> cambio.excluirSocket().isEmpty() || !esDePlataforma(p)
                        || esOtroSocket(specs.apply(p).socket(), cambio.excluirSocket()))
                .toList();
    }

    private static boolean esDePlataforma(Product p) {
        return "Motherboard".equals(p.categoria()) || "CPU".equals(p.categoria());
    }

    private static boolean esOtroSocket(String socket, String excluido) {
        return !socket.isEmpty() && !socket.equals(excluido);
    }

    private static void informarFijadosImposibles(List<SlotDeArmado> slots, CambioDeParte cambio,
            Map<String, Product> fijados, List<String> sinStock, List<String> sinCompatible,
            Map<String, String> mensajes) {
        for (String slot : cambio.fijar().keySet()) {
            if (fijados.containsKey(slot)) continue;
            boolean existe = indiceDeSiExiste(slots, slot) >= 0;
            (existe ? sinStock : sinCompatible).add(slot);
            mensajes.put(slot, existe ? "la parte fijada ya no está disponible"
                    : "este armado no lleva la parte fijada");
        }
    }

    private static Map<String, Double> preciosDe(Map<String, Product> fijados) {
        return fijados.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().precio()));
    }

    private static Set<String> urlsDeOtros(String slot, List<PcPick> picks, Map<String, Product> fijados) {
        Set<String> urls = picks.stream().map(PcPick::url).collect(Collectors.toSet());
        fijados.forEach((nombre, p) -> {
            if (!nombre.equals(slot)) urls.add(p.url());
        });
        return urls;
    }

    private static Set<String> resueltosAlElegirCpu(Map<String, Product> fijados) {
        Set<String> resueltos = new LinkedHashSet<>(fijados.keySet());
        resueltos.add("mother");
        resueltos.add("cpu");
        return resueltos;
    }

    private boolean aceptaLoFijado(Product mother, Map<String, Product> fijados, List<SlotDeArmado> slots,
            ContextoDeArmado contexto) {
        TechSpecs specs = contexto.specsDe(mother);
        Product cpu = fijados.get("cpu");
        String socketCpu = cpu == null ? "" : contexto.specsDe(cpu).socket();
        return (socketCpu.isEmpty() || socketCpu.equals(specs.socket()))
                && dejaIntactosLosDemas(fijados, slots, contexto.conMother(specs));
    }

    private Optional<CambioMasBarato> cambioMasBarato(Map<String, Product> elegidos, List<SlotDeArmado> slots,
            Function<String, List<Product>> pools, ContextoDeArmado contextoPrevio, ContextoDeArmado contexto,
            double total, double presupuesto) {
        CambioMasBarato mejor = null;
        for (Map.Entry<String, Product> e : elegidos.entrySet()) {
            Product actual = e.getValue();
            double techo = actual.precio() - (total - presupuesto);
            if (techo <= 0) continue;
            SlotDeArmado slot = slots.get(indiceDe(slots, e.getKey()));
            ContextoDeArmado contextoDelSlot = "mother".equals(slot.nombre()) ? contextoPrevio : contexto;
            List<Product> candidatos = pools.apply(slot.categoria()).stream()
                    .filter(p -> p.precio() <= techo)
                    .filter(p -> elegidos.values().stream().noneMatch(otro -> otro.url().equals(p.url())))
                    .filter(p -> primeraQueVeta(slot, p, contextoDelSlot).isEmpty())
                    .filter(p -> tieneDatoClave(slot.categoria(), contexto.specsDe(p)))
                    .filter(p -> encajaConElResto(slot, p, elegidos, slots, contextoPrevio))
                    .toList();
            if (candidatos.isEmpty()) continue;
            Product cambio = slot.criterio().elegir(candidatos, contextoDelSlot);
            double totalNuevo = total - actual.precio() + cambio.precio();
            if (mejor == null || totalNuevo > mejor.total()) {
                mejor = new CambioMasBarato(toPick(slot.nombre(), cambio, contexto.specsDe(cambio)), totalNuevo);
            }
        }
        return Optional.ofNullable(mejor);
    }

    private static boolean tieneDatoClave(String categoria, TechSpecs specs) {
        return switch (categoria) {
            case "Fuente" -> specs.watts() > 0;
            case "RAM" -> specs.capacidadGb() > 0;
            case "Almacenamiento" -> specs.capacidadGb() > 0;
            case "CPU" -> !specs.socket().isEmpty();
            case "GPU" -> specs.gama() != Gama.DESCONOCIDA;
            default -> true;
        };
    }

    private boolean encajaConElResto(SlotDeArmado slot, Product cambio, Map<String, Product> elegidos,
            List<SlotDeArmado> slots, ContextoDeArmado contextoPrevio) {
        if ("cpu".equals(slot.nombre())) {
            return elegidos.containsKey("cooler") || !CpuSpecsReader.diceSinCooler(cambio.nombre());
        }
        if (!"mother".equals(slot.nombre())) return true;
        TechSpecs specs = contextoPrevio.specsDe(cambio);
        return contextoPrevio.specsDe(elegidos.get("mother")).socket().equals(specs.socket())
                && dejaIntactosLosDemas(elegidos, slots, contextoPrevio.conMother(specs));
    }

    private Product motherConElSobrante(Map<String, Product> elegidos, List<SlotDeArmado> slots,
            Function<String, List<Product>> pools, ContextoDeArmado contextoPrevio, double sobrante) {
        Product actual = elegidos.get("mother");
        SlotDeArmado slotMother = slots.get(indiceDe(slots, "mother"));
        Set<String> deOtros = elegidos.entrySet().stream()
                .filter(e -> !"mother".equals(e.getKey()))
                .map(e -> e.getValue().url()).collect(Collectors.toSet());
        String socketActual = contextoPrevio.specsDe(actual).socket();
        List<Product> candidatas = new ArrayList<>();
        candidatas.add(actual);
        for (Product p : pools.apply(slotMother.categoria())) {
            if (p == actual || deOtros.contains(p.url()) || p.precio() > actual.precio() + sobrante) continue;
            TechSpecs specs = contextoPrevio.specsDe(p);
            if (!socketActual.equals(specs.socket())) continue;
            if (primeraQueVeta(slotMother, p, contextoPrevio).isPresent()) continue;
            if (!dejaIntactosLosDemas(elegidos, slots, contextoPrevio.conMother(specs))) continue;
            candidatas.add(p);
        }
        List<Product> sinOutlet = candidatas.stream().filter(p -> !esOutlet(p.nombre()))
                .collect(Collectors.toList());
        if (!sinOutlet.isEmpty()) candidatas = sinOutlet;
        return slotMother.criterio().elegir(candidatas, contextoPrevio.conSinPresupuesto(true));
    }

    private boolean dejaIntactosLosDemas(Map<String, Product> elegidos, List<SlotDeArmado> slots,
            ContextoDeArmado conCandidata) {
        for (Map.Entry<String, Product> e : elegidos.entrySet()) {
            if ("mother".equals(e.getKey())) continue;
            SlotDeArmado slot = slots.get(indiceDe(slots, e.getKey()));
            if (primeraQueVeta(slot, e.getValue(), conCandidata).isPresent()) return false;
        }
        return true;
    }

    private static int indiceDePick(List<PcPick> picks, String slot) {
        for (int i = 0; i < picks.size(); i++) if (picks.get(i).slot().equals(slot)) return i;
        throw new IllegalStateException("pick inexistente: " + slot);
    }

    private static Map<String, ReferenciaDeRendimiento> referencias(List<PcPick> picks,
            Function<String, List<Product>> catalogo, ContextoDeArmado contexto, Uso uso) {
        Map<String, ReferenciaDeRendimiento> referencias = new LinkedHashMap<>();
        for (PcPick pick : picks) {
            boolean cpu = "cpu".equals(pick.slot());
            if (!cpu && !"gpu".equals(pick.slot())) continue;
            boolean gaming = cpu && uso == Uso.GAMING;
            ToIntFunction<TechSpecs> puntaje = gaming ? TechSpecs::rendimientoGaming : TechSpecs::rendimiento;
            List<TechSpecs> specs = catalogo.apply(cpu ? "CPU" : "GPU").stream()
                    .map(contexto::specsDe).collect(Collectors.toList());
            referencias.put(pick.slot(), ReferenciaDeRendimiento.de(
                    cpu ? (gaming ? "gaming" : "blender") : "gpu", pick.specs(), specs, puntaje));
        }
        return referencias;
    }

    private Optional<ReglaCompatibilidad> primeraQueVeta(SlotDeArmado slot, Product candidato, ContextoDeArmado contexto) {
        TechSpecs specs = contexto.specsDe(candidato);
        return slot.reglas().stream().filter(regla -> !regla.permite(specs, contexto)).findFirst();
    }

    private String mensajeSinCompatible(SlotDeArmado slot, List<Product> pool, ContextoDeArmado contexto) {
        Set<ReglaCompatibilidad> vetantes = pool.stream()
                .map(p -> primeraQueVeta(slot, p, contexto))
                .flatMap(Optional::stream)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return slot.reglas().stream()
                .filter(vetantes::contains)
                .map(ReglaCompatibilidad::motivo)
                .collect(Collectors.joining(" · "));
    }

    private static int indiceDe(List<SlotDeArmado> slots, String nombre) {
        int i = indiceDeSiExiste(slots, nombre);
        if (i < 0) throw new IllegalStateException("slot inexistente: " + nombre);
        return i;
    }

    private static int indiceDeSiExiste(List<SlotDeArmado> slots, String nombre) {
        for (int i = 0; i < slots.size(); i++) if (slots.get(i).nombre().equals(nombre)) return i;
        return -1;
    }

    private static boolean dejaLugarAlCpu(Product mother, Map<String, Product> cpuObjetivo, double motherMasCpu,
            ContextoDeArmado contexto) {
        Product cpu = cpuObjetivo.get(contexto.specsDe(mother).socket());
        return cpu == null || mother.precio() + cpu.precio() <= motherMasCpu;
    }

    private static Map<String, Double> techoCpuPorSocket(Function<String, List<Product>> pools,
            List<SlotDeArmado> slots, CuotasDePresupuesto cuotas, double presupuesto,
            ContextoDeArmado contexto) {
        int iMother = indiceDeSiExiste(slots, "mother");
        if (iMother < 0) return Map.of();
        SlotDeArmado slotMother = slots.get(iMother);
        Map<String, Double> motherMasBarata = new LinkedHashMap<>();
        for (Product p : pools.apply(slotMother.categoria())) {
            TechSpecs specs = contexto.specsDe(p);
            if (specs.socket().isEmpty()) continue;
            if (slotMother.reglas().stream().anyMatch(regla -> !regla.permite(specs, contexto))) continue;
            motherMasBarata.merge(specs.socket(), p.precio(), Math::min);
        }
        double cuotaMother = cuotas.cuota("mother", presupuesto);
        double cuotaCpu = cuotas.cuota("cpu", presupuesto);
        Map<String, Double> techos = new LinkedHashMap<>();
        motherMasBarata.forEach((socket, precio) ->
                techos.put(socket, cuotaCpu + Math.max(0, cuotaMother - precio)));
        return techos;
    }

    private static Map<String, Product> cpuObjetivoPorSocket(Function<String, List<Product>> pools,
            SlotDeArmado slotCpu, Map<String, Double> techos, double techoSinMother,
            ContextoDeArmado contexto, Comparator<TechSpecs> ejeCpu) {
        Comparator<Product> mejor = Comparator.comparing(contexto::specsDe, ejeCpu)
                .thenComparingDouble(Product::precio)
                .thenComparing(p -> StringUtils.defaultString(p.url()));
        Map<String, Product> objetivo = new LinkedHashMap<>();
        for (Product p : pools.apply(slotCpu.categoria())) {
            TechSpecs specs = contexto.specsDe(p);
            if (specs.socket().isEmpty()) continue;
            if (p.precio() > techos.getOrDefault(specs.socket(), techoSinMother)) continue;
            if (slotCpu.reglas().stream().anyMatch(regla -> !regla.permite(specs, contexto))) continue;
            objetivo.merge(specs.socket(), p, (a, b) -> mejor.compare(a, b) <= 0 ? a : b);
        }
        return objetivo;
    }

    private static Set<String> socketsConCpuElegible(List<Product> cpuPool, Set<String> excluir,
            Gama gamaPedida, PreferenciasDeArmado preferencias, ContextoDeArmado contexto) {
        if (!excluir.isEmpty()) {
            List<Product> frescos = cpuPool.stream().filter(p -> !excluir.contains(p.url()))
                    .collect(Collectors.toList());
            if (!frescos.isEmpty()) cpuPool = frescos;
        }
        String marcaCpuPedida = preferencias.marcaCpu();
        Set<String> sockets = new LinkedHashSet<>();
        for (Product p : cpuPool) {
            TechSpecs specs = contexto.specsDe(p);
            if (specs.socket().isEmpty()) continue;
            if (specs.gama() != gamaPedida) continue;
            if (marcaCpuPedida != null && !marcaCpuPedida.equals(specs.marcaChip())) continue;
            sockets.add(specs.socket());
        }
        return sockets;
    }

    private static List<SlotDeArmado> slotsFijos(PreferenciasDeArmado prefs) {
        return List.of(
                slotMother(prefs, EjesTecnicos.cpu(Uso.GAMING)),
                slotCpu(prefs, EjesTecnicos.cpu(Uso.GAMING)),
                slotRam(prefs, EjesTecnicos.RAM),
                slotGabinete(prefs),
                slotFuente(),
                slotAlmacenamiento("almacenamiento", prefs, EjesTecnicos.ALMACENAMIENTO));
    }

    private static SlotDeArmado slotMother(PreferenciasDeArmado prefs, Comparator<TechSpecs> ejeCpu) {
        return new SlotDeArmado("mother", "Motherboard",
                List.of(new ReglaDdrPedidaMother(prefs.ddr()), new ReglaMarcaChip(prefs.marcaCpu()),
                        new ReglaWifi(prefs.wifi()), new ReglaPlataformaConCpu()),
                new CriterioPorEjesTecnicos((ContextoDeArmado ctx) ->
                        EjesTecnicos.mother(ctx.gamaPedida(), ctx.mejorCpuPorSocket(), ejeCpu)));
    }

    private static SlotDeArmado slotCpu(PreferenciasDeArmado prefs, Comparator<TechSpecs> ejeCpu) {
        return new SlotDeArmado("cpu", "CPU",
                List.of(new ReglaSocket(), new ReglaGama(), new ReglaMarcaChip(prefs.marcaCpu())),
                new CriterioPorEjesTecnicos(ejeCpu));
    }

    private static SlotDeArmado slotRam(PreferenciasDeArmado prefs, Comparator<TechSpecs> ejes) {
        return new SlotDeArmado("ram", "RAM",
                List.of(new ReglaDdr(), new ReglaSodimm(), new ReglaDdrPedidaRam(prefs.ddr()),
                        new ReglaRamDual(prefs.ramDual()), new ReglaRamMinimaGb(prefs.ramMinimaGb())),
                new CriterioPorEjesTecnicos(ejes));
    }

    private static SlotDeArmado slotGabinete(PreferenciasDeArmado prefs) {
        return new SlotDeArmado("gabinete", "Gabinete",
                List.of(new ReglaFormFactor(), new ReglaTamanioGabinete(prefs.tamanioGabinete())),
                new CriterioPorEjesTecnicos(EjesTecnicos.GABINETE));
    }

    private static SlotDeArmado slotFuente() {
        return new SlotDeArmado("fuente", "Fuente", List.of(new ReglaWatts(), new ReglaCertificacion()),
                new CriterioPorEjesTecnicos(EjesTecnicos.FUENTE));
    }

    private static SlotDeArmado slotAlmacenamiento(String id, PreferenciasDeArmado prefs,
            Comparator<TechSpecs> ejes) {
        return new SlotDeArmado(id, "Almacenamiento",
                List.of(new ReglaDiscoInterno(), new ReglaTipoAlmacenamiento(prefs.tipoAlmacenamiento()),
                        new ReglaCapacidadMinima(prefs.capacidadMinimaGb())),
                new CriterioPorEjesTecnicos(ejes));
    }

    private static SlotDeArmado slotGpu(PreferenciasDeArmado prefs) {
        return new SlotDeArmado("gpu", "GPU",
                List.of(new ReglaGama(), new ReglaMarcaChip(prefs.marcaGpu())),
                new CriterioPorEjesTecnicos(EjesTecnicos.GPU));
    }

    private static List<SlotDeArmado> slotsFijosHomelab(PreferenciasDeArmado prefs) {
        return List.of(
                slotMother(prefs, EjesTecnicos.cpu(Uso.HOMELAB)),
                slotCpu(prefs, EjesTecnicos.cpu(Uso.HOMELAB)),
                slotRam(prefs, EjesTecnicos.RAM_HOMELAB),
                slotGabinete(prefs),
                slotFuente(),
                slotAlmacenamiento("sistema", prefs, EjesTecnicos.ALMACENAMIENTO),
                slotAlmacenamiento("datos", prefs, EjesTecnicos.ALMACENAMIENTO_DATOS));
    }

    private static List<SlotDeArmado> slotsMiniPc(PreferenciasDeArmado prefs) {
        return List.of(
                new SlotDeArmado("minipc", "Mini PC", List.of(new ReglaGama()),
                        new CriterioPorEjesTecnicos(EjesTecnicos.MINI_PC)),
                slotAlmacenamiento("datos", prefs, EjesTecnicos.ALMACENAMIENTO_DATOS));
    }

    private static void insertarCoolerYGpu(List<SlotDeArmado> slots, Gama gamaPedida, boolean conGpu,
            PreferenciasDeArmado preferencias) {
        if (gamaPedida == Gama.ALTA || preferencias.tipoCooler() != null) {
            slots.add(indiceDe(slots, "cpu") + 1, slotCooler(preferencias));
        }
        if (conGpu) slots.add(slots.size() - 1, slotGpu(preferencias));
    }

    private PcPick toPick(String slot, Product p, TechSpecs specs) {
        String img = StringUtils.defaultString(p.imagenUrl());
        if (img.startsWith("//")) img = "https:" + img;
        return new PcPick(slot,
                StringUtils.defaultString(p.sitio()),
                StringUtils.defaultString(p.nombre()),
                p.precio(),
                StringUtils.defaultString(p.url()),
                img,
                StringUtils.defaultString(p.marca()),
                specs);
    }
}
