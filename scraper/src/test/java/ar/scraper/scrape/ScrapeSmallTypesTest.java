package ar.scraper.scrape;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ScrapeSmallTypesTest {

    @Test
    void onlyTheFinalPassIsMissingWhenNoSiteIsPending() {
        CorridaInterrumpida sin = new CorridaInterrumpida(1, UUID.randomUUID(), Instant.EPOCH, List.of("a"), List.of(), List.of());
        CorridaInterrumpida con = new CorridaInterrumpida(1, UUID.randomUUID(), Instant.EPOCH, List.of(), List.of("b"), List.of());
        assertThat(sin.soloFaltaLaPasadaFinal()).isTrue();
        assertThat(con.soloFaltaLaPasadaFinal()).isFalse();
    }

    @Test
    void registryNamesWinAndTheFirstOfTwoSpellingsOfTheSameKeyIsKept() {
        UltimaCorrida u = new UltimaCorrida(UUID.randomUUID(), Instant.EPOCH, List.of(
                new UltimaCorrida.SitioFallido("Under Armour", "boom", false),
                new UltimaCorrida.SitioFallido("Gone Store", "x", true)));

        UltimaCorrida out = u.conNombresDelRegistro(List.of("Underarmour", "UNDER-ARMOUR"));

        assertThat(out.fallidos()).extracting(UltimaCorrida.SitioFallido::sitio)
                .containsExactly("Underarmour", "Gone Store");
        assertThat(out.fallidos().get(1).porDeadline()).isTrue();
    }

    @Test
    void theNullBusHandsOutACloseableSubscription() {
        StatusEvents.Subscription s = StatusEvents.NONE.subscribe(e -> { });
        assertThat(s).isNotNull();
        s.close();
        StatusEvents.NONE.publish(new StatusEvent.Resync());
    }
}
