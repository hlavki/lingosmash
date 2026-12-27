---
name: concurrency-review
description: Review lingosmash concurrent code: the single llama thread and its queue, coroutine cancellation at the token boundary, the window's state from background threads, the single-instance socket thread, the clipboard watcher process, the cross-process model download lock, the smoke test and the memory-speed pool. Use when the user asks about thread safety, cancellation or races, or a change touches TranslationEngine, TranslatorModel, TranslatorApp, TranslatorWindows, SmokeTest, SingleInstance, DoubleCopy, ModelDownload or SystemCheck.
---

# Concurrency review

Races here show up as a window that hangs, a translation of an older text, a JVM killed by a native
stack overflow, or a download two processes write at once. The tests drive most of it with fakes; assume
timing bugs pass them.

## Where concurrency lives

| Site | Shape |
|---|---|
| `Main.kt` `run()` | One worker thread with a 512 MB stack does the whole command; main joins it. |
| `ui/TranslationEngine` | A single-thread executor ("llama", 512 MB stack, daemon) owns model, context and the side it translates with (`TranslationSide`: `OverGenerator`, `ByLingoSmashServer`); `translate` is `withContext(dispatcher)`. `state` is a `StateFlow` written from that thread. A document (`Dispatchers.IO`) enters it text by text and gives way to what else is `waiting`; on a LingoSmash server it has a connection of its own (`documentServers`), which a switch or the close aborts. |
| `ui/TranslatorModel` | Debounces typing (500 ms), cancels the job of the previous text, collects the newest. |
| `Generator` implementations | `LocalGenerator` checks nothing itself: cancellation arrives as the exception `onText` throws (`job.ensureActive()` in `OverGenerator`'s generator, at every token). `LlamaServer` closes the HTTP body on that exception, which drops the connection and stops the server. |
| `LingoSmashServer` | One gRPC call per translation, or per 20,000 characters of a document, inside a `Context.CancellableContext`: the exception `onPiece` throws, `abort` from another thread and its own watchdog all cancel that context, and the server sees the call go and stops its llama-server. |
| `ui/SingleInstance` | A daemon thread accepts on a Unix socket and hands words to a `Channel`. |
| `ui/DoubleCopy` | A `wl-paste --watch` child process and its reader thread; destroyed by a shutdown hook. Under X11 a daemon thread that waits in `XNextEvent` on a connection only it uses (`X11Clipboard`). |
| `ModelDownload` | One download per model across processes: an OS lock (`FileChannel.lock`) on a lock file next to the `.part`; the file is deleted in `finally`, the lock dies with its process. |
| `SystemCheck.bandwidth` | A fixed pool of N threads reading one array, shut down in `finally`. |
| `ui/TranslatorApp` | One loop, keyed on `Unit`, takes every `Request` from the channel on the UI thread: later starts, the tray, the clipboard watcher and an update only send. |
| `ui/TranslatorWindows` | Which window shows and the text that waits for a model: snapshot state, written on the UI thread only. `PopupFrame` is what other threads may read of the popup (atomics). |
| `ui/SmokeTest` | Its own daemon thread waits for `Ready`, translates, then `exitProcess`. |

## Checks

### The llama thread
- [ ] Every llama/ggml call, `close()` included, runs on the engine's executor (or `run()`'s worker in the
      command line). `close()` queues the frees and then shuts the executor down; nothing may be queued
      after it.
- [ ] Fields used only by that thread (`model`, `context`, `profile`) are touched nowhere else; `side` also by
      `abort` from the caller's thread, hence `@Volatile`.
- [ ] A long task on it (loading, a download, a translation) blocks every request behind it; the window
      must stay responsive (requests are queued, not awaited on the AWT thread).

### Cancellation
- [ ] A new text cancels the previous translation; the work stops at its next token, and nothing of the old
      text reaches the screen afterwards (the engine's stream checks `job.ensureActive()` before every write).
- [ ] `CancellationException` is not caught and swallowed: a `catch (e: Exception)` around a suspending
      call must rethrow it.
- [ ] The server path does not keep reading after cancellation, and the connection is closed (`use`).

### Compose state from other threads
- [ ] State the UI reads is a `StateFlow` or snapshot state; a value written from the llama thread into a
      plain `var` the composition reads is a race. `rememberUpdatedState` for values a long-lived effect
      reads (the request handler).
- [ ] `LaunchedEffect` keys: an effect keyed on a value that changes restarts and drops what it was doing
      (the request loop is keyed on `Unit` for that reason).

### Processes, sockets and files
- [ ] The socket thread survives a client that disconnects early; a second window started at the same time
      either hands over or takes over, never both listening.
- [ ] Child processes (wl-paste, xrdb) are read to the end or destroyed; a blocked pipe must not hang the
      window.
- [ ] The download lock is the OS's (`FileChannel.lock`), so a killed process cannot leave it held; after
      waiting for it, the download checks again whether another process finished the file. Deleting the
      lock file while another process waits on it must not let a third one lock a new file of the same name.

### Exiting
- [ ] `exitProcess` from a background thread (the smoke test) runs shutdown hooks while the AWT thread may
      be drawing: only for the test path, never in normal use.
- [ ] Daemon threads only for work that may die with the program; anything that writes a file finishes or
      cleans up first.

## Probes

```bash
grep -rn "thread(\|Executors\.\|newSingleThread\|Dispatchers\.\|runBlocking\|GlobalScope" app/src/main/kotlin
grep -rn "catch (e: Exception)\|catch (_: Exception)\|catch (e: Throwable)" app/src/main/kotlin   # rethrows cancellation?
grep -rn "ProcessBuilder\|exitProcess\|addShutdownHook" app/src/main/kotlin
grep -rn "@Volatile\|Atomic\|synchronized\|Mutex" app/src/main/kotlin
```

## Reporting

Give the interleaving: thread A does X, thread B does Y in between, the result is Z. A finding without a
concrete interleaving is a guess and says so. Rank by effect: a JVM crash or a wrong translation shown as
current beats a slow quit.
