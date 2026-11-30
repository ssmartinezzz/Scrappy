package ar.scraper.aggregator.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PrecioParserUnparseableTest {

    @Test
    void aLoneSeparatorLeavesNothingToParse() {
        assertThat(PrecioParser.parse(".")).isEmpty();
        assertThat(PrecioParser.parse(",")).isEmpty();
    }
}
