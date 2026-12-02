package ar.scraper.pages;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@Epic("Scraping Engine")
@Feature("Base Page")
@Story("Navigation budget")
@DisplayName("BasePage — networkidle is bounded independently of the page timeout")
class BasePageNavigateBudgetTest {

    private static final int PAGE_TIMEOUT_MS = 30_000;

    static class TestPage extends BasePage {
        TestPage(Page page) {
            super(page, PAGE_TIMEOUT_MS);
        }

        void go(String url) {
            navigateTo(url);
        }
    }

    private Page.WaitForLoadStateOptions capturedIdleOptions(Page mockPage) {
        new TestPage(mockPage).go("https://tienda.test/productos");

        ArgumentCaptor<Page.WaitForLoadStateOptions> opts =
                ArgumentCaptor.forClass(Page.WaitForLoadStateOptions.class);
        verify(mockPage).waitForLoadState(eq(LoadState.NETWORKIDLE), opts.capture());
        return opts.getValue();
    }

    @Test
    void networkIdleWaitIsCappedWellBelowThePageTimeout() {
        Page.WaitForLoadStateOptions opts = capturedIdleOptions(Mockito.mock(Page.class));

        assertThat(opts.timeout).isEqualTo((double) BasePage.NETWORK_IDLE_MAX_MS);
        assertThat(BasePage.NETWORK_IDLE_MAX_MS).isLessThan(PAGE_TIMEOUT_MS);
    }

    @Test
    void capLeavesHeadroomOverTheSlowestHealthySiteMeasured() {
        assertThat(BasePage.NETWORK_IDLE_MAX_MS).isGreaterThan(3_601);
    }

    @Test
    void navigationItselfStillGetsTheFullPageTimeout() {
        Page mockPage = Mockito.mock(Page.class);

        new TestPage(mockPage).go("https://tienda.test/productos");

        ArgumentCaptor<Page.NavigateOptions> opts =
                ArgumentCaptor.forClass(Page.NavigateOptions.class);
        verify(mockPage).navigate(anyString(), opts.capture());
        assertThat(opts.getValue().timeout).isEqualTo((double) PAGE_TIMEOUT_MS);
    }

    @Test
    void aNetworkIdleTimeoutIsSwallowedSoScrapingContinues() {
        Page mockPage = Mockito.mock(Page.class);
        doThrow(new RuntimeException("Timeout 8000ms exceeded"))
                .when(mockPage).waitForLoadState(eq(LoadState.NETWORKIDLE), any());

        new TestPage(mockPage).go("https://tienda.test/productos");
    }
}
