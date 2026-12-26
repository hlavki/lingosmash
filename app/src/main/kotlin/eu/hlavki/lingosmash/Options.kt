package eu.hlavki.lingosmash

import picocli.CommandLine
import picocli.CommandLine.Command
import picocli.CommandLine.Option
import picocli.CommandLine.Parameters
import java.nio.file.Path

/**
 * The command line, declared for picocli: it fills the fields from the arguments, reports what it does not
 * understand and writes the help text from the descriptions. Null means "not given".
 *
 * picocli finds the annotated fields by reflection, so a native image needs this class in
 * `META-INF/native-image/.../reachability-metadata.json`.
 */
@Command(
    name = "lingosmash",
    description = ["Translates text with a local model, through llama.cpp, or with the model of a llama-server."],
    footer = ["", "Without TEXT the text is read from standard input."],
    abbreviateSynopsis = true,
    sortOptions = false,
    showEndOfOptionsDelimiterInUsageHelp = true,
    usageHelpWidth = 110,
)
class Options {
    @Parameters(paramLabel = "TEXT", description = ["the text to translate; several arguments are joined with a space"])
    var words: List<String>? = null

    @Option(
        names = ["-t", "--to"], paramLabel = "LANG",
        description = [
            "target language: code (\"sk\", \"de\", \"pt-BR\") or English name (\"Slovak\")",
            "(default: the language of the locale when the model supports it, else \"en\")",
        ],
    )
    var to: String? = null

    @Option(
        names = ["-f", "--from"], paramLabel = "LANG",
        description = ["source language; TranslateGemma needs it, Hy-MT3 detects it unless it is given"],
    )
    var from: String? = null

    @Option(
        names = ["-d", "--document"], paramLabel = "FILE",
        description = [
            "translate a document, .docx, .odt or .pdf, into a new file next to it, with the language in its name",
            "(report.sk.docx); formatting is kept, but of a .pdf only the text is translated, into a .docx",
        ],
    )
    var document: Path? = null

    @Option(
        names = ["--bilingual"],
        description = ["keep the original in the translation of --document, each paragraph with its translation after it (report.sk.bilingual.docx)"],
    )
    var bilingual = false

    @Option(names = ["-o", "--output"], paramLabel = "FILE", description = ["where the translation of --document is written; an existing file is not replaced"])
    var output: Path? = null

    @Option(
        names = ["--glossary"], paramLabel = "FILE",
        description = [
            "use the terms of FILE: on every line a term, a tab and its translation",
            "(Hy-MT3 only, here or on a llama-server)",
        ],
    )
    var glossary: Path? = null

    @Option(
        names = ["-m", "--model"], paramLabel = "MODEL",
        description = [
            "hymt3-7b (the default), hymt3-1.8b, translategemma-4b or translategemma-12b, downloaded on first use; or a GGUF file",
            "(default: \$LINGOSMASH_MODEL, else hymt3-7b)",
        ],
    )
    var model: String? = null

    @Option(
        names = ["--server"], paramLabel = "URL",
        description = [
            "translate with the model of a server, not here: a llama-server (llama.cpp's) at http://host:8080, or a",
            "LingoSmash server at grpc://host:8070",
            "(default: \$LINGOSMASH_SERVER when no --model is given; its API key in \$LINGOSMASH_SERVER_KEY)",
        ],
    )
    var server: String? = null

    @Option(
        names = ["--lib-dir"], paramLabel = "DIR",
        description = ["directory with the llama.cpp libraries (default: \$LLAMA_LIB_DIR, else native/lib)"],
    )
    var libDir: String? = null

    @Option(
        names = ["--profile"], paramLabel = "NAME",
        description = ["prompt profile: translategemma, hymt3-7b or hymt3-1.8b (default: from the model)"],
    )
    var profile: Profile? = null

    @Option(names = ["--threads"], paramLabel = "N", description = ["CPU threads (default: min(8, available processors))"])
    var threads: Int = minOf(8, Runtime.getRuntime().availableProcessors())

    @Option(names = ["--ctx"], paramLabel = "N", description = ["context size in tokens (default: 4096)"])
    var contextSize: Int = 4096

    @Option(
        names = ["--max-tokens"], paramLabel = "N",
        description = ["limit of generated tokens per paragraph (default: from the length of the text)"],
    )
    var maxTokens: Int? = null

    @Option(names = ["--cpu"], description = ["use the CPU even when a GPU backend is installed"])
    var cpuOnly = false

    @Option(names = ["--stats"], description = ["print timing to standard error"])
    var stats = false

    @Option(names = ["-v", "--verbose"], description = ["show llama.cpp's own log (INFO and above; default: errors only), and in how many texts --glossary had a term"])
    var verbose = false

    @Option(names = ["--list-languages"], description = ["print the languages of the selected model's profile and exit"])
    var listLanguages = false

    @Option(names = ["--info"], description = ["print what your organisation has set, library version, backends, devices and model details and exit"])
    var info = false

    @Option(names = ["-y", "--yes"], description = ["download a model without asking first (asked only in a terminal)"])
    var yes = false

    @Option(names = ["--formal"], description = ["address the reader formally (Slovak \"vy\", German \"Sie\"); Hy-MT3 only"])
    var formal = false

    @Option(names = ["--informal"], description = ["address the reader informally (Slovak \"ty\", German \"du\"); Hy-MT3 only"])
    var informal = false

    @Option(names = ["--no-context"], description = ["translate every paragraph on its own, without the one before as context (Hy-MT3)"])
    var noContext = false

    @Option(
        names = ["--check-update"],
        description = ["say whether there is a newer version of LingoSmash (asks GitHub; it never checks by itself) and exit"]
    )
    var checkUpdate = false

    @Option(names = ["--models"], description = ["list the models: which are downloaded, and the space they take; then exit"])
    var models = false

    @Option(
        names = ["--remove-model"], paramLabel = "MODEL",
        description = ["remove a downloaded model to free its space (it is downloaded again when used), or old: the files of earlier versions; then exit"],
    )
    var removeModel: String? = null

    @Option(
        names = ["--check"],
        description = ["check whether this computer can run the models (memory, disk, speed), recommend one and exit"],
    )
    var check = false

    @Option(
        names = ["--no-check"],
        description = ["download a model even when the check before the download finds it too big or too slow here"],
    )
    var noCheck = false

    @Option(names = ["-h", "--help"], usageHelp = true, description = ["print this help and exit"])
    var help = false

    @Option(names = ["-V", "--version"], versionHelp = true, description = ["print the version and exit"])
    var version = false

    /** The text given as arguments, or null when it is to be read from standard input. */
    val text: String? get() = words?.joinToString(" ")

    companion object {
        /**
         * A picocli parser that fills [options]. The converters are objects, not classes named in the
         * annotations: picocli would create those by reflection.
         */
        fun commandLine(options: Options): CommandLine = CommandLine(options)
            // "@name" is text to translate, not a file with more arguments
            .setExpandAtFiles(false)
            .registerConverter(Profile::class.java) { id ->
                Profile.byId(id) ?: throw CommandLine.TypeConversionException("unknown profile \"$id\" (there are: ${Profile.ids})")
            }
            .countsArePositive()

        /** Every number of a command line here is a count: 0 and below are refused (the window's options too). */
        fun CommandLine.countsArePositive(): CommandLine = this
            .registerConverter(Int::class.javaObjectType, ::positive)
            .registerConverter(Int::class.javaPrimitiveType!!, ::positive)

        private fun positive(value: String): Int = value.toIntOrNull()?.takeIf { it > 0 }
            ?: throw CommandLine.TypeConversionException("needs a positive number, not \"$value\"")
    }
}
