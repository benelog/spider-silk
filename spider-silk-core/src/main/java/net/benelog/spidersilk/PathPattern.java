package net.benelog.spidersilk;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * A path pattern such as "/decks/{deckId}/cards".
 * Compares string segments only; no regular expressions, no reflection.
 *
 * <p>A final "*" segment matches the rest of the path, including nothing at all:
 * "/admin/*" covers "/admin", "/admin/users", and "/admin/users/7". That is what
 * makes it useful for filters, which usually want to guard a prefix and the
 * prefix itself. "*" is only allowed as the last segment.
 *
 * <p>A final "{name*}" segment matches exactly the same paths and binds what it
 * matched: "/files/{path*}" covers "/files", "/files/a.txt", and "/files/a/b.txt",
 * binding "", "a.txt", and "a/b.txt" in turn. The slashes inside the tail are
 * kept, since the tail is a remainder rather than a segment. Like "*", it is
 * only allowed as the last segment, and the two forms match the same set of
 * paths, so {@link #canonicalForm()} reports them as one shape.
 *
 * <p>A variable name appears once per pattern, a named tail included:
 * "/tenants/{id}/items/{id}" and "/decks/{id}/{id*}" are rejected, since one
 * binding would silently overwrite the other.
 *
 * <p>Every segment is one of four things: a literal with no "*", "{", or "}"
 * in it, a "{name}" variable, a final "*", or a final "{name*}" tail. Anything
 * else is rejected, because the router would take it as a literal no request
 * path spells: "/admin/**", "/admin*", and "/admin/*.json" would guard nothing,
 * and "/y/{id" would answer 404 for "/y/3". A literal segment is therefore never
 * "{}", which is what lets {@link #probes(int)} stand "{}" in for any value.
 */
final class PathPattern {

    /** What a probe path holds where any segment would do. No literal segment is this. */
    private static final String ANY_SEGMENT = "{}";

    private final String[] segments;
    private final boolean matchesRest;

    /** The name a "{name*}" tail binds under, or null when there is no such tail. */
    private final @Nullable String tailName;

    PathPattern(String pattern) {
        Objects.requireNonNull(pattern, "path");
        rejectWhitespace(pattern);
        String[] parsed = split(pattern);
        rejectNamelessVariables(pattern, parsed);
        rejectMalformedSegments(pattern, parsed);
        for (int i = 0; i < parsed.length - 1; i++) {
            if (parsed[i].equals("*")) {
                throw new IllegalArgumentException(
                        "\"*\" is only allowed as the last segment: " + pattern);
            }
            if (tailVariableName(parsed[i]) != null) {
                throw new IllegalArgumentException(
                        "\"" + parsed[i] + "\" is only allowed as the last segment: " + pattern);
            }
        }
        rejectDuplicateNames(pattern, parsed);
        String last = parsed.length == 0 ? null : parsed[parsed.length - 1];
        this.tailName = last == null ? null : tailVariableName(last);
        this.matchesRest = last != null && (last.equals("*") || tailName != null);
        this.segments = matchesRest ? Arrays.copyOf(parsed, parsed.length - 1) : parsed;
    }

    /**
     * A pattern never holds whitespace, since a request path cannot: a space in
     * a URL arrives percent-encoded. Registering one is almost always a
     * description passed where the path goes — {@code app.get("List decks",
     * "/decks", handler)} — and without this check it would register a route
     * nothing can reach, and compile.
     */
    private static void rejectWhitespace(String pattern) {
        for (int i = 0; i < pattern.length(); i++) {
            if (Character.isWhitespace(pattern.charAt(i))) {
                throw new IllegalArgumentException(("A path pattern has no whitespace: \"%s\"."
                        + " With a description, the path comes first: get(path, description, handler).")
                        .formatted(pattern));
            }
        }
    }

    /**
     * A variable has a name. "{}" and "{*}" would otherwise be taken as
     * single-segment variables named "" and "*", so "/files/{*}" would match
     * "/files/a" and answer 404 for "/files/a/b", where "*" or "{path*}" was meant.
     */
    private static void rejectNamelessVariables(String pattern, String[] parsed) {
        for (String segment : parsed) {
            if (segment.equals("{}") || segment.equals("{*}")) {
                throw new IllegalArgumentException(("A path variable needs a name: \"%s\" has %s."
                        + " Name it, such as {id}, or end the pattern with * or {path*} to match the rest.")
                        .formatted(pattern, segment));
            }
        }
    }

    /**
     * A segment is a literal, a whole "{name}" or "{name*}", or "*". The router
     * takes anything else as a literal no request spells, so a filter written
     * "/admin/**", "/admin*", or "/admin/*.json" would register, guard nothing,
     * and fail open, and a route written "/y/{id" would answer 404.
     * Where a "*" stands alone is checked after this, by the caller.
     */
    private static void rejectMalformedSegments(String pattern, String[] parsed) {
        for (int i = 0; i < parsed.length; i++) {
            String segment = parsed[i];
            if (segment.equals("*") || isWellFormedVariable(segment)) {
                continue;
            }
            if (segment.equals("**")) {
                String prefix = "/" + String.join("/", Arrays.copyOf(parsed, i));
                throw new IllegalArgumentException(("\"**\" is not a path pattern: \"%s\"."
                        + " A final * already matches the rest of the path: write \"%s\","
                        + " which covers %s and everything under it.")
                        .formatted(pattern, prefix.equals("/") ? "/*" : prefix + "/*", prefix));
            }
            if (segment.indexOf('{') >= 0 || segment.indexOf('}') >= 0) {
                throw new IllegalArgumentException(("A path variable is a whole segment: \"%s\" has %s."
                        + " Write {name}, or {name*} as the last segment, with no brace or * in the name.")
                        .formatted(pattern, segment));
            }
            if (segment.indexOf('*') >= 0) {
                throw new IllegalArgumentException(("A * is a segment of its own: \"%s\" has %s."
                        + " A pattern has no wildcard inside a segment; end it with * or {path*}"
                        + " to match the rest of the path.")
                        .formatted(pattern, segment));
            }
        }
    }

    /**
     * "{name}" or "{name*}", the name non-empty and free of braces and stars.
     * Where a tail may stand is not this method's concern.
     */
    private static boolean isWellFormedVariable(String segment) {
        if (segment.length() < 3 || !segment.startsWith("{") || !segment.endsWith("}")) {
            return false;
        }
        String name = segment.substring(1, segment.length() - (segment.endsWith("*}") ? 2 : 1));
        return !name.isEmpty() && name.indexOf('{') < 0 && name.indexOf('}') < 0 && name.indexOf('*') < 0;
    }

    /**
     * Each variable binds under its own name. Two segments binding one name —
     * "/tenants/{id}/items/{id}", or "/decks/{id}/{id*}" with a named tail —
     * would leave the later value in place of the earlier one, and a lookup
     * or an authorization check would read the wrong identifier.
     */
    private static void rejectDuplicateNames(String pattern, String[] parsed) {
        Set<String> names = new HashSet<>();
        for (String segment : parsed) {
            String tail = tailVariableName(segment);
            String name = tail != null ? tail
                    : isVariable(segment) ? segment.substring(1, segment.length() - 1)
                    : null;
            if (name != null && !names.add(name)) {
                throw new IllegalArgumentException(("A path pattern binds each variable once: \"%s\" repeats {%s}."
                        + " Give each segment its own name, such as {tenantId} and {itemId}.")
                        .formatted(pattern, name));
            }
        }
    }

    /** Splits a path into segments. A trailing slash is ignored. */
    static String[] split(String path) {
        String trimmed = path;
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/");
    }

    /**
     * The first segment when it is a literal, which is what a router can index
     * by: "" for the root, "decks" for "/decks/{deckId}". Null when the pattern
     * can match any first segment — it starts with a variable, or it is a bare
     * "*".
     */
    @Nullable String literalFirstSegment() {
        if (segments.length == 0) {
            return matchesRest ? null : "";
        }
        String first = segments[0];
        return isVariable(first) ? null : first;
    }

    private static boolean isVariable(String segment) {
        return segment.length() >= 2 && segment.startsWith("{") && segment.endsWith("}");
    }

    /**
     * The name inside a "{path*}" segment, or null when the segment is not one.
     * "{*}" is not one: a tail has a name, and that is the whole point of it.
     */
    private static @Nullable String tailVariableName(String segment) {
        return segment.length() >= 4 && segment.startsWith("{") && segment.endsWith("*}")
                ? segment.substring(1, segment.length() - 2)
                : null;
    }

    /**
     * The set of paths this pattern matches, as a string: variable names erased,
     * slashes normalized. "/decks/{deckId}" and "decks/{id}/" both come back as
     * "/decks/{}", which is what lets the router spot a second registration that
     * could never run. A named tail erases to the "*" it matches the same paths
     * as, so "/files/{path*}" and "/files/*" are one shape.
     */
    String canonicalForm() {
        StringBuilder sb = new StringBuilder();
        for (String segment : segments) {
            sb.append('/').append(isVariable(segment) ? "{}" : segment);
        }
        if (matchesRest) {
            sb.append("/*");
        }
        return sb.isEmpty() ? "/" : sb.toString();
    }

    /** How many segments the pattern names, a final "*" or "{name*}" not counted. */
    int segmentCount() {
        return segments.length;
    }

    /**
     * One path of each length this pattern matches, up to {@code longest}
     * segments or its own count if that is more: its literals where it has
     * literals, and "{}" where it has a variable or a tail. No literal is "{}",
     * so another pattern matches a probe only when it matches every path of
     * that length this one does. A router asks the routes before this one
     * about each probe, and a route none of the probes reaches past them is a
     * route that could never run.
     *
     * <p>A pattern without a tail has one length and so one probe. A tail
     * matches every length from its own count on, and past {@code longest}
     * every probe is answered alike, so a caller passes one more than the
     * longest count it compares against.
     */
    List<String[]> probes(int longest) {
        int last = matchesRest ? Math.max(segments.length, longest) : segments.length;
        String[][] probes = new String[last - segments.length + 1][];
        for (int length = segments.length; length <= last; length++) {
            String[] probe = new String[length];
            Arrays.fill(probe, ANY_SEGMENT);
            for (int i = 0; i < segments.length; i++) {
                if (!isVariable(segments[i])) {
                    probe[i] = segments[i];
                }
            }
            probes[length - segments.length] = probe;
        }
        return List.of(probes);
    }

    /** Returns the path variable map on a match, or null otherwise. */
    @Nullable Map<String, String> match(String[] actual) {
        if (matchesRest ? actual.length < segments.length : actual.length != segments.length) {
            return null;
        }
        Map<String, String> params = null;
        for (int i = 0; i < segments.length; i++) {
            String segment = segments[i];
            if (isVariable(segment)) {
                if (params == null) {
                    params = new HashMap<>();
                }
                params.put(segment.substring(1, segment.length() - 1), actual[i]);
            } else if (!segment.equals(actual[i])) {
                return null;
            }
        }
        if (tailName != null) {
            if (params == null) {
                params = new HashMap<>();
            }
            params.put(tailName, tail(actual));
        }
        return params == null ? Map.of() : params;
    }

    /**
     * Everything past the pattern's own segments, joined by the slashes that
     * separated them, and "" when the tail matched nothing.
     */
    private String tail(String[] actual) {
        return String.join("/", Arrays.copyOfRange(actual, segments.length, actual.length));
    }
}
