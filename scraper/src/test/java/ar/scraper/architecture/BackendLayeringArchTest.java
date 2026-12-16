package ar.scraper.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition;

import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "ar.scraper", importOptions = ImportOption.DoNotIncludeTests.class)
class BackendLayeringArchTest {

    @ArchTest
    static final ArchRule grafoSinCiclos =
        SlicesRuleDefinition.slices().matching("ar.scraper.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule dbNoDependeDeAggregator = noClasses()
        .that().resideInAPackage("ar.scraper.db..")
        .should().dependOnClassesThat().resideInAnyPackage("ar.scraper.aggregator..");

    private static final Set<String> AGREGATOR_LEAVES_F3B = Set.of(
        "ar.scraper.aggregator.normalize.GarmentTaxonomy",
        "ar.scraper.aggregator.text.AccentStripper");

    @ArchTest
    static final ArchRule areasSonSumideros = noClasses()
        .that().resideInAnyPackage("ar.scraper.catalog..", "ar.scraper.classification..",
                                   "ar.scraper.scrape..", "ar.scraper.scheduling..",
                                   "ar.scraper.favoritos..", "ar.scraper.financiacion..",
                                   "ar.scraper.feedback..", "ar.scraper.outfits..",
                                   "ar.scraper.indices..", "ar.scraper.pcs..",
                                   "ar.scraper.notificaciones..", "ar.scraper.atributos..",
                                   "ar.scraper.segmento..", "ar.scraper.tipoproducto..", "ar.scraper.nombre..",
                                   "ar.scraper.busqueda..")
        .should().dependOnClassesThat(
            JavaClass.Predicates.resideInAnyPackage("ar.scraper.db..",
                                                    "ar.scraper.aggregator..",
                                                    "ar.scraper.web..",
                                                    "ar.scraper.ml..",
                                                    "ar.scraper.json..",
                                                    "ar.scraper.agent..",
                                                    "ar.scraper.security..",
                                                    "ar.scraper.config..",
                                                    "ar.scraper.scrapers..",
                                                    "ar.scraper.pages..",
                                                    "ar.scraper.health..")
            .and(DescribedPredicate.not(new DescribedPredicate<JavaClass>(
                    "an aggregator leaf under the F3b carve-out") {
                @Override
                public boolean test(JavaClass target) {
                    return AGREGATOR_LEAVES_F3B.contains(target.getName());
                }
            })));

    @ArchTest
    static final ArchRule dominioSinHerramientas = noClasses()
        .that().resideInAnyPackage("ar.scraper.catalog..", "ar.scraper.classification..",
                                   "ar.scraper.scrape..", "ar.scraper.scheduling..",
                                   "ar.scraper.favoritos..", "ar.scraper.financiacion..",
                                   "ar.scraper.feedback..", "ar.scraper.outfits..",
                                   "ar.scraper.indices..", "ar.scraper.pcs..",
                                   "ar.scraper.model..", "ar.scraper.health..",
                                   "ar.scraper.atributos..", "ar.scraper.medidas..",
                                   "ar.scraper.segmento..", "ar.scraper.tipoproducto..", "ar.scraper.nombre..",
                                   "ar.scraper.busqueda..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "org.springframework..", "com.fasterxml.jackson..", "java.sql..", "javax.sql..",
            "com.microsoft.playwright..", "jakarta.servlet..", "ch.qos.logback..");

    @ArchTest
    static final ArchRule mlNoDependeDeWeb = noClasses()
        .that().resideInAPackage("ar.scraper.ml..")
        .should().dependOnClassesThat().resideInAnyPackage("ar.scraper.web..");

    @ArchTest
    static final ArchRule agentNoDependeDeWeb = noClasses()
        .that().resideInAPackage("ar.scraper.agent..")
        .should().dependOnClassesThat().resideInAnyPackage("ar.scraper.web..");

    @ArchTest
    static final ArchRule agentNoTocaUsuariosRolesNiCron = noClasses()
        .that().resideInAPackage("ar.scraper.agent..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "ar.scraper.security..", "ar.scraper.scheduling..", "ar.scraper.db..");

    @ArchTest
    static final ArchRule cronFueAbsorbidoEnScheduling = noClasses()
        .should().resideInAPackage("ar.scraper.cron..");

    private static final Set<String> METODOS_FAVORITOS =
        Set.of("guardarFavorito", "eliminarFavorito", "listarFavoritos", "tocarFavorito");

    @ArchTest
    static final ArchRule webUsaFavoritosPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a favoritos method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_FAVORITOS.contains(call.getTarget().getName());
            }
        });

    @ArchTest
    static final ArchRule webNoUsaElOutbox = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().dependOnClassesThat().haveFullyQualifiedName("ar.scraper.db.NotificacionOutboxRepository");

    private static final Set<String> METODOS_PRESETS =
        Set.of("listarPresets", "cargarPresetActivo", "crearPreset",
               "editarPreset", "activarPreset", "eliminarPreset");

    @ArchTest
    static final ArchRule webUsaPresetsPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a preset method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_PRESETS.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_HISTORIAL =
        Set.of("getHistorialPrecios", "cargarHistorial");

    @ArchTest
    static final ArchRule webUsaHistorialPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a historial method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_HISTORIAL.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_CATALOG_QUERY =
        Set.of("buscarCatalogo", "facetasCatalogo", "resumenCatalogo");

    @ArchTest
    static final ArchRule webUsaCatalogQueryPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a catalog-query method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_CATALOG_QUERY.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_PRODUCTOS =
        Set.of("obtenerProducto", "obtenerProductoPorKey", "cargarProductos",
               "cargarClasificacionBloqueada", "estaBloqueado", "esProductoActivo",
               "contarEmbeddings", "upsertProductos", "upsertParcial", "actualizarCategoria",
               "marcarDescontinuado", "limpiarProductos",
               "aplicarReclasificacionAuditada");

    @ArchTest
    static final ArchRule webUsaProductoPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a product method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_PRODUCTOS.contains(call.getTarget().getName());
            }
        });

    private static final String[] CONSUMIDORES_DEL_CLUSTER =
        { "ar.scraper.web..", "ar.scraper.aggregator.." };

    private static final Set<String> METODOS_CATEGORIA_STATS =
        Set.of("guardarCategoriaStats", "cargarCategoriaStats");

    @ArchTest
    static final ArchRule consumidoresUsanCategoriaStatsPorElPuerto = noClasses()
        .that().resideInAnyPackage(CONSUMIDORES_DEL_CLUSTER)
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a categoria-stats method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_CATEGORIA_STATS.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_ML_OUTPUT =
        Set.of("guardarMlOutput", "cargarMlOutput", "limpiarMlOutput");

    @ArchTest
    static final ArchRule consumidoresUsanMlOutputPorElPuerto = noClasses()
        .that().resideInAnyPackage(CONSUMIDORES_DEL_CLUSTER)
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target an ml-output method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_ML_OUTPUT.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_SCRAPE_RUN =
        Set.of("crearScrapeRun", "marcarSitioEnCurso", "marcarSitioTerminado",
               "finalizarScrapeRun", "marcarRunsInterrumpidos", "ultimaCorridaInterrumpida",
               "reabrirScrapeRun", "marcarSitiosAusentesDelRegistro", "startedAtDeRun",
               "existeCorridaCompletada");

    @ArchTest
    static final ArchRule consumidoresUsanScrapeRunPorElPuerto = noClasses()
        .that().resideInAnyPackage(CONSUMIDORES_DEL_CLUSTER)
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a scrape-run method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_SCRAPE_RUN.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_SITIOS =
        Set.of("guardarSitio", "eliminarSitio", "cargarSitiosDinamicos");

    @ArchTest
    static final ArchRule consumidoresUsanSitiosPorElPuerto = noClasses()
        .that().resideInAnyPackage(CONSUMIDORES_DEL_CLUSTER)
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a sitio method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_SITIOS.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_FEEDBACK =
        Set.of("guardarOutfitFeedbackItem", "obtenerOutfitFeedback", "limpiarOutfitFeedback",
               "guardarCategoriaDismiss", "borrarCategoriaDismiss", "obtenerCategoriaDismiss");

    @ArchTest
    static final ArchRule webUsaFeedbackPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a feedback method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_FEEDBACK.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_OUTFITS_GUARDADOS =
        Set.of("guardarOutfit", "obtenerOutfitsGuardados", "eliminarOutfitGuardado",
               "renombrarOutfit");

    @ArchTest
    static final ArchRule webUsaOutfitsGuardadosPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a saved-outfit method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_OUTFITS_GUARDADOS.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_PCS_GUARDADAS =
        Set.of("guardarPc", "obtenerPcsGuardadas", "eliminarPcGuardada", "renombrarPc");

    @ArchTest
    static final ArchRule webUsaPcsGuardadasPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a saved-pc method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_PCS_GUARDADAS.contains(call.getTarget().getName());
            }
        });

    private static final Set<String> METODOS_PRECIOS_EXTERNOS =
        Set.of("guardarPreciosExternos", "cargarPreciosExternos");

    @ArchTest
    static final ArchRule webUsaPreciosExternosPorElPuerto = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().callMethodWhere(new DescribedPredicate<JavaMethodCall>(
                "target a precios-externos method of ar.scraper.db.DatabaseService") {
            @Override
            public boolean test(JavaMethodCall call) {
                return call.getTargetOwner().isEquivalentTo(ar.scraper.db.DatabaseService.class)
                    && METODOS_PRECIOS_EXTERNOS.contains(call.getTarget().getName());
            }
        });

    @ArchTest
    static final ArchRule elDominioDeOutfitsNoViveEnWeb = noClasses()
        .that().resideInAPackage("ar.scraper.web..")
        .should().haveSimpleName("OutfitService")
        .orShould().haveSimpleName("OutfitBudgetBuilder")
        .orShould().haveSimpleName("OutfitRules")
        .orShould().haveSimpleName("VisualCoherence")
        .orShould().haveSimpleName("RecommendationService")
        .orShould().haveSimpleName("FeedbackModels")
        .orShould().haveSimpleName("SupplementCombo")
        .orShould().haveSimpleName("SupplementSizeParser");
}
