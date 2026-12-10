package flashcard.web;

import org.junit.jupiter.api.Test;

import net.benelog.spidersilk.HttpStatus;
import net.benelog.spidersilk.WebResponse;
import net.benelog.spidersilk.test.TestRequest;

import flashcard.domain.Deck;
import flashcard.repository.CardRepository;
import flashcard.repository.DeckRepository;
import flashcard.repository.RepositoryTestSupport;
import flashcard.repository.ReviewLogRepository;
import flashcard.repository.ReviewStateRepository;
import flashcard.repository.SmartDeckRepository;
import flashcard.repository.TagRepository;
import flashcard.service.CardService;
import flashcard.service.DeckService;
import flashcard.service.SmartDeckService;
import flashcard.service.StudyService;

import static org.assertj.core.api.Assertions.assertThat;


/**
 * Calls the handler methods directly and asserts on the response they return,
 * without a running server.
 */
class DeckControllerTest extends RepositoryTestSupport {

    private final DeckRepository deckRepository = new DeckRepository(dataSource);
    private final CardRepository cardRepository = new CardRepository(dataSource);
    private final TagRepository tagRepository = new TagRepository(dataSource);
    private final CardService cardService =
            new CardService(cardRepository, tagRepository, tx);
    private final DeckService deckService =
            new DeckService(deckRepository, cardRepository, cardService, tx);
    private final SmartDeckService smartDeckService =
            new SmartDeckService(new SmartDeckRepository(dataSource), cardRepository, tx);
    private final StudyService studyService = new StudyService(cardRepository,
            new ReviewStateRepository(dataSource), new ReviewLogRepository(dataSource),
            deckService, smartDeckService, tx);
    private final HomeAction homeAction =
            new HomeAction(deckService, studyService, smartDeckService);
    private final DeckController controller =
            new DeckController(deckService, cardService, homeAction);

    @Test
    void createDeckRedirectsToTheNewDeck() {
        WebResponse response = controller.createDeck(TestRequest.post("/decks")
                .formParam("name", "English")
                .build());

        assertThat(response.status()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.header("Location"))
                .as("unexpected redirect: " + response.header("Location"))
                .matches("/decks/\\d+");
    }

    @Test
    void aBlankNameAnswersTheHomePageAgainWithTheMessageAndWhatWasTyped() {
        WebResponse response = controller.createDeck(TestRequest.post("/decks")
                .formParam("name", "   ")
                .build());

        assertThat(response.status()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        WebResponse.Template page = (WebResponse.Template) response.body();
        assertThat(page.name()).isEqualTo("home");
        assertThat(page.model().asMap())
                .containsEntry("newDeckName", "   ")
                .containsEntry("newDeckError", "Enter a name for the deck.");
        assertThat(deckService.deckSummaries()).isEmpty();
    }

    @Test
    void anOverLongNameAnswersTheHomePageAgainWithTheMessageAndWhatWasTyped() {
        String typed = "x".repeat(Deck.MAX_NAME_LENGTH + 1);

        WebResponse response = controller.createDeck(TestRequest.post("/decks")
                .formParam("name", typed)
                .build());

        assertThat(response.status()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        WebResponse.Template page = (WebResponse.Template) response.body();
        assertThat(page.name()).isEqualTo("home");
        assertThat(page.model().asMap())
                .containsEntry("newDeckName", typed)
                .containsEntry("newDeckError", "A deck name is at most 100 characters.");
        assertThat(deckService.deckSummaries()).isEmpty();
    }

    @Test
    void aFormWithoutTheFieldIsAnsweredLikeABlankOneRatherThanWith400() {
        WebResponse response = controller.createDeck(TestRequest.post("/decks").build());

        assertThat(response.status()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(((WebResponse.Template) response.body()).model().asMap())
                .containsEntry("newDeckName", "")
                .containsEntry("newDeckError", "Enter a name for the deck.");
    }

    @Test
    void theHomePageItselfHasAnEmptyFormAndNoMessage() {
        WebResponse response = homeAction.handle(TestRequest.get("/").build());

        assertThat(response.status()).isEqualTo(HttpStatus.OK);
        assertThat(((WebResponse.Template) response.body()).model().asMap())
                .containsEntry("newDeckName", "")
                .containsEntry("newDeckError", null);
    }

    @Test
    void renameDeckUpdatesTheNameAndRedirects() {
        Deck deck = deckService.createDeck("Old name");

        WebResponse response = controller.renameDeck(TestRequest.post("/decks/" + deck.id())
                .pathParam("deckId", String.valueOf(deck.id()))
                .formParam("name", "New name")
                .build());

        assertThat(deckService.getDeck(deck.id()).name()).isEqualTo("New name");
        assertThat(response.header("Location")).isEqualTo("/decks/" + deck.id());
    }

    @Test
    void importCsvAddsTheCardsInTheUploadedFile() {
        Deck deck = deckService.createDeck("Spanish");

        WebResponse response = controller.importCsv(
                TestRequest.post("/decks/" + deck.id() + "/import")
                        .pathParam("deckId", String.valueOf(deck.id()))
                        .file("file", "cards.csv", "hola,hello,greeting\nadios,goodbye\n")
                        .build());

        assertThat(response.header("Location")).isEqualTo("/decks/" + deck.id());
        assertThat(cardService.cardsWithTags(deck.id())).hasSize(2);
    }
}
