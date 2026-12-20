# Spider Silk

## Design Principles

- **spider-silk-core covers the web tier only.**
  Routing, parameter extraction, JSON bodies, and templates are the extent of core's territory.
  Transaction/DB helpers (`Transactions` and the like) belong in example-flashcard (`flashcard.service`), not in core.
  Do not add data-layer dependencies such as spring-jdbc to core's build.gradle.
  (When adding a new feature to core, if it falls outside the web tier — persistence, transactions, scheduling, and so on — propose the example module or a separate module instead.)
- **A module names what it is tied to.**
  `spider-silk-tomcat` and `spider-silk-undertow` are `WebServer` implementations for those servers; they depend on core, never the other way round.
  Core's default stays Jetty, and anything server-specific belongs in the matching module rather than behind a flag in core.
  Each server module carries its own copy of the acceptance tests, deliberately: they assert what core promises against that container.
- **silk-json is a JSON library of its own, and core is built on it.**
  The engine (`JsonOutput`, `JsonInput`, `JsonKey`), the tree, the writers and readers, and `@JsonBound` live in `silk-json`, in `net.benelog.silkjson` under the group `net.benelog.silkjson`, tied to nothing, so an application that is not a Spider Silk one can take it alone.
  It needs nothing but the JDK at run time, and it never depends on core: what is the web's, such as `JsonSink` and `bodyJson`, stays in core.
  It lives in this repository until its API settles.
- **Test-only code lives in spider-silk-test.**
  The `WebTest` harness is its own module, so core's jar carries no test code.
  Core's tests depend on it (`testImplementation project(':spider-silk-test')`); it does not move into core.
- **No reflection.**
  There is no annotation scanning, no proxies, and no automatic binding in core or in silk-json.
  Do not make changes that break this principle.
- **`silk-json-processor` runs inside javac and ships nothing to the runtime.**
  It generates a `JsonCodec` for each `@JsonBound` type from the type's declaration and the `jakarta.json.bind` annotations, read by qualified name so the processor depends on neither silk-json nor the API.
  Generated code calls constructors and accessors only: no registry, no `ServiceLoader`, and nothing looked up by name at run time.
- **`silk-json-jsonb` is the part of JSON-B that needs no reflection, and no more.**
  `SilkJsonb` takes its codecs from the application by name, and `JsonbBuilder` never finds it.
  What JSON-B defines through reflection, such as binding a type with no `@JsonBound`, stays out rather than behind an opt-in.
- There is no DI container: `FlashcardContext` assembles the object graph by calling constructors directly.

## Code Style

- **A trailing `//` comment sits one space after the code, with one space after the `//`.**
  Comments on neighbouring lines are not aligned into a column: `app.gzip(); // the defaults`, never `app.gzip();      // the defaults`.
  Text inside a comment is not padded to line up with the line above either (`// GET /api/decks`, not `// GET  /api/decks`).
  A comment too long for one line goes on its own line above the code, not on an indented continuation line under the trailing one.
  The rule covers the code blocks in `manual/`, `manual-ko/`, `README.adoc`, and `skills/` as well as the source.

## Documentation

- **Markdown is one sentence per line.**
  Do not wrap prose to a column width: a line ends where a sentence ends, however long it runs.
  A diff then shows the sentence that changed instead of every line a rewrap touched.
  Headings, tables, and code blocks are unaffected.
  The same rule applies to the AsciiDoc pages under `manual/` and to `README.adoc`.
- **The manual lives in `manual/`, as an Antora component.**
  Pages are AsciiDoc under `manual/modules/ROOT/pages/`, one chapter per file, listed in `manual/modules/ROOT/nav.adoc`.
  A new chapter is a new page plus a `nav.adoc` entry, nested under one of the existing groups (`**`, not `*`); only Introduction and Installation sit at the top level.
  `README.adoc` stays a Quick Start: why Spider Silk, installation, hello world, the agent-skill install, and links into the site.
  Everything past the Quick Start belongs in the manual, not the README.
- **The Korean manual lives in `manual-ko/`, the Antora component `ko`, and mirrors `manual/` page for page.**
  The English page is the source: a change to a page under `manual/` is a change to the same page under `manual-ko/` in the same commit, sentence for sentence, and a new chapter is added to both `nav.adoc` files.
  The Korean prose is 해라체 평서문 in the register of a technical reference manual, one sentence per line, with code blocks, xref targets, anchors, and image paths kept identical to the English page; only the alt text and the link text are translated.
  `manual-ko/antora.yml` repeats what `manual/antora.yml` says apart from the name, the title, and `page-lang`, and `verifyManualAttributes` fails the build when the two drift.
- **The site lists versions: `main` is the unreleased manual, and every `docs/x.y.z` branch is a released one.**
  `antora-playbook.yml` builds the worktree as `main (unreleased)` beside every `docs/*` branch, and the latest release answers at the site root with no version in its URL.
  `scripts/docs-branch.sh x.y.z` cuts the branch from the tag at release time (RELEASING.md has the step); a fix to a released manual is a commit on its branch.
  The language switch, the `hreflang` links, and the locale redirect are `supplemental-ui/`, laid over the default UI bundle, and the diagrams are copied into `manual-ko/` by `npm run diagrams`.
- `notes/positioning.md` and `notes/decisions.md` stay Markdown; they are background, not the manual.
- **A design decision is a file of its own under `notes/decisions/`, named by its number** (`079-java-release.md`, `010a-…`).
  `notes/decisions.md` keeps the index, which links every file, and the rejected list.
  A new decision is a new file with the next number plus a row in the index, and the released manuals still link to `notes/decisions.md`, so it stays.
- **Diagrams are draw.io sources in `manual/diagrams/`, exported to SVG in `manual/modules/ROOT/images/`.**
  Edit the `.drawio` file and run `npm run diagrams` to regenerate the SVG; never edit an exported SVG by hand, and commit both files.
  The export runs the draw.io desktop app (`drawio` on the path, under `xvfb-run` when there is no display), and the snap build of it cannot read `/tmp`.
  A page embeds a diagram with a captioned `image::name.svg[alt,link=self]`, after the sentence that states what the diagram shows.
- **The prose style is a skill**: `.claude/skills/doc-tone/SKILL.md`.
  Lead with the conclusion, one idea per sentence, the register of a technical reference manual.
  It covers `manual/`, `manual-ko/`, `README.adoc`, and `notes/` alike, and carries the before/after examples and the verification steps.

## Build / Verification

```bash
./gradlew build              # compiles every module + runs all tests
./gradlew publishToMavenLocal # verifies the Maven Central publication config (RELEASING.md has the release)
npm install && npm run docs   # builds the Antora site into build/site
claude plugin eval . --tag task      # agent-skill task evals, with and without the plugin
claude plugin eval . --tag trigger --ablation none   # whether the skill description triggers
java scripts/DependencyUpdates.java  # outdated dependencies; --apply moves them (the dependency-update skill)
```

- Dependencies move when someone runs the dependency-update skill (`.claude/skills/dependency-update/SKILL.md`), not through Dependabot pull requests.

- The agent-skill evals live in `evals/` at the plugin root, in the `claude plugin eval` case format: `evals/tasks/` checks what the skill makes Claude write, and `evals/trigger/` checks when its description loads it.
  Runs write to `evals/results/`, which is git-ignored.

- H2 DB file location for the example app: `~/db/spider-silk/flashcard`

## Issues and Commits

- **Do not commit or push until explicitly told to.**
  Finish the change in the working tree and stop there; a request to edit a file is not a request to commit it.
  Each commit and each push waits for its own instruction, and an instruction to commit is not an instruction to push.
- **A commit message never references an issue.**
  No `#12`, no `Fixes #34`, no tracker URL: a commit message says what the change does and stops there.
  The link runs the other way — once the commit is pushed, comment its SHA on the related issue.
  The history then stays readable on its own if the issue tracker is ever replaced, and the mapping lives in the tracker, which is the thing a migration would carry across.
- **What an issue waits on is GitHub's "blocked by" relation**, as well as a sentence in its text.
  An issue whose blocker is still open waits for it; `.claude/skills/issue-relations/SKILL.md` says when an issue waits on another and how to set and read the relation.
