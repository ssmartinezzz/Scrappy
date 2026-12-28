package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCelular;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosPintura;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosTelevisor;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGabinete;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosJuguete;
import ar.scraper.model.atributos.AtributosDesodorante;
import ar.scraper.model.atributos.AtributosMiniPc;
import ar.scraper.model.atributos.AtributosPerfume;
import ar.scraper.model.atributos.AtributosMotherboard;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.belleza.Concentracion;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static ar.scraper.db.ColumnaDeAtributo.booleana;
import static ar.scraper.db.ColumnaDeAtributo.decimal;
import static ar.scraper.db.ColumnaDeAtributo.deProducto;
import static ar.scraper.db.ColumnaDeAtributo.entero;
import static ar.scraper.db.ColumnaDeAtributo.lookup;
import static ar.scraper.db.ColumnaDeAtributo.texto;

final class AtributosSql {

    private static final String SQL_REASIGNAR_SEGMENTOS =
            "UPDATE productos p SET segmento_id = h.id "
                    + "FROM (SELECT url, segmento_asegurar(categoria, sub_categoria, segmento_capacidad_de(url, categoria)) AS id "
                    + "      FROM productos WHERE url = ANY(?) AND categoria IS NOT NULL) h "
                    + "WHERE p.url = h.url AND p.segmento_id IS DISTINCT FROM h.id";

    private static final String SOCKETS_DEL_COOLER =
            "SELECT cs.url, s.nombre FROM producto_attr_cooler_socket cs JOIN socket s ON s.id = cs.socket_id";

    static final List<FamiliaDeAtributosSql<? extends Atributos>> FAMILIAS = List.of(
            new FamiliaDeAtributosSql<>("CPU", "producto_attr_cpu", AtributosCpu.class, List.of(
                    lookup("socket_id", "socket", "socket", AtributosCpu::socket),
                    lookup("gama_id", "gama", "gama", a -> nombreDeGama(a.gama())),
                    lookup("marca_chip_id", "marca_chip", "marca_chip", AtributosCpu::marcaChip),
                    entero("generacion", AtributosCpu::generacion),
                    entero("nivel", AtributosCpu::nivel),
                    texto("modelo", AtributosCpu::modelo)),
                    (rs, i) -> new AtributosCpu(leerTexto(rs, "socket"), gama(rs), leerEntero(rs, "generacion"),
                            leerTexto(rs, "marca_chip"), leerEntero(rs, "nivel"), leerTexto(rs, "modelo"))),
            new FamiliaDeAtributosSql<>("Motherboard", "producto_attr_motherboard", AtributosMotherboard.class, List.of(
                    lookup("socket_id", "socket", "socket", AtributosMotherboard::socket),
                    lookup("ddr_id", "ddr", "ddr", AtributosMotherboard::ddr),
                    lookup("form_factor_id", "form_factor", "form_factor", AtributosMotherboard::formFactor),
                    lookup("marca_chip_id", "marca_chip", "marca_chip", AtributosMotherboard::marcaChip),
                    lookup("chipset_tier_id", "chipset_tier", "chipset_tier",
                            a -> nombreDeTierChipset(a.tierChipset())),
                    booleana("wifi", AtributosMotherboard::wifi),
                    entero("anio_chipset", AtributosMotherboard::anioChipset)),
                    (rs, i) -> new AtributosMotherboard(leerTexto(rs, "socket"), leerTexto(rs, "ddr"),
                            leerTexto(rs, "form_factor"), leerTexto(rs, "marca_chip"),
                            tierDeChipset(leerTexto(rs, "chipset_tier")), rs.getBoolean("wifi"),
                            leerEntero(rs, "anio_chipset"))),
            new FamiliaDeAtributosSql<>("RAM", "producto_attr_ram", AtributosRam.class, List.of(
                    lookup("ddr_id", "ddr", "ddr", AtributosRam::ddr),
                    entero("capacidad_gb", AtributosRam::capacidadGb),
                    lookup("tipo_memoria_id", "tipo_memoria", "tipo_memoria", AtributosRam::tipoMemoria),
                    entero("velocidad_mhz", AtributosRam::velocidadMhz),
                    entero("modulos", AtributosRam::modulos),
                    entero("latencia_cl", AtributosRam::latenciaCl)),
                    (rs, i) -> new AtributosRam(leerTexto(rs, "ddr"), leerEntero(rs, "capacidad_gb"),
                            leerTexto(rs, "tipo_memoria"), leerEntero(rs, "velocidad_mhz"), leerEntero(rs, "modulos"),
                            leerEntero(rs, "latencia_cl"))),
            new FamiliaDeAtributosSql<>("GPU", "producto_attr_gpu", AtributosGpu.class, List.of(
                    lookup("marca_chip_id", "marca_chip", "marca_chip", AtributosGpu::marcaChip),
                    lookup("gama_id", "gama", "gama", a -> nombreDeGama(a.gama())),
                    entero("generacion", AtributosGpu::generacion),
                    entero("capacidad_gb", AtributosGpu::capacidadGb),
                    entero("nivel", AtributosGpu::nivel),
                    texto("modelo", AtributosGpu::modelo)),
                    (rs, i) -> new AtributosGpu(leerTexto(rs, "marca_chip"), gama(rs), leerEntero(rs, "generacion"),
                            leerEntero(rs, "capacidad_gb"), leerEntero(rs, "nivel"), leerTexto(rs, "modelo"))),
            new FamiliaDeAtributosSql<>("Fuente", "producto_attr_fuente", AtributosFuente.class, List.of(
                    entero("watts", AtributosFuente::watts),
                    lookup("certificacion_id", "certificacion", "certificacion",
                            a -> nombreDe(a.certificacion(), Certificacion.NINGUNA))),
                    (rs, i) -> new AtributosFuente(leerEntero(rs, "watts"),
                            enumDe(Certificacion.class, leerTexto(rs, "certificacion"), Certificacion.NINGUNA))),
            new FamiliaDeAtributosSql<>("Gabinete", "producto_attr_gabinete", AtributosGabinete.class, List.of(
                    lookup("form_factor_id", "form_factor", "form_factor", AtributosGabinete::formFactor),
                    lookup("tamanio_gabinete_id", "tamanio_gabinete", "tamanio_gabinete",
                            a -> nombreDe(a.tamanioGabinete(), TamanioGabinete.DESCONOCIDO))),
                    (rs, i) -> new AtributosGabinete(leerTexto(rs, "form_factor"),
                            enumDe(TamanioGabinete.class, leerTexto(rs, "tamanio_gabinete"),
                                    TamanioGabinete.DESCONOCIDO))),
            new FamiliaDeAtributosSql<>("Cooler", "producto_attr_cooler", AtributosCooler.class, List.of(
                    lookup("tipo_cooler_id", "tipo_cooler", "tipo_cooler",
                            a -> nombreDe(a.tipoCooler(), TipoCooler.DESCONOCIDO)),
                    entero("radiador_mm", AtributosCooler::radiadorMm),
                    lookup("clase_disipador_id", "clase_disipador", "clase_disipador",
                            a -> nombreDe(a.claseDisipador(), ClaseDisipador.DESCONOCIDA)),
                    entero("heatpipes", AtributosCooler::heatpipes)),
                    (rs, i) -> new AtributosCooler(
                            enumDe(TipoCooler.class, leerTexto(rs, "tipo_cooler"), TipoCooler.DESCONOCIDO),
                            leerEntero(rs, "radiador_mm"),
                            enumDe(ClaseDisipador.class, leerTexto(rs, "clase_disipador"), ClaseDisipador.DESCONOCIDA),
                            leerEntero(rs, "heatpipes"), List.of())),
            new FamiliaDeAtributosSql<>("Almacenamiento", "producto_attr_almacenamiento",
                    AtributosAlmacenamiento.class, List.of(
                    entero("capacidad_gb", AtributosAlmacenamiento::capacidadGb),
                    lookup("tipo_almacenamiento_id", "tipo_almacenamiento", "tipo_almacenamiento",
                            a -> nombreDe(a.tipoAlmacenamiento(), TipoAlmacenamiento.DESCONOCIDO))),
                    (rs, i) -> new AtributosAlmacenamiento(leerEntero(rs, "capacidad_gb"),
                            enumDe(TipoAlmacenamiento.class, leerTexto(rs, "tipo_almacenamiento"),
                                    TipoAlmacenamiento.DESCONOCIDO))),
            new FamiliaDeAtributosSql<>("Mini PC", "producto_attr_minipc", AtributosMiniPc.class, List.of(
                    lookup("gama_id", "gama", "gama", a -> nombreDeGama(a.gama())),
                    lookup("marca_chip_id", "marca_chip", "marca_chip", AtributosMiniPc::marcaChip),
                    entero("nivel", AtributosMiniPc::nivel),
                    entero("capacidad_gb", AtributosMiniPc::capacidadGb)),
                    (rs, i) -> new AtributosMiniPc(gama(rs), leerTexto(rs, "marca_chip"), leerEntero(rs, "nivel"),
                            leerEntero(rs, "capacidad_gb"))),
            new FamiliaDeAtributosSql<>(AtributosSuplemento.CATEGORIAS,
                    "producto_attr_suplemento", AtributosSuplemento.class, List.of(
                    lookup("subtipo_id", "suplemento_subtipo", "subtipo", AtributosSuplemento::subtipo),
                    texto("tamanio_familia", a -> nombreDe(a.tamanioFamilia(), FamiliaDeTamanio.DESCONOCIDA)),
                    decimal("tamanio_valor", AtributosSuplemento::tamanioValor)),
                    (rs, i) -> new AtributosSuplemento(leerTexto(rs, "subtipo"),
                            enumDe(FamiliaDeTamanio.class, leerTexto(rs, "tamanio_familia"),
                                    FamiliaDeTamanio.DESCONOCIDA),
                            rs.getDouble("tamanio_valor")))
                    .tambien(AtributosSuplemento.CATEGORIA_SIN_CLASIFICAR, AtributosSuplemento.RUBRO),
            new FamiliaDeAtributosSql<>("Perfume", "producto_attr_perfume", AtributosPerfume.class, List.of(
                    entero("volumen_ml", AtributosPerfume::volumenMl),
                    lookup("concentracion_id", "concentracion_perfume", "concentracion",
                            a -> a.concentracion().etiqueta())),
                    (rs, i) -> new AtributosPerfume(leerEntero(rs, "volumen_ml"),
                            Concentracion.deEtiqueta(leerTexto(rs, "concentracion")))),
            new FamiliaDeAtributosSql<>("Desodorante", "producto_attr_desodorante", AtributosDesodorante.class,
                    List.of(entero("volumen_ml", AtributosDesodorante::volumenMl)),
                    (rs, i) -> new AtributosDesodorante(leerEntero(rs, "volumen_ml"))),
            new FamiliaDeAtributosSql<>(AtributosCalzado.CATEGORIAS, "producto_attr_calzado", AtributosCalzado.class,
                    List.of(
                    lookup("modelo_id", "modelo_calzado", "modelo", AtributosCalzado::modelo),
                    deProducto("categoria")),
                    (rs, i) -> new AtributosCalzado(UsoDeCalzado.deCategoria(leerTexto(rs, "categoria")),
                            leerTexto(rs, "modelo"))),
            new FamiliaDeAtributosSql<>(AtributosJuguete.CATEGORIAS, "producto_attr_juguete", AtributosJuguete.class,
                    List.of(lookup("franquicia_id", "franquicia_juguete", "franquicia", AtributosJuguete::franquicia)),
                    (rs, i) -> new AtributosJuguete(leerTexto(rs, "franquicia"))),
            new FamiliaDeAtributosSql<>(AtributosCelular.CATEGORIA, "producto_attr_celular", AtributosCelular.class,
                    List.of(
                    entero("almacenamiento_gb", AtributosCelular::almacenamientoGb),
                    entero("ram_gb", AtributosCelular::ramGb),
                    decimal("pulgadas", AtributosCelular::pulgadas)),
                    (rs, i) -> new AtributosCelular(leerEntero(rs, "almacenamiento_gb"), leerEntero(rs, "ram_gb"),
                            rs.getDouble("pulgadas"))),
            new FamiliaDeAtributosSql<>(AtributosTelevisor.CATEGORIA, "producto_attr_televisor",
                    AtributosTelevisor.class, List.of(
                    decimal("pulgadas", AtributosTelevisor::pulgadas)),
                    (rs, i) -> new AtributosTelevisor(rs.getDouble("pulgadas"))),
            new FamiliaDeAtributosSql<>(AtributosHeladera.CATEGORIAS, "producto_attr_heladera",
                    AtributosHeladera.class, List.of(entero("litros", AtributosHeladera::litros)),
                    (rs, i) -> new AtributosHeladera(leerEntero(rs, "litros"))),
            new FamiliaDeAtributosSql<>(AtributosLavarropas.CATEGORIAS, "producto_attr_lavarropas",
                    AtributosLavarropas.class, List.of(decimal("carga_kg", AtributosLavarropas::cargaKg)),
                    (rs, i) -> new AtributosLavarropas(rs.getDouble("carga_kg"))),
            new FamiliaDeAtributosSql<>(AtributosElectro.CATEGORIAS, "producto_attr_electro", AtributosElectro.class,
                    List.of(
                    entero("watts", AtributosElectro::watts),
                    decimal("litros", AtributosElectro::litros)),
                    (rs, i) -> new AtributosElectro(leerEntero(rs, "watts"), rs.getDouble("litros"))),
            new FamiliaDeAtributosSql<>(AtributosColchon.CATEGORIA, "producto_attr_colchon", AtributosColchon.class,
                    List.of(
                    entero("ancho_cm", AtributosColchon::anchoCm),
                    entero("largo_cm", AtributosColchon::largoCm),
                    entero("alto_cm", AtributosColchon::altoCm)),
                    (rs, i) -> new AtributosColchon(leerEntero(rs, "ancho_cm"), leerEntero(rs, "largo_cm"),
                            leerEntero(rs, "alto_cm"))),
            new FamiliaDeAtributosSql<>(AtributosPintura.CATEGORIA, "producto_attr_pintura", AtributosPintura.class,
                    List.of(decimal("litros", AtributosPintura::litros)),
                    (rs, i) -> new AtributosPintura(rs.getDouble("litros"))),
            new FamiliaDeAtributosSql<>(AtributosIluminacion.CATEGORIAS, "producto_attr_iluminacion",
                    AtributosIluminacion.class, List.of(decimal("watts", AtributosIluminacion::watts)),
                    (rs, i) -> new AtributosIluminacion(rs.getDouble("watts"))));

    private static final Map<Class<?>, FamiliaDeAtributosSql<? extends Atributos>> POR_TIPO = porTipo();

    private AtributosSql() {
    }

    private static Map<Class<?>, FamiliaDeAtributosSql<? extends Atributos>> porTipo() {
        Map<Class<?>, FamiliaDeAtributosSql<? extends Atributos>> mapa = new LinkedHashMap<>();
        for (FamiliaDeAtributosSql<? extends Atributos> f : FAMILIAS) mapa.put(f.tipo(), f);
        return mapa;
    }

    static boolean soportado(Atributos atributos) {
        return POR_TIPO.containsKey(atributos.getClass());
    }

    static int guardar(JdbcTemplate jdbc, List<AtributosDeProducto> filas) {
        Map<FamiliaDeAtributosSql<? extends Atributos>, List<AtributosDeProducto>> porFamilia = new LinkedHashMap<>();
        for (AtributosDeProducto fila : filas) {
            FamiliaDeAtributosSql<? extends Atributos> familia = POR_TIPO.get(fila.atributos().getClass());
            if (familia == null) continue;
            porFamilia.computeIfAbsent(familia, k -> new ArrayList<>()).add(fila);
        }
        int escritas = 0;
        for (Map.Entry<FamiliaDeAtributosSql<? extends Atributos>, List<AtributosDeProducto>> e : porFamilia.entrySet()) {
            escritas += guardarFamilia(jdbc, e.getKey(), e.getValue());
        }
        for (FamiliaDeAtributosSql<? extends Atributos> f : FAMILIAS) jdbc.update(f.sqlLimpiarOtrasCategorias());
        if (escritas > 0) reasignarSegmentos(jdbc, filas);
        return escritas;
    }

    private static void reasignarSegmentos(JdbcTemplate jdbc, List<AtributosDeProducto> filas) {
        String[] urls = filas.stream().map(AtributosDeProducto::url).toArray(String[]::new);
        jdbc.update(SQL_REASIGNAR_SEGMENTOS, ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", urls)));
    }

    private static int guardarFamilia(JdbcTemplate jdbc, FamiliaDeAtributosSql<? extends Atributos> familia,
                                      List<AtributosDeProducto> filas) {
        int[][] resultados = jdbc.batchUpdate(familia.sqlUpsert(), filas, filas.size(),
                (ps, fila) -> familia.enlazar(ps, fila.url(), fila.atributos()));
        List<AtributosDeProducto> escritas = new ArrayList<>();
        int indice = 0;
        for (int[] lote : resultados) {
            for (int cuenta : lote) {
                if (cuenta != 0) escritas.add(filas.get(indice));
                indice++;
            }
        }
        if (familia.tipo() == AtributosCooler.class && !escritas.isEmpty()) reemplazarSockets(jdbc, escritas);
        return escritas.size();
    }

    private static void reemplazarSockets(JdbcTemplate jdbc, List<AtributosDeProducto> coolers) {
        String[] urls = coolers.stream().map(AtributosDeProducto::url).toArray(String[]::new);
        jdbc.update("DELETE FROM producto_attr_cooler_socket WHERE url = ANY(?)",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", urls)));
        List<String[]> pares = new ArrayList<>();
        for (AtributosDeProducto c : coolers) {
            for (String socket : ((AtributosCooler) c.atributos()).socketsSoportados()) {
                pares.add(new String[]{c.url(), socket});
            }
        }
        if (pares.isEmpty()) return;
        jdbc.batchUpdate("INSERT INTO producto_attr_cooler_socket (url, socket_id) "
                        + "SELECT ?, id FROM socket WHERE nombre = ? ON CONFLICT DO NOTHING",
                pares, pares.size(), (ps, par) -> {
                    ps.setString(1, par[0]);
                    ps.setString(2, par[1]);
                });
    }

    static Map<String, Atributos> cargar(JdbcTemplate jdbc, List<String> urls) {
        return cargar(jdbc, urls, null);
    }

    static Map<String, Atributos> cargar(JdbcTemplate jdbc, List<String> urls, Collection<String> categorias) {
        Map<String, Atributos> porUrl = new HashMap<>();
        if (urls != null && urls.isEmpty()) return porUrl;
        if (categorias != null && categorias.isEmpty()) return porUrl;
        boolean cooler = false;
        for (FamiliaDeAtributosSql<? extends Atributos> familia : FAMILIAS) {
            if (categorias != null && Collections.disjoint(familia.categorias(), categorias)) continue;
            if (familia.tipo() == AtributosCooler.class) cooler = true;
            jdbc.query(familia.sqlSelect(urls != null),
                    ps -> {
                        if (urls != null) ps.setArray(1, ps.getConnection().createArrayOf("text", urls.toArray()));
                    },
                    rs -> {
                        porUrl.putIfAbsent(rs.getString("url"), familia.lector().mapRow(rs, 0));
                    });
        }
        if (cooler) completarSockets(jdbc, porUrl, urls);
        return porUrl;
    }

    private static void completarSockets(JdbcTemplate jdbc, Map<String, Atributos> porUrl, List<String> urls) {
        Map<String, List<String>> sockets = new HashMap<>();
        jdbc.query(SOCKETS_DEL_COOLER + (urls != null ? " WHERE cs.url = ANY(?)" : "") + " ORDER BY cs.url, s.nombre",
                ps -> {
                    if (urls != null) ps.setArray(1, ps.getConnection().createArrayOf("text", urls.toArray()));
                },
                rs -> {
                    sockets.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
                });
        porUrl.replaceAll((url, atributos) -> atributos instanceof AtributosCooler c
                ? new AtributosCooler(c.tipoCooler(), c.radiadorMm(), c.claseDisipador(), c.heatpipes(),
                        sockets.getOrDefault(url, List.of()))
                : atributos);
    }

    private static String leerTexto(ResultSet rs, String columna) throws SQLException {
        return StringUtils.defaultString(rs.getString(columna));
    }

    private static int leerEntero(ResultSet rs, String columna) throws SQLException {
        return rs.getInt(columna);
    }

    private static Gama gama(ResultSet rs) throws SQLException {
        String nombre = rs.getString("gama");
        return nombre == null ? Gama.DESCONOCIDA : GamaMapeo.gamaDeNombre(nombre);
    }

    private static String nombreDeGama(Gama gama) {
        return gama == Gama.DESCONOCIDA ? null : GamaMapeo.nombreDeGama(gama);
    }

    private static <E extends Enum<E>> String nombreDe(E valor, E sentinela) {
        return valor == sentinela ? null : valor.name();
    }

    private static <E extends Enum<E>> E enumDe(Class<E> tipo, String nombre, E sentinela) {
        return StringUtils.isBlank(nombre) ? sentinela : Enum.valueOf(tipo, nombre);
    }

    private static String nombreDeTierChipset(int tierChipset) {
        return switch (tierChipset) {
            case 1 -> "X_Z";
            case 2 -> "B";
            case 3 -> "A_H";
            default -> null;
        };
    }

    private static int tierDeChipset(String nombre) {
        return switch (nombre) {
            case "X_Z" -> 1;
            case "B" -> 2;
            case "A_H" -> 3;
            default -> 0;
        };
    }
}
