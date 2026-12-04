package check;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.json.bind.annotation.JsonbDateFormat;
import jakarta.json.bind.annotation.JsonbNumberFormat;
import jakarta.json.bind.annotation.JsonbProperty;
import jakarta.json.bind.annotation.JsonbSubtype;
import jakarta.json.bind.annotation.JsonbTypeDeserializer;
import jakarta.json.bind.annotation.JsonbTypeInfo;
import jakarta.json.bind.annotation.JsonbTypeSerializer;

import org.jspecify.annotations.Nullable;

import net.benelog.silkjson.JsonBound;

/** The bound types the check reads and writes. */
public final class Types {

    private Types() {
    }

    /** Number formats with no locale, so Locale.ROOT's symbols. */
    @JsonBound
    public record RootNumbers(
            @JsonbNumberFormat("#,##0.00") BigDecimal decimal,
            @JsonbNumberFormat("#,##0.###") double real,
            @JsonbNumberFormat("000000") int padded,
            @JsonbNumberFormat("#,##0") BigInteger big,
            @JsonbNumberFormat("0.0#") List<Double> list,
            @JsonbNumberFormat("#,##0.0") Map<String, Long> map,
            @JsonbNumberFormat("0.00") Optional<BigDecimal> optional,
            @JsonbNumberFormat("#,##0.00¤") BigDecimal currency,
            @JsonbNumberFormat("0.0%") double percent) {
    }

    /** Number formats in named locales whose symbols differ from Locale.ROOT's. */
    @JsonBound
    public record LocaleNumbers(
            @JsonbNumberFormat(value = "#,##0.00", locale = "de-DE") BigDecimal german,
            @JsonbNumberFormat(value = "#,##0.###", locale = "fr-FR") double french,
            @JsonbNumberFormat(value = "#,##0.00", locale = "de-CH") BigDecimal swiss,
            @JsonbNumberFormat(value = "#,##0.00", locale = "ar-EG") BigDecimal arabic,
            @JsonbNumberFormat(value = "#,##0", locale = "en-IN") long indian) {
    }

    /** A date in a named locale, whose month names come from the locale's data. */
    @JsonBound
    public record LocaleDates(
            @JsonbDateFormat(value = "d MMMM yyyy", locale = "de-DE") LocalDate german,
            @JsonbDateFormat(value = "EEEE d MMMM yyyy", locale = "fr-FR") LocalDate french,
            @JsonbDateFormat(value = "yyyy-MM-dd'T'HH:mm", locale = "de-DE") Instant instant,
            @JsonbDateFormat("d MMMM yyyy") LocalDate unnamed) {
    }

    @JsonBound
    public record Millis(
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) Instant instant,
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) ZonedDateTime zoned,
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) OffsetDateTime offset,
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) LocalDateTime local,
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) LocalDate date,
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) List<Instant> list,
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) Optional<Instant> optional) {
    }

    @JsonBound
    @JsonbTypeInfo({
        @JsonbSubtype(alias = "dog", type = Dog.class),
        @JsonbSubtype(alias = "cat", type = Cat.class)
    })
    public sealed interface Animal permits Dog, Cat {
    }

    @JsonBound
    public record Dog(String name) implements Animal {
    }

    @JsonBound
    @JsonbTypeInfo(key = "kind", value = @JsonbSubtype(alias = "lion", type = Lion.class))
    public static sealed class Cat implements Animal permits Lion {
        private int lives;

        public int getLives() {
            return lives;
        }

        public void setLives(int lives) {
            this.lives = lives;
        }

        @Override
        public String toString() {
            return "Cat[lives=" + lives + "]";
        }
    }

    @JsonBound
    public static final class Lion extends Cat {
        private String pride = "";

        public String getPride() {
            return pride;
        }

        public void setPride(String pride) {
            this.pride = pride;
        }

        @Override
        public String toString() {
            return "Lion[lives=" + getLives() + ", pride=" + pride + "]";
        }
    }

    @JsonBound
    public record Zoo(List<Animal> animals, Map<String, Animal> keepers, Optional<Animal> star) {
    }

    @JsonBound
    public record Deck(long id, @JsonbProperty("deck_name") String name, @Nullable String note) {
    }

    @JsonBound
    public record Page<T>(List<T> items, @Nullable String next) {
    }

    @JsonBound
    public record Node<T>(T value, @Nullable Node<T> next) {
    }

    @JsonBound
    public record Pair<A, B extends Comparable<B>>(A first, B second) {
    }

    /** Properties that name type arguments, so the processor builds each codec where it is used. */
    @JsonBound
    public record Library(
            Page<Deck> decks,
            Page<String> names,
            Page<List<Deck>> shelves,
            Page<Page<Integer>> pages,
            Page<Map<String, Optional<Long>>> counts,
            Node<String> chain,
            Pair<Deck, String> pair,
            Page<Animal> animals,
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS) Page<Instant> times) {
    }

    /** Null elements, in a list and in a generic type's argument. */
    @JsonBound
    public record Nulls(List<@Nullable String> list, Page<@Nullable String> page) {
    }

    /** A value with no codec of its own: the serializer and deserializer write and read it. */
    public record Point(int x, int y) {
    }

    @JsonBound
    public record Route(
            String name,
            @JsonbTypeSerializer(Serializers.PointSerializer.class)
            @JsonbTypeDeserializer(Serializers.PointDeserializer.class)
            Point from,
            @JsonbTypeSerializer(Serializers.PointSerializer.class)
            @JsonbTypeDeserializer(Serializers.PointDeserializer.class)
            @Nullable Point to,
            List<Tag> tags) {
    }

    /** A type whose whole value goes through the serializer and the deserializer. */
    @JsonBound
    @JsonbTypeSerializer(Serializers.TagSerializer.class)
    @JsonbTypeDeserializer(Serializers.TagDeserializer.class)
    public record Tag(String label, Level level, double weight) {
    }

    public enum Level { LOW, HIGH }
}
