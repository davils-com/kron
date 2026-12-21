# kron

kron is the scheduler of Davils: one-time, delayed, interval and cron jobs with overlap and misfire policies,
timeouts, jitter and resilience stages, whose state survives a restart behind a store of the application, for Kotlin
on the JVM, on WebAssembly (`wasmJs`) and on Kotlin/Native (`linuxX64`, `macosArm64`, `mingwX64`). It reports
through meters, spans and health in [kollect](https://github.com/davils-com/kollect) and events on
[konfetti](https://github.com/davils-com/konfetti) topics, wraps runs in the stages of
[kontinuity](https://github.com/davils-com/kontinuity), is built on [Kore](https://github.com/davils-com/kore) and is
published under the [Apache License 2.0](LICENSE). kron starts no thread and touches no file: its jobs run in the
coroutine scope it is given, and a store of the application decides where records live.

| Module | Artifact | What it holds |
|---|---|---|
| `kron-core` | `com.davils:kron-core` | The scheduler, jobs, triggers, cron expressions, events, meters, spans, health, the `JobStore` SPI, records of a [kore-kheck](https://github.com/davils-com/kore) logger and the [knot](https://github.com/davils-com/knot) shutdown and failure handler |
| `kron-kaml` | `com.davils:kron-kaml` | Job records as YAML through [kaml](https://github.com/davils-com/kaml), over a `RecordStorage` of the application |
| `kron-testing` | `com.davils:kron-testing` | Test support: `VirtualClock` and `MemoryJobStore` |
| `kron-bom` | `com.davils:kron-bom` | One version for every module |

kron requires Kotlin 2.5 or newer and, on the JVM, JDK 25. On Wasm it is tested under Node.js, on Kotlin/Native on
the host of each target.

## Installation

kron is published to the Davils repository, not to Maven Central:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://repo.davils.com/releases") }
            filter { includeGroupAndSubgroups("com.davils") }
        }
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts
dependencies {
    implementation(platform("com.davils:kron-bom:2.0.0"))
    implementation("com.davils:kron-core")
    implementation("com.davils:kron-kaml")
    testImplementation("com.davils:kron-testing")
}
```

## Scheduling

```kotlin
val scheduler = scheduler(applicationScope) {
    zone = TimeZoneContext.System.get("Europe/Berlin")
    parallelism = 8
    meters = registry
    events = bus
    store = YamlJobStore(storage)
}

val nightly = CronExpression.parse("0 3 * * *") as CronParsing.Parsed

scheduler.schedule(JobId("billing.invoices"), cron(nightly.expression)) {
    overlap = Overlap.Skip
    misfire = Misfire.RunOnce
    timeout = 10.minutes
    jitter = 30.seconds
    stages(retry)
} {
    invoices.close(scheduledAt)
}

scheduler.schedule(JobId("cache.refresh"), every(5.minutes, mode = EveryMode.FixedDelay)) { cache.refresh() }
scheduler.schedule(JobId("welcome.mail"), once(after = 1.hours)) { mails.sendWelcome() }
```

`schedule` answers `ScheduleResult.Scheduled` with the handle of the job, or `Duplicate`, `Invalid`, `Full` or
`Closed`. A handle pauses, resumes, runs now and cancels its job and shows its `state` and its `runs`.

| Policy | Values |
|---|---|
| `overlap` | `Skip` a time while a run still runs, `Queue` runs one after another, or run `Concurrent`ly within the parallelism |
| `misfire` | after a time was missed by more than `misfireThreshold`, `RunOnce` for all of them or `Skip` them |
| `timeout` | a run that takes longer is cancelled and ends as `TimedOut` |
| `jitter` | each wait is lengthened by a random share of it |
| `stages` | kontinuity stages around every run, the first outermost |
| `isPersistent` | whether the job keeps its state in the store |

## Cron expressions

Five fields, `minute hour day-of-month month day-of-week`, or six with a leading `second`. A field takes `*`, values,
ranges `a-b`, steps `/n` and lists; months and weekdays may be named. The day of month also takes `L`, `LW` and `nW`,
the day of week `dL` and `d#n`; when both day fields are restricted a day matches if either does. The macros `@yearly`,
`@annually`, `@monthly`, `@weekly`, `@daily`, `@midnight` and `@hourly` are understood. `CronExpression.parse` never
throws and refuses a text longer than 256 characters before it reads it.

## Changes of the clock

A scheduler waits on a monotonic time source and reads the wall clock only when a job comes due, so on its own it
cannot see the machine sleep, the wall clock being set or the zone of the system change. A job on an absolute time,
`once` at an instant or a cron expression, never fires before its time on the wall clock; when the clock went back it
waits for it again. Whoever observes the system, such as the power and clock notifications of the operating system,
tells the scheduler what changed:

```kotlin
scheduler.reconcile(ClockDisruption.Resumed(asleepFor = 2.hours))
scheduler.reconcile(ClockDisruption.Jumped(delta = (-90).seconds))
scheduler.reconcile(ClockDisruption.ZoneChanged(TimeZone.of("Europe/Berlin")))
scheduler.reconcile(ClockDisruption.Unknown)
```

Every waiting job is then checked against the wall clock as it is now:

- A time that passed by more than the misfire threshold misfires once, `RunOnce` or `Skip`, and the job continues from
  now; a time that passed by less runs at once.
- Cron jobs keep their wall times and never fire twice for a time they already fired at, even when the clock went back
  before it; a cron job that has not fired yet takes an earlier time the clock went back to.
- Jobs on durations move by the delta of a `Jumped` and, after any other change, never wait longer than their delay or
  interval from now.
- `ZoneChanged` moves the cron jobs without a zone of their own, and every job scheduled later, to the new zone;
  `Scheduler.zone` shows it.

A job whose time moved emits `Rescheduled`; a miss found this way emits `Misfired` with the change as its `cause`.
Paused jobs keep their new time until they resume, running jobs are not touched, and a stopped scheduler ignores the
call. kron watches nothing itself; `VirtualClock.jump` of `kron-testing` sets a virtual wall clock in tests.

## Persistence

A persistent job keeps a `JobRecord` in the `JobStore` of its scheduler: when it fired last, when it fires next and
how its last run ended. A job whose trigger is unchanged continues its schedule after a restart; a time it missed is a
misfire. `kron-kaml` writes records as YAML through a `RecordStorage` that the application implements over files, a
database or browser storage:

```kotlin
class FileStorage(private val directory: Path) : RecordStorage {
    override suspend fun read(id: JobId): String? = directory.resolve("$id.yaml").takeIf { it.exists() }?.readText()
    override suspend fun write(id: JobId, text: String) { /* write to a temporary file and move it atomically */ }
    override suspend fun delete(id: JobId) { directory.resolve("$id.yaml").deleteIfExists() }
}
```

A record that is broken is treated as absent and counted in `YamlJobStore.brokenRecords`.

## Observability

| Meter | Labels | What it counts |
|---|---|---|
| `kron.scheduler.runs` | `scheduler`, `outcome` | Runs by `succeeded`, `failed` and `timedout` |
| `kron.scheduler.run.duration` | `scheduler`, `outcome` | How long runs took |
| `kron.scheduler.skipped` | `scheduler` | Runs skipped by overlap |
| `kron.scheduler.misfires` | `scheduler` | Missed times |
| `kron.scheduler.reconciliations` | `scheduler` | Changes of the clock the scheduler was told about |
| `kron.scheduler.rescheduled` | `scheduler` | Times of jobs that moved after a change of the clock |
| `kron.scheduler.rejected_events` | `scheduler` | Events the event bus did not take |
| `kron.scheduler.jobs` | `scheduler` | Jobs that will fire again |
| `kron.scheduler.running` | `scheduler` | Runs that run now |

Every run opens the span `kron.job` with the attributes `kron.job.id`, `kron.scheduler` and `kron.job.outcome`. The
scheduler is a kollect `HealthIndicator`, degraded with `ThresholdCrossed` while a job failed `failureThreshold` runs in
a row. `Scheduler.events` and the konfetti topic `kron.jobs` carry `Scheduled`, `Started`, `Finished`, `Skipped`,
`Misfired`, `Rescheduled`, `Completed` and `Cancelled`.

## Shutdown, failures and logging

`kron-core` stops, drains and closes a scheduler as tasks of a knot shutdown, reports failed runs to the failure
handler of knot and writes the events of a scheduler as records of a kore-kheck logger:

```kotlin
val shutdown = shutdown(applicationScope) {
    scheduler(scheduler, drainTimeout = 30.seconds)
}
scheduler.reportFailures(failureHandler, applicationScope)
scheduler.logTo(logger, applicationScope)
```

## Targets

Everything works on every target: the JVM, `wasmJs`, `linuxX64`, `macosArm64` and `mingwX64`. Time zones other than
UTC need the time zone database of kotlinx-datetime, which a Wasm application brings itself; on the JVM and on
Kotlin/Native the database of the system serves them.

## Building

```bash
./gradlew check
```

See [AGENTS.md](AGENTS.md) for the rules of the code and [CONTRIBUTING.md](CONTRIBUTING.md) for how a change gets in.
