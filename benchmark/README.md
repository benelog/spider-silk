# Benchmark

This directory measures Spider Silk against Spring Boot on the same machine, with the same JVM and the same load.
The manual's [Performance Benchmark](../manual/modules/ROOT/pages/benchmark.adoc) appendix reports a run of it and explains the method.

## What is here

- `spider-silk-app/`: the Spider Silk application, on Jetty or Tomcat, rendering with jte or Thymeleaf, with its JSON through the codecs generated from its records.
- `spring-boot-app/`: the Spring Boot application, with Spring Web MVC, Jackson, and Thymeleaf on Spring Boot's defaults.
- `json-bench/`: a JMH microbenchmark of the JSON serializer and parser alone, on the documents the HTTP cases send and on a document of decimals, against Jackson and fastjson2, and of `silk-json-jsonp` against Parsson.
- `items.json`: the 100 records the `json-list` case answers with, which the `json-post` case sends as a body through `post-items.lua`.
- `run.sh`: runs the whole benchmark through the scripts below, starts a fresh process per case, warms it up, measures it with [wrk](https://github.com/wg/wrk), and writes `results/<timestamp>/`.
- `native-build.sh`: builds both applications as GraalVM native images from a clean project and times each build.
- `pgo-profile.sh`: runs an application's instrumented native image under load and keeps the profile that its optimized image is built from.
- `startup.sh`: times each target's startup on an idle machine.
- `targets.sh`: the targets and cases the scripts share.
- `summarize.sh`: reduces a result directory to medians.
- `environment.sh`: prints the machine, the OS, the JVM, and wrk, into each result directory.

This is a Gradle build of its own, so `./gradlew build` at the root does not download Spring Boot.
It includes the root build, so the Spider Silk side runs the modules of this working tree rather than a published release.

## Running it

It needs Linux (`taskset` and `/proc`), Java 25 or later, curl, and wrk.
The native images also need a GraalVM JDK named by `GRAALVM_HOME`; without it, `run.sh` measures the JVM cases only.
An Oracle GraalVM JDK named by `ORACLE_GRAALVM_HOME` adds two more native targets for each application: one built with Oracle GraalVM's defaults (`-native-oracle`), and one built with profile-guided optimization (`-native-pgo`).

```bash
sudo apt install wrk # or: brew install wrk
sdk install java 25.2.4-graalce # for the native images
sdk install java 25.4.4+1-graal # for the Oracle GraalVM and PGO images
GRAALVM_HOME=~/.sdkman/candidates/java/25.2.4-graalce ORACLE_GRAALVM_HOME=~/.sdkman/candidates/java/25.4.4+1-graal benchmark/run.sh
```

Profile-guided optimization takes three steps for each application, all in `native-build.sh`.
It builds an image with `--pgo-instrument` once, and `pgo-profile.sh` runs it under the load of every case the application serves, `PROFILE_DURATION` (10 seconds) each.
The instrumented image writes what it counted to a `.iprof` file when it stops, one for each command line, so Spider Silk gets one for jte and one for Thymeleaf.
Each build round then builds the optimized image with `--pgo` on those files.

The default run takes about 80 minutes: three native builds of each application, ten timed starts of each target, then 23 cases in three rounds, each with a fresh process, 20 seconds of warm-up, and 30 seconds of measurement.
With `ORACLE_GRAALVM_HOME` it takes about three hours: an instrumented build and a profiling run of each application, nine native builds of each, ten timed starts of each of nine targets, and 45 cases in three rounds.
The server runs on CPUs 0-3 and wrk on CPUs 4-7, so a machine with fewer than eight CPUs needs `SERVER_CPUS` and `CLIENT_CPUS` set.
Every setting is an environment variable, listed at the top of `run.sh`:

```bash
ROUNDS=1 BUILD_ROUNDS=1 STARTS=3 WARMUP=5s DURATION=10s benchmark/run.sh # a quick look
ONLY='json' benchmark/run.sh # the JSON cases only
SERVER_CPUS=0-1 CLIENT_CPUS=2-3 THREADS=2 benchmark/run.sh # a four-CPU machine
```

Close other heavy programs first: the numbers are only comparable within one run on a quiet machine.

## The JSON microbenchmark

`json-bench` measures the serializer and the parser with no HTTP around them: the tree, a hand-written writer, the generated codec, Jackson, and fastjson2, each writing or reading the same 100 records and the same 27-byte object.
The `Places` cases write and read 100 places with a latitude, a longitude, and a rating each, which measures the numbers with a fraction that the records have none of.
The `PlainList` and `KoreanList` cases write the same records through the generated codec and fastjson2, once with nothing to escape and once with Korean strings, which tells apart the paths a string can take.
The `KoreanList`, `ReversedList`, and `LongStringList` cases read the same records in Korean, with their keys in reverse order, and with a description of 200 characters, and `writeLongStringList` writes the last of them.
`writeLongKoreanList` writes the records with a description of 200 Korean characters.
The `PythonList` and `PrettyList` cases read the same records spaced out, with the separators of Python's `json.dumps` and indented by two spaces, `BigIdList` reads them with ids of 13 and 18 digits, and `ShortStringList` with strings of no character or one.
The `Orders` cases write and read 100 orders whose status is an enum.
`writeList_stream` writes the records into the thread's buffer and sends them to a stream with no copy, as a JSON response body is sent, beside fastjson2's `JSON.writeTo`.
`readList_jacksonCodecs` reads the records through `spider-silk-jackson`, the whole list handed to Jackson at once, and its distance from `readList_jackson` is what the adapter adds.
`readList_jacksonNested` reads them with a Jackson reader for one record nested in silk-json's `JsonReader.list`, the path a Jackson reader takes inside another reader.
The `fastjson2Reflect` cases run fastjson2 with `-Dfastjson2.creator=reflect`, the mode it takes in a native image, where it builds no classes at run time.
The documents those reads take are made in a `@State` that only they use, since a document set up for every case would train the JIT compiler on strings that the other cases never see.

```bash
../gradlew -p json-bench installDist
taskset -c 0-3 json-bench/build/install/json-bench/bin/json-bench JsonBench -jvmArgs "-Xms1g -Xmx1g" -prof gc
```

Each case runs in two forks of five warm-up and five measured iterations of a second, pinned to the server CPUs, and `-prof gc` reports the bytes allocated per operation beside the time.
`JsonBench` names the appendix's cases, which leaves out the JSON-P comparison below.

### Jakarta JSON Processing

`JsonpBench` measures `silk-json-jsonp` against Parsson, the reference implementation of Jakarta JSON Processing, on the same 100 records and 100 places.
Each provider is made with its constructor, and reads the records and the places as a tree, walks the records as parser events, writes the tree, generates the records with a `JsonGenerator`, and builds their tree with the builders.
The `codecs` cases read and write the same tree through `JsonpCodecs`, the way a Spider Silk handler takes and answers with one.
Its setup checks that both providers read the documents as equal trees and write the same text.

The `sized` cases tell the two ways `silk-json-jsonp` reads a document apart: whole, by one `JsonInput`, and streamed, a value at a time.
They read the same records in documents of 10, 1,000, 9,000, and 100,000 records, 1 KB, 108 KB, 997 KB, and 11 MB, as events and as a tree, each way and through Parsson.
A document's size picks the way by default, whole up to 1 MiB and streamed past it, so the `_whole` and `_streamed` cases fork with `-Dnet.benelog.silkjson.jsonp.streamAbove` set to put every document on one way.
Their setup checks that the fork reads the way the case is named for, and that it reads the events and the tree Parsson reads.

```bash
taskset -c 0-3 json-bench/build/install/json-bench/bin/json-bench JsonpBench -jvmArgs "-Xms1g -Xmx1g" -prof gc
```

### In a native image

JMH forks a JVM for each case, so it cannot run in a GraalVM native image.
`NativeBench` runs twelve of the cases, six operations each through the generated codec and through fastjson2, with no JMH around them: a warm-up of three seconds and ten measured rounds of one second each, reporting the median round.
`native-bench.sh` builds it as a native image, with the reachability metadata fastjson2 needs recorded first by the tracing agent on a quick JVM run:

```bash
GRAALVM_HOME=~/.sdkman/candidates/java/25.2.4-graalce json-bench/native-bench.sh
taskset -c 0-3 json-bench/build/native-bench
taskset -c 0-3 java -Xms1g -Xmx1g -cp "json-bench/build/install/json-bench/lib/*" benchmark.json.NativeBench # the same cases on the JVM
```
