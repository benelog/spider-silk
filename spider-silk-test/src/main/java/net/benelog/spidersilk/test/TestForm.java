package net.benelog.spidersilk.test;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * A form body for {@link TestClient} to send, built with the same calls
 * {@link TestRequest} takes: {@code formParam(name, value)} and
 * {@code file(name, fileName, contentType, content)}.
 *
 * <pre>{@code
 * client.postForm("/cards", new TestForm()
 *         .formParam("tag", "verb")
 *         .formParam("tag", "irregular")
 *         .file("audio", "hablar.mp3", "audio/mpeg", mp3))
 * }</pre>
 *
 * <p>A form with no file is sent URL-encoded, under
 * {@code application/x-www-form-urlencoded}, as an HTML {@code <form>} sends
 * one. A form with a file is sent as {@code multipart/form-data}, as a form
 * with {@code enctype="multipart/form-data"} sends one, and its fields are
 * the text parts of that body.
 *
 * <p>A name called twice is a field sent twice: a checkbox group, which
 * {@code req.params(name)} reads back, or a file input that takes several
 * files, which {@code req.files(name)} reads back. The fields and files go out
 * in the order they were added.
 */
public final class TestForm {

    private static final String URL_ENCODED = "application/x-www-form-urlencoded";

    private final List<Entry> entries = new ArrayList<>();

    /** An empty form; {@link #formParam} and {@link #file} fill it. */
    public TestForm() {
    }

    /** A form field. Call it twice with one name for a repeated one. */
    public TestForm formParam(String name, String value) {
        entries.add(new Entry(name, null, null, value.getBytes(StandardCharsets.UTF_8)));
        return this;
    }

    /**
     * An uploaded file, read back by {@code req.file(name)}. It makes the form
     * a multipart one.
     *
     * <p>Call it twice with one name for a field that carries several files.
     * An empty file name is the file input a browser sent with nothing chosen,
     * so {@code req.fileOrNull(name)} answers null for it.
     */
    public TestForm file(String name, String fileName, String contentType, byte[] content) {
        entries.add(new Entry(name, fileName, contentType, content.clone()));
        return this;
    }

    /** A text file upload, encoded as UTF-8 — a CSV import and the like. */
    public TestForm file(String name, String fileName, String content) {
        return file(name, fileName, "text/plain; charset=UTF-8",
                content.getBytes(StandardCharsets.UTF_8));
    }

    /** The body and the {@code Content-Type} it goes with, encoded at the moment of sending. */
    Encoded encode() {
        boolean multipart = entries.stream().anyMatch(entry -> entry.fileName() != null);
        return multipart ? multipart() : urlEncoded();
    }

    private Encoded urlEncoded() {
        StringJoiner pairs = new StringJoiner("&");
        for (Entry entry : entries) {
            pairs.add(URLEncoder.encode(entry.name(), StandardCharsets.UTF_8) + "="
                    + URLEncoder.encode(new String(entry.content(), StandardCharsets.UTF_8),
                            StandardCharsets.UTF_8));
        }
        return new Encoded(URL_ENCODED, pairs.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * The body a browser sends: one part per entry, the names in UTF-8 with
     * {@code "}, CR, and LF percent-escaped, and a text field with no
     * {@code Content-Type} of its own. Jetty, Tomcat, and Undertow read such a
     * name back as UTF-8 and leave an escape as it is, so a {@code "} reaches
     * the handler as {@code %22}, as it does from a browser. The boundary is
     * new for every body, so no content can contain it by accident.
     */
    private Encoded multipart() {
        String boundary = "spider-silk-test-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (Entry entry : entries) {
            StringBuilder head = new StringBuilder()
                    .append("--").append(boundary).append("\r\n")
                    .append("Content-Disposition: form-data; name=\"").append(escape(entry.name())).append('"');
            String fileName = entry.fileName();
            if (fileName != null) {
                head.append("; filename=\"").append(escape(fileName)).append('"');
            }
            head.append("\r\n");
            String contentType = entry.contentType();
            if (contentType != null) {
                head.append("Content-Type: ").append(contentType).append("\r\n");
            }
            head.append("\r\n");
            body.writeBytes(head.toString().getBytes(StandardCharsets.UTF_8));
            body.writeBytes(entry.content());
            body.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return new Encoded("multipart/form-data; boundary=" + boundary, body.toByteArray());
    }

    /** What the HTML standard escapes in a part's name and file name. */
    private static String escape(String name) {
        return name.replace("\"", "%22").replace("\r", "%0D").replace("\n", "%0A");
    }

    /** A field when {@code fileName} is null, a file otherwise. */
    @SuppressWarnings("ArrayRecordComponent")
    private record Entry(String name, @Nullable String fileName, @Nullable String contentType,
            byte[] content) {
    }

    /** A body ready to send. */
    @SuppressWarnings("ArrayRecordComponent")
    record Encoded(String contentType, byte[] body) {
    }
}
