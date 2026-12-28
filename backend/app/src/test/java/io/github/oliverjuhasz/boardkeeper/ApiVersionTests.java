package io.github.oliverjuhasz.boardkeeper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The version of the API that a request asks for in the {@code API-Version} header (ADR 0027).
 * The API has only version 1 so far, so a made-up controller shows what happens once an address
 * gets a second.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ApiVersionTests.TwoVersions.class})
class ApiVersionTests {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void theHeaderMayBeLeftOut() {
        assertThat(mvc.get().uri("/api/session")).hasStatusOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "1.0"})
    void versionOneIsThere(String version) {
        assertThat(ask("/api/session", version)).hasStatusOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"9", "0", "1.1", "newest"})
    void aVersionThatDoesNotExistIsRefusedWithACode(String version) {
        assertThat(ask("/api/session", version))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("request.unknownApiVersion");
    }

    @Test
    @WithMockUser
    void anAddressCanHaveTwoVersionsSideBySide() {
        assertThat(ask("/api/two-versions", "1")).hasStatusOk().hasBodyTextEqualTo("one");
        assertThat(ask("/api/two-versions", "2")).hasStatusOk().hasBodyTextEqualTo("two");
    }

    @Test
    @WithMockUser
    void aProgramThatNamesNoVersionStaysOnVersionOne() {
        assertThat(mvc.get().uri("/api/two-versions")).hasStatusOk().hasBodyTextEqualTo("one");
    }

    @Test
    void anAddressThatDidNotChangeServesTheNewVersionToo() {
        assertThat(ask("/api/session", "2")).hasStatusOk();
    }

    private MvcTestResult ask(String address, String version) {
        return mvc.get().uri(address).header("API-Version", version).exchange();
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Import(TwoVersionsController.class)
    static class TwoVersions {}

    @RestController
    static class TwoVersionsController {

        @GetMapping("/api/two-versions")
        String one() {
            return "one";
        }

        @GetMapping(path = "/api/two-versions", version = "2")
        String two() {
            return "two";
        }
    }
}
