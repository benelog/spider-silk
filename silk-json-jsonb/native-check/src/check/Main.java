package check;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import jakarta.json.bind.Jsonb;

import net.benelog.silkjson.JsonCodec;
import net.benelog.silkjson.JsonInput;
import net.benelog.silkjson.JsonOutput;

import check.Types.*;

/**
 * Runs every check and prints one line per result to standard output, so the
 * JVM's output and a native image's can be compared byte for byte.
 */
public final class Main {

    private static int failures;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("probe")) {
            probe();
            return;
        }
        numbers();
        dates();
        millis();
        subtypes();
        generics();
        serializers();
        jsonb();
        System.out.println("round-trip failures: " + failures);
    }

    /** What the runtime knows of the locales the codecs name; printed apart, since it is not the codecs' output. */
    private static void probe() {
        System.out.println("default locale: " + Locale.getDefault() + " / format " + Locale.getDefault(Locale.Category.FORMAT));
        for (String tag : List.of("de-DE", "fr-FR", "de-CH", "ar-EG", "en-IN")) {
            Locale locale = Locale.forLanguageTag(tag);
            DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(locale);
            System.out.printf("%s: grouping U+%04X decimal U+%04X zero U+%04X symbols.locale=%s available=%s%n", tag,
                    (int) symbols.getGroupingSeparator(), (int) symbols.getDecimalSeparator(), (int) symbols.getZeroDigit(),
                    symbols.getLocale(), List.of(DecimalFormatSymbols.getAvailableLocales()).contains(locale));
        }
        DecimalFormatSymbols root = DecimalFormatSymbols.getInstance(Locale.ROOT);
        System.out.printf("ROOT: grouping U+%04X decimal U+%04X currency %s%n",
                (int) root.getGroupingSeparator(), (int) root.getDecimalSeparator(), root.getCurrencySymbol());
    }

    private static <T> void check(String label, T value, JsonCodec<T> codec) {
        JsonOutput out = JsonOutput.inMemory();
        codec.write(value, out);
        String json = out.toJson();
        System.out.println(label + ": " + json);
        T read = codec.read(JsonInput.of(json));
        JsonOutput again = JsonOutput.inMemory();
        codec.write(read, again);
        System.out.println(label + " read: " + read);
        if (!again.toJson().equals(json)) {
            failures++;
            System.out.println(label + " ROUND TRIP DIFFERS: " + again.toJson());
        }
    }

    private static void read(String label, String json, JsonCodec<?> codec) {
        System.out.println(label + " <- " + json + ": " + attempt(() -> String.valueOf(codec.read(JsonInput.of(json)))));
    }

    private static String attempt(Supplier<String> body) {
        try {
            return body.get();
        } catch (RuntimeException e) {
            return e.getClass().getName() + ": " + e.getMessage();
        }
    }

    private static void numbers() {
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("a", 1234567L);
        map.put("b", -5L);
        check("root numbers", new RootNumbers(new BigDecimal("1234567.891"), 1234.5678, 42, new BigInteger("123456789012345678901234567890"),
                List.of(1.5, 2.0, 0.125), map, Optional.of(new BigDecimal("3.14159")), new BigDecimal("9876.5"), 0.4567),
                TypesRootNumbersJson.CODEC);
        read("root numbers", "{\"decimal\":\"1.234,56\",\"real\":\"1\",\"padded\":\"7\",\"big\":\"1\",\"list\":[],\"map\":{},"
                + "\"currency\":\"1¤\",\"percent\":\"1%\"}", TypesRootNumbersJson.CODEC);
        read("root numbers", "{\"decimal\":\"1.5\",\"real\":\"1\",\"padded\":\"1.5\",\"big\":\"1\",\"list\":[],\"map\":{},"
                + "\"currency\":\"1¤\",\"percent\":\"1%\"}", TypesRootNumbersJson.CODEC);
        check("locale numbers", new LocaleNumbers(new BigDecimal("1234567.891"), 1234567.891, new BigDecimal("1234567.891"),
                new BigDecimal("1234567.891"), 123456789L), TypesLocaleNumbersJson.CODEC);
        read("locale numbers", "{\"german\":\"1,234,567.89\",\"french\":\"1\",\"swiss\":\"1\",\"arabic\":\"1\",\"indian\":\"1\"}",
                TypesLocaleNumbersJson.CODEC);
        read("locale numbers", "{\"german\":\"1.234.567,89\",\"french\":\"1\",\"swiss\":\"1\",\"arabic\":\"1\",\"indian\":\"1\"}",
                TypesLocaleNumbersJson.CODEC);
    }

    private static void dates() {
        check("locale dates", new LocaleDates(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 3, 1), Instant.parse("2026-12-05T03:40:00Z"),
                LocalDate.of(2026, 12, 5)),
                TypesLocaleDatesJson.CODEC);
    }

    private static void millis() {
        Instant instant = Instant.parse("2026-12-05T03:40:12.345Z");
        check("millis", new Millis(instant, ZonedDateTime.of(2026, 12, 5, 12, 40, 12, 345_000_000, ZoneId.of("Asia/Seoul")),
                OffsetDateTime.of(2026, 12, 5, 12, 40, 12, 0, ZoneOffset.ofHours(9)), LocalDateTime.of(2026, 12, 5, 3, 40),
                LocalDate.of(1969, 12, 31), List.of(Instant.EPOCH, Instant.ofEpochMilli(-1)), Optional.of(instant)), TypesMillisJson.CODEC);
        read("millis", "{\"instant\":\"1\",\"zoned\":1,\"offset\":1,\"local\":1,\"date\":1,\"list\":[]}", TypesMillisJson.CODEC);
    }

    private static void subtypes() {
        Cat cat = new Cat();
        cat.setLives(9);
        Lion lion = new Lion();
        lion.setLives(7);
        lion.setPride("Serengeti");
        check("animal dog", new Dog("Rex"), TypesAnimalJson.CODEC);
        check("animal cat", cat, TypesAnimalJson.CODEC);
        check("animal lion", lion, TypesAnimalJson.CODEC);
        check("cat lion", lion, TypesCatJson.CODEC);
        check("cat itself", cat, TypesCatJson.CODEC);
        check("lion itself", lion, TypesLionJson.CODEC);
        check("dog itself", new Dog("Rex"), TypesDogJson.CODEC);
        Map<String, Animal> keepers = new LinkedHashMap<>();
        keepers.put("ann", lion);
        keepers.put("bob", new Dog("Fido"));
        check("zoo", new Zoo(List.of(new Dog("Rex"), cat, lion), keepers, Optional.of(lion)), TypesZooJson.CODEC);
        read("animal", "{\"name\":\"Rex\",\"@type\":\"dog\"}", TypesAnimalJson.CODEC);
        read("animal", "{\"lives\":3,\"pride\":\"x\",\"kind\":\"lion\",\"@type\":\"cat\"}", TypesAnimalJson.CODEC);
        read("animal", "{\"lives\":3,\"@type\":\"cat\"}", TypesAnimalJson.CODEC);
        read("animal", "{\"name\":\"Rex\"}", TypesAnimalJson.CODEC);
        read("animal", "{\"@type\":\"cow\"}", TypesAnimalJson.CODEC);
        System.out.println("animal neither: " + attempt(() -> {
            JsonOutput out = JsonOutput.inMemory();
            ((JsonCodec<Animal>) TypesAnimalJson.CODEC).write(null, out);
            return out.toJson();
        }));
    }

    private static void generics() {
        JsonCodec<Page<Deck>> deckPage = TypesPageJson.of(TypesDeckJson.CODEC);
        Deck english = new Deck(1, "English", null);
        Deck spanish = new Deck(2, "Spanish", "hola");
        check("page of decks", new Page<>(List.of(english, spanish), "cursor-2"), deckPage);
        check("node", new Node<>(english, new Node<>(spanish, null)), TypesNodeJson.of(TypesDeckJson.CODEC));
        check("pair", new Pair<>(english, "x"), TypesPairJson.of(TypesDeckJson.CODEC, JsonCodec.of((String s, JsonOutput o) -> o.value(s),
                JsonInput::readString)));
        Map<String, Optional<Long>> counts = new LinkedHashMap<>();
        counts.put("a", Optional.of(3L));
        counts.put("b", Optional.empty());
        Cat cat = new Cat();
        cat.setLives(9);
        java.util.ArrayList<String> maybe = new java.util.ArrayList<>();
        maybe.add("y");
        maybe.add(null);
        check("library", new Library(new Page<>(List.of(english), null), new Page<>(List.of("a", "b"), "n"),
                new Page<>(List.of(List.of(english, spanish), List.of()), null),
                new Page<>(List.of(new Page<>(List.of(1, 2), null), new Page<>(List.of(), "z")), null),
                new Page<>(List.of(counts), null), new Node<>("a", new Node<>("b", new Node<>("c", null))),
                new Pair<>(spanish, "s"), new Page<>(List.of(new Dog("Rex"), cat), null),
                new Page<>(List.of(Instant.ofEpochMilli(1764906012345L)), null)), TypesLibraryJson.CODEC);
        System.out.println("nulls: " + attempt(() -> {
            JsonOutput out = JsonOutput.inMemory();
            TypesNullsJson.CODEC.write(new Nulls(maybe, new Page<>(maybe, null)), out);
            return out.toJson();
        }));
        read("nulls list", "{\"list\":[\"y\",null],\"page\":{\"items\":[]}}", TypesNullsJson.CODEC);
        read("nulls page", "{\"list\":[],\"page\":{\"items\":[\"y\",null]}}", TypesNullsJson.CODEC);
        read("library", "{\"decks\":{\"items\":[{\"id\":1}]}}", TypesLibraryJson.CODEC);
    }

    private static void serializers() {
        check("route", new Route("r1", new Point(1, 2), new Point(-3, 4), List.of(new Tag("fast", Level.HIGH, 0.5),
                new Tag("x", Level.LOW, 12.0))), TypesRouteJson.CODEC);
        check("route no to", new Route("r2", new Point(0, 0), null, List.of()), TypesRouteJson.CODEC);
        check("tag", new Tag("solo", Level.LOW, 1.25), TypesTagJson.CODEC);
        read("route", "{\"name\":\"r\",\"from\":[1,2,3],\"tags\":[{\"weight\":2,\"label\":\"q\",\"level\":\"LOW\","
                + "\"meta\":{\"len\":1}}]}", TypesRouteJson.CODEC);
        read("route", "{\"name\":\"r\",\"from\":{\"x\":1},\"tags\":[]}", TypesRouteJson.CODEC);
        read("route", "{\"name\":\"r\",\"from\":[1,2],\"tags\":[{\"label\":7}]}", TypesRouteJson.CODEC);
    }

    /** The type a caller of fromJson(text, type) holds for Page<Deck>. */
    private static final Type PAGE_OF_DECKS = new ParameterizedType() {
        @Override
        public Type[] getActualTypeArguments() {
            return new Type[] {Deck.class};
        }

        @Override
        public Type getRawType() {
            return Page.class;
        }

        @Override
        public Type getOwnerType() {
            return Types.class;
        }
    };

    private static void jsonb() throws Exception {
        Jsonb jsonb = net.benelog.silkjson.jsonb.SilkJsonb.builder()
                .bind(Deck.class, TypesDeckJson.CODEC)
                .bind(Animal.class, TypesAnimalJson.CODEC)
                .bind(Route.class, TypesRouteJson.CODEC)
                .bind(LocaleNumbers.class, TypesLocaleNumbersJson.CODEC)
                .bind(PAGE_OF_DECKS, TypesPageJson.of(TypesDeckJson.CODEC))
                .build();
        Deck deck = new Deck(7, "English", "né");
        String text = jsonb.toJson(deck);
        System.out.println("jsonb deck: " + text);
        System.out.println("jsonb deck read: " + jsonb.fromJson(text, Deck.class));
        Cat cat = new Cat();
        cat.setLives(9);
        System.out.println("jsonb animal: " + jsonb.toJson(cat, Animal.class));
        System.out.println("jsonb animal read: " + jsonb.fromJson("{\"lives\":2,\"@type\":\"cat\"}", Animal.class));
        Route route = new Route("r", new Point(5, 6), null, List.of(new Tag("t", Level.HIGH, 3.5)));
        String routeText = jsonb.toJson(route);
        System.out.println("jsonb route: " + routeText);
        System.out.println("jsonb route read: " + jsonb.fromJson(routeText, Route.class));
        System.out.println("jsonb numbers: " + jsonb.toJson(new LocaleNumbers(new BigDecimal("1234.5"), 1234.5, new BigDecimal("1234.5"),
                new BigDecimal("1234.5"), 1234567L)));
        Page<Deck> page = new Page<>(List.of(deck), null);
        String pageText = jsonb.toJson(page, PAGE_OF_DECKS);
        System.out.println("jsonb page: " + pageText);
        Page<Deck> pageRead = jsonb.fromJson(pageText, PAGE_OF_DECKS);
        System.out.println("jsonb page read: " + pageRead);

        StringWriter writer = new StringWriter();
        jsonb.toJson(deck, writer);
        System.out.println("jsonb writer: " + writer);
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        jsonb.toJson(deck, stream);
        System.out.println("jsonb stream: " + stream.toString(StandardCharsets.UTF_8));
        System.out.println("jsonb reader read: " + jsonb.fromJson(new StringReader(text), Deck.class));
        System.out.println("jsonb stream read: " + jsonb.fromJson(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), Deck.class));

        System.out.println("jsonb unbound: " + attempt(() -> jsonb.toJson(new Dog("Rex"))));
        System.out.println("jsonb unbound read: " + attempt(() -> String.valueOf(jsonb.fromJson("{}", Dog.class))));
        System.out.println("jsonb bad document: " + attempt(() -> String.valueOf(jsonb.fromJson("{\"id\":\"x\"}", Deck.class))));
        System.out.println("jsonb broken document: " + attempt(() -> String.valueOf(jsonb.fromJson("{\"id\":", Deck.class))));
        jsonb.close();
    }
}
