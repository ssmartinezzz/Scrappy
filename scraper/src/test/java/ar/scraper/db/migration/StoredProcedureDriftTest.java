package ar.scraper.db.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class StoredProcedureDriftTest {

    private static final String V1 = "/db/migration/V1__baseline.sql";
    private static final String V3 = "/db/migration/V3__manual_classification_lock.sql";
    private static final String V5 = "/db/migration/V5__boolean_and_date_column_types.sql";
    private static final String V7 = "/db/migration/V7__product_multivalue_child_tables.sql";
    private static final String V17 = "/db/migration/V17__precio_orig_numeric.sql";
    private static final String V21 = "/db/migration/V21__marca_lookup_table.sql";
    private static final String V22 = "/db/migration/V22__drop_marca_premium.sql";
    private static final String R_UPSERT = "/db/migration/R__sp_upsert_run.sql";
    private static final String R_SOFT_DELETE = "/db/migration/R__sp_soft_delete_ausentes.sql";

    private static final String SP_UPSERT_RUN_START = "CREATE OR REPLACE FUNCTION sp_upsert_run";
    private static final String SP_SOFT_DELETE_AUSENTES_START =
            "CREATE OR REPLACE FUNCTION sp_soft_delete_ausentes";
    private static final String FUNCTION_END = "$$ LANGUAGE plpgsql;";
    private static final String SET_MARKER = "ON CONFLICT (url) DO UPDATE SET";

    private record Substitution(String description, Pattern pattern, String replacement) {
    }

    private record Hop(String functionStart, String previous, String current, List<Substitution> substitutions) {
    }

    private static final Substitution UNGUARD_LOCKED_COLUMNS = new Substitution(
            "V3 lock-guard CASE -> plain EXCLUDED.<col> (Decision D3, 5 locked columns)",
            Pattern.compile(
                    "CASE WHEN productos\\.bloqueado_por IS NULL THEN EXCLUDED\\.(\\w+) ELSE productos\\.\\1 END"),
            "EXCLUDED.$1");

    private static final List<Substitution> SP_UPSERT_RUN_V5_CASTS = List.of(
            new Substitution(
                    "activo boolean predicate -> activo = 1 (productos.activo INTEGER pre-V5)",
                    Pattern.compile("WHERE url = r->>'url' AND activo;"),
                    "WHERE url = r->>'url' AND activo = 1;"),
            new Substitution(
                    "mlOferta boolean cast -> INTEGER cast",
                    Pattern.compile("COALESCE\\(\\(r->>'mlOferta'\\)::boolean, false\\)"),
                    "COALESCE((r->>'mlOferta')::INTEGER, 0)"),
            new Substitution(
                    "gymrat boolean cast -> INTEGER cast",
                    Pattern.compile("COALESCE\\(\\(r->>'gymrat'\\)::boolean, false\\)"),
                    "COALESCE((r->>'gymrat')::INTEGER, 0)"),
            new Substitution(
                    "marcaPremium boolean cast -> INTEGER cast",
                    Pattern.compile("COALESCE\\(\\(r->>'marcaPremium'\\)::boolean, false\\)"),
                    "COALESCE((r->>'marcaPremium')::INTEGER, 0)"),
            new Substitution(
                    "INSERT VALUES tail: activo literal + touched_at/created_at timestamptz casts -> plain text",
                    Pattern.compile(
                            "v_fit, v_estampado, v_escote, v_color, true, \\(r->>'now'\\)::timestamptz, \\(r->>'now'\\)::timestamptz"),
                    "v_fit, v_estampado, v_escote, v_color, 1, r->>'now', r->>'now'"),
            new Substitution(
                    "DO UPDATE SET activo = true -> activo = 1",
                    Pattern.compile("activo = true,"),
                    "activo = 1,"),
            new Substitution(
                    "precio_historico.fecha date cast -> plain text (2 occurrences: nuevos/actualizados branches)",
                    Pattern.compile("VALUES \\(r->>'url', v_new_precio, \\(r->>'fecha'\\)::date\\)"),
                    "VALUES (r->>'url', v_new_precio, r->>'fecha')")
    );

    private static final List<Substitution> SP_SOFT_DELETE_AUSENTES_V5_CASTS = List.of(
            new Substitution(
                    "SET activo boolean literal -> INTEGER literal",
                    Pattern.compile("SET activo = false,"),
                    "SET activo = 0,"),
            new Substitution(
                    "touched_at timestamptz cast on p_now -> plain text param",
                    Pattern.compile("touched_at = p_now::timestamptz"),
                    "touched_at = p_now"),
            new Substitution(
                    "WHERE activo boolean predicate -> activo = 1",
                    Pattern.compile("WHERE activo AND NOT"),
                    "WHERE activo = 1 AND NOT")
    );

    private static final List<Substitution> SP_UPSERT_RUN_V7_CHILD_TABLES = List.of(
            new Substitution(
                    "INSERT column list: talles/ml_badge dropped",
                    Pattern.compile("categoria, genero, ml_score, ml_oferta"),
                    "categoria, genero, talles, ml_badge, ml_score, ml_oferta"),
            new Substitution(
                    "INSERT VALUES: talles/mlBadge expressions dropped",
                    Pattern.compile("r->>'genero', COALESCE\\(\\(r->>'mlScore'\\)"),
                    "r->>'genero', COALESCE(r->>'talles', '[]'), COALESCE(r->>'mlBadge', ''), "
                            + "COALESCE((r->>'mlScore')"),
            new Substitution(
                    "DO UPDATE SET: talles/ml_badge assignments dropped",
                    Pattern.compile("productos\\.genero END, ml_score = EXCLUDED\\.ml_score,"),
                    "productos.genero END, talles = EXCLUDED.talles, ml_badge = EXCLUDED.ml_badge, "
                            + "ml_score = EXCLUDED.ml_score,"),
            new Substitution(
                    "child-table DELETE + INSERT…WITH ORDINALITY pairs added inside the loop",
                    Pattern.compile("touched_at = EXCLUDED\\.touched_at; DELETE FROM producto_talle"
                            + ".*?IF v_prev_precio IS NULL THEN"),
                    "touched_at = EXCLUDED.touched_at; IF v_prev_precio IS NULL THEN")
    );

    private static final Substitution SP_UPSERT_RUN_V17_PRECIO_ORIG_CAST = new Substitution(
            "INSERT VALUES: precioOrig gains a (::DOUBLE PRECISION) cast (D1/DD7 — Double retype)",
            Pattern.compile(Pattern.quote("(r->>'precioOrig')::DOUBLE PRECISION")),
            "r->>'precioOrig'");

    private static final Substitution SP_UPSERT_RUN_V21_MARCA_NULLIF = new Substitution(
            "INSERT VALUES: marca gains nullif('') instead of COALESCE('') (design E4, FK abstention)",
            Pattern.compile(Pattern.quote("nullif(r->>'marca','')")),
            "COALESCE(r->>'marca', '')");

    private static final List<Substitution> SP_UPSERT_RUN_V22_DROP_MARCA_PREMIUM = List.of(
            new Substitution(
                    "INSERT column list: marca_premium removed (design E2)",
                    Pattern.compile(Pattern.quote("rubro, marca, gymrat, cantidad_unidades,")),
                    "rubro, marca, gymrat, marca_premium, cantidad_unidades,"),
            new Substitution(
                    "INSERT VALUES: the (r->>'marcaPremium') expression removed — the grep-invisible one",
                    Pattern.compile(Pattern.quote(
                            "COALESCE((r->>'gymrat')::boolean, false), COALESCE((r->>'cantidadUnidades')::INTEGER, 1),")),
                    "COALESCE((r->>'gymrat')::boolean, false), COALESCE((r->>'marcaPremium')::boolean, false), "
                            + "COALESCE((r->>'cantidadUnidades')::INTEGER, 1),"),
            new Substitution(
                    "ON CONFLICT SET: marca_premium assignment removed (design E2)",
                    Pattern.compile(Pattern.quote("gymrat = EXCLUDED.gymrat, cantidad_unidades")),
                    "gymrat = EXCLUDED.gymrat, marca_premium = EXCLUDED.marca_premium, cantidad_unidades"));

    private static final Substitution SP_UPSERT_RUN_E7_SITIO_GET_OR_CREATE = new Substitution(
            "get-or-create de sitio antes del INSERT de producto (design E7, FK fk_productos_sitio)",
            Pattern.compile("INSERT INTO sitio \\(.*?ON CONFLICT DO NOTHING; "),
            "");

    private static final List<Substitution> SP_UPSERT_RUN_R_REACTIVATION_IS_NOT_NEW = List.of(
            new Substitution(
                    "declaración de v_prev_existe",
                    Pattern.compile("v_prev_existe BOOLEAN; "),
                    ""),
            new Substitution(
                    "lectura del precio previo sin el filtro por activo, + captura de FOUND",
                    Pattern.compile("SELECT precio INTO v_prev_precio FROM productos WHERE url = r->>'url'; "
                            + "v_prev_existe := FOUND;"),
                    "SELECT precio INTO v_prev_precio FROM productos WHERE url = r->>'url' AND activo;"),
            new Substitution(
                    "rama de producto nuevo discriminada por existencia, no por precio NULL",
                    Pattern.compile("IF NOT v_prev_existe THEN"),
                    "IF v_prev_precio IS NULL THEN"));

    private static final List<Substitution> SP_UPSERT_RUN_R_PRICE_DROP_OUTBOX = List.of(
            new Substitution(
                    "umbral de baja y acumuladores de bajas",
                    Pattern.compile("c_umbral_baja CONSTANT .*?v_encoladas INTEGER; "),
                    ""),
            new Substitution(
                    "recolección de bajas dentro de la rama de precio cambiado",
                    Pattern.compile("IF v_new_precio > 0 AND v_new_precio < v_prev_precio \\* c_umbral_baja .*?v_baja_nuevo, v_new_precio\\); END IF; "),
                    ""),
            new Substitution(
                    "INSERT set-based en notificacion_precio y pg_notify después del loop",
                    Pattern.compile("IF cardinality\\(v_baja_urls\\) > 0 THEN .*?PERFORM pg_notify\\('notificaciones', ''\\); END IF; END IF; "),
                    ""));

    private static final List<Substitution> SP_SOFT_DELETE_AUSENTES_R_SITE_SCOPE = List.of(
            new Substitution(
                    "tercer argumento p_sitios en la firma",
                    Pattern.compile("\\(p_urls text\\[\\], p_now text, p_sitios text\\[\\]\\)"),
                    "(p_urls text[], p_now text)"),
            new Substitution(
                    "condición de alcance por sitio en el UPDATE",
                    Pattern.compile("WHERE activo AND sitio = ANY\\(p_sitios\\) AND NOT"),
                    "WHERE activo AND NOT"));

    private static final List<Substitution> SP_UPSERT_RUN_R_SAME_DAY_LAST_PRICE = List.of(
            new Substitution(
                    "ON CONFLICT (url, fecha) DO UPDATE SET precio -> DO NOTHING",
                    Pattern.compile("ON CONFLICT \\(url, fecha\\) DO UPDATE SET precio = EXCLUDED\\.precio;"),
                    "ON CONFLICT (url, fecha) DO NOTHING;"));

    private static final List<Substitution> SP_UPSERT_RUN_R_SUB_VOCABULARY = List.of(
            new Substitution(
                    "declarations of the raw and resolved sub and the out-of-vocabulary accumulator",
                    Pattern.compile(Pattern.quote("v_sub TEXT; v_sub_crudo TEXT; v_cat_crudo TEXT; v_subs_ajenas TEXT[] := '{}'; ")),
                    ""),
            new Substitution(
                    "lookup of the sub in the vocabulary and the accumulation of the unknown ones",
                    Pattern.compile("v_sub_crudo := r->>'subCategoria'; v_cat_crudo := r->>'categoria'; SELECT s\\.nombre INTO v_sub .*?END IF; "),
                    ""),
            new Substitution(
                    "INSERT VALUES: the resolved sub instead of the raw one",
                    Pattern.compile(Pattern.quote("v_sub, nullif(r->>'deporte','')")),
                    "COALESCE(r->>'subCategoria', ''), nullif(r->>'deporte','')"),
            new Substitution(
                    "warning after the loop for the subs stored as NULL",
                    Pattern.compile("IF cardinality\\(v_subs_ajenas\\) > 0 THEN RAISE WARNING .*?END IF; "),
                    ""));

    private static final List<Substitution> SP_UPSERT_RUN_R_DEPORTE = List.of(
            new Substitution(
                    "INSERT column list: deporte",
                    Pattern.compile(Pattern.quote("cantidad_unidades, sub_categoria, deporte, fit,")),
                    "cantidad_unidades, sub_categoria, fit,"),
            new Substitution(
                    "INSERT VALUES: NULLIF(deporte, '')",
                    Pattern.compile(Pattern.quote("COALESCE(r->>'subCategoria', ''), nullif(r->>'deporte',''), v_fit")),
                    "COALESCE(r->>'subCategoria', ''), v_fit"),
            new Substitution(
                    "ON CONFLICT SET: deporte behind the manual lock",
                    Pattern.compile(Pattern.quote(
                            "deporte = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.deporte "
                                    + "ELSE productos.deporte END, ")),
                    ""));

    private static final List<Substitution> SP_UPSERT_RUN_R_STOCK = List.of(
            new Substitution(
                    "INSERT column list: the three stock columns",
                    Pattern.compile(Pattern.quote(
                            "touched_at, created_at, en_stock, visto_en_stock_at, stock_chequeado_at )")),
                    "touched_at, created_at )"),
            new Substitution(
                    "INSERT VALUES: the three stock expressions",
                    Pattern.compile(Pattern.quote(
                            "(r->>'now')::timestamptz, (r->>'enStock')::boolean, "
                                    + "CASE WHEN (r->>'enStock')::boolean THEN (r->>'now')::timestamptz END, "
                                    + "CASE WHEN r->>'enStock' IS NOT NULL THEN (r->>'now')::timestamptz END )")),
                    "(r->>'now')::timestamptz )"),
            new Substitution(
                    "ON CONFLICT SET: the three stock columns, COALESCE-d so NULL keeps the stored value",
                    Pattern.compile("touched_at = EXCLUDED\\.touched_at, en_stock = .*?"
                            + "stock_chequeado_at = COALESCE\\(EXCLUDED\\.stock_chequeado_at, "
                            + "productos\\.stock_chequeado_at\\);"),
                    "touched_at = EXCLUDED.touched_at;"));

    private static final List<Substitution> SP_UPSERT_RUN_R_PRODUCTO_VISUAL = List.of(
            new Substitution(
                    "declarations of the four visual text variables",
                    Pattern.compile(Pattern.quote("v_sin_cambios INTEGER := 0; ")),
                    "v_sin_cambios INTEGER := 0; v_fit TEXT; v_estampado TEXT; v_escote TEXT; v_color TEXT; "),
            new Substitution(
                    "upsert into producto_visual after the productos upsert",
                    Pattern.compile("IF p_include_visual THEN INSERT INTO producto_visual .*?END IF; "),
                    ""),
            new Substitution(
                    "the visual text variables filled before the productos upsert",
                    Pattern.compile(Pattern.quote("v_new_precio := (r->>'precio')::DOUBLE PRECISION; ")),
                    "v_new_precio := (r->>'precio')::DOUBLE PRECISION; "
                            + "IF p_include_visual THEN v_fit := COALESCE(r->>'fit', ''); "
                            + "v_estampado := COALESCE(r->>'estampado', ''); "
                            + "v_escote := COALESCE(r->>'escote', ''); "
                            + "v_color := COALESCE(r->>'colorDominante', ''); "
                            + "ELSE v_fit := ''; v_estampado := ''; v_escote := ''; v_color := ''; END IF; "),
            new Substitution(
                    "INSERT column list: the four visual columns",
                    Pattern.compile(Pattern.quote("sub_categoria, deporte, activo, touched_at, created_at,")),
                    "sub_categoria, deporte, fit, estampado, escote, color_dominante, activo, touched_at, created_at,"),
            new Substitution(
                    "INSERT VALUES: the four visual variables",
                    Pattern.compile(Pattern.quote("nullif(r->>'deporte',''), true,")),
                    "nullif(r->>'deporte',''), v_fit, v_estampado, v_escote, v_color, true,"),
            new Substitution(
                    "ON CONFLICT SET: the four visual columns, fill-only on productos",
                    Pattern.compile(Pattern.quote("productos.deporte END, activo = true,")),
                    "productos.deporte END, fit = COALESCE(NULLIF(EXCLUDED.fit, ''), productos.fit), "
                            + "estampado = COALESCE(NULLIF(EXCLUDED.estampado, ''), productos.estampado), "
                            + "escote = COALESCE(NULLIF(EXCLUDED.escote, ''), productos.escote), "
                            + "color_dominante = COALESCE(NULLIF(EXCLUDED.color_dominante, ''), productos.color_dominante), "
                            + "activo = true,"));

    private static final List<Substitution> SP_UPSERT_RUN_R_TIPO_PRODUCTO = List.of(
            new Substitution(
                    "declaration of the product type id",
                    Pattern.compile(Pattern.quote("v_tipo INTEGER; v_tipo_crudo jsonb; ")),
                    ""),
            new Substitution(
                    "get-or-create of the product type before the INSERT of the product",
                    Pattern.compile(Pattern.quote(
                            "v_tipo_crudo := r->'tipoProducto'; "
                                    + "v_tipo := CASE WHEN jsonb_typeof(v_tipo_crudo) = 'object' "
                                    + "THEN tipo_producto_asegurar(v_tipo_crudo->>'categoria', v_tipo_crudo->>'marca', "
                                    + "v_tipo_crudo->>'modelo', v_tipo_crudo->>'clave', v_tipo_crudo->>'etiqueta') END; ")),
                    ""),
            new Substitution(
                    "INSERT VALUES: the category already read into v_cat_crudo",
                    Pattern.compile(Pattern.quote("r->>'imagenUrl', v_cat_crudo, r->>'genero',")),
                    "r->>'imagenUrl', r->>'categoria', r->>'genero',"),
            new Substitution(
                    "INSERT column list: tipo_producto_id",
                    Pattern.compile(Pattern.quote("segmento_id, tipo_producto_id, activo,")),
                    "segmento_id, activo,"),
            new Substitution(
                    "INSERT VALUES: the resolved product type",
                    Pattern.compile(Pattern.quote("v_segmento, v_tipo, true,")),
                    "v_segmento, true,"),
            new Substitution(
                    "ON CONFLICT SET: tipo_producto_id behind the manual lock",
                    Pattern.compile(Pattern.quote(
                            "tipo_producto_id = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.tipo_producto_id "
                                    + "ELSE productos.tipo_producto_id END, ")),
                    ""));

    private static final List<Substitution> SP_UPSERT_RUN_R_ML_SEGMENTO = List.of(
            new Substitution(
                    "INSERT column list: ml_segmento_id",
                    Pattern.compile(Pattern.quote("ml_zscore, ml_segmento_id, rubro,")),
                    "ml_zscore, rubro,"),
            new Substitution(
                    "INSERT VALUES: the node resolved through its stats row",
                    Pattern.compile(" " + Pattern.quote(
                            "(SELECT t.segmento_id FROM segmento_precio_stats t "
                                    + "JOIN segmento sg ON sg.id = t.segmento_id WHERE sg.slug = nullif(r->>'mlSegmento','')")
                            + "\\s+AND t\\.segmento_id IN \\(WITH RECURSIVE ruta\\(id\\) AS \\(.*?SELECT id FROM ruta\\)\\),"),
                    ""),
            new Substitution(
                    "ON CONFLICT SET: ml_segmento_id overwritten like the other ML columns",
                    Pattern.compile(Pattern.quote("ml_zscore = EXCLUDED.ml_zscore, ml_segmento_id = EXCLUDED.ml_segmento_id,")),
                    "ml_zscore = EXCLUDED.ml_zscore,"));

    private static final List<Substitution> SP_UPSERT_RUN_R_SEGMENTO = List.of(
            new Substitution(
                    "declaration of the segment id",
                    Pattern.compile(Pattern.quote("v_segmento INTEGER; ")),
                    ""),
            new Substitution(
                    "get-or-create of the segment nodes before the INSERT of the product",
                    Pattern.compile(Pattern.quote(
                            "v_segmento := segmento_asegurar(v_cat_crudo, v_sub, nullif(r->>'segmentoCapacidad', '')); ")),
                    ""),
            new Substitution(
                    "INSERT column list: segmento_id",
                    Pattern.compile(Pattern.quote("sub_categoria, deporte, segmento_id, activo,")),
                    "sub_categoria, deporte, activo,"),
            new Substitution(
                    "INSERT VALUES: the resolved segment",
                    Pattern.compile(Pattern.quote("nullif(r->>'deporte',''), v_segmento, true,")),
                    "nullif(r->>'deporte',''), true,"),
            new Substitution(
                    "ON CONFLICT SET: segmento_id behind the manual lock",
                    Pattern.compile(Pattern.quote(
                            "segmento_id = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.segmento_id "
                                    + "ELSE productos.segmento_id END, ")),
                    ""));

    private static final List<Hop> CHAIN = List.of(
            new Hop(SP_UPSERT_RUN_START, V1, V3, List.of(UNGUARD_LOCKED_COLUMNS)),
            new Hop(SP_UPSERT_RUN_START, V3, V5, SP_UPSERT_RUN_V5_CASTS),
            new Hop(SP_UPSERT_RUN_START, V5, V7, SP_UPSERT_RUN_V7_CHILD_TABLES),
            new Hop(SP_UPSERT_RUN_START, V7, V17, List.of(SP_UPSERT_RUN_V17_PRECIO_ORIG_CAST)),
            new Hop(SP_UPSERT_RUN_START, V17, V21, List.of(SP_UPSERT_RUN_V21_MARCA_NULLIF)),
            new Hop(SP_UPSERT_RUN_START, V21, V22, SP_UPSERT_RUN_V22_DROP_MARCA_PREMIUM),
            new Hop(SP_SOFT_DELETE_AUSENTES_START, V1, V5, SP_SOFT_DELETE_AUSENTES_V5_CASTS),

            new Hop(SP_UPSERT_RUN_START, V22, R_UPSERT,
                    concat(concat(concat(concat(concat(concat(concat(concat(concat(concat(SP_UPSERT_RUN_R_TIPO_PRODUCTO, SP_UPSERT_RUN_R_ML_SEGMENTO), SP_UPSERT_RUN_R_SEGMENTO), SP_UPSERT_RUN_R_PRODUCTO_VISUAL), List.of(SP_UPSERT_RUN_E7_SITIO_GET_OR_CREATE)),
                                    SP_UPSERT_RUN_R_REACTIVATION_IS_NOT_NEW),
                            SP_UPSERT_RUN_R_PRICE_DROP_OUTBOX),
                            SP_UPSERT_RUN_R_SAME_DAY_LAST_PRICE),
                    SP_UPSERT_RUN_R_SUB_VOCABULARY),
                    SP_UPSERT_RUN_R_DEPORTE),
                    SP_UPSERT_RUN_R_STOCK)),
            new Hop(SP_SOFT_DELETE_AUSENTES_START, V5, R_SOFT_DELETE,
                    SP_SOFT_DELETE_AUSENTES_R_SITE_SCOPE)
    );

    @Test
    void everyHopInTheChainIsIdenticalModuloItsDeclaredSubstitutions() {
        for (Hop hop : CHAIN) {
            String previousBody = normalizeWhitespace(readFunctionBody(hop.previous(), hop.functionStart()));
            String currentBody = normalizeWhitespace(readFunctionBody(hop.current(), hop.functionStart()));

            String undone = currentBody;
            for (Substitution s : hop.substitutions()) {
                String before = undone;
                undone = s.pattern().matcher(undone).replaceAll(s.replacement());
                assertThat(undone).as("substitution '%s' (%s -> %s) must actually match something",
                                s.description(), hop.current(), hop.previous())
                        .isNotEqualTo(before);
            }

            assertThat(undone)
                    .as("%s's body, with its declared substitutions undone, must equal %s's body exactly (function %s)",
                            hop.current(), hop.previous(), hop.functionStart())
                    .isEqualTo(previousBody);
        }
    }

    @Test
    void v3GuardsExactlyTheFiveDecisionD3Columns() {
        String v3Body = readFunctionBody(V3, SP_UPSERT_RUN_START);
        List<ColumnAssignment> v3Pairs = parseSetClause(v3Body);

        Pattern lockGuard = Pattern.compile(
                "CASE WHEN productos\\.bloqueado_por IS NULL THEN EXCLUDED\\.(\\w+) ELSE productos\\.(\\w+) END",
                Pattern.CASE_INSENSITIVE);
        List<String> guardedColumns = new ArrayList<>();
        for (ColumnAssignment pair : v3Pairs) {
            if (lockGuard.matcher(pair.expression()).matches()) {
                guardedColumns.add(pair.column());
            }
        }

        assertThat(guardedColumns)
                .containsExactlyInAnyOrder("categoria", "sub_categoria", "marca", "genero", "rubro");
    }

    private record ColumnAssignment(String column, String expression) {
    }

    private static String readFunctionBody(String classpathResource, String functionStart) {
        String full = readClasspathResource(classpathResource);
        int start = full.indexOf(functionStart);
        assertThat(start).as(functionStart + " definition present in " + classpathResource).isNotEqualTo(-1);
        int end = full.indexOf(FUNCTION_END, start);
        assertThat(end).as(functionStart + " terminator present in " + classpathResource).isNotEqualTo(-1);
        return full.substring(start, end + FUNCTION_END.length());
    }

    private static String readClasspathResource(String path) {
        try (InputStream in = StoredProcedureDriftTest.class.getResourceAsStream(path)) {
            Objects.requireNonNull(in, "Missing classpath resource: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<ColumnAssignment> parseSetClause(String functionBody) {
        int setStart = functionBody.indexOf(SET_MARKER);
        assertThat(setStart).as("DO UPDATE SET marker present").isNotEqualTo(-1);
        int contentStart = setStart + SET_MARKER.length();
        int terminator = findTopLevelSemicolon(functionBody, contentStart);
        String clause = functionBody.substring(contentStart, terminator);

        List<String> rawPairs = splitTopLevel(clause, ',');
        List<ColumnAssignment> pairs = new ArrayList<>();
        for (String rawPair : rawPairs) {
            String trimmed = rawPair.trim();
            if (trimmed.isEmpty()) continue;
            int eq = trimmed.indexOf('=');
            String col = trimmed.substring(0, eq).trim();
            String expr = normalizeWhitespace(trimmed.substring(eq + 1).trim());
            pairs.add(new ColumnAssignment(col, expr));
        }
        return pairs;
    }

    private static int findTopLevelSemicolon(String text, int from) {
        int depth = 0;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
            else if (c == ';' && depth == 0) return i;
        }
        throw new IllegalStateException("No top-level ';' found terminating DO UPDATE SET clause");
    }

    private static List<String> splitTopLevel(String text, char separator) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int last = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
            else if (c == separator && depth == 0) {
                parts.add(text.substring(last, i));
                last = i + 1;
            }
        }
        parts.add(text.substring(last));
        return parts;
    }

    private static String normalizeWhitespace(String text) {
        return stripLineComments(text).replaceAll("\\s+", " ").trim();
    }

    private static String stripLineComments(String sql) {
        StringBuilder out = new StringBuilder(sql.length());
        boolean inString = false;
        int i = 0;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (c == '\'') {
                inString = !inString;
            } else if (!inString && c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                while (i < sql.length() && sql.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static List<Substitution> concat(List<Substitution> a, List<Substitution> b) {
        List<Substitution> all = new ArrayList<>(a);
        all.addAll(b);
        return List.copyOf(all);
    }
}
