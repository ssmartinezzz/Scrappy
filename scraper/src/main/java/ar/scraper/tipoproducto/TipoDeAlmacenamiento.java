package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.stream.Collectors;

public final class TipoDeAlmacenamiento extends ResolutorPorModelo {

    private static final Set<String> RUIDO = palabras(
            "negro golpes antigolpe resistente a disco duro rigido solido ssd hdd hd interno externo externa portatil portable estado unidad memoria "
                    + "tarjeta micro sd microsd microsdhc microsdxc sdhc sdxc m2 nvme pcie pci gen2 gen3 gen4 gen5 "
                    + "x2 x4 x1 q s c p 2280 2242 2230 22110 sata sata3 sataiii sata2 usb 3p0 3p1 3p2 2p5 3p5 35 25 rpm cmr smr "
                    + "nand 3d tlc qlc nas bulk oem videovigilancia surveillance dvr nvr cctv version generacion clase "
                    + "class adaptador adaptadores c10 u1 u3 a1 a2 v30 v10 uhs i ii iii 5400 5640 7200 plus1 con sin "
                    + "interfaz interface type tipo gamer gaming mb mbs g1 g2 g3 g4 g5 compatible compatibles "
                    + "pendrive ps5 playstation camara camaras celular tablet notebook pc servidor server enterprise");
    private static final Set<String> EXCLUIDAS = palabras(
            "funda carry docking caddy enclosure adaptador cable bolsillos estuche clonador case gabinete lector "
                    + "soporte bahia rack caja organizador");
    private static final Set<String> EXTERNO = palabras("externo externa portatil portable usb");
    private static final Set<String> TARJETA = palabras(
            "tarjeta microsd microsdhc microsdxc sdhc sdxc sd");
    private static final Set<String> PENDRIVE = palabras("pendrive pen");
    private static final Set<String> HDD = palabras("hdd duro rigido rpm");
    private static final Set<String> SSD = palabras("ssd solido nvme");

    public TipoDeAlmacenamiento() {
        super("Almacenamiento");
    }

    @Override
    protected Set<String> ruido() {
        return RUIDO;
    }

    @Override
    protected Set<String> excluidas() {
        return EXCLUIDAS;
    }

    @Override
    protected boolean descarta(String palabra) {
        return super.descarta(palabra) || palabra.matches("\\d(?:p\\d)?");
    }

    @Override
    protected boolean coloresSonLinea(NombreNormalizado n) {
        return n.marcas().contains("wd");
    }

    @Override
    protected SortedSet<String> modelo(NombreNormalizado n) {
        return super.modelo(n).stream().map(TipoDeAlmacenamiento::sku).filter(w -> !w.isEmpty()).collect(
                Collectors.toCollection(java.util.TreeSet::new));
    }

    private static String sku(String palabra) {
        if (palabra.startsWith("snv3s")) return "nv3";
        if (palabra.equals("snvs")) return "";
        if (palabra.startsWith("sa400s37")) return "a400";
        return palabra;
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        SortedSet<Integer> capacidades = n.capacidadesGb();
        if (capacidades.size() != 1) return Optional.empty();
        String medio = medio(n);
        if (medio.isEmpty()) return Optional.empty();
        boolean disco = medio.equals("ssd") || medio.equals("hdd");
        return Optional.of(List.of(capacidades.first() + "gb", medio, disco ? externo(n) : "", interfaz(n), generacion(n)));
    }

    private static String medio(NombreNormalizado n) {
        if (n.tieneAlguna(PENDRIVE)) return "pendrive";
        if (n.tieneAlguna(TARJETA)) return "tarjeta";
        if (n.tieneAlguna(SSD)) return "ssd";
        if (n.tieneAlguna(HDD)) return "hdd";
        return "";
    }

    private static String externo(NombreNormalizado n) {
        return n.tieneAlguna(EXTERNO) ? "externo" : "";
    }

    private static String generacion(NombreNormalizado n) {
        boolean gen5 = n.tiene("gen5") || n.tiene("g5") || (n.tiene("5p0") && (n.tiene("pcie") || n.tiene("pci")));
        return gen5 ? "gen5" : "";
    }

    private static String interfaz(NombreNormalizado n) {
        boolean m2 = n.tiene("m2") || n.tiene("nvme") || n.tiene("pcie") || n.tiene("pci");
        boolean sata = n.tieneAlguna(Set.of("sata", "sata3", "sataiii", "sata2")) || n.tiene("2p5");
        if (m2 && sata && !n.tiene("nvme") && !n.tiene("pcie")) return "m2sata";
        if (m2) return "m2";
        return sata ? "sata" : "";
    }
}
