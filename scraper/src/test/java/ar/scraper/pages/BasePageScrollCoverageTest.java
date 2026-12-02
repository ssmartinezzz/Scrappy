package ar.scraper.pages;

import com.microsoft.playwright.Page;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Epic("Scraping Engine")
@Feature("Base Page")
@Story("Scroll")
@DisplayName("BasePage — scroll reaches the real bottom of lazy-loading grids")
class BasePageScrollCoverageTest {

    static class TestPage extends BasePage {
        TestPage(Page page) {
            super(page, 5000);
        }
    }

    private String capturedScrollJs() {
        Page mockPage = Mockito.mock(Page.class);
        when(mockPage.evaluate(anyString())).thenReturn(null);

        new TestPage(mockPage).scrollToBottom();

        ArgumentCaptor<String> js = ArgumentCaptor.forClass(String.class);
        verify(mockPage).evaluate(js.capture());
        return js.getValue();
    }

    @Test
    void scrollStepIsAFullViewportNotAFixed600px() {
        String js = capturedScrollJs();

        assertThat(js).contains("window.innerHeight");
        assertThat(js).doesNotContain("scrollBy(0, 600)");
    }

    @Test
    void scrollTerminatesOnReachingTheBottomNotOnAPollCeiling() {
        String js = capturedScrollJs();

        assertThat(js).contains("scrollHeight");
        assertThat(js).contains("scrollY");
    }

    @Test
    void scrollStillPollsImageCount() {
        assertThat(capturedScrollJs()).contains("querySelectorAll('img')");
    }

    @Test
    void scrollWaitsLongEnoughForLazyLoadersToRespond() {
        assertThat(BasePage.SCROLL_POLL_MS).isBetween(150, 300);
        assertThat(BasePage.SCROLL_STABLE_POLLS * BasePage.SCROLL_POLL_MS)
                .isGreaterThanOrEqualTo(1000);
    }

    @Test
    void scrollIsBoundedSoAnInfiniteFeedCannotHangTheRun() {
        assertThat(BasePage.SCROLL_MAX_MS).isPositive().isLessThanOrEqualTo(30000);
        assertThat(capturedScrollJs()).contains(String.valueOf(BasePage.SCROLL_MAX_MS));
    }
}
