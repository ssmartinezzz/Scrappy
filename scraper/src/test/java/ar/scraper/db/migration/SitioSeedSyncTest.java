package ar.scraper.db.migration;

import ar.scraper.classification.SiteClassification;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Site registry")
@Story("V18 ∪ V24 ∪ V27 ∪ V28 ∪ V30 ∪ V43 ∪ V44 ∪ V45 ∪ V54 ∪ V61 ∪ V62 ∪ V74 ∪ V75 ∪ V77 ∪ V86 ∪ V87 ∪ V91 ∪ V95 ∪ V98 ∪ V104 ∪ V105 ∪ V107 ∪ V108 ∪ V109 ∪ V110 ∪ V114 ∪ V115 ∪ V116 ∪ V122 ∪ V123 ∪ V125 ∪ V126 ∪ V145 ∪ V177 ∪ V180 ∪ V181 ∪ V182 seed covers every config.properties site")
@DisplayName("sitio seed sync (V18 ∪ V24 ∪ V27 ∪ V28 ∪ V30 ∪ V43 ∪ V44 ∪ V45 ∪ V54 ∪ V61 ∪ V62 ∪ V74 ∪ V75 ∪ V77 ∪ V86 ∪ V87 ∪ V91 ∪ V95 ∪ V98 ∪ V104 ∪ V105 ∪ V107 ∪ V108 ∪ V109 ∪ V110 ∪ V114 ∪ V115 ∪ V116 ∪ V122 ∪ V123 ∪ V125 ∪ V126 ∪ V145 ∪ V177 ∪ V180 ∪ V181 ∪ V182, no DB)")
class SitioSeedSyncTest {

    private static final String V18 = "/db/migration/V18__sitio_lookup_table.sql";
    private static final String V24 = "/db/migration/V24__platform_vocabulary_qloud_oscommerce.sql";
    private static final String V27 = "/db/migration/V27__rubro_oficina_and_inpro_platform.sql";
    private static final String V28 = "/db/migration/V28__morashop_platform.sql";
    private static final String V30 = "/db/migration/V30__seed_zentra_mmartinez.sql";
    private static final String V43 = "/db/migration/V43__seed_flowin_and_prestashop_armytech.sql";
    private static final String V44 = "/db/migration/V44__seed_gamerfactory.sql";
    private static final String V45 = "/db/migration/V45__rubros_construccion_hogar.sql";
    private static final String V54 = "/db/migration/V54__seed_baesics.sql";
    private static final String V61 = "/db/migration/V61__seed_notebookspro.sql";
    private static final String V62 = "/db/migration/V62__seed_easy.sql";
    private static final String V74 = "/db/migration/V74__categorias_gaming_y_seed_hadriatica.sql";
    private static final String V75 = "/db/migration/V75__seed_dellorean.sql";
    private static final String V77 = "/db/migration/V77__seed_elmundodeljuguete.sql";
    private static final String V86 = "/db/migration/V86__seed_oneplaceworld_burtonargentina_kingofthekongo_equus.sql";
    private static final String V87 = "/db/migration/V87__platform_vocabulary_kevingston.sql";
    private static final String V91 = "/db/migration/V91__platform_vocabulary_magento_laspepas.sql";
    private static final String V95 = "/db/migration/V95__seed_underarmour_nike.sql";
    private static final String V104 = "/db/migration/V104__seed_arredo.sql";
    private static final String V105 = "/db/migration/V105__seed_sportline.sql";
    private static final String V107 = "/db/migration/V107__seed_samsung.sql";
    private static final String V108 = "/db/migration/V108__seed_prestigio.sql";
    private static final String V109 = "/db/migration/V109__seed_naldo.sql";
    private static final String V110 = "/db/migration/V110__seed_cetrogar.sql";
    private static final String V114 = "/db/migration/V114__seed_oncity.sql";
    private static final String V115 = "/db/migration/V115__seed_somosrex.sql";
    private static final String V116 = "/db/migration/V116__seed_sommiercenter.sql";
    private static final String V122 = "/db/migration/V122__seed_dexter.sql";
    private static final String V123 = "/db/migration/V123__seed_moov.sql";
    private static final String V125 = "/db/migration/V125__seed_macstation.sql";
    private static final String V126 = "/db/migration/V126__seed_gentech.sql";
    private static final String V145 = "/db/migration/V145__seed_fravega.sql";
    private static final String V177 = "/db/migration/V177__platform_vocabulary_empretienda_tazasrayuela.sql";
    private static final String V180 = "/db/migration/V180__seed_flint_ena.sql";
    private static final String V181 = "/db/migration/V181__seed_lufit.sql";
    private static final String V182 = "/db/migration/V182__seed_blinktrash.sql";
    private static final String V98 = "/db/migration/V98__seed_ayrun.sql";

    private record SeedRow(String nombre, String sitioKey, String plataforma,
                            boolean esPremium, String rubroForzado, String origen) {
    }

    @Test
    @DisplayName("todo sitio activo de config.properties tiene una fila con origen='config'")
    void todoSitioDeConfigTieneFilaConOrigenConfig() {
        List<SeedRow> rows = seedRows();
        Set<String> sitioKeysConfig = rows.stream()
                .filter(r -> "config".equals(r.origen()))
                .map(SeedRow::sitioKey)
                .collect(java.util.stream.Collectors.toSet());

        for (String nombreConfig : sitiosActivosDeConfigProperties()) {
            assertThat(sitioKeysConfig)
                    .as("sitio.%s.url activo en config.properties tiene que estar sembrado con origen='config'", nombreConfig)
                    .contains(SiteClassification.sitioKey(nombreConfig));
        }
    }

    @Test
    @DisplayName("todo sitio con sitio.X.rubro=Y en config.properties tiene rubro_forzado=Y sembrado")
    void todoSitioConRubroDeConfigTieneRubroForzadoSembrado() {
        List<SeedRow> rows = seedRows();
        Map<String, String> rubroForzadoPorKey = rows.stream()
                .collect(java.util.stream.Collectors.toMap(SeedRow::sitioKey, r -> r.rubroForzado() == null ? "" : r.rubroForzado(),
                        (a, b) -> a));

        for (var entry : sitiosConRubroDeConfigProperties().entrySet()) {
            String sitioKey = SiteClassification.sitioKey(entry.getKey());
            assertThat(rubroForzadoPorKey)
                    .as("sitio.%s.rubro=%s en config.properties", entry.getKey(), entry.getValue())
                    .containsEntry(sitioKey, entry.getValue());
        }
    }

    private static List<String> sitiosActivosDeConfigProperties() {
        List<String> nombres = new ArrayList<>();
        Pattern urlLine = Pattern.compile("^sitio\\.([a-z0-9]+)\\.url=");
        Pattern activoFalse = Pattern.compile("^sitio\\.([a-z0-9]+)\\.activo=false");
        Set<String> inactivos = new LinkedHashSet<>();
        String texto = readClasspathResource("/config.properties");
        for (String line : texto.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("#")) continue;
            Matcher mInactivo = activoFalse.matcher(trimmed);
            if (mInactivo.find()) inactivos.add(mInactivo.group(1));
        }
        for (String line : texto.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("#")) continue;
            Matcher m = urlLine.matcher(trimmed);
            if (m.find()) {
                String nombre = m.group(1);
                if (!inactivos.contains(nombre)) nombres.add(nombre);
            }
        }
        return nombres;
    }

    private static Map<String, String> sitiosConRubroDeConfigProperties() {
        Map<String, String> result = new LinkedHashMap<>();
        Pattern rubroLine = Pattern.compile("^sitio\\.([a-z0-9]+)\\.rubro=(\\S+)");
        String texto = readClasspathResource("/config.properties");
        for (String line : texto.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("#")) continue;
            Matcher m = rubroLine.matcher(trimmed);
            if (m.find()) result.put(m.group(1), m.group(2));
        }
        return result;
    }

    private static final Pattern ROW = Pattern.compile(
            "\\(\\s*'([^']*)'\\s*,\\s*'([^']*)'\\s*,\\s*'([^']*)'\\s*,\\s*(true|false)\\s*,\\s*('([^']*)'|NULL)\\s*,\\s*'([^']*)'\\s*\\)");

    private static List<SeedRow> seedRows() {
        List<SeedRow> rows = new ArrayList<>();
        for (String migration : List.of(V18, V24, V27, V28, V30, V43, V44, V45, V54, V61, V62, V74, V75, V77, V86, V87, V91, V95, V98, V104, V105, V107, V108, V109, V110, V114, V115, V116, V122, V123, V125, V126, V145, V177, V180, V181, V182)) {
            rows.addAll(seedRowsFrom(migration));
        }
        assertThat(rows).as("at least one seed row parsed across V18 ∪ V24 ∪ V27 ∪ V28").isNotEmpty();
        return rows;
    }

    private static List<SeedRow> seedRowsFrom(String migrationPath) {
        String sql = readClasspathResource(migrationPath);
        String marker = "INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) VALUES";
        int start = sql.indexOf(marker);
        assertThat(start).as(marker + " present in " + migrationPath).isNotEqualTo(-1);
        int end = sql.indexOf(';', start);
        assertThat(end).as("terminating ';' present after the VALUES block in " + migrationPath).isNotEqualTo(-1);
        String block = sql.substring(start + marker.length(), end);

        List<SeedRow> rows = new ArrayList<>();
        Matcher m = ROW.matcher(block);
        while (m.find()) {
            String nombre = m.group(1);
            String sitioKey = m.group(2);
            String plataforma = m.group(3);
            boolean esPremium = Boolean.parseBoolean(m.group(4));
            String rubroForzado = m.group(6);
            String origen = m.group(7);
            rows.add(new SeedRow(nombre, sitioKey, plataforma, esPremium, rubroForzado, origen));
        }
        assertThat(rows).as("at least one seed row parsed from " + migrationPath).isNotEmpty();
        return rows;
    }

    private static String readClasspathResource(String path) {
        try (InputStream in = SitioSeedSyncTest.class.getResourceAsStream(path)) {
            Objects.requireNonNull(in, "Missing classpath resource: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
