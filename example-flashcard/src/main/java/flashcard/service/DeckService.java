package flashcard.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import flashcard.domain.Card;
import flashcard.domain.Deck;
import flashcard.domain.DeckSummary;
import flashcard.repository.CardRepository;
import flashcard.repository.DeckRepository;
import flashcard.service.CsvCodec.CsvCard;

public class DeckService {

    private final DeckRepository deckRepository;
    private final CardRepository cardRepository;
    private final CardService cardService;
    private final Transactions tx;

    public DeckService(DeckRepository deckRepository, CardRepository cardRepository,
                       CardService cardService, Transactions tx) {
        this.deckRepository = deckRepository;
        this.cardRepository = cardRepository;
        this.cardService = cardService;
        this.tx = tx;
    }

    public Deck createDeck(String name) {
        String checked = checkName(name);
        return tx.write(() -> deckRepository.insert(Deck.create(checked, LocalDateTime.now(ZoneId.systemDefault()))));
    }

    public void renameDeck(Long deckId, String newName) {
        String checked = checkName(newName);
        tx.writeVoid(() -> deckRepository.update(getDeck(deckId).rename(checked)));
    }

    /**
     * The name without its surrounding spaces, or the reason it cannot name a deck.
     * Every route that writes a name comes through here, the form and the JSON API alike.
     */
    private static String checkName(String name) {
        String stripped = name.strip();
        if (stripped.isEmpty()) {
            throw new InvalidInputException("Enter a name for the deck.");
        }
        if (stripped.length() > Deck.MAX_NAME_LENGTH) {
            throw new InvalidInputException(
                    "A deck name is at most " + Deck.MAX_NAME_LENGTH + " characters.");
        }
        return stripped;
    }

    public void deleteDeck(Long deckId) {
        tx.writeVoid(() -> deckRepository.deleteById(deckId));
    }

    public Deck getDeck(Long deckId) {
        return deckRepository.findById(deckId)
                .orElseThrow(() -> new NotFoundException("Deck not found: " + deckId));
    }

    public List<DeckSummary> deckSummaries() {
        return deckRepository.findAllSummaries(LocalDate.now(ZoneId.systemDefault()));
    }

    /**
     * Imports the whole CSV in a single transaction.
     * If any line is malformed, everything is rolled back.
     */
    public int importCsv(Long deckId, String csvContent) {
        return tx.write(() -> {
            List<CsvCard> parsed = CsvCodec.parse(csvContent);

            LocalDateTime now = LocalDateTime.now(ZoneId.systemDefault());
            for (CsvCard csvCard : parsed) {
                Card card = cardRepository.insert(
                        Card.create(deckId, csvCard.text(), csvCard.meaning(), now));
                cardService.attachTags(card.id(), String.join(",", csvCard.tags()));
            }
            return parsed.size();
        });
    }

    public String exportCsv(Long deckId) {
        // cardsWithTags() already runs its reads in one snapshot
        return CsvCodec.format(cardService.cardsWithTags(deckId));
    }
}
