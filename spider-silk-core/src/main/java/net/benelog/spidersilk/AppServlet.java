package net.benelog.spidersilk;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import jakarta.servlet.http.HttpSession;

import org.jspecify.annotations.Nullable;

import net.benelog.silkjson.JsonOutput;

/**
 * The entry point that deploys an {@link App} to a servlet container.
 * Mapped to "/*", it takes care of routing, static files, and exception handling.
 *
 * <p>Handlers answer with a {@link WebResponse} rather than writing one, so this
 * class runs in two halves: {@link #dispatch} works out what the answer is, and
 * {@link #write} puts it on the wire. Everything that can be routed to
 * {@link App#exception} happens in the first half — template rendering included,
 * which is why a {@link WebResponse.Template} is materialized before the second
 * half begins, and a {@link WebResponse.Json} is written into the thread's
 * buffer.
 *
 * <p>Not final, and neither is the dispatch it inherits from
 * {@link HttpServlet}: a {@code web.xml} names a class and calls the no-argument
 * constructor the container requires, so deploying to one at all means writing a
 * subclass that builds its {@link App} and passes it up. Nothing but the servlet
 * lifecycle is open to that subclass — {@link #dispatch} and {@link #write} are
 * this class's own.
 *
 * <p>The servlet takes what it serves from the {@link App} in {@link #init},
 * and registration on that {@code App} is closed from then until
 * {@link #destroy}. A container that initializes the servlet lazily leaves
 * registration open until the first request, so a deployment maps it with
 * {@code <load-on-startup>} or the container's equivalent. A subclass that
 * overrides {@code init(ServletConfig)} or {@code destroy()} calls the
 * superclass's, as the servlet API asks of every servlet.
 *
 * <pre>{@code
 * public final class MyServlet extends AppServlet {
 *     public MyServlet() {
 *         super(Routes.app()); // whatever assembles the App
 *     }
 * }
 * }</pre>
 */
public class AppServlet extends HttpServlet {

    private final App app;

    /**
     * What {@link App#deploy()} handed over at {@link #init}: the routes and
     * settings every request reads. Replaced, never cleared, so a request still
     * running when a container gives up waiting and destroys the servlet reads a
     * table rather than null.
     */
    @SuppressWarnings("NullAway.Init")
    private volatile Deployment deployment;

    /** Whether this servlet holds registration on {@link #app} closed. */
    private boolean deployed;

    /**
     * The init parameter a server sets to {@code "true"} when it registers this
     * servlet with no multipart configuration. Tomcat and Undertow say so
     * themselves, with a bare {@link IllegalStateException} from
     * {@code getParts}; Jetty throws what it throws for an upload over its
     * limits, so a parameter read of a multipart request answered 413 there.
     * With this set, {@link WebRequest#param} reads such a request through
     * {@code getParameter}, as it does on the other two.
     */
    public static final String NO_MULTIPART_PARAMETER = "net.benelog.spidersilk.noMultipart";

    private boolean noMultipart;

    /** The application this serves. Every request is routed against it. */
    public AppServlet(App app) {
        this.app = Objects.requireNonNull(app, "app");
    }

    /**
     * Takes the routes and settings the {@link App} holds now, and closes
     * registration on it until {@link #destroy}.
     */
    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        noMultipart = Boolean.parseBoolean(config.getInitParameter(NO_MULTIPART_PARAMETER));
        synchronized (this) {
            if (!deployed) {
                deployment = app.deploy();
                deployed = true;
            }
        }
    }

    /** Opens registration on the {@link App} again, once the container has finished with this servlet. */
    @Override
    public void destroy() {
        synchronized (this) {
            if (deployed) {
                deployed = false;
                app.undeploy();
            }
        }
        super.destroy();
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse res)
            throws IOException, ServletException {
        if (deployment == null) {
            throw new IllegalStateException("AppServlet has not been initialized: the container calls init() first");
        }
        if (declaresNoCharset(req)) {
            // The request declared no charset. One that did is read as it said.
            req.setCharacterEncoding("UTF-8");
        }
        promoteFlash(req);
        if (noMultipart) {
            req.setAttribute(WebRequest.NO_MULTIPART_ATTRIBUTE, true);
        }

        long startedAt = System.nanoTime();
        WebRequest arrived = new WebRequest(req, Map.of(), deployment.bodyLimits());
        // Split here and nowhere else: the router, the filters, and the CORS
        // path all read the same segments, and the path cannot change under them.
        String[] segments = PathPattern.split(arrived.path());
        Answer answer = renderJson(dispatch(arrived, segments));
        WebRequest request = answer.request();
        WebResponse response = answer.response();
        RenderedJson json = answer.json();
        Throwable failure = null;
        boolean head = "HEAD".equals(req.getMethod());
        try {
            response = decorate(response, request, segments, json);
            write(response, req, res, head, json);
        } catch (Throwable e) {
            failure = e;
            writeFailed(e, req, res, request, segments, head);
        } finally {
            if (json != null) {
                json.output().release();
            }
            logRequest(request, response, res.getStatus(), startedAt, failure);
        }
    }

    /**
     * Whether the container holds no charset for the request. Undertow throws
     * for a Content-Type of {@code charset=}, before any framework code could
     * answer it, so a charset it cannot parse counts as declared: the body
     * reads then answer 415 for it, with the usual headers.
     */
    private static boolean declaresNoCharset(HttpServletRequest req) {
        try {
            return req.getCharacterEncoding() == null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * What {@link #dispatch} worked out: the answer, and the request as it was
     * answered, which from routing on carries the matched route and its
     * variables, and after an exception carries what was thrown. Once
     * {@link #renderJson} has run, a {@link WebResponse.Json} answer carries its
     * document too.
     */
    private record Answer(WebRequest request, WebResponse response, @Nullable RenderedJson json) {

        Answer(WebRequest request, WebResponse response) {
            this(request, response, null);
        }
    }

    /**
     * A JSON body written into the thread's kept buffer, and the body it was
     * written from. The buffer stays inside this servlet: it is sent, and
     * released in {@link #service}'s {@code finally}, whatever became of the
     * answer in between.
     */
    private record RenderedJson(WebResponse.Json<?> body, JsonOutput output) {

        /** The document, when that response still answers with the body it was written from. */
        @SuppressWarnings("ReferenceEquality")
        @Nullable JsonOutput of(WebResponse response) {
            return response.body() == body ? output : null;
        }
    }

    /**
     * The concerns that belong to every answer rather than to a route: CORS,
     * security headers, compression. They run here rather than in an
     * {@link AfterFilter} because here is the only place all the answers meet,
     * after {@link #filterResponse} too —
     * {@link #dispatch} returns static files and errors without running route
     * after-filters.
     *
     * <p>The order is the order they depend on each other. A handler that asked
     * {@link WebRequest#accepts} says so here, because only the servlet sees
     * every answer that question shaped — the 406 among them. CORS and the
     * security headers add headers; compression runs last, because what it does
     * depends on the content type and the length the other two have settled.
     */
    private WebResponse decorate(WebResponse response, WebRequest request, String[] segments,
            @Nullable RenderedJson json) {
        WebResponse decorated = response;
        if (Boolean.TRUE.equals(request.raw().getAttribute(WebRequest.NEGOTIATED_ATTRIBUTE))) {
            decorated = decorated.vary("Accept");
        }
        if (deployment.cors() != null) {
            decorated = deployment.cors().apply(decorated, request, segments);
        }
        if (deployment.securityHeaders() != null) {
            decorated = deployment.securityHeaders().apply(decorated, request);
        }
        if (deployment.gzip() != null) {
            decorated = deployment.gzip().apply(decorated, request, json == null ? null : json.of(decorated));
        }
        return decorated;
    }

    /**
     * Reports the finished request, with the response it was finally answered
     * with. What the logger throws, an {@link Error} included, is reported to
     * the servlet log and goes no further: from the {@code finally} of
     * {@link #service} it reached the container, which threw away the answer
     * still in its buffer and sent its own 500.
     */
    private void logRequest(WebRequest request, WebResponse response, int statusCode,
            long startedAt, @Nullable Throwable failure) {
        if (deployment.requestLogger() == null) {
            return;
        }
        try {
            deployment.requestLogger().log(request, new RequestCompletion(response, statusCode,
                    Duration.ofNanos(System.nanoTime() - startedAt), failure, request.thrown()));
        } catch (Throwable e) {
            log("Request logger failed", e);
        }
    }

    // ---- Working out the answer ----

    /**
     * Never throws and never returns null: every path here ends in a response,
     * and every response goes through the response filters on the way out.
     *
     * <p>What it catches is a {@link Throwable}, not only an {@link Exception}.
     * An {@link Error} such as an {@link AssertionError} or a
     * {@link StackOverflowError} is answered as an exception is, with the
     * framework's 500 and the headers every answer carries, and reported to the
     * request logger. Left to the container, it went out as the container's own
     * page, and the logger never heard of the request.
     */
    private Answer dispatch(WebRequest request, String[] segments) {
        HttpServletRequest req = request.raw();
        String method = req.getMethod();
        String path = request.path();
        WebRequest current = request;
        WebResponse response;
        try {
            if (hasEmptyOrDotSegment(req.getRequestURI())) {
                throw new HttpException(HttpStatus.BAD_REQUEST, "Path has an empty or a dot segment");
            }
            WebResponse early = runBefore(deployment.requestFilters(), segments, current);
            if (early != null) {
                return new Answer(current,
                        filterResponse(completeErrorResponse(renderTemplate(early), current), current));
            }
            Router.Match match = routeFor(method, segments);
            if (match != null) {
                current = request.withRoute(match.route(), match.pathParams());
                WebResponse answered = runBefore(deployment.beforeFilters(), segments, current);
                if (answered != null) {
                    response = answered;
                } else {
                    response = required(match.handler().handle(current), "Handler", method, path);
                    response = runAfter(segments, current, response);
                }
            } else if (isReadMethod(method)) {
                WebResponse file = staticFile(path, req);
                if (file != null) {
                    return new Answer(current, filterResponse(file, current));
                }
                response = noRoute(current, method, path, segments);
            } else {
                response = noRoute(current, method, path, segments);
            }
            response = renderTemplate(response);
        } catch (Throwable e) {
            response = handleException(e, current);
        }
        return new Answer(current, filterResponse(completeErrorResponse(response, current), current));
    }

    /**
     * Whether the path as the client sent it has an empty segment inside it, or
     * a {@code .} or {@code ..} segment, literal or percent-encoded. Each
     * container normalises such a path its own way before the servlet sees it:
     * Jetty resolves a literal {@code ..} and, left to its defaults, refuses
     * {@code //} and {@code %2e} with its own 400, Tomcat collapses and
     * resolves all of them, and Undertow hands them on as they came, so
     * {@code /a//b} bound a variable to {@code ""} and {@code /files/../secret}
     * a tail to {@code ../secret}. The raw URI is what every container reports
     * alike, and refusing these paths there makes the answer the app's 400 on
     * each. A trailing slash is an empty last segment, and stays.
     */
    private static boolean hasEmptyOrDotSegment(String requestUri) {
        String path = requestUri;
        int scheme = path.indexOf("://");
        if (!path.startsWith("/") && scheme >= 0) {
            int slash = path.indexOf('/', scheme + 3);
            path = slash < 0 ? "/" : path.substring(slash);
        }
        String[] segments = path.split("/", -1);
        for (int i = 1; i < segments.length; i++) {
            String segment = segments[i];
            int semicolon = segment.indexOf(';');
            if (semicolon >= 0) {
                // A path parameter such as ;jsessionid is not part of the segment.
                segment = segment.substring(0, semicolon);
            }
            segment = segment.replace("%2e", ".").replace("%2E", ".");
            if ((segment.isEmpty() && i < segments.length - 1) || segment.equals(".") || segment.equals("..")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Runs the {@link App#responseFilter} filters over the response that has
     * been worked out, each on what the one before it answered, and renders a
     * template one of them put in.
     *
     * <p>A filter that throws is answered the way a handler that throws is, and
     * that answer skips the filters: running them over the answer to their own
     * failure could fail the same way again.
     */
    private WebResponse filterResponse(WebResponse response, WebRequest request) {
        if (deployment.responseFilters().isEmpty()) {
            return response;
        }
        WebResponse current = response;
        try {
            for (ResponseFilter filter : deployment.responseFilters()) {
                current = required(filter.handle(request, current), "Response filter",
                        request.method(), request.path());
            }
            return renderTemplate(current);
        } catch (Throwable e) {
            // The message of an error answered earlier does not describe this one.
            request.errorMessage(null);
            return completeErrorResponse(handleException(e, request), request);
        }
    }

    /** The first configured root that holds the file answers; null when none does. */
    private @Nullable WebResponse staticFile(String path, HttpServletRequest req) throws IOException {
        for (StaticFiles files : deployment.staticFiles()) {
            WebResponse file = files.resolve(path, req);
            if (file != null) {
                return file;
            }
        }
        return null;
    }

    /** A HEAD with no route of its own is answered by the GET route, minus the body. */
    private Router.@Nullable Match routeFor(String method, String[] segments) {
        Router.Match match = deployment.router().find(method, segments);
        if (match == null && "HEAD".equals(method)) {
            return deployment.router().find("GET", segments);
        }
        return match;
    }

    /**
     * The answer when nothing is registered for this path and method: 404 when
     * the path is unknown, and otherwise an {@code Allow} header with either an
     * OPTIONS answer or a 405 behind it.
     */
    private WebResponse noRoute(WebRequest request, String method, String path,
            String[] segments) {
        Set<String> allowed = allowedMethods(segments);
        if (allowed.isEmpty()) {
            return fail(request, HttpStatus.NOT_FOUND, "Not Found: " + path);
        }
        String allow = String.join(", ", allowed);
        if ("OPTIONS".equals(method)) {
            WebResponse answer =
                    WebResponse.empty().header("Allow", allow).header("Content-Length", "0");
            // A preflight is this same answer, told in the words CORS uses. The
            // methods it may name are the ones the Allow header just worked out.
            return deployment.cors() == null
                    ? answer
                    : deployment.cors().preflight(answer, request, allow, segments);
        }
        return fail(request, HttpStatus.METHOD_NOT_ALLOWED, "Method Not Allowed: " + method + " " + path)
                .header("Allow", allow);
    }

    /**
     * What the path answers to, for the {@code Allow} header of a 405 or an
     * OPTIONS response. HEAD and OPTIONS are in there because this servlet
     * answers them without a route being registered for either.
     */
    private Set<String> allowedMethods(String[] segments) {
        Set<String> registered = deployment.router().allowedMethods(segments);
        if (registered.isEmpty()) {
            return registered;
        }
        Set<String> allowed = new LinkedHashSet<>(registered);
        if (allowed.contains("GET")) {
            allowed.add("HEAD");
        }
        allowed.add("OPTIONS");
        return allowed;
    }

    private boolean isReadMethod(String method) {
        return "GET".equals(method) || "HEAD".equals(method);
    }

    /**
     * Runs the matching before-filters and reports whether one of them answered.
     * A filter that returns a response — a redirect to the login page, a 403 —
     * ends the request there: the route handler must not run after a guard has
     * turned the caller away. To reject with the framework's own body, throw an
     * {@link HttpException}.
     */
    private @Nullable WebResponse runBefore(List<BeforeEntry> filters, String[] segments,
            WebRequest request) throws Exception {
        for (BeforeEntry entry : filters) {
            if (entry.matches(segments)) {
                WebResponse answered = entry.filter().handle(request);
                if (answered != null) {
                    return answered;
                }
            }
        }
        return null;
    }

    /** Lets each matching after-filter return a replacement or the current response. */
    private WebResponse runAfter(String[] segments, WebRequest request, WebResponse response)
            throws Exception {
        WebResponse current = response;
        for (AfterEntry entry : deployment.afterFilters()) {
            if (entry.matches(segments)) {
                current = required(entry.filter().handle(request, current), "After-route filter",
                        request.method(), request.path());
            }
        }
        return current;
    }

    /**
     * Renders a {@link WebResponse.Template} into the text it produces, while the
     * exception handling around the handler still applies. A template that throws
     * therefore reaches {@link App#exception} rather than the container, and a
     * HEAD of a rendered page reports the length the GET would have sent.
     */
    private WebResponse renderTemplate(WebResponse response) {
        if (!(response.body() instanceof WebResponse.Template template)) {
            return response;
        }
        TemplateBuffer out = new TemplateBuffer();
        app.templateRenderer().render(template.name(), template.model(), out);
        return response.body(new WebResponse.Text(out.toString()));
    }

    /**
     * Writes a {@link WebResponse.Json} answer into the thread's kept buffer,
     * as {@link #renderTemplate} renders a page: while exception handling
     * still applies, so a writer that throws reaches {@link App#exception}, and
     * before the headers go out, so the answer carries its length. It runs once
     * every filter has answered, so a body a filter replaced is never written.
     *
     * <p>The answer to a writer's failure skips the response filters, as the
     * answer to a filter's own failure does. Should that answer be JSON whose
     * writer fails as well, a plain 500 goes out.
     */
    private Answer renderJson(Answer answer) {
        if (!(answer.response().body() instanceof WebResponse.Json<?> json)) {
            return answer;
        }
        WebRequest request = answer.request();
        try {
            return new Answer(request, answer.response(), new RenderedJson(json, json.render()));
        } catch (Throwable e) {
            request.errorMessage(null);
            WebResponse failed = completeErrorResponse(handleException(e, request), request);
            if (!(failed.body() instanceof WebResponse.Json<?> again)) {
                return new Answer(request, failed);
            }
            try {
                return new Answer(request, failed, new RenderedJson(again, again.render()));
            } catch (Throwable twice) {
                log("Writing the JSON of an error response failed", twice);
                reportAlso(request, twice);
                return new Answer(request, WebResponse.text("Internal Server Error")
                        .status(HttpStatus.INTERNAL_SERVER_ERROR));
            }
        }
    }

    /**
     * The buffer a template renders into. {@link java.io.StringWriter
     * StringWriter} would do the
     * same job over a {@code StringBuffer}, whose every append is synchronized
     * although the buffer never leaves this method, and whose {@code toString}
     * copies the whole page a second time. A {@link StringBuilder} handed
     * straight to {@code append} avoids both.
     */
    private static final class TemplateBuffer extends Writer {

        private final StringBuilder text = new StringBuilder();

        @Override
        public void write(int c) {
            text.append((char) c);
        }

        @Override
        public void write(char[] buffer, int offset, int length) {
            text.append(buffer, offset, length);
        }

        @Override
        public void write(String string) {
            text.append(string);
        }

        @Override
        public void write(String string, int offset, int length) {
            text.append(string, offset, offset + length);
        }

        @Override
        public Writer append(CharSequence characters) {
            text.append(characters);
            return this;
        }

        @Override
        public Writer append(CharSequence characters, int start, int end) {
            text.append(characters, start, end);
            return this;
        }

        @Override
        public Writer append(char character) {
            text.append(character);
            return this;
        }

        /** Nothing is buffered elsewhere, so there is nothing to push out. */
        @Override
        public void flush() {
        }

        /** Nothing is held open, so a write after this one is still fine. */
        @Override
        public void close() {
        }

        /** The page rendered so far. */
        @Override
        public String toString() {
            return text.toString();
        }
    }

    /**
     * Moves flash left in the session by the request before the redirect into
     * this request.
     *
     * <p>Two requests in one session can be served at once — a form posted in
     * one tab while another is loading, or a browser prefetching a link — and
     * handing the same message to both of them is the one thing flash promises
     * not to do. {@link WebRequest#takeFlash} takes each entry out of the map
     * with its own {@code remove}, which gives it to exactly one request.
     *
     * <p>No lock on the session object is taken here. A container need not
     * answer one HttpSession object per session id, and Undertow answers a new
     * one on every request, so two requests would each hold a monitor of their
     * own and exclude nothing. The write side, {@link WebRequest#flash}, locks
     * by session id for the same reason.
     */
    private void promoteFlash(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return;
        }
        Map<String, String> flash = WebRequest.takeFlash(session);
        if (flash != null) {
            req.setAttribute(WebRequest.FLASH_ATTRIBUTE, flash);
        }
    }

    /**
     * Answers for what a handler, a filter, or a template threw.
     *
     * <p>An {@link HttpException} is a status the handler chose, not a failure:
     * it answers with that status and goes to {@link App#statusPage} for its body, and
     * a handler registered for a broader type never sees it. Any other exception
     * goes to the most specific handler registered for it, or to a 500, and is
     * kept on the request for the request logger to report either way. An
     * exception handler may throw an {@link HttpException} as well, and it answers
     * with that status as one thrown by a handler does.
     */
    private WebResponse handleException(Throwable e, WebRequest request) {
        if (!(e instanceof HttpException)) {
            request.thrown(e);
        }
        // An exception handler is registered for an Exception type, so an Error
        // goes straight to the 500.
        ExceptionHandler<Exception> handler = e instanceof Exception exception
                ? exceptionHandlerFor(exception) : null;
        if (handler != null) {
            try {
                return renderTemplate(required(handler.handle(request, (Exception) e),
                        "Exception handler", request.method(), request.path()));
            } catch (HttpException chosen) {
                return fail(request, chosen.status(), chosen.getMessage());
            } catch (Throwable handlerFailure) {
                return internalError(handlerFailure, request);
            }
        }
        if (e instanceof HttpException httpException) {
            return fail(request, httpException.status(), httpException.getMessage());
        }
        return internalError(e, request);
    }

    /**
     * The handler registered for the most specific type this exception is an
     * instance of, or null when none matches. Registration order plays no part:
     * every type that matches sits on one inheritance chain, so of any two the
     * one assignable to the other is the more specific, and a handler for a
     * subtype is reached whether it was registered before or after its
     * supertype's.
     *
     * <p>An {@link HttpException} is matched only by a handler for
     * {@code HttpException} or a subtype of it. A handler for
     * {@code RuntimeException} or {@code Exception} is there for what went
     * wrong, and a status a handler threw on purpose is not that.
     */
    @SuppressWarnings("unchecked")
    private @Nullable ExceptionHandler<Exception> exceptionHandlerFor(Exception e) {
        Class<?> bestType = null;
        ExceptionHandler<? extends Exception> best = null;
        for (var entry : deployment.exceptionHandlers().entrySet()) {
            Class<?> type = entry.getKey();
            if (e instanceof HttpException && !HttpException.class.isAssignableFrom(type)) {
                continue;
            }
            if (type.isInstance(e) && (bestType == null || bestType.isAssignableFrom(type))) {
                bestType = type;
                best = entry.getValue();
            }
        }
        return (ExceptionHandler<Exception>) best;
    }

    private WebResponse internalError(Throwable e, WebRequest request) {
        log("Error while handling request", e);
        return fail(request, HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error");
    }

    /** Records the body the framework would answer with by default, and the status. */
    private WebResponse fail(WebRequest request, HttpStatus status, @Nullable String message) {
        request.errorMessage(message);
        return WebResponse.empty(status);
    }

    private WebResponse required(@Nullable WebResponse response, String what, String method, String path) {
        if (response == null) {
            throw new NullPointerException(
                    "%s returned no response for %s %s".formatted(what, method, path));
        }
        return response;
    }

    /**
     * Fills in the body of an error response nobody wrote one for, preferring a
     * handler registered through {@link App#statusPage(HttpStatus, Handler)}. Whatever the
     * handler returns keeps the headers already set — the {@code Allow} of a 405,
     * say — and answers with the registered status unless it set one itself.
     *
     * <p>Every status page runs from here, so this is where the request reports
     * the status the page fills, through {@link WebRequest#errorStatus()}, and
     * stops reporting it once the page has answered.
     */
    private WebResponse completeErrorResponse(WebResponse response, WebRequest request) {
        if (response.status().code() < 400 || !(response.body() instanceof WebResponse.Empty)) {
            return response;
        }
        HttpStatus status = response.status();
        Handler handler = deployment.statusPages().get(status);
        if (handler != null) {
            request.errorStatus(status);
            try {
                WebResponse answered = renderTemplate(required(handler.handle(request),
                        "Error handler", request.method(), request.path()));
                return answered.over(response).status(
                        answered.hasStatus() ? answered.status() : status);
            } catch (Throwable e) {
                log("Error handler failed for status " + status, e);
                // Reported as a handler's failure is: a 404 page that throws is a
                // 500, and the logger would otherwise hear of a 500 nothing threw.
                reportAlso(request, e);
                return WebResponse.text("Internal Server Error")
                        .status(HttpStatus.INTERNAL_SERVER_ERROR);
            } finally {
                request.errorStatus(null);
            }
        }
        if (request.errorMessage() != null) {
            return WebResponse.text(request.errorMessage()).over(response).status(status);
        }
        return response;
    }

    /**
     * Keeps a failure met while answering an earlier one for the request
     * logger. An exception the request was already answered for stays first,
     * with this one suppressed under it.
     */
    private static void reportAlso(WebRequest request, Throwable e) {
        Throwable earlier = request.thrown();
        if (earlier == null) {
            request.thrown(e);
        } else if (!earlier.equals(e)) {
            earlier.addSuppressed(e);
        }
    }

    // ---- Putting the answer on the wire ----

    private void write(WebResponse response, HttpServletRequest req, HttpServletResponse res,
            boolean head, @Nullable RenderedJson rendered) throws Exception {
        res.setStatus(response.status().code());
        for (Map.Entry<String, String> header : response.headers().entrySet()) {
            if ("Content-Type".equalsIgnoreCase(header.getKey())) {
                res.setContentType(header.getValue());
            } else {
                res.setHeader(header.getKey(), header.getValue());
            }
        }
        for (Cookie cookie : response.cookiesToSend()) {
            res.addCookie(cookie);
        }

        switch (response.body()) {
            case WebResponse.Empty ignored -> {
                // The status and the headers are the whole answer.
            }
            case WebResponse.Text text ->
                    writeBytes(text.content().getBytes(StandardCharsets.UTF_8), res, head);
            case WebResponse.Bytes bytes -> writeBytes(bytes.data(), res, head);
            case WebResponse.Json<?> json -> {
                JsonOutput document = rendered == null ? null : rendered.of(response);
                if (document == null) {
                    writeBytes(json.toBytes(), res, head);
                } else {
                    writeJson(document, res, head);
                }
            }
            case WebResponse.Streamed stream -> writeStream(stream.writer(), res, head);
            case WebResponse.Sse sse -> writeSse(sse.writer(), res, head);
            case WebResponse.Raw raw -> writeRaw(raw.writer(), req, res, head);
            case WebResponse.Template ignored -> throw new IllegalStateException(
                    "A template should have been rendered before the response was written");
        }
    }

    /**
     * A body already in memory: its length is known before a byte of it is
     * written, so the answer carries a {@code Content-Length} rather than
     * being chunked once it outgrows the container's buffer, and a HEAD knows
     * the length without producing the body.
     */
    private void writeBytes(byte[] data, HttpServletResponse res, boolean head) throws IOException {
        setLengthIfUnset(res, data.length);
        if (head) {
            return;
        }
        res.getOutputStream().write(data);
    }

    /**
     * A JSON document in the thread's kept buffer: the same answer as
     * {@link #writeBytes}, sent from the buffer itself rather than from a copy
     * of it. {@link #service} releases the buffer, on a HEAD too.
     */
    private void writeJson(JsonOutput document, HttpServletResponse res, boolean head) throws IOException {
        setLengthIfUnset(res, document.length());
        if (head) {
            return;
        }
        document.writeTo(res.getOutputStream());
    }

    /**
     * A body produced as it goes. A HEAD runs the writer only to learn how long
     * the body would have been, and throws the bytes away; when the answer
     * already says how long it is — {@link WebResponse#file(java.nio.file.Path)} and
     * {@link StaticFiles} both take the length off the file itself — there is
     * nothing to learn, and the file is never read. What the writer would have
     * released is released by whoever opened it, which for a static file is
     * {@code StaticFiles} itself.
     */
    private void writeStream(StreamWriter writer, HttpServletResponse res, boolean head)
            throws Exception {
        if (head) {
            if (res.getHeader("Content-Length") != null) {
                return;
            }
            if (Gzip.UNKNOWN_LENGTH.equals(writer)) {
                // Committed with no length, so the container cannot fill in a 0.
                res.flushBuffer();
                return;
            }
            CountingStream counted = new CountingStream();
            writer.write(counted);
            setLengthIfUnset(res, counted.written);
            return;
        }
        writer.write(res.getOutputStream());
    }

    /**
     * An SSE stream, which occupies this thread until it ends. A HEAD answers
     * with the headers and never runs the writer: a stream whose body is thrown
     * away would never end.
     */
    private void writeSse(SseWriter writer, HttpServletResponse res, boolean head)
            throws Exception {
        if (head) {
            res.flushBuffer();
            return;
        }
        SseStream stream = new SseStream(res);
        app.openStreams.add(stream);
        try {
            res.flushBuffer(); // commit the headers, so the client opens before the first event
            writer.write(stream);
        } catch (SseStream.Closed e) {
            // The client left, or the server is stopping. Both end the request normally.
        } finally {
            app.openStreams.remove(stream);
            stream.close();
        }
    }

    /** The escape hatch. A HEAD counts what it wrote and throws the bytes away. */
    private void writeRaw(ServletWriter writer, HttpServletRequest req, HttpServletResponse res,
            boolean head) throws Exception {
        if (!head) {
            writer.write(req, res);
            return;
        }
        HeadResponse counted = new HeadResponse(res);
        writer.write(req, counted);
        counted.finish();
    }

    private void setLengthIfUnset(HttpServletResponse res, long length) {
        if (length > 0 && !res.isCommitted() && res.getHeader("Content-Length") == null) {
            res.setContentLengthLong(length);
        }
    }

    /**
     * A body that failed halfway. When nothing has been sent yet, the answer
     * becomes a 500. When the status and the headers are already on the wire,
     * the failure is rethrown into the container, which aborts the transfer
     * rather than ending it: the client sees a connection cut short, or a body
     * shorter than its {@code Content-Length}, instead of a truncated download
     * that looks complete. The failure is logged here either way, since how
     * loudly a container reports what it was handed differs from one to the next.
     */
    private void writeFailed(Throwable e, HttpServletRequest req, HttpServletResponse res,
            WebRequest request, String[] segments, boolean head)
            throws IOException, ServletException {
        log("Failed while writing the response", e);
        if (res.isCommitted()) {
            if (e instanceof IOException io) {
                throw io;
            }
            if (e instanceof RuntimeException unchecked) {
                throw unchecked;
            }
            if (e instanceof Error error) {
                throw error;
            }
            throw new ServletException("Failed while writing the response", e);
        }
        res.reset();
        // The reset took the CORS and security headers with it, so the 500 is
        // decorated as any other answer is: without them a browser reports a
        // CORS failure in place of the 500. Should that fail as well, the 500
        // goes out bare.
        try {
            write(decorate(WebResponse.text("Internal Server Error").status(HttpStatus.INTERNAL_SERVER_ERROR),
                    request, segments, null), req, res, head, null);
        } catch (Throwable again) {
            e.addSuppressed(again);
            res.reset();
            res.setStatus(500);
            res.setContentType("text/plain; charset=UTF-8");
            res.getWriter().write("Internal Server Error");
        }
    }

    /**
     * A HEAD answered by a {@link WebResponse.Raw} handler: every header it sets
     * goes through, the body goes nowhere. The bytes are counted, so a handler
     * that did not set {@code Content-Length} itself still reports the length the
     * GET would have sent.
     */
    private static final class HeadResponse extends HttpServletResponseWrapper {

        private final CountingStream body = new CountingStream();
        private @Nullable PrintWriter writer;

        HeadResponse(HttpServletResponse res) {
            super(res);
        }

        @Override
        public ServletOutputStream getOutputStream() {
            return new ServletStream(body);
        }

        @Override
        public PrintWriter getWriter() {
            if (writer == null) {
                writer = new PrintWriter(new OutputStreamWriter(body, charset()));
            }
            return writer;
        }

        private Charset charset() {
            String encoding = getCharacterEncoding();
            return encoding == null ? StandardCharsets.UTF_8 : Charset.forName(encoding);
        }

        void finish() {
            if (writer != null) {
                writer.flush();
            }
            if (body.written > 0 && !isCommitted() && getHeader("Content-Length") == null) {
                setContentLengthLong(body.written);
            }
        }
    }

    /** Counts what a HEAD would have sent, and throws it away. */
    private static final class CountingStream extends OutputStream {

        private long written;

        @Override
        public void write(int b) {
            written++;
        }

        @Override
        public void write(byte[] b, int off, int len) {
            written += len;
        }
    }

    /** The same counting, in the shape the servlet API asks for. */
    private static final class ServletStream extends ServletOutputStream {

        private final CountingStream counted;

        ServletStream(CountingStream counted) {
            this.counted = counted;
        }

        @Override
        public void write(int b) {
            counted.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) {
            counted.write(b, off, len);
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setWriteListener(WriteListener listener) {
            throw new UnsupportedOperationException("HEAD responses are not written asynchronously");
        }
    }
}
