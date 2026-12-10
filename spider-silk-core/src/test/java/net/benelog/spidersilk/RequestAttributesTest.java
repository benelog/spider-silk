package net.benelog.spidersilk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.net.URI;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import net.benelog.spidersilk.test.TestRequest;
import net.benelog.spidersilk.test.WebTest;

/**
 * {@code req.attributes()}: a value one stage of a request works out for the
 * stages after it, such as the caller a before-filter resolved from a token.
 */
class RequestAttributesTest {

    record User(String name) {
    }

    /** The callers a token stands for, as the manual's guard looks them up. */
    static final class Users {

        @Nullable User byToken(@Nullable String token) {
            return "t-ada".equals(token) ? new User("Ada") : null;
        }
    }

    /** The manual's block under "Request attributes", verbatim: a guard resolves the caller, and the handler reads it. */
    static void guard(App app, Users users) {
        app.beforeRoute("/api/*", req -> {
            User user = users.byToken(req.header("Authorization"));
            if (user == null) {
                throw new HttpException(HttpStatus.UNAUTHORIZED, "Unknown token");
            }
            req.attributes().set("user", user);
            return null;
        });
        app.get("/api/me", req -> {
            User user = req.attributes().get("user", User.class);
            return WebResponse.text("Signed in as " + user.name());
        });
    }

    @Test
    void aBeforeFilterHandsAValueToTheHandler() {
        App app = new App();
        guard(app, new Users());

        WebTest.test(app, client -> {
            HttpResponse<String> signedIn = client.send(request -> request
                    .uri(URI.create(client.url("/api/me"))).header("Authorization", "t-ada"));
            assertThat(signedIn.body()).isEqualTo("Signed in as Ada");
            assertThat(client.get("/api/me").statusCode()).isEqualTo(401);
        });
    }

    /**
     * A filter before routing, the handler, a status page, a response filter,
     * and the request logger each hold a WebRequest of their own, and every one
     * of them reads what the first wrote.
     */
    @Test
    void everyStageOfTheRequestSeesTheSameValues() {
        List<String> seen = new CopyOnWriteArrayList<>();
        App app = new App()
                .beforeRequest(req -> {
                    req.attributes().set("requestId", "r-1");
                    return null;
                })
                .get("/missing", req -> {
                    seen.add("handler:" + req.attributes().get("requestId"));
                    return WebResponse.empty(HttpStatus.NOT_FOUND);
                })
                .statusPage(HttpStatus.NOT_FOUND, req -> {
                    seen.add("page:" + req.attributes().get("requestId"));
                    return WebResponse.text("not here");
                })
                .responseFilter((req, res) -> {
                    seen.add("response:" + req.attributes().get("requestId"));
                    return res;
                })
                .requestLogger((req, completion) -> seen.add("log:" + req.attributes().get("requestId")));

        WebTest.test(app, client -> assertThat(client.get("/missing").body()).isEqualTo("not here"));

        assertThat(seen).containsExactly("handler:r-1", "page:r-1", "response:r-1", "log:r-1");
    }

    @Test
    void aTestRequestPutsAValueInPlaceBeforeTheHandlerRuns() throws Exception {
        Handler me = req -> WebResponse.text(req.attributes().get("user", User.class).name());

        WebResponse response = me.handle(TestRequest.get("/me").attribute("user", new User("Ada")).build());

        assertThat(((WebResponse.Text) response.body()).content()).isEqualTo("Ada");
    }

    /** Absence is null, not a failure, whichever form asked. */
    @Test
    void anAbsentValueIsNull() {
        WebRequest request = TestRequest.get("/me").attribute("other", "x").build();

        assertThat(request.attributes().<Object>get("user")).isNull();
        assertThat(request.attributes().get("user", User.class)).isNull();
    }

    /** The failure lands on the read, and names the key and both types. */
    @Test
    void aValueOfAnotherTypeFailsWhereItIsRead() {
        WebRequest request = TestRequest.get("/me").attribute("user", "Ada").build();

        assertThatIllegalStateException()
                .isThrownBy(() -> request.attributes().get("user", User.class))
                .withMessageContaining("user")
                .withMessageContaining("java.lang.String")
                .withMessageContaining(User.class.getName());
    }

    /** A wrong type is the application's own mistake, so it answers 500 rather than 400. */
    @Test
    void aWrongTypeIsAServerError() {
        App app = new App()
                .beforeRoute(req -> {
                    req.attributes().set("user", "Ada");
                    return null;
                })
                .get("/me", req -> WebResponse.text(req.attributes().get("user", User.class).name()));

        WebTest.test(app, client -> assertThat(client.get("/me").statusCode()).isEqualTo(500));
    }

    /** A null type is not a removal in disguise: it fails, and leaves the value where it was. */
    @Test
    void aNullTypeFailsAndNamesTheRemoval() {
        WebRequest request = TestRequest.get("/me").attribute("user", new User("Ada")).build();

        assertThatNullPointerException()
                .isThrownBy(() -> request.attributes().get("user", null))
                .withMessageContaining("remove(key)");
        assertThat(request.attributes().get("user", User.class)).isEqualTo(new User("Ada"));
    }

    /** A null value removes, as it does for a session attribute, and remove says the same by name. */
    @Test
    void aNullValueAndRemoveBothTakeTheValueOut() {
        WebRequest request = TestRequest.get("/me").attribute("a", "1").attribute("b", "2").build();

        request.attributes().set("a", null);
        request.attributes().remove("b");
        request.attributes().remove("never-set");

        assertThat(request.attributes().<Object>get("a")).isNull();
        assertThat(request.attributes().<Object>get("b")).isNull();
    }

    /** One store: what raw() wrote reads back here, and what this wrote reads back through raw(). */
    @Test
    void theValuesAreTheServletRequestsAttributes() {
        WebRequest request = TestRequest.get("/me").build();

        request.raw().setAttribute("fromServlet", "s");
        request.attributes().set("fromApp", "a");

        assertThat(request.attributes().<String>get("fromServlet")).isEqualTo("s");
        assertThat(request.raw().getAttribute("fromApp")).isEqualTo("a");
    }

    /** The keys the framework keeps its body and flash under are out of reach, through every method. */
    @Test
    void aKeyTheFrameworkKeepsForItselfIsRefused() {
        WebRequest request = TestRequest.post("/me").body("text").build();
        String reserved = "net.benelog.spidersilk.body";

        assertThatIllegalArgumentException().isThrownBy(() -> request.attributes().set(reserved, "x"))
                .withMessageContaining(reserved);
        assertThatIllegalArgumentException().isThrownBy(() -> request.attributes().get(reserved));
        assertThatIllegalArgumentException().isThrownBy(() -> request.attributes().get(reserved, Object.class));
        assertThatIllegalArgumentException().isThrownBy(() -> request.attributes().remove(reserved));
        assertThat(request.body()).isEqualTo("text");
    }

    @Test
    void aTestRequestRefusesAKeyTheFrameworkKeepsForItself() {
        TestRequest request = TestRequest.get("/me").attribute("net.benelog.spidersilk.flash", "x");

        assertThatIllegalArgumentException().isThrownBy(request::build)
                .withMessageContaining("net.benelog.spidersilk.flash");
    }

    /** A value lives as long as its request: the next request starts with none. */
    @Test
    void aValueDoesNotOutliveItsRequest() {
        App app = new App()
                .get("/set", req -> {
                    req.attributes().set("user", new User("Ada"));
                    return WebResponse.text("set");
                })
                .get("/read", req -> WebResponse.text(String.valueOf(req.attributes().<Object>get("user"))));

        WebTest.test(app, client -> {
            assertThat(client.get("/set").body()).isEqualTo("set");
            assertThat(client.get("/read").body()).isEqualTo("null");
        });
    }
}
