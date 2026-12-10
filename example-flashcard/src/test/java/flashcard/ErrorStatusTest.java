package flashcard;

import java.util.Map;

import org.junit.jupiter.api.Test;

import net.benelog.spidersilk.test.WebTest;

import flashcard.repository.RepositoryTestSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which status a failure answers with over HTTP: a lookup that found nothing
 * is the one 404 FlashcardContext maps, and a body the framework rejects is
 * its own 400, with no exception handler of the application's involved.
 * A deck name the service refuses is a 422: the new-deck form answers its
 * page again, and the JSON API answers the message.
 */
class ErrorStatusTest extends RepositoryTestSupport {

    @Test
    void aMissingDeckIsA404NamingIt() {
        WebTest.test(new FlashcardContext(dataSource).createApp(), client -> {
            var response = client.get("/api/decks/9999/cards");

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(response.body()).isEqualTo("Deck not found: 9999");
        });
    }

    @Test
    void aBodyThatIsNotJsonIsA400() {
        WebTest.test(new FlashcardContext(dataSource).createApp(), client ->
                assertThat(client.postJson("/api/decks", "{\"name\":").statusCode())
                        .isEqualTo(400));
    }

    @Test
    void aBodyWithoutTheKeyIsA400() {
        WebTest.test(new FlashcardContext(dataSource).createApp(), client ->
                assertThat(client.postJson("/api/decks", "{}").statusCode())
                        .isEqualTo(400));
    }

    @Test
    void aRefusedDeckNameIsA422WithTheHomePageShowingTheMessageAndTheTypedValue() {
        WebTest.test(new FlashcardContext(dataSource).createApp(), client -> {
            String typed = "<b>" + "x".repeat(100);
            var response = client.postForm("/decks", Map.of("name", typed));

            assertThat(response.statusCode()).isEqualTo(422);
            assertThat(response.headers().firstValue("Content-Type"))
                    .hasValueSatisfying(type -> assertThat(type).startsWith("text/html"));
            assertThat(response.body())
                    .contains("<p class=\"error\">A deck name is at most 100 characters.</p>")
                    .contains("value=\"&lt;b>" + "x".repeat(100) + "\"");
        });
    }

    @Test
    void aRefusedDeckNameThroughTheApiIsA422NamingTheRule() {
        WebTest.test(new FlashcardContext(dataSource).createApp(), client -> {
            var response = client.postJson("/api/decks", "{\"name\":\" \"}");

            assertThat(response.statusCode()).isEqualTo(422);
            assertThat(response.body()).isEqualTo("Enter a name for the deck.");
        });
    }
}
