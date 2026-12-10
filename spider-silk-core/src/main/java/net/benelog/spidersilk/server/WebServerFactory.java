package net.benelog.spidersilk.server;

import net.benelog.spidersilk.App;

/**
 * Creates the server that {@link App#start(int)} runs.
 * The default is {@code JettyServer::new}.
 *
 * <p>Each bundled server takes the app and the port in its constructor, so a
 * constructor reference is a whole factory, and a factory that tunes the server
 * cannot leave the port out:
 *
 * <pre>{@code
 * app.server(TomcatServer::new).start(8080);
 *
 * app.server((a, port) -> new JettyServer(a, port)
 *                 .customizeServer(server -> server.setStopTimeout(5_000)))
 *    .start(8080);
 * }</pre>
 */
@FunctionalInterface
public interface WebServerFactory {

    /**
     * Creates the server, configured but not yet started.
     *
     * @param app  the application to serve
     * @param port the port passed to {@link App#start(int)}
     * @return the server {@link App#start(int)} will start
     */
    WebServer create(App app, int port);
}
