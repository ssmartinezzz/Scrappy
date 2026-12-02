package ar.scraper.db.migration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

final class DocumentedRollback {

    private static final String DOC = "DATABASE.md";

    private static final int MAX_NIVELES_HACIA_ARRIBA = 6;

    private DocumentedRollback() {
    }

    static String sqlFor(String version) {
        String doc = leerDoc();
        String open = "-- >>> rollback:" + version;
        String close = "-- <<< rollback:" + version;

        int start = doc.indexOf(open);
        assertThat(start).as("marcador de apertura '%s' presente en docs/%s", open, DOC).isNotEqualTo(-1);
        int end = doc.indexOf(close, start);
        assertThat(end).as("marcador de cierre '%s' presente en docs/%s", close, DOC).isNotEqualTo(-1);

        String sql = doc.substring(start + open.length(), end).trim();
        assertThat(sql).as("el bloque de rollback documentado para %s no está vacío", version).isNotEmpty();
        return sql;
    }

    private static String leerDoc() {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < MAX_NIVELES_HACIA_ARRIBA && dir != null; i++) {
            Path candidate = dir.resolve("docs").resolve(DOC);
            if (Files.isRegularFile(candidate)) {
                try {
                    return Files.readString(candidate);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("docs/" + DOC + " no encontrado subiendo desde "
                + System.getProperty("user.dir"));
    }
}
