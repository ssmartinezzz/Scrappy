package ar.scraper.aggregator;

import ar.scraper.testsupport.TestRubros;

import ar.scraper.aggregator.normalize.CategoryClassifier;
import ar.scraper.aggregator.normalize.GenderResolver;
import ar.scraper.aggregator.normalize.GymratTagger;
import ar.scraper.aggregator.normalize.PackQuantityDetector;
import ar.scraper.aggregator.normalize.SportResolver;
import ar.scraper.classification.BrandExtractor;
import ar.scraper.classification.RubroResolver;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.aggregator.normalize.SizeNormalizer;
import ar.scraper.aggregator.normalize.SubcategoryResolver;

import java.util.Map;

public final class NormalizerServiceTestFactory {

    private NormalizerServiceTestFactory() {}

    public static NormalizerService create() {
        SiteRegistry siteRegistry = SiteRegistry.forTesting(Map.of());
        return new NormalizerService(
                new PackQuantityDetector(),
                new CategoryClassifier(),
                new BrandExtractor(),
                new GenderResolver(),
                new SizeNormalizer(),
                new SubcategoryResolver(),
                TestRubros.resolver(siteRegistry),
                new GymratTagger(),
                new SportResolver(),
                siteRegistry,
                org.mockito.Mockito.mock(ar.scraper.catalog.SitioCategoriaPort.class));
    }
}
