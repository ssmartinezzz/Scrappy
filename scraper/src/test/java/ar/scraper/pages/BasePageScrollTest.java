package ar.scraper.pages;

import com.microsoft.playwright.Page;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Epic("Scraping Engine")
@Feature("Base Page")
@Story("Scroll")
@DisplayName("BasePage — scroll-to-bottom via img-count poll")
class BasePageScrollTest {

    static class TestPage extends BasePage {
        TestPage(Page page) {
            super(page, 5000);
        }
    }

    @Test
    void scrollUsesImgCountPoll() {
        Page mockPage = Mockito.mock(Page.class);
        when(mockPage.evaluate(anyString())).thenReturn(null);

        new TestPage(mockPage).scrollToBottom();

        verify(mockPage, atLeastOnce())
                .evaluate(argThat(s -> s.contains("querySelectorAll('img')")));
    }

    @Test
    void scrollDoesNotUseOldWaitTimeout() {
        Page mockPage = Mockito.mock(Page.class);
        when(mockPage.evaluate(anyString())).thenReturn(null);

        new TestPage(mockPage).scrollToBottom();

        verify(mockPage, never()).waitForTimeout(anyDouble());
    }
}
