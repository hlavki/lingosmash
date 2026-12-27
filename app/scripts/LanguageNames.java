// LanguageNames.java - the names of the models' languages in each language the window speaks.
//
//   java app/scripts/LanguageNames.java        (in the repository root, with JDK 25 or newer)
//
// Writes app/src/main/resources/eu/hlavki/lingosmash/ui/i18n/language-names-<code>.tsv, one line per language of
// the models' tables (core's hymt3-languages.tsv and translategemma-languages.tsv): its code, a tab, its name in
// the window's language of <code> (French, German, Slovak, Czech, Swedish, Danish, Norwegian, Simplified Chinese,
// Japanese, Korean), as that language writes it in a sentence ("nemčina", not "Nemčina"), in Chinese and Japanese
// with their full-width brackets. English needs no table: the window shows the models' names.
//
// The names are the JDK's, from its CLDR data. The window cannot ask the JDK while it runs: the runtime of a
// distribution is linked from what jdeps finds, and that has no jdk.localedata, so German in Slovak would be
// "German" there. The tables in the repository were made with OpenJDK 27.0.1; another JDK may word a few names
// otherwise. A language without a name in CLDR (the JDK then gives its code back) stops the script: the window
// would show the code. Run it again when a model's table gains a language; LanguageNamesTest says when.
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class LanguageNames {
    /** The window's languages but English: the file's code (InterfaceLanguage's) and the JDK's tag. */
    private static final Map<String, String> LANGUAGES = Map.of(
            "fr", "fr", "de", "de", "sk", "sk", "cs", "cs", "sv", "sv", "da", "da", "no", "nb",
            "zh-Hans", "zh-Hans", "ja", "ja", "ko", "ko");

    /** The languages that write brackets full-width, as the window's texts in them do. */
    private static final Set<String> FULL_WIDTH = Set.of("zh-Hans", "ja");

    /** Codes of the models' own that say something else in BCP 47: Hy-MT3's Traditional Chinese is "Chinese in Turkey" there. */
    private static final Map<String, String> MEANT = Map.of("zh-TR", "zh-Hant");

    public static void main(String[] args) throws IOException {
        Path tables = Path.of("core/src/main/resources/eu/hlavki/lingosmash");
        Path out = Path.of("app/src/main/resources/eu/hlavki/lingosmash/ui/i18n");
        if (!Files.isDirectory(tables)) throw new IllegalStateException("run it in the repository root: no " + tables);
        var codes = new TreeSet<String>();
        for (String table : new String[]{"hymt3-languages.tsv", "translategemma-languages.tsv"}) {
            for (String line : Files.readAllLines(tables.resolve(table), StandardCharsets.UTF_8)) {
                if (!line.isBlank()) codes.add(line.substring(0, line.indexOf('\t')));
            }
        }
        Files.createDirectories(out);
        for (var entry : new java.util.TreeMap<>(LANGUAGES).entrySet()) {
            Locale in = Locale.forLanguageTag(entry.getValue());
            var lines = new StringBuilder();
            for (String code : codes) {
                Locale language = Locale.forLanguageTag(MEANT.getOrDefault(code, code));
                String name = language.getDisplayName(in);
                if (name.isBlank() || name.equalsIgnoreCase(code) || name.equals(language.getLanguage())) {
                    throw new IllegalStateException("no name for " + code + " in " + in);
                }
                // the JDK puts a region or a script in Latin brackets in every language
                if (FULL_WIDTH.contains(entry.getKey())) name = name.replace(" (", "（").replace("(", "（").replace(")", "）");
                lines.append(code).append('\t').append(name).append('\n');
            }
            Path file = out.resolve("language-names-" + entry.getKey() + ".tsv");
            Files.writeString(file, lines, StandardCharsets.UTF_8);
            System.out.println(file + ": " + codes.size() + " names");
        }
    }
}
