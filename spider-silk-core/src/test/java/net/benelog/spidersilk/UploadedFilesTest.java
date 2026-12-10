package net.benelog.spidersilk;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringJoiner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.benelog.spidersilk.test.TestForm;
import net.benelog.spidersilk.test.WebTest;

/**
 * Uploads read as a stream, written to disk, and counted per field, against a
 * real container parsing a real multipart body.
 */
class UploadedFilesTest {

    @TempDir
    Path dir;

    /** The whole point of writeTo: the bytes reach a file without a byte[] in between. */
    @Test
    void anUploadIsWrittenToAFile() throws Exception {
        Path target = dir.resolve("saved.csv");
        App app = new App().post("/import", req -> {
            req.file("csv").writeTo(target);
            return WebResponse.text("saved");
        });

        WebTest.test(app, client -> {
            HttpResponse<String> response = client.postForm("/import",
                    new TestForm().file("csv", "deck.csv", "front,back\nhola,hello\n"));

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(Files.readString(target)).isEqualTo("front,back\nhola,hello\n");
        });
    }

    /** A relative target is resolved against the working directory, not the container's. */
    @Test
    void aRelativeTargetIsResolvedAgainstTheWorkingDirectory() throws Exception {
        Path target = dir.resolve("relative.csv");
        Path relative = Path.of("").toAbsolutePath().relativize(target);
        App app = new App().post("/import", req -> {
            req.file("csv").writeTo(relative);
            return WebResponse.text("saved");
        });

        WebTest.test(app, client -> {
            client.postForm("/import", new TestForm().file("csv", "deck.csv", "front,back\n"));

            assertThat(Files.readString(target)).isEqualTo("front,back\n");
        });
    }

    @Test
    void anUploadIsReadAsAStream() throws Exception {
        App app = new App().post("/import", req -> {
            try (InputStream in = req.file("csv").inputStream()) {
                return WebResponse.text(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });

        WebTest.test(app, client -> assertThat(client.postForm("/import",
                new TestForm().file("csv", "deck.csv", "front,back\n")).body())
                .isEqualTo("front,back\n"));
    }

    /** One field, several files: what an {@code <input type="file" multiple>} sends. */
    @Test
    void aFieldCarriesSeveralFiles() throws Exception {
        App app = new App().post("/pages", req -> {
            StringJoiner names = new StringJoiner(",");
            for (UploadedFile page : req.files("pages")) {
                names.add(page.fileName() + ":" + page.text());
            }
            return WebResponse.text(names.toString());
        });

        WebTest.test(app, client -> assertThat(client.postForm("/pages", new TestForm()
                .file("pages", "one.txt", "1")
                .file("pages", "two.txt", "2")
                .formParam("title", "Scans")).body())
                .isEqualTo("one.txt:1,two.txt:2"));
    }

    /** A text field of the same form is a part too, and is not a file. */
    @Test
    void aTextFieldIsNotCountedAsAFile() throws Exception {
        App app = new App().post("/pages", req ->
                WebResponse.text(req.files("title").size() + " " + req.param("title")));

        WebTest.test(app, client -> assertThat(client.postForm("/pages", new TestForm()
                .file("pages", "one.txt", "1")
                .formParam("title", "Scans")).body())
                .isEqualTo("0 Scans"));
    }

    @Test
    void anOptionalUploadIsNullWhenTheFieldIsAbsent() throws Exception {
        App app = new App().post("/avatar", req -> {
            UploadedFile avatar = req.fileOrNull("avatar");
            return WebResponse.text(avatar == null ? "none" : avatar.fileName());
        });

        WebTest.test(app, client -> {
            assertThat(client.postForm("/avatar", new TestForm().file("other", "note.txt", "x")).body())
                    .isEqualTo("none");
            assertThat(client.postForm("/avatar", new TestForm()
                    .file("avatar", "me.png", "image/png", "PNG".getBytes(StandardCharsets.US_ASCII))).body())
                    .isEqualTo("me.png");
        });
    }

    /** A request that is not multipart at all has no file either, and no 400. */
    @Test
    void anOptionalUploadIsNullWhenTheRequestIsNotMultipart() throws Exception {
        App app = new App().post("/avatar", req ->
                WebResponse.text(req.fileOrNull("avatar") == null ? "none" : "one"));

        WebTest.test(app, client -> {
            assertThat(client.postJson("/avatar", "{}").body()).isEqualTo("none");
            assertThat(client.post("/avatar", "").body()).isEqualTo("none");
        });
    }

    /**
     * A browser sends the part with an empty file name when a file input was
     * left alone, so an empty name is no file rather than an empty one.
     */
    @Test
    void aFileInputLeftEmptyIsNotAnUpload() throws Exception {
        App app = new App()
                .post("/avatar", req ->
                        WebResponse.text(req.fileOrNull("avatar") == null ? "none" : "one"))
                .post("/import", req -> WebResponse.text(req.file("csv").text()));

        WebTest.test(app, client -> {
            assertThat(client.postForm("/avatar", new TestForm()
                    .file("avatar", "", "application/octet-stream", new byte[0])).body())
                    .isEqualTo("none");
            assertThat(client.postForm("/import", new TestForm()
                    .file("csv", "", "application/octet-stream", new byte[0])).statusCode())
                    .isEqualTo(400);
        });
    }

    /**
     * Two inputs of one name, the first left empty: file(name) is the first
     * file, the one files(name) puts first. It used to read the empty part
     * alone and answer that nothing was uploaded.
     */
    @Test
    void theFirstFileIsFoundPastAnEmptyInputOfTheSameName() throws Exception {
        App app = new App().post("/scan", req -> WebResponse.text(req.files("f").size() + " "
                + req.fileOrNull("f").fileName() + " " + req.file("f").text()));

        WebTest.test(app, client -> assertThat(client.postForm("/scan", new TestForm()
                .file("f", "", "application/octet-stream", new byte[0])
                .file("f", "scan.txt", "page one")).body())
                .isEqualTo("1 scan.txt page one"));
    }
}
