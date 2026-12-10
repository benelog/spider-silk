package flashcard;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

import net.benelog.spidersilk.test.WebTest;

import flashcard.repository.RepositoryTestSupport;

/**
 * Both of the template modes {@code FlashcardContext} picks from render the
 * pages: the precompiled classes the build generated, and, with {@code --dev},
 * the {@code .jte} files read from the source tree. The test runs in the
 * module's directory, as {@code ./gradlew :example-flashcard:run} does, so the
 * relative source path resolves the same way.
 */
class TemplateModesTest extends RepositoryTestSupport {

    @Test
    void thePrecompiledClassesRenderTheHomePage() {
        assertRendersTheHomePage(new FlashcardContext(dataSource, false));
    }

    @Test
    void theSourceDirectoryRendersTheHomePageInDevMode() {
        assertRendersTheHomePage(new FlashcardContext(dataSource, true));
    }

    private static void assertRendersTheHomePage(FlashcardContext context) {
        WebTest.test(context.createApp(), client -> {
            client.postJson("/api/decks", "{\"name\":\"Rendered deck\"}");

            HttpResponse<String> home = client.get("/");

            assertThat(home.statusCode()).isEqualTo(200);
            assertThat(home.body()).contains("Rendered deck");
        });
    }
}
