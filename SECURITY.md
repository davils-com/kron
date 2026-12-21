# Security Policy

## Supported Versions

Security fixes are released for the latest minor version of the current major release.

| Version | Supported |
|---------|-----------|
| 1.0.x   | Yes       |
| < 1.0   | No        |

## Reporting a Vulnerability

**Do not open a public issue for a security problem.**

Report it privately through GitHub's
[private vulnerability reporting](https://github.com/davils-com/kron/security/advisories/new),
or by email to development@davils.com.

Please include the affected kron version, module and target (JVM, Wasm or Kotlin/Native), a description of
the impact, the steps to reproduce it, ideally as a Kotlin test, and any mitigation you are aware of. We acknowledge a
report within three working days and agree on a disclosure date with you.

## Threat Model

kron runs in the process and with the privileges of the application that uses it. It trusts the application, the
actions of its jobs, the stages, stores, storages, event buses, registries and tracers the application hands it. It
assumes that the following may come from an attacker:

- the **text of a cron expression**, such as one read from a configuration or a request,
- the **ids of jobs** and the **records** a store or a storage hands back, such as a YAML text edited by hand,
- the **messages of failures** that actions throw.

kron guarantees:

- **Limits before work.** Cron texts, cron items, job ids, fingerprints, YAML texts, the search of cron times and the
  number of jobs are bounded by `SchedulerLimits` and `RecordLimits`; input past a limit is refused, never shortened.
- **No regular expressions.** Job ids and cron expressions are read by hand-written scanners that cannot backtrack.
- **Nothing unescaped is shown.** Cron texts and fingerprints are shown through `SafeText`; the reasons of refused
  records are constant text; a run and an event show the type of a failure, never its message.
- **A broken record is never trusted in part.** It is treated as absent and its job starts anew.
- **A job never stops the scheduler.** A failure or a timeout of an action ends its run, never the scheduler; fatal
  errors and the cancellation of the scheduler are passed on.
- **Secure randomness.** The jitter comes from an `Entropy`, `SecureEntropy` of Kore by default.

kron does not protect against:

- **Actions of the application**, which run with its privileges in the scope of the scheduler.
- **Stores and storages of the application**, which decide where records live and who may read or change them; kron
  neither encrypts nor signs a record.
- **Load the application asks for**, such as thousands of jobs that fire every second within the limits.

## What counts as a vulnerability

- input within the limits that makes kron use unbounded memory or CPU, crash or hang,
- a cron text, job id or record that reaches a message, a `toString` or a log unescaped,
- a failure of an action, a store or an event bus that stops the scheduler or another job,
- a broken record that is trusted in part.
