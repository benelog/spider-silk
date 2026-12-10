# Setup: dependencies, modules, build integration

Spider Silk requires Java 25 or later.
Releases are published to Maven Central, so neither Gradle nor Maven needs a repository beyond the default or any credentials.
The snippets below write `1.1.0`, the release this skill was written against.
SKILL.md has the rule for checking it before it reaches a build file.
The group id, the package root, and the `Automatic-Module-Name` are all `net.benelog.spidersilk`.
The JSON library core is built on, `silk-json`, and its processor are the exception: they are `net.benelog.silkjson`, since the library is usable on its own.

## Gradle

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation 'net.benelog.spidersilk:spider-silk-core:1.1.0'
    runtimeOnly 'ch.qos.logback:logback-classic:1.6.5'
    testImplementation 'net.benelog.spidersilk:spider-silk-test:1.1.0'
}
```

## Maven

```xml
<dependencies>
  <dependency>
    <groupId>net.benelog.spidersilk</groupId>
    <artifactId>spider-silk-core</artifactId>
    <version>1.1.0</version>
  </dependency>
  <dependency>
    <groupId>ch.qos.logback</groupId>
    <artifactId>logback-classic</artifactId>
    <version>1.6.5</version>
    <scope>runtime</scope>
  </dependency>
  <dependency>
    <groupId>net.benelog.spidersilk</groupId>
    <artifactId>spider-silk-test</artifactId>
    <version>1.1.0</version>
    <scope>test</scope>
  </dependency>
</dependencies>
```

`logback-classic` is the logging backend in both builds: Jetty logs through slf4j, which discards every line without one, the exception behind a 500 included.
Without a `logback.xml` Logback prints at DEBUG; web-api.md (Logging) has the file that keeps the console to INFO.

## Modules

Four groups. Only core is required; add anything else only when the application asks for it.

### Core

| Artifact | What it adds | Note |
|---|---|---|
| `spider-silk-core` | The framework: routing, request/response, JSON, jte templates, static files, SSE, embedded Jetty | The only required module; brings `silk-json` (`net.benelog.silkjson`), whose types the JSON API is |
| `spider-silk-test` | `WebTest` harness and `TestRequest` | Test scope only |

### Extensions (optional)

Add one only when the user wants what it names instead of, or beside, the core default. Do not add one pre-emptively.

| Artifact | Use it when | Note |
|---|---|---|
| **Servers** (default: Jetty) | | |
| `spider-silk-tomcat` | `TomcatServer`: the app should run on embedded Tomcat | May `exclude group: 'org.eclipse.jetty.ee10'` |
| `spider-silk-undertow` | `UndertowServer`: the app should run on embedded Undertow | Same optional Jetty exclusion |
| **Templates** (default: jte) | | |
| `spider-silk-freemarker` | `FreeMarkerTemplates`: templates are FreeMarker | May `exclude group: 'gg.jte'` |
| `spider-silk-handlebars` | `HandlebarsTemplates`: templates are Handlebars | Same optional jte exclusion |
| `spider-silk-thymeleaf` | `ThymeleafTemplates`: templates are Thymeleaf | Same optional jte exclusion |
| **Features** | | |
| `spider-silk-jetty-websocket` | `WebSockets`: WebSocket endpoints beside the routes | Jetty-only by design |
| `spider-silk-jackson` | `JacksonCodecs`: Jackson 3 behind `JsonWriter`/`JsonReader`, the `ObjectMapper` handed to its constructor once | Brings `jackson-databind` 3.x; bound types need native-image reflection entries |
| `silk-json-jsonp` (group `net.benelog.silkjson`) | `SilkJsonProvider`: Jakarta JSON Processing (JSON-P) 2.1 on silk-json, and `JsonpCodecs` for the JSON-P tree behind `JsonWriter`/`JsonReader` | Passes the JSON-P TCK; no reflection; does not depend on core |
| `silk-json-jsonb` (group `net.benelog.silkjson`) | `SilkJsonb`: a `Jsonb` over codecs the application names, and `JsonbCodecs` for `@JsonbTypeSerializer`/`Deserializer` on a generated codec | Not a JSON-B implementation: no `JsonbBuilder`, no TCK; no reflection; does not depend on core |
| `spider-silk-openapi` | `OpenApi.document(...)`: an OpenAPI 3.1 document from `app.routes()` | Depends on core only |
| `spider-silk-opentelemetry-agent` | Spans of the OpenTelemetry Java agent named after the matched route (`GET /decks/{deckId}`, not `GET /*`) | Not a dependency: the jar goes to `-Dotel.javaagent.extensions`, with no code in the app |
| `silk-json-processor` (group `net.benelog.silkjson`) | Generated JSON codecs for types annotated `@JsonBound` (see content.md) | `annotationProcessor` scope, plus `compileOnly 'jakarta.json.bind:jakarta.json.bind-api:3.0.4'` for the annotations; `spiderSilk { json() }` adds both; nothing at run time |

The exclusions are optional; they only keep an unused server or engine off the classpath.

### Build (optional)

Packaging conventions (precompiled jte, a Jib image, a native build), one per build tool: the [Gradle plugin](#the-gradle-plugin-packaging-conventions) `net.benelog.spidersilk` and the [Maven parent](#the-maven-parent-same-conventions-by-inheritance) `spider-silk-maven-parent`, both below.

### Example

`example-flashcard` in the repository is a full app on core, spring-jdbc, and H2. It is not published.
Each module's classes live in a subpackage of the core root: `net.benelog.spidersilk.tomcat`, `net.benelog.spidersilk.undertow`, `net.benelog.spidersilk.freemarker`, `net.benelog.spidersilk.jetty.websocket`, `net.benelog.spidersilk.openapi`.

## The Gradle plugin (packaging conventions)

The `net.benelog.spidersilk` plugin carries the packaging block an application would otherwise restate: it applies `application`, Jib, and the GraalVM native plugin, with Jib on `eclipse-temurin:25-jre` exposing port 8080 and the native binary built `--static-nolibc`.

```groovy
plugins {
    id 'net.benelog.spidersilk' version '1.1.0'
}

spiderSilk {
    jte() // precompiled templates; leave out for FreeMarker, Handlebars, or Thymeleaf
    json() // generated JSON codecs for @JsonBound types; leave out when every mapping is hand-written
}

application {
    mainClass = 'com.example.Main'
}

jib {
    to { image = 'ghcr.io/example/my-app' }
}
```

The plugin is published to Maven Central, not the Gradle Plugin Portal, so `settings.gradle` adds Central to the plugin repositories:

```groovy
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}
```

`spiderSilk { jte() }` sets up jte precompilation (templates under `src/main/resources/jte` become classes at build time) plus jte's native-image resources extension.
`spiderSilk { json() }` puts `silk-json-processor` on the `annotationProcessor` path and `jakarta.json.bind-api` on the compile classpath; the Maven parent puts the processor on every child's compiler path, and a child adds the API itself with `<scope>provided</scope>`.
`-Pnative` re-aims the Jib tasks at the GraalVM binary on a `distroless/base` image, tagged `:native`.

## The Maven parent (same conventions by inheritance)

```xml
<parent>
  <groupId>net.benelog.spidersilk</groupId>
  <artifactId>spider-silk-maven-parent</artifactId>
  <version>1.1.0</version>
</parent>
```

The parent resolves from Maven Central like the jars, so it needs no repository declaration.
Everything sits in the parent's `pluginManagement` and is inert until the child declares the plugin: declaring `jib-maven-plugin`, `jte-maven-plugin`, or `native-maven-plugin` is the opt-in.
The main class is declared once, in the `maven-jar-plugin` manifest; Jib and the native plugin read it from there.
`mvn -Pnative package jib:buildTar` ships the GraalVM binary instead of the jar.
