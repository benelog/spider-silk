package net.benelog.spidersilk;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import gg.jte.CodeResolver;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.TemplateNotFoundException;
import gg.jte.output.WriterOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import gg.jte.resolve.ResourceCodeResolver;

/**
 * jte (https://jte.gg) integration.
 * With ContentType.Html, ${} output is HTML-escaped automatically.
 *
 * <p>This is what an {@link App} renders with unless {@link App#templates} says
 * otherwise, reading {@code classpath:/jte} — so a plain {@code new App()}
 * already renders {@code WebResponse.template("deck")} from
 * {@code classpath:/jte/deck.jte}.
 *
 * <p>jte's other two modes each have a factory that names where templates come
 * from, so an application picks one without importing a jte type:
 *
 * <pre>{@code
 * app.templates(dev
 *         ? JteTemplates.directory(Path.of("src/main/resources/jte")) // recompiled on change
 *         : JteTemplates.precompiled()); // the classes the build generated
 * }</pre>
 */
public final class JteTemplates implements TemplateRenderer {

    /** The classpath root an {@link App} reads templates from by default. */
    public static final String DEFAULT_ROOT = "jte";

    /** The extension appended to a template name by default. */
    public static final String DEFAULT_SUFFIX = ".jte";

    private final TemplateEngine engine;
    private final boolean precompiled;
    private String suffix = DEFAULT_SUFFIX;

    /** Looks up templates under the given classpath root, e.g. "jte". */
    public JteTemplates(String classpathRoot) {
        this(new ResourceCodeResolver(classpathRoot));
    }

    /**
     * Compiles the templates the resolver finds into a temporary directory of
     * this instance's own, deleted when the JVM exits.
     */
    public JteTemplates(CodeResolver codeResolver) {
        this(compiling(codeResolver), false);
    }

    /** For an engine the application built itself, such as one with jte settings of its own. */
    public JteTemplates(TemplateEngine engine) {
        this(engine, false);
    }

    private JteTemplates(TemplateEngine engine, boolean precompiled) {
        this.engine = engine;
        this.precompiled = precompiled;
    }

    /**
     * Templates read from a directory on disk, the development mode: before
     * each render jte checks the template file and everything it includes, and
     * recompiles what changed, so an edit shows on the next request.
     *
     * <pre>{@code
     * app.templates(JteTemplates.directory(Path.of("src/main/resources/jte")));
     * }</pre>
     *
     * <p>A relative root resolves against the working directory. The root is
     * read at render time, not here: a template that is not there fails the
     * render with a {@link TemplateNotFoundException} naming the
     * absolute path jte tried. Rendering compiles, so this mode needs a JDK and
     * does not run in a native image.
     *
     * @param root the directory holding the {@code .jte} files, as the build's
     *     {@code sourceDirectory} names it
     */
    public static JteTemplates directory(Path root) {
        return new JteTemplates(new DirectoryCodeResolver(Objects.requireNonNull(root, "root")));
    }

    /**
     * The template classes the build generated, the production mode: no
     * compiler at runtime, no JDK on the machine, and the only mode a native
     * image has.
     *
     * <pre>{@code
     * app.templates(JteTemplates.precompiled());
     * }</pre>
     *
     * <p>The classes are the ones jte's {@code generate()} writes into the
     * package {@code gg.jte.generated.precompiled}, its default, which is what
     * {@code spiderSilk { jte() }} in the Gradle plugin and the jte Maven plugin
     * under {@code spider-silk-maven-parent} set up. They are loaded through
     * the thread context class loader at the time of this call. A build that
     * generates into another package hands {@link #JteTemplates(TemplateEngine)}
     * an engine from {@code TemplateEngine.createPrecompiled} instead.
     *
     * <p>Nothing is loaded until a template renders. A template with no
     * generated class, because the build does not precompile or because the
     * name is wrong, fails that render with a
     * {@link TemplateNotFoundException} that names the class it looked
     * for and the build step that writes it.
     */
    public static JteTemplates precompiled() {
        return new JteTemplates(TemplateEngine.createPrecompiled(ContentType.Html), true);
    }

    private static TemplateEngine compiling(CodeResolver codeResolver) {
        try {
            return TemplateEngine.create(codeResolver, ClassDirectories.create(), ContentType.Html);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the jte compilation directory", e);
        }
    }

    /**
     * The extension appended to the name a template body carries, so a handler
     * writes the name and nothing else:
     *
     * <pre>{@code
     * app.templates(new JteTemplates("jte").suffix(".html"));
     *
     * WebResponse.template("deck"); // renders classpath:/jte/deck.html
     * }</pre>
     *
     * <p>The default is {@code ".jte"}. It is appended, never checked for: a
     * name that already ends in the suffix would be looked up twice over.
     */
    public JteTemplates suffix(String suffix) {
        this.suffix = Objects.requireNonNull(suffix, "suffix");
        return this;
    }

    @Override
    public void render(String template, Model model, Writer out) {
        String name = template + suffix;
        try {
            engine.render(name, model.asMap(), new WriterOutput(out));
        } catch (TemplateNotFoundException e) {
            if (precompiled && e.getCause() instanceof ClassNotFoundException missing) {
                throw new TemplateNotFoundException(name + " has no precompiled class " + missing.getMessage() + "."
                        + " JteTemplates.precompiled() renders the classes jte's generate() writes at build time,"
                        + " which spiderSilk { jte() } in Gradle, or the jte-maven-plugin under"
                        + " spider-silk-maven-parent, sets up for src/main/resources/jte."
                        + " Check that the build runs that step and that the template name is spelled right.",
                        e);
            }
            throw e;
        }
    }

    /**
     * The directories jte compiles templates into, deleted by one shutdown hook
     * for the whole JVM.
     *
     * <p>Each instance keeps a directory of its own: two renderers over two
     * roots can hold templates of one name, whose classes would overwrite each
     * other in a shared one. The directory cannot go any earlier than the JVM,
     * because the engine loads classes from it for as long as it renders, and
     * nothing tells a renderer that its last render is over. Left alone, every
     * run left a {@code jte-classes*} directory behind in the temp directory.
     */
    private static final class ClassDirectories {

        private static final Set<Path> CREATED = ConcurrentHashMap.newKeySet();

        static {
            Runtime.getRuntime().addShutdownHook(new Thread(ClassDirectories::deleteAll, "jte-classes-cleanup"));
        }

        private ClassDirectories() {
        }

        static Path create() throws IOException {
            Path directory = Files.createTempDirectory("jte-classes");
            CREATED.add(directory);
            return directory;
        }

        private static void deleteAll() {
            for (Path directory : CREATED) {
                try (Stream<Path> tree = Files.walk(directory)) {
                    tree.sorted(Comparator.reverseOrder()).forEach(ClassDirectories::deleteQuietly);
                } catch (IOException | UncheckedIOException e) {
                    // Best effort at exit: what cannot be walked stays, as all of it used to.
                }
            }
        }

        private static void deleteQuietly(Path path) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException e) {
                // Best effort at exit: a file that cannot be deleted stays, and so does its directory.
            }
        }
    }
}
