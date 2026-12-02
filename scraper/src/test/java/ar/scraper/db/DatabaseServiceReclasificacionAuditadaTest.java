package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("LLM Catalog Agent")
@Story("Audited reclassification write acquires the classification lock")
@DisplayName("DatabaseService — aplicarReclasificacionAuditada")
class DatabaseServiceReclasificacionAuditadaTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private Product producto(String url, String categoria, String marca, String genero, List<String> talles) {
        return Product.builder()
                .sitio("freres")
                .nombre("Producto")
                .precio(15000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria(categoria)
                .genero(genero)
                .talles(talles)
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .build();
    }

    private int contarFilasAudit(String url) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM agent_reclassify_audit WHERE url=?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private record LockRow(String bloqueadoPor, String bloqueadoAt, String rubro) {}

    private LockRow leerLock(String url) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT bloqueado_por, bloqueado_at, rubro FROM productos WHERE url=?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return new LockRow(rs.getString(1), rs.getString(2), rs.getString(3));
            }
        }
    }

    private String leerAppliedBy(String url) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT applied_by FROM agent_reclassify_audit WHERE url=? ORDER BY id DESC LIMIT 1")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getString(1);
            }
        }
    }

    private String leerMarcaCruda(String url) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT marca FROM productos WHERE url=?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getString(1);
            }
        }
    }

    @Test
    @DisplayName("una marca vacía se guarda como NULL — '' no es una marca que la FK pueda referenciar")
    void marcaVaciaSeGuardaComoNullYNoRompeLaFk() throws Exception {
        Product previo = producto("https://site.com/sin-marca", "Remera", "", "hombre", List.of("M"));
        db.upsertProductos(List.of(previo));

        boolean applied = db.aplicarReclasificacionAuditada(
                "https://site.com/sin-marca", "Musculosa", "", "hombre", List.of("M"),
                "urbano", previo, "local");

        assertThat(applied).as("la reclasificación tiene que aplicarse, no reventar").isTrue();
        assertThat(leerMarcaCruda("https://site.com/sin-marca"))
                .as("abstención se guarda como NULL, nunca como la cadena vacía")
                .isNull();
        assertThat(db.obtenerProducto("https://site.com/sin-marca")).isPresent();
        assertThat(db.obtenerProducto("https://site.com/sin-marca").get().marca()).isEmpty();
    }

    @Test
    @DisplayName("success: UPDATE applied + exactly one audit row with old and new values")
    void successWritesUpdateAndAuditRow() throws Exception {
        Product previo = producto("https://site.com/p1", "Remera", "Nike", "hombre", List.of("M", "L"));
        db.upsertProductos(List.of(previo));

        boolean applied = db.aplicarReclasificacionAuditada(
                "https://site.com/p1", "Buzo", "Adidas", "mujer", List.of("S"), "urbano", previo, "local");

        assertThat(applied).isTrue();

        Optional<Product> actualizado = db.obtenerProducto("https://site.com/p1");
        assertThat(actualizado).isPresent();
        assertThat(actualizado.get().categoria()).isEqualTo("Buzo");
        assertThat(actualizado.get().marca()).isEqualTo("Adidas");
        assertThat(actualizado.get().genero()).isEqualTo("mujer");
        assertThat(actualizado.get().subCategoria()).isEqualTo("urbano");

        assertThat(contarFilasAudit("https://site.com/p1")).isEqualTo(1);

        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT categoria_antes, categoria_despues, marca_antes, marca_despues, " +
                     "genero_antes, genero_despues, sub_categoria_antes, sub_categoria_despues " +
                     "FROM agent_reclassify_audit WHERE url=?");) {
            ps.setString(1, "https://site.com/p1");
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString("categoria_antes")).isEqualTo("Remera");
                assertThat(rs.getString("categoria_despues")).isEqualTo("Buzo");
                assertThat(rs.getString("marca_antes")).isEqualTo("Nike");
                assertThat(rs.getString("marca_despues")).isEqualTo("Adidas");
                assertThat(rs.getString("genero_antes")).isEqualTo("hombre");
                assertThat(rs.getString("genero_despues")).isEqualTo("mujer");
                assertThat(rs.getString("sub_categoria_antes")).isEqualTo("");
                assertThat(rs.getString("sub_categoria_despues")).isEqualTo("urbano");
            }
        }
    }

    @Test
    @DisplayName("success acquires the classification lock: bloqueado_por/at set, rubro derived, applied_by audited")
    void successAcquiresTheClassificationLockAndDerivesRubro() throws Exception {
        Product previo = producto("https://site.com/lock-acquire", "Remera", "Nike", "hombre", List.of("M"));
        db.upsertProductos(List.of(previo));

        boolean applied = db.aplicarReclasificacionAuditada(
                "https://site.com/lock-acquire", "Buzo", "Adidas", "mujer", List.of("S"), "urbano", previo, "local");

        assertThat(applied).isTrue();

        LockRow lock = leerLock("https://site.com/lock-acquire");
        assertThat(lock.bloqueadoPor()).isEqualTo("local");
        assertThat(lock.bloqueadoAt()).isNotBlank();
        assertThat(lock.rubro()).isEqualTo("indumentaria");

        assertThat(leerAppliedBy("https://site.com/lock-acquire")).isEqualTo("local");
    }

    @Test
    @DisplayName("second confirmation overwrites the lock: new actor and new timestamp replace the old ones")
    void secondConfirmationOverwritesLockAndActor() throws Exception {
        Product previo = producto("https://site.com/lock-overwrite", "Remera", "Nike", "hombre", List.of("M"));
        db.upsertProductos(List.of(previo));

        db.aplicarReclasificacionAuditada(
                "https://site.com/lock-overwrite", "Buzo", "Adidas", "mujer", List.of("S"), "urbano", previo, "local");
        LockRow firstLock = leerLock("https://site.com/lock-overwrite");

        Product actualizado = db.obtenerProducto("https://site.com/lock-overwrite").orElseThrow();
        boolean secondApplied = db.aplicarReclasificacionAuditada(
                "https://site.com/lock-overwrite", "Pantalón", "Puma", "unisex", List.of("M"), "trekking",
                actualizado, "otro-actor");

        assertThat(secondApplied).isTrue();
        LockRow secondLock = leerLock("https://site.com/lock-overwrite");
        assertThat(secondLock.bloqueadoPor()).isEqualTo("otro-actor");
        assertThat(secondLock.bloqueadoAt()).isNotBlank();

        Optional<Product> reloaded = db.obtenerProducto("https://site.com/lock-overwrite");
        assertThat(reloaded).isPresent();
        assertThat(reloaded.get().categoria()).isEqualTo("Pantalón");
        assertThat(reloaded.get().marca()).isEqualTo("Puma");

        assertThat(contarFilasAudit("https://site.com/lock-overwrite")).isEqualTo(2);
        assertThat(leerAppliedBy("https://site.com/lock-overwrite")).isEqualTo("otro-actor");
    }

    @Test
    @DisplayName("zero-row UPDATE (nonexistent url) → false, zero audit rows, no partial write")
    void nonexistentUrlReturnsFalseWithNoAuditRow() throws Exception {
        Product previoInexistente = producto("https://site.com/no-existe", "Remera", "Nike", "hombre", List.of());

        boolean applied = db.aplicarReclasificacionAuditada(
                "https://site.com/no-existe", "Buzo", "Adidas", "mujer", List.of(), "urbano", previoInexistente, "local");

        assertThat(applied).isFalse();
        assertThat(contarFilasAudit("https://site.com/no-existe")).isEqualTo(0);
    }

    @Test
    @DisplayName("audit INSERT failure (schema mutation) rolls back the UPDATE — no partial write")
    void auditInsertFailureRollsBackTheUpdate() throws Exception {
        Product previo = producto("https://site.com/p2", "Remera", "Nike", "hombre", List.of("M"));
        db.upsertProductos(List.of(previo));

        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            st.execute("ALTER TABLE agent_reclassify_audit DROP COLUMN categoria_despues");
        }
        try {
            boolean applied = db.aplicarReclasificacionAuditada(
                    "https://site.com/p2", "Buzo", "Adidas", "mujer", List.of("S"), "urbano", previo, "local");

            assertThat(applied).isFalse();

            Optional<Product> sinCambios = db.obtenerProducto("https://site.com/p2");
            assertThat(sinCambios).isPresent();
            assertThat(sinCambios.get().categoria()).isEqualTo("Remera");
            assertThat(sinCambios.get().marca()).isEqualTo("Nike");

            LockRow lock = leerLock("https://site.com/p2");
            assertThat(lock.bloqueadoPor()).isNull();
        } finally {
            try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
                st.execute("ALTER TABLE agent_reclassify_audit ADD COLUMN categoria_despues TEXT");
            }
        }
    }
}
