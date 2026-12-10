package net.benelog.spidersilk;

import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;

/**
 * The values one request carries from the code that worked them out to the
 * code that needs them, reached through {@link WebRequest#attributes()}: what
 * a before-filter resolved for the handler, such as the caller behind a token.
 *
 * <pre>{@code
 * app.beforeRoute("/api/*", req -> {
 *     req.attributes().set("user", users.byToken(req.header("Authorization")));
 *     return null;
 * });
 * app.get("/api/me", req -> WebResponse.json(req.attributes().get("user", User.class), Codecs.USER));
 * }</pre>
 *
 * <p>The values are the servlet request's attributes, under the keys given
 * here. A before-filter, the handler, a status page, a response filter, and
 * the request logger each hold a {@code WebRequest} of their own over that one
 * servlet request, so each of them reads what any other wrote. A value a
 * servlet filter or the container put there through
 * {@code setAttribute} reads back here too, under the same key, and
 * {@link WebRequest#raw()} sees what this writes.
 *
 * <p>Keys that start with {@code net.benelog.spidersilk.} are the framework's
 * own: it keeps the request body and the flash under them. Every method here
 * refuses such a key with an {@link IllegalArgumentException}, so a value the
 * application writes never lands on one.
 *
 * <p>The values last as long as the request does. A value that outlives it
 * belongs in the {@link WebRequest#session() session}.
 */
public final class RequestAttributes {

    /** The prefix of the attribute names {@link WebRequest} and {@link AppServlet} keep for themselves. */
    static final String RESERVED_PREFIX = "net.benelog.spidersilk.";

    private final HttpServletRequest req;

    RequestAttributes(HttpServletRequest req) {
        this.req = req;
    }

    /**
     * A value, or null when there is none under that key. The type parameter is
     * the caller's cast, so that {@code User user = req.attributes().get("user")}
     * reads as one line; a value of another type fails at that assignment, as it
     * would with the cast written out.
     *
     * <p>{@link #get(String, Class)} names the type instead, and fails at the
     * read rather than at the assignment.
     *
     * @throws IllegalArgumentException for a key the framework keeps for itself
     */
    @SuppressWarnings({"unchecked", "TypeParameterUnusedInFormals"})
    public <T> @Nullable T get(String key) {
        return (T) req.getAttribute(applicationKey(key));
    }

    /**
     * A value of a named type, or null when there is none under that key.
     *
     * <p>The cast is {@link Class#cast}, so a value of another type fails on this
     * line, naming the key and both types, rather than on the assignment several
     * lines away that {@link #get(String)} fails on. The type is written at the
     * call site, so this is not reflection in the sense this framework avoids.
     *
     * <p>A value of the wrong type is a mismatch between the line that wrote it
     * and the line that reads it, both of them the application's own, so it is
     * an {@link IllegalStateException} and a 500, as it is for a
     * {@link WebSession#get(String, Class) session attribute}.
     *
     * @throws IllegalArgumentException for a key the framework keeps for itself
     */
    public <T> @Nullable T get(String key, Class<T> type) {
        Objects.requireNonNull(type,
                "type: get(key, type) reads; removing an attribute is remove(key)");
        Object value = req.getAttribute(applicationKey(key));
        if (value != null && !type.isInstance(value)) {
            throw new IllegalStateException("Request attribute %s is a %s, not a %s"
                    .formatted(key, value.getClass().getName(), type.getName()));
        }
        return type.cast(value);
    }

    /**
     * Stores a value for the rest of this request.
     *
     * <p>A null value removes the attribute, which is what
     * {@link HttpServletRequest#setAttribute} does with one, and what
     * {@link WebSession#set(String, Object)} does too.
     *
     * @throws IllegalArgumentException for a key the framework keeps for itself
     */
    public void set(String key, @Nullable Object value) {
        req.setAttribute(applicationKey(key), value);
    }

    /**
     * Removes a value. Does nothing when there is none.
     *
     * @throws IllegalArgumentException for a key the framework keeps for itself
     */
    public void remove(String key) {
        req.removeAttribute(applicationKey(key));
    }

    private static String applicationKey(String key) {
        Objects.requireNonNull(key, "key");
        if (key.startsWith(RESERVED_PREFIX)) {
            throw new IllegalArgumentException("Request attribute " + key + " is the framework's own:"
                    + " a key that starts with " + RESERVED_PREFIX + " is kept for Spider Silk");
        }
        return key;
    }
}
