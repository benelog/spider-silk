package flashcard.domain;

import java.time.LocalDateTime;

public record Deck(Long id, String name, LocalDateTime createdAt) {

    /** The longest name the {@code deck.name} column holds, varchar(100) in schema.sql. */
    public static final int MAX_NAME_LENGTH = 100;

    public static Deck create(String name, LocalDateTime now) {
        return new Deck(null, name, now);
    }

    public Deck rename(String newName) {
        return new Deck(id, newName, createdAt);
    }
}
