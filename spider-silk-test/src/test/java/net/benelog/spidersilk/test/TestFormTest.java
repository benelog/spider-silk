package net.benelog.spidersilk.test;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.StringJoiner;
import java.util.function.BiFunction;

import org.junit.jupiter.api.Test;

import net.benelog.spidersilk.App;
import net.benelog.spidersilk.HttpStatus;
import net.benelog.spidersilk.UploadedFile;
import net.benelog.spidersilk.WebRequest;
import net.benelog.spidersilk.WebResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** What a {@link TestForm} puts on the wire, read back by a handler behind a real container. */
class TestFormTest {

    /** The media type alone, since a multipart one carries a boundary that changes per body. */
    private static String mediaType(WebRequest req) {
        String type = req.contentType();
        if (type == null) {
            return "none";
        }
        int semicolon = type.indexOf(';');
        return semicolon < 0 ? type : type.substring(0, semicolon);
    }

    /** A checkbox group: one name, several values, which only a form value can send. */
    @Test
    void aFieldSentTwiceIsReadBackWithParams() {
        App app = new App().post("/cards", req ->
                WebResponse.text(mediaType(req) + " " + req.params("tag")));

        WebTest.test(app, client -> assertThat(client.postForm("/cards", new TestForm()
                .formParam("tag", "verb")
                .formParam("tag", "irregular")).body())
                .isEqualTo("application/x-www-form-urlencoded [verb, irregular]"));
    }

    @Test
    void aFileIsReadBackWithItsNameTypeAndBytes() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, (byte) 0xFF};
        App app = new App().post("/avatar", req -> {
            UploadedFile avatar = req.file("avatar");
            return WebResponse.text(mediaType(req) + " " + avatar.fileName() + " "
                    + avatar.contentType() + " " + HexFormat.of().formatHex(avatar.bytes()));
        });

        WebTest.test(app, client -> assertThat(client.postForm("/avatar", new TestForm()
                .file("avatar", "me.png", "image/png", png)).body())
                .isEqualTo("multipart/form-data me.png image/png " + HexFormat.of().formatHex(png)));
    }

    /** The three-argument file is text, as TestRequest's is. */
    @Test
    void aTextFileIsSentAsUtf8() {
        App app = new App().post("/import", req -> {
            UploadedFile csv = req.file("csv");
            return WebResponse.text(csv.contentType() + " " + csv.text());
        });

        WebTest.test(app, client -> assertThat(client.postForm("/import", new TestForm()
                .file("csv", "deck.csv", "front,back\nhola,안녕\n")).body())
                .isEqualTo("text/plain; charset=UTF-8 front,back\nhola,안녕\n"));
    }

    /** A file input that takes several files, with a text field of the same form beside it. */
    @Test
    void severalFilesUnderOneNameAreReadBackWithFiles() {
        App app = new App().post("/pages", req -> {
            StringJoiner pages = new StringJoiner(",");
            for (UploadedFile page : req.files("pages")) {
                pages.add(page.fileName() + ":" + page.text());
            }
            return WebResponse.text(pages + " " + req.param("title") + " " + req.params("tag"));
        });

        WebTest.test(app, client -> assertThat(client.postForm("/pages", new TestForm()
                .formParam("title", "Scans")
                .file("pages", "one.txt", "1")
                .formParam("tag", "a")
                .file("pages", "two.txt", "2")
                .formParam("tag", "b")).body())
                .isEqualTo("one.txt:1,two.txt:2 Scans [a, b]"));
    }

    @Test
    void anEmptyFileNameIsAFileInputLeftEmpty() {
        App app = new App().post("/avatar", req ->
                WebResponse.text(req.fileOrNull("avatar") == null ? "none" : "one"));

        WebTest.test(app, client -> assertThat(client.postForm("/avatar", new TestForm()
                .formParam("name", "Ann")
                .file("avatar", "", "application/octet-stream", new byte[0])).body())
                .isEqualTo("none"));
    }

    /** Names and values outside ASCII, in both encodings. */
    @Test
    void nonAsciiNamesAndValuesRoundTrip() {
        App app = new App().post("/decks", req -> {
            UploadedFile file = req.fileOrNull("단어장");
            return WebResponse.text(req.param("이름") + " "
                    + (file == null ? "-" : file.fileName() + " " + file.text()));
        });

        WebTest.test(app, client -> {
            assertThat(client.postForm("/decks", new TestForm()
                    .formParam("이름", "스페인어 ñ")).body())
                    .isEqualTo("스페인어 ñ -");
            assertThat(client.postForm("/decks", new TestForm()
                    .formParam("이름", "스페인어 ñ")
                    .file("단어장", "카드 목록.csv", "hola,안녕")).body())
                    .isEqualTo("스페인어 ñ 카드 목록.csv hola,안녕");
        });
    }

    /** A form is read on PUT and PATCH too, in either encoding. */
    @Test
    void everyFormSendCarriesItsMethod() {
        App app = new App()
                .post("/a", TestFormTest::echoForm)
                .put("/a", TestFormTest::echoForm)
                .patch("/a", TestFormTest::echoForm);

        WebTest.test(app, client -> {
            List<BiFunction<String, TestForm, HttpResponse<String>>> sends =
                    List.of(client::postForm, client::putForm, client::patchForm);
            List<String> methods = List.of("POST", "PUT", "PATCH");

            for (int i = 0; i < sends.size(); i++) {
                assertThat(sends.get(i).apply("/a", new TestForm()
                        .formParam("tag", "x").formParam("tag", "y")).body())
                        .isEqualTo(methods.get(i) + " application/x-www-form-urlencoded [x, y] -");
                assertThat(sends.get(i).apply("/a", new TestForm()
                        .formParam("tag", "x").file("f", "f.txt", "z")).body())
                        .isEqualTo(methods.get(i) + " multipart/form-data [x] z");
            }
        });
    }

    private static WebResponse echoForm(WebRequest req) {
        UploadedFile file = req.fileOrNull("f");
        return WebResponse.text(req.method() + " " + mediaType(req) + " " + req.formParams("tag")
                + " " + (file == null ? "-" : file.text()));
    }

    /** The example on the testing page, run as it is printed there. */
    @Test
    void theManualExampleRuns() {
        byte[] mp3 = {'I', 'D', '3', 4, 0};
        App app = new App().post("/cards", req ->
                req.params("tag").equals(List.of("verb", "irregular"))
                        && "audio/mpeg".equals(req.file("audio").contentType())
                        && req.file("audio").size() == mp3.length
                        ? WebResponse.empty(HttpStatus.CREATED)
                        : WebResponse.empty(HttpStatus.BAD_REQUEST));

        WebTest.test(app, client -> {
            var created = client.postForm("/cards", new TestForm()
                    .formParam("tag", "verb")
                    .formParam("tag", "irregular")
                    .file("audio", "hablar.mp3", "audio/mpeg", mp3));
            assertThat(created.statusCode()).isEqualTo(201);
        });
    }

    /** The bytes are taken when file is called, so changing the array afterwards sends nothing new. */
    @Test
    void theFileBytesAreCopied() {
        byte[] content = "before".getBytes(StandardCharsets.UTF_8);
        TestForm form = new TestForm().file("f", "f.txt", "text/plain", content);
        content[0] = 'B';
        App app = new App().post("/f", req -> WebResponse.text(req.file("f").text()));

        WebTest.test(app, client -> assertThat(client.postForm("/f", form).body()).isEqualTo("before"));
    }
}
