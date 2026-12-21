# AGENTS.md

Binding rules for every agent and every person working in this repository. kron is the scheduler of Davils: one-time,
delayed, interval and cron jobs with overlap and misfire policies, timeouts, jitter, resilience stages of kontinuity,
persisted state behind a store, meters, spans and health in kollect and events on konfetti topics, for Kotlin on the
JVM, on WebAssembly (`wasmJs`) and on Kotlin/Native (`linuxX64`, `macosArm64`, `mingwX64`), built on
[Kore](https://github.com/davils-com/kore). It is published under the Apache License 2.0 and is built to the standard
it is used for, with security first.

## Repository

| Module | Artifact | Purpose |
|---|---|---|
| `kron-core` | `com.davils:kron-core` | The scheduler, jobs, triggers, cron expressions, events, meters, spans, health, the `JobStore` SPI, the scheduler log and the knot shutdown and failure bindings |
| `kron-kaml` | `com.davils:kron-kaml` | Job records as YAML through kaml and the `RecordStorage` SPI an application implements |
| `kron-testing` | `com.davils:kron-testing` | Test support: a virtual clock and an in-memory job store; never on a production class path |
| `kron-bom` | `com.davils:kron-bom` | The bill of materials |
| `build-logic` | - | One convention plugin per Kreate concern; see Build for what they may hold |

The root package of a module is `com.davils.kron.<module without kron->`, such as `com.davils.kron.core`, and its Java
module, named as `Automatic-Module-Name`, has the same name. The code is ported from the scheduler of an internal
Davils project. kontinuity, kollect, konfetti, knot and kore-kheck are part of `kron-core`; the knot shutdown, the
failure handler of knot and the kore-kheck log read the events of a scheduler and live in the root package beside
it. kron never touches the file system: a `JobStore`, or the `RecordStorage` of `kron-kaml`, of the application
decides where records live.

## Targets

Every module is a Kotlin Multiplatform library for `jvm`, `wasmJs`, `linuxX64`, `macosArm64` and `mingwX64`; the Wasm
tests run under Node.js, the native tests on the host of their target, and the native tests of the other hosts are
compiled on every machine.

- Code lives in `src/commonMain/kotlin`. A platform difference hides behind an `internal expect fun` in `<Role>.kt`
  with its `actual` in `<Role>.jvm.kt`, `<Role>.wasmJs.kt` and `<Role>.native.kt`; kron declares no `expect` or
  `actual` class and has no platform difference today.
- On Kotlin/Native a scheduler runs on real threads; shared state goes through the guards of Kore and the atomics of
  `kotlin.concurrent.atomics`.
- Time zones other than UTC need the time zone database of kotlinx-datetime, which a Wasm application brings itself;
  tests that need a named zone live in `src/jvmUnitTest/kotlin`.

## Verify

```bash
./gradlew check
```

Nothing is done until it is green: compilation with warnings as errors, Detekt with the Kreate rule set and
`allRules` over main and test sources, the tests on the JVM, on Wasm and on the native target of the host, Kover at
97 % of lines, branches and instructions, the API and semver check, the license header and changelog checks, every
Trivy scan, the standards audit and the assurance gate. `check` needs the network. The build runs on JDK 25.

## Code rules

The rules of Kore apply unchanged; the most important ones:

- **License header first**, byte for byte as in the existing files.
- **No comments.** Names, types and tests carry the intent.
- **KDoc on public API only**, with `@param`, `@return`, `@throws` and `@since`, stating behaviour on invalid input,
  limits, thread safety and security considerations.
- **No `else`**, at most two chained calls, one top-level type per file, no package for a single file.
- **No `!!`, no `lateinit`, explicit API, no public `data class`**; public values are immutable.
- **No `Regex`.** Job ids and cron expressions are read by hand-written scanners.
- **Nothing global**: no singletons with state, no threads or timers of kron's own. A scheduler runs in the scope it is
  given.
- **Shared building blocks first**: foreign code runs through `attempted` of Kore when it suspends, such as the action
  of a job or a stage, and through `isolated` when it does not, such as an offer to a konfetti topic; random bits
  come from an `Entropy`, `SecureEntropy` by default.

## Scheduler rules

- **A job never stops the scheduler.** A failure of an action ends its run as `Failed`; a timeout ends it as
  `TimedOut`; both are told through runs and events and never thrown out of the scheduler.
- **Limits before work.** `SchedulerLimits` bounds job ids, cron texts, cron items, fingerprints, the search of cron
  times and the number of jobs. A new limit goes there.
- **No input in messages.** Job ids are safe by grammar; cron texts and fingerprints are shown through `SafeText`; a
  run shows the type of its failure, never its message.
- **Missed times are never caught up one by one**: a misfire runs once or is skipped, then the schedule continues from
  now. The same holds after `Scheduler.reconcile`.
- **Absolute times follow the wall clock, durations the time source.** A cron job or a job at an instant never fires
  before its wall time and never twice for a time it fired at; a delay or an interval is measured on the time source.
  kron learns of sleeps, set clocks and new zones only through `Scheduler.reconcile` and never watches the system.

## Tests

- Kotest `FunSpec` only, Kotest assertions only, no mocking library; fakes come from `kron-testing` or a `fixture`.
- Tests live in `src/commonUnitTest/kotlin` in the package of the code they test; tests that need the JVM, such as a
  named time zone, live in `src/jvmUnitTest/kotlin`. A `fixture` folder holds at least two files.
- Virtual time through `runTest`, `VirtualClock` and the time source of the test scheduler.
- Property tests with adversarial generators for the cron parser, job ids and the YAML codec; injection tests with the
  hostile fragments of `kore-testing` for everything that shows input.

## Build

- Every module applies exactly one plugin, `kron.kotlin-library` or `kron.bom`, and declares nothing but its
  description and its dependencies.
- `build-logic` holds no Kotlin classes, no tasks of its own and no Gradle API calls beyond reading the version
  catalog and, as in krypt and kheck, the substitution of `org.lz4:lz4-java` by `at.yawk.lz4:lz4-java` on the
  classpaths of Detekt, which Kreate cannot express.
- Dependencies are declared in `gradle/libs.versions.toml`. JetBrains libraries and the Davils libraries Kore,
  kollect, konfetti, kontinuity, kaml, knot and kheck may be added when needed; every other dependency needs the
  approval of a maintainer.
- After a dependency changes, refresh the locks and the verification metadata and review what changed:

  ```bash
  ./gradlew kreateResolveAndLockAll :build-logic:dependencies --write-locks --no-configuration-cache
  ```

  ```bash
  ./gradlew --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache check
  ```

- An `ignore` rule of the assurance gate has a reason, the exact module and an expiry no more than six months ahead.

## Kore internals

kron opts into these `@DavilsInternal` declarations of Kore: `SafeText.quoted`, `immutableList`, `immutableMap` and
`guard`. A new use is added here and to the table of Kore's `AGENTS.md`.

## Public API

The `api/*.api` dumps are the contract. A deliberate change is recorded with `./gradlew kreateApiDump` and gets a
`CHANGELOG.md` entry. A breaking change needs a major version.

## Releases

The version lives in `gradle.properties`. Every build without a release tag is a `-SNAPSHOT`; a release is a tag
without a `v` on a commit of `main`, published to `https://repo.davils.com`, never to Maven Central.

## Git

Work on `develop`, release from `main`. Conventional Commits in English with the module as scope. Small commits, one
concern each. Commit only when asked. No `Co-Authored-By` trailer and no other attribution to tools or AI assistants.
