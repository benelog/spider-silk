package check;

import java.lang.reflect.Type;
import java.math.BigDecimal;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.bind.serializer.DeserializationContext;
import jakarta.json.bind.serializer.JsonbDeserializer;
import jakarta.json.bind.serializer.JsonbSerializer;
import jakarta.json.bind.serializer.SerializationContext;
import jakarta.json.stream.JsonGenerator;
import jakarta.json.stream.JsonParser;

import check.Types.Level;
import check.Types.Point;
import check.Types.Tag;

/** JSON-P serializers and deserializers the generated codecs hand values to. */
public final class Serializers {

    private Serializers() {
    }

    public static class PointSerializer implements JsonbSerializer<Point> {
        @Override
        public void serialize(Point point, JsonGenerator generator, SerializationContext context) {
            generator.writeStartArray().write(point.x()).write(point.y()).writeEnd();
        }
    }

    public static class PointDeserializer implements JsonbDeserializer<Point> {
        @Override
        public Point deserialize(JsonParser parser, DeserializationContext context, Type type) {
            JsonArray array = parser.getArray();
            return new Point(array.getInt(0), array.getInt(1));
        }
    }

    /** Writes through the context too: an enum, a JSON-P value built by Json.*, and a BigDecimal. */
    public static class TagSerializer implements JsonbSerializer<Tag> {
        @Override
        public void serialize(Tag tag, JsonGenerator generator, SerializationContext context) {
            generator.writeStartObject();
            generator.write("label", tag.label());
            context.serialize("level", tag.level(), generator);
            context.serialize("weight", new BigDecimal(Double.toString(tag.weight())), generator);
            context.serialize("meta", Json.createObjectBuilder().add("len", tag.label().length()).build(), generator);
            generator.writeEnd();
        }
    }

    /** Reads the object event by event, and the label through the context. */
    public static class TagDeserializer implements JsonbDeserializer<Tag> {
        @Override
        public Tag deserialize(JsonParser parser, DeserializationContext context, Type type) {
            String label = null;
            Level level = null;
            double weight = 0;
            while (parser.hasNext()) {
                JsonParser.Event event = parser.next();
                if (event == JsonParser.Event.END_OBJECT) {
                    break;
                }
                String key = parser.getString();
                switch (key) {
                    case "label" -> label = context.deserialize(String.class, parser);
                    case "level" -> level = Level.valueOf(context.deserialize(String.class, parser));
                    case "weight" -> weight = context.<BigDecimal>deserialize(BigDecimal.class, parser).doubleValue();
                    case "meta" -> {
                        JsonObject meta = context.deserialize(JsonObject.class, parser);
                        if (meta.getInt("len") != label.length()) {
                            throw new IllegalStateException("meta.len");
                        }
                    }
                    default -> throw new IllegalStateException(key);
                }
            }
            return new Tag(label, level, weight);
        }
    }
}
