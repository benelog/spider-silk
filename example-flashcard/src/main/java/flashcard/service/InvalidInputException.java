package flashcard.service;

/**
 * Thrown when a value breaks a rule of the data, such as a blank deck name.
 * The message is written for the person who typed the value.
 * A handler that can show the form again catches it, and FlashcardContext
 * answers it with 422 everywhere else.
 */
public class InvalidInputException extends RuntimeException {

    public InvalidInputException(String message) {
        super(message);
    }
}
