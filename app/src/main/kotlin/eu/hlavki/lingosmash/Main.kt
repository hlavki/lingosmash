package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.document.TextDocument
import picocli.CommandLine
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.system.exitProcess

private val started = System.nanoTime()

fun main(args: Array<String>) {
    // on Windows in a console switched to UTF-8 for the run: what lingosmash.cmd did with chcp before
    exitProcess(WindowsConsole.inUtf8 {
        run(
            WindowsCommandLine.arguments(args),
            System.`in`,
            FileOutputStream(FileDescriptor.out),
            System.err
        )
    })
}

/**
 * The whole program but the exit; returns the exit code. The translation goes to [stdout] as UTF-8 bytes,
 * whatever the locale says, and unbuffered: every token shows at once. [managed] is what the organisation has set
 * for this computer, read once and before anything but `--help` and `--version` is done.
 */
fun run(
    args: Array<String>,
    stdin: InputStream,
    stdout: OutputStream,
    stderr: PrintStream,
    managed: () -> ManagedSettings = { ManagedSettings.ofThisComputer() },
): Int {
    var status = 1
    // The work is done by a thread with a stack of 512 MB (address space; only the pages that are used
    // take memory). llama.cpp splits the text for Hy-MT3-1.8B into words with std::regex, which calls
    // itself once per character: on the 1 MB stack of the JVM's main thread, 2,900 letters without a space
    // overflow it, and that kills the process. (Translator.prompt() refuses what is too long for this stack
    // as well.) All calls into llama.cpp come from this one thread; libgomp keeps a team of worker threads
    // for each thread that calls it.
    val worker = Thread(null, { status = runCommand(args, stdin, stdout, stderr, managed) }, "lingosmash", 512L shl 20)
    worker.start()
    worker.join()
    return status
}

private fun runCommand(
    args: Array<String>,
    stdin: InputStream,
    rawStdout: OutputStream,
    stderr: PrintStream,
    readManaged: () -> ManagedSettings,
): Int =
    try {
        val stdout = ReaderGuard(rawStdout)
        val options = Options()
        val commandLine = Options.commandLine(options)
        commandLine.parseArgs(*args)
        NativeLog.verbose = options.verbose
        // For everything but the translation.
        val out = PrintStream(stdout, true, Charsets.UTF_8)
        when {
            options.help -> commandLine.usage(out)
            options.version -> out.println("lingosmash ${version()}")
            else -> runManaged(options, readManaged(), stdin, stdout, out, stderr)
        }
        0
    } catch (e: CommandLine.ParameterException) {
        // picocli's message for an argument it does not understand, e.g. "Unknown option: '--bogus'"
        stderr.println("lingosmash: ${e.message} (see --help)")
        2
    } catch (e: Failure) {
        stderr.println("lingosmash: ${e.message}")
        e.exitCode
    } catch (_: ReaderGone) {
        // The translation could not be written: the reader has gone (lingosmash ... | head -1). That ends
        // the run and is no error.
        0
    } catch (e: IOException) {
        // any other I/O error the code did not turn into a Failure
        stderr.println("lingosmash: ${describe(e)}")
        1
    }

/** What [options] ask for, as far as [managed] leaves it to the user. The translation goes to [stdout], everything else to [out]. */
private fun runManaged(
    options: Options, managed: ManagedSettings, stdin: InputStream, stdout: OutputStream, out: PrintStream, stderr: PrintStream,
) {
    val licence = managed.askForLicence(LlamaServer.keyOf())
    if (managed.replaces(options.server)) stderr.println("lingosmash: warning: your organisation has set the server; --server is ignored")
    when {
        options.info -> info(options, managed, licence, out)
        options.listLanguages -> listLanguages(options, managed, out)
        options.check -> check(options, out)
        options.models -> ModelStore.report(out, Locations.modelsDir())
        options.checkUpdate -> checkUpdate(managed, out)
        options.removeModel != null -> removeModel(options.removeModel!!, out)
        options.document != null -> translateDocument(options.document!!, options, managed, stderr)
        else -> translate(options, managed, stdin, stdout, stderr)
    }
}

/** `--info`: what the organisation has set, then the server, or the libraries and the model here. */
private fun info(options: Options, managed: ManagedSettings, licence: LicensedTo?, out: PrintStream) {
    printManagedSettings(out, managed, licence)
    val url = managed.serverUrl(options.server, options.model)
    when {
        url == null -> printInfo(out, loadLlama(options), Locations.model(options.model), options.cpuOnly, managed)
        LingoSmashServer.isNamedBy(url) -> lingoSmashServer(url, options).use { printServerInfo(out, it) }
        else -> LlamaServer(url, LlamaServer.keyOf()).use { printServerInfo(out, it) }
    }
}

/** A failed write to standard output: the reader has gone. Not an IOException, so that no other one passes for it. */
private class ReaderGone(cause: IOException) : RuntimeException(cause)

/** Standard output whose write errors are [ReaderGone]. */
private class ReaderGuard(private val out: OutputStream) : OutputStream() {
    override fun write(byte: Int) = guarded { out.write(byte) }

    override fun write(buffer: ByteArray, offset: Int, length: Int) = guarded { out.write(buffer, offset, length) }

    override fun flush() = guarded { out.flush() }

    private inline fun guarded(write: () -> Unit) = try {
        write()
    } catch (e: IOException) {
        throw ReaderGone(e)
    }
}

private fun translate(options: Options, managed: ManagedSettings, stdin: InputStream, stdout: OutputStream, stderr: PrintStream) {
    if (options.bilingual) throw usageError("--bilingual is for --document; a translated text goes to standard output alone")
    // Standard input is read as UTF-8 whatever the locale says.
    val text = options.text ?: try {
        // without the byte order mark Windows editors put at the start of UTF-8 files
        stdin.readBytes().toString(Charsets.UTF_8).removePrefix("\uFEFF")
    } catch (e: IOException) {
        throw Failure("cannot read standard input: ${e.message}")
    }
    if (text.isBlank()) throw usageError("nothing to translate: give the text as arguments or on standard input")
    if (options.output != null) throw usageError("--output is for --document; a translated text goes to standard output")
    // files of earlier versions whose replacement is there are not used any more
    ModelStore.removeReplaced(Locations.modelsDir())
        .forEach { stderr.println("lingosmash: removed ${it.fileName}, an earlier version, no longer used") }
    // Arguments were decoded by the JVM, with the charset of the locale: under LC_ALL=C every character
    // that is not ASCII arrives as U+FFFD, and the model would translate something else.
    if (options.text?.contains('\uFFFD') == true) {
        stderr.println(
            "lingosmash: warning: the text has characters that could not be decoded; " +
                    "use a UTF-8 locale or give the text on standard input",
        )
    }

    val url = managed.serverUrl(options.server, options.model)
    val glossary = glossaryOf(options, url)
    if (url != null && LingoSmashServer.isNamedBy(url)) {
        lingoSmashServer(url, options).use { server -> translate(server, text, options, stdout, stderr) }
        return
    }
    withGenerator(url, options, managed, stderr) { generator, profile ->
        val translator = translatorOf(generator, profile, wishesOf(profile, options), options, glossary)
        if (!translator.translateParagraphs(text, stdout)) {
            stderr.println("lingosmash: warning: the token limit cut the translation short (raise --max-tokens or --ctx)")
        }
        report(translator, glossary, options, stderr)
    }
}

/** What `-v` tells of the [glossary], in numbers: its terms are the user's text. And `--stats`. */
private fun report(translator: Translator, glossary: Glossary?, options: Options, stderr: PrintStream) {
    if (options.verbose && glossary != null) {
        stderr.println("glossary: terms: ${glossary.size}, texts with a term: ${translator.textsWithTerms} of ${translator.textCount}")
    }
    if (options.stats) stderr.println(stats(translator))
}

/** Gives [use] the model of the llama-server at [url], or without one the model here, with its profile. */
private fun withGenerator(
    url: String?, options: Options, managed: ManagedSettings, stderr: PrintStream, use: (Generator, Profile) -> Unit,
) {
    if (url != null) {
        LlamaServer(url, LlamaServer.keyOf()).use { server -> use(server, serverProfile(server, options)) }
        return
    }
    val choice = Locations.model(options.model)
    managed.requireAllowed(choice)
    loadLlama(options)
    val modelFile = ensureModel(choice, options, stderr)
    val loadStarted = System.nanoTime()
    Model.load(modelFile, options.cpuOnly).use { model ->
        if (options.stats) stderr.println("model load: ${seconds(System.nanoTime() - loadStarted)}")
        val profile = profileOf(model, modelFile, options)
        model.newContext(options.contextSize, options.threads).use { context ->
            use(LocalGenerator(model, context), profile)
        }
    }
}

/** What the command line asks of a translation, resolved against the model's [Profile]. */
private class Wishes(val target: Language, val source: Language?, val formality: Formality?)

/** The wishes of [options] for a model of [profile]; a language it does not know, or a source it lacks, is a usage error. */
private fun wishesOf(profile: Profile, options: Options): Wishes {
    if (options.glossary != null) requireTerms(profile)
    val target = options.to?.let(profile.languages::resolve) ?: profile.languages.defaultFor(Locale.getDefault())
    // TranslateGemma needs the source; Hy-MT3 detects it, and is told one that is given (Profile.sourceNote)
    val source = options.from?.let(profile.languages::resolve)
    if (source == null && profile.needsSource) throw usageError("this model needs the source language: add --from LANG")
    if (options.formal && options.informal) throw usageError("--formal or --informal, not both")
    val formality = when {
        options.formal -> Formality.FORMAL
        options.informal -> Formality.INFORMAL
        else -> null
    }
    return Wishes(target, source, formality)
}

private fun translatorOf(generator: Generator, profile: Profile, wishes: Wishes, options: Options, glossary: Glossary?) = Translator(
    generator, profile, wishes.source, wishes.target, options.maxTokens, wishes.formality, context = !options.noContext, glossary = glossary,
)

/**
 * The glossary of `--glossary`, or null without it. Refused before a model is downloaded, loaded or asked: a file that
 * is none, a LingoSmash server at [url], and a known model that takes no terms.
 */
private fun glossaryOf(options: Options, url: String?): Glossary? {
    val file = options.glossary ?: return null
    if (url != null && LingoSmashServer.isNamedBy(url)) {
        throw usageError("--glossary is for a model here or a llama-server: a LingoSmash server takes no terms yet")
    }
    if (url == null) (options.profile ?: Locations.model(options.model).known?.profile)?.let(::requireTerms)
    return GlossaryFile.read(file)
}

/** Refuses `--glossary` for a model of [profile] that was not trained to use terms: TranslateGemma. */
private fun requireTerms(profile: Profile) {
    if (profile.takesHints) return
    val taking = KnownModel.entries.filter { it.profile.takesHints }.joinToString(" and ") { it.id }
    throw usageError("this model takes no --glossary: $taking do")
}

/**
 * `--document`: the translation of [file] is a file next to it, or `--output`. What can be refused is refused
 * before anything is translated, and the file is written when every paragraph is done.
 */
private fun translateDocument(file: Path, options: Options, managed: ManagedSettings, stderr: PrintStream) {
    if (options.text != null) throw usageError("--document takes no text besides the file")
    val url = managed.serverUrl(options.server, options.model)
    options.output?.let(::requireNew)
    val glossary = glossaryOf(options, url)
    val document = TextDocument.open(file, options.bilingual)
    val progress = ProgressLine(stderr)
    fun translateInto(target: Language, translate: (onProgress: (Int) -> Unit) -> TextDocument.Outcome) {
        val translated = options.output ?: document.nameFor(target.code).also(::requireNew)
        val outcome = translate { done -> progress.show(done * 100L / document.passageCount, "text $done of ${document.passageCount}") }
        progress.end()
        document.write(translated)
        stderr.println("lingosmash: the translation is in $translated")
        outcome.warnings().forEach { stderr.println("lingosmash: warning: $it") }
    }
    if (url != null && LingoSmashServer.isNamedBy(url)) {
        lingoSmashServer(url, options).use { server ->
            val wishes = wishesOf(server.profile, options)
            var tokens = 0
            translateInto(wishes.target) { onProgress ->
                document.translateParts({ texts, onText ->
                    server.translateDocument(
                        texts, wishes.source, wishes.target, wishes.formality, context = !options.noContext, maxTokens = options.maxTokens,
                        onRetry = { why, seconds ->
                            progress.end()
                            stderr.println("lingosmash: $why; trying again in $seconds s")
                        },
                    ) { generated ->
                        tokens += generated
                        onText()
                    }
                }, onProgress)
            }
            if (options.stats) stderr.println("generated tokens: $tokens, total: ${seconds(System.nanoTime() - started)}")
        }
        return
    }
    withGenerator(url, options, managed, stderr) { generator, profile ->
        val wishes = wishesOf(profile, options)
        val translator = translatorOf(generator, profile, wishes, options, glossary)
        translateInto(wishes.target) { onProgress -> document.translate(translator::translateFormatted, onProgress) }
        report(translator, glossary, options, stderr)
    }
}

/** Refuses a [file] that is there already or could not be written, before the hour a long document takes. */
private fun requireNew(file: Path) {
    val folder = file.toAbsolutePath().parent
    if (folder == null || !Files.isDirectory(folder)) throw usageError("cannot write $file: there is no such folder")
    if (!Files.isWritable(folder)) throw usageError("cannot write $file: no permission to write there; name another place with --output")
    if (Files.exists(file)) throw usageError("$file exists already and is not replaced: remove it, or name another with --output")
}

/** Progress on standard error: one line that is rewritten on a terminal, a line per tenth otherwise. */
private class ProgressLine(private val stderr: PrintStream) {
    private val terminal = System.console()?.isTerminal == true
    private var lastTenth = -1L

    fun show(percent: Long, text: String) {
        if (terminal) {
            stderr.print("\r\u001B[2K$text")
            stderr.flush()
        } else if (percent / 10 != lastTenth) {
            lastTenth = percent / 10
            stderr.println(text)
        }
    }

    fun end() {
        if (terminal) stderr.print("\r\u001B[2K")
    }
}

/**
 * The LingoSmash server at [url], for --info, --list-languages and a translation. `--profile` is refused before any
 * call, whether the server answers or not: the server prompts its model itself, so a profile chosen here would be
 * ignored without a word.
 */
private fun lingoSmashServer(url: String, options: Options): LingoSmashServer {
    if (options.profile != null) {
        throw usageError("--profile is for a model here or a llama-server: a LingoSmash server prompts its model itself")
    }
    return LingoSmashServer(url, LlamaServer.keyOf())
}

/**
 * Translates [text] on a LingoSmash server, which prompts its model itself: the wishes travel as the request's
 * fields, and each piece goes to [stdout] as it arrives.
 */
private fun translate(server: LingoSmashServer, text: String, options: Options, stdout: OutputStream, stderr: PrintStream) {
    val wishes = wishesOf(server.profile, options)
    if (server.isOutdated) {
        // only what this run asked for: the command line sends no second language and asks no language
        val ignored = listOfNotNull(
            "--formal".takeIf { options.formal }, "--informal".takeIf { options.informal },
            "--no-context".takeIf { options.noContext }, "--max-tokens".takeIf { options.maxTokens != null },
        )
        if (ignored.isNotEmpty()) {
            stderr.println(
                "lingosmash: warning: the LingoSmash server at ${server.url} is older than this program and ignores " +
                        "${ignored.joinToString(", ")}: it needs an update",
            )
        }
    }
    val asked = System.nanoTime()
    var firstPiece: Long? = null
    val done = server.translate(
        text, wishes.source, wishes.target, formality = wishes.formality, context = !options.noContext, maxTokens = options.maxTokens,
        onRetry = { why, seconds -> stderr.println("lingosmash: $why; trying again in $seconds s") },
    ) { piece ->
        if (firstPiece == null) firstPiece = System.nanoTime()
        stdout.write(piece.toByteArray(Charsets.UTF_8))
        stdout.flush()
    }
    stdout.write('\n'.code)
    stdout.flush()
    if (!done.complete) stderr.println("lingosmash: warning: the token limit cut the translation short (raise --max-tokens)")
    if (options.stats) {
        val now = System.nanoTime()
        stderr.println(
            "generated tokens: ${done.generatedTokens}, first piece after: ${seconds((firstPiece ?: now) - asked)}, " +
                    "total: ${seconds(now - started)}",
        )
    }
}

private fun serverProfile(server: LlamaServer, options: Options): Profile =
    options.profile ?: server.profile ?: throw Failure(
        "unsupported model ${server.modelName} on the llama-server at ${server.url}: its chat template is not that " +
                "of a known profile (${Profile.ids}; --profile forces the prompt of one of them)",
    )

private fun listLanguages(options: Options, managed: ManagedSettings, out: PrintStream) {
    // A known model's profile is known without the model; another model has to be loaded to tell.
    managed.serverUrl(options.server, options.model)?.let { url ->
        val profile = when {
            LingoSmashServer.isNamedBy(url) -> lingoSmashServer(url, options).use { it.profile }
            else -> options.profile ?: LlamaServer(url, LlamaServer.keyOf()).use { serverProfile(it, options) }
        }
        profile.languages.all.forEach { out.println("${it.code.padEnd(12)}${it.name}") }
        return
    }
    val choice = Locations.model(options.model)
    val profile = options.profile ?: choice.known?.profile ?: run {
        loadLlama(options)
        Model.load(choice.file, options.cpuOnly).use { profileOf(it, choice.file, options) }
    }
    profile.languages.all.forEach { out.println("${it.code.padEnd(12)}${it.name}") }
}

/**
 * The model's file, downloaded first when it is a known model that is not there yet (only the first run).
 * The progress goes to [stderr]: one line that is rewritten on a terminal, a line per tenth otherwise.
 */
private fun ensureModel(choice: ModelChoice, options: Options, stderr: PrintStream): Path {
    val known = choice.known
    if (known == null || Files.isRegularFile(choice.file)) return choice.file
    if (!options.noCheck) {
        val machine = SystemCheck.machine(choice.file.parent, options.threads, options.cpuOnly, librariesLoaded = true)
        val verdict = SystemCheck.requireUsable(machine, known, "--no-check")
        if (verdict.fit == Fit.SLOW) {
            stderr.println(
                "lingosmash: warning: ${known.id} will be slow here, about %.0f tokens/s (lingosmash --check tells more)"
                    .format(Locale.ROOT, verdict.tokensPerSecond),
            )
        }
        verdict.notes.forEach { stderr.println("lingosmash: warning: $it") }
    }
    // In a terminal the first download asks; a script or a pipe could not answer, there it goes ahead. A
    // download begun before (its part is there) continues without asking: it was agreed to then.
    val console = System.console()
    val begun = Files.exists(choice.file.resolveSibling(choice.file.fileName.toString() + ".part"))
    if (!options.yes && console != null && console.isTerminal && !begun) {
        val answer = console.readLine(
            "lingosmash: download %s (%s, %s licence) into %s, once? [Y/n] ",
            known.title, known.size, known.licence, choice.file.parent,
        )
        if (answer == null || answer.trim().lowercase(Locale.ROOT) !in setOf("", "y", "yes")) {
            val smaller = if (known != KnownModel.HYMT3_1_8B) "--model hymt3-1.8b is the smallest (${KnownModel.HYMT3_1_8B.size}); " else ""
            throw Failure(
                "${known.title} was not downloaded. $smaller--server URL translates with the model of another computer; " +
                        "--yes downloads without asking",
            )
        }
    }
    stderr.println("lingosmash: downloading ${known.title} (${known.size}, ${known.licence}) to ${choice.file.parent}; this happens once")
    val progress = ProgressLine(stderr)
    val removed =
        { old: java.nio.file.Path -> stderr.println("lingosmash: removed ${old.fileName}, the earlier version of ${known.title}") }
    ModelDownload.ensure(known, choice.file, removed) { p ->
        val percent = p.done * 100 / p.total
        val text = if (p.checking) {
            "checking: $percent %"
        } else {
            "%d %%, %.1f of %.1f GB, %.0f MB/s".format(Locale.ROOT, percent, p.done / 1e9, p.total / 1e9, p.bytesPerSecond / 1e6)
        }
        progress.show(percent, text)
    }
    progress.end()
    stderr.println("lingosmash: ${known.title} is ready in ${choice.file}")
    return choice.file
}

/** `--check`: this computer against the known models. Works without the libraries too, with less to say. */
private fun check(options: Options, out: PrintStream) {
    val note = try {
        loadLlama(options)
        null
    } catch (e: Failure) {
        "unknown: the llama.cpp libraries did not load (${e.message})"
    }
    val modelsDir = Locations.modelsDir()
    val machine = SystemCheck.machine(modelsDir, options.threads, options.cpuOnly, librariesLoaded = note == null)
    val verdicts = SystemCheck.verdicts(machine) { Files.isRegularFile(Locations.model(it.id).file) }
    SystemCheck.report(out, machine, verdicts, note)
}

/** Loads llama.cpp from the library directory and returns that directory. */
private fun loadLlama(options: Options): Path = Locations.libDir(options.libDir).also(NativeLibs::load)

private fun profileOf(model: Model, file: Path, options: Options): Profile =
    options.profile ?: Profile.detect(model.chatTemplate) ?: throw Failure(
        "unsupported model $file: its chat template is not that of a known profile " +
                "(${Profile.ids}; --profile forces the prompt of one of them)",
    )

/** Measured with our own clock; the times count from the start of the program. */
private fun stats(translator: Translator): String {
    val now = System.nanoTime()
    val tokensPerSecond = translator.generatedTokens / (translator.generationNanos / 1e9)
    return "prompt tokens: ${translator.promptTokens}, generated tokens: ${translator.generatedTokens}, " +
            "first token after: ${seconds((translator.firstTokenAt ?: now) - started)}, " +
            "generation: ${"%.1f".format(Locale.ROOT, tokensPerSecond)} tokens/s, total: ${seconds(now - started)}"
}

private fun seconds(nanos: Long): String = "%.2f s".format(Locale.ROOT, nanos / 1e9)

/** `--check-update`: whether the latest release is newer than this one. */
private fun checkUpdate(managed: ManagedSettings, out: PrintStream) {
    managed.requireUpdates()
    val current = Version.parse(version())
        ?: throw Failure("this build has no version (it is not packaged), so there is nothing to compare; lingosmash --version")
    when (val result = Updates.check(managed, current, updateSource(managed), updateKeys())) {
        is UpdateCheck.Available -> {
            val build = if (result.asset == null) " (it has no build for this computer)" else ""
            out.println("LingoSmash ${result.release.version} is available$build; this is $current. ${Updates.notesOf(result.release.version)}")
        }

        is UpdateCheck.UpToDate -> out.println(
            when {
                managed.version != null -> "this is LingoSmash $current; your organisation has set ${managed.version}, which is not newer"
                result.latest == current -> "LingoSmash $current is the latest version"
                else -> "LingoSmash $current is newer than the latest release, ${result.latest}"
            },
        )

        is UpdateCheck.Failed -> throw Failure("cannot check for a new version: ${result.message}")
    }
}

/**
 * The keys a release's signature may be made with: the app's own, or with `-Dlingosmash.updates.url` (a test's
 * own server) the test's `-Dlingosmash.updates.key`.
 */
internal fun updateKeys(): List<String> =
    System.getProperty("lingosmash.updates.key")?.takeIf { System.getProperty("lingosmash.updates.url") != null }?.let(::listOf)
        ?: Updates.KEYS

/** Where releases are looked for: on GitHub the latest, or the version [managed] sets; or `-Dlingosmash.updates.url` (a test's own server). */
internal fun updateSource(managed: ManagedSettings): java.net.URI =
    System.getProperty("lingosmash.updates.url")?.let { java.net.URI(it.trimEnd('/') + "/") } ?: Updates.source(managed.version)

/** `--remove-model MODEL`, or `--remove-model old`: the files of earlier versions. */
private fun removeModel(id: String, out: PrintStream) {
    val dir = Locations.modelsDir()
    if (id == "old") {
        val freed = ModelStore.removeEarlierVersions(dir)
        out.println(if (freed > 0) "removed the earlier versions, ${ModelStore.gb(freed)} freed" else "there are no earlier versions in $dir")
        return
    }
    val model = KnownModel.byId(id) ?: throw usageError("unknown model \"$id\": ${KnownModel.ids}, or old")
    val freed = ModelStore.remove(model, dir)
    out.println(if (freed > 0) "removed ${model.title} from $dir, ${ModelStore.gb(freed)} freed" else "${model.title} is not downloaded in $dir")
}

/** From the jar manifest (Implementation-Version); there is none when running from target/classes. */
internal fun version(): String = Locations::class.java.`package`.implementationVersion ?: "(not packaged)"
