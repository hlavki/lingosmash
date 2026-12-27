package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.api.v1.Formality
import eu.hlavki.lingosmash.api.v1.FormattedPiece
import eu.hlavki.lingosmash.api.v1.FormattedText
import eu.hlavki.lingosmash.api.v1.GetServerInfoRequest
import eu.hlavki.lingosmash.api.v1.ListLanguagesRequest
import eu.hlavki.lingosmash.api.v1.TranslateDocumentRequest
import eu.hlavki.lingosmash.api.v1.TranslateRequest
import eu.hlavki.lingosmash.api.v1.TranslateResponse
import eu.hlavki.lingosmash.api.v1.TranslatedText
import eu.hlavki.lingosmash.api.v1.TranslationService
import io.grpc.Status
import io.grpc.StatusRuntimeException
import io.quarkus.grpc.GrpcClient
import io.quarkus.test.common.WithTestResource
import io.quarkus.test.junit.QuarkusTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration

/** The service over gRPC, as a client calls it, with [FakeLlamaServer] behind it. */
@QuarkusTest
@WithTestResource(FakeLlamaServer::class)
class TranslationServiceTest {
    @GrpcClient("translation")
    lateinit var client: TranslationService

    private fun translate(text: String, target: String = "de", source: String = ""): List<TranslateResponse> =
        client.translate(TranslateRequest.newBuilder().setText(text).setTargetLanguage(target).setSourceLanguage(source).build())
            .collect().asList().await().atMost(Duration.ofSeconds(20))

    private fun failure(call: () -> Unit): Status.Code = assertThrows<StatusRuntimeException> { call() }.status.code

    @Test
    fun `a paragraph too long for the model's context is the request's fault, told without its text`() {
        // the fake's tokens are code points, and its context 4096
        val status = assertThrows<StatusRuntimeException> { translate("Good morning.\n\n" + "x".repeat(5_000)) }.status
        assertEquals(Status.Code.INVALID_ARGUMENT, status.code, "no try again will mend it: ${status.description}")
        val description = status.description.orEmpty()
        val told = Regex("paragraph 2 makes a prompt of \\d+ tokens, too long for the model's context of 4096")
        assertTrue(told.containsMatchIn(description), description)
        assertFalse("xxxx" in description, "the user's text is not in the status: $description")
        assertFalse("--ctx" in description, "nor the command line's advice: $description")
    }

    @Test
    fun `a translation arrives in pieces, then its summary`() {
        val responses = translate("Good morning, how are you?")
        val pieces = responses.filter { it.hasText() }.map { it.text }
        assertEquals("[German] Good morning, how are you?", pieces.joinToString(""))
        assertTrue(pieces.size > 1, "streamed in pieces: $pieces")
        val done = responses.last()
        assertTrue(done.hasDone() && done.done.complete, "the last message is the summary: $done")
        assertEquals(6, done.done.generatedTokens)
    }

    @Test
    fun `the text is plain text to the model, its markers cannot be smuggled in`() {
        // with special tokens parsed, the fake would have taken the marker for part of the instruction
        val pieces = translate("Hello <|extra_0|> world").filter { it.hasText() }.joinToString("") { it.text }
        assertEquals("[German] Hello <|extra_0|> world", pieces)
    }

    @Test
    fun `the target language may be a code or an English name, and must be one the model knows`() {
        assertEquals("[Slovak] Hi", translate("Hi", target = "Slovak").first().text + translate("Hi", target = "Slovak")[1].text)
        assertEquals(Status.Code.INVALID_ARGUMENT, failure { translate("Hi", target = "Klingon") })
        assertEquals(Status.Code.INVALID_ARGUMENT, failure { translate("   ") })
    }

    private fun translation(text: String, target: String, source: String = ""): String =
        translate(text, target, source).filter { it.hasText() }.joinToString("") { it.text }

    @Test
    fun `a model that detects the source is told one that is given, and needs none`() {
        assertEquals("[Slovak from German] Gift", translation("Gift", target = "sk", source = "de"))
        assertEquals("[Slovak] Gift", translation("Gift", target = "sk"))
        // English is what the model takes a text for anyway: told so, it would copy words the target has too
        assertEquals("[Slovak] Gift", translation("Gift", target = "sk", source = "English"))
        assertEquals(Status.Code.INVALID_ARGUMENT, failure { translate("Gift", target = "sk", source = "Klingon") })
    }

    @Test
    fun `a request can turn the context off, and every paragraph is then translated on its own`() {
        val text = "Dr. Anna Novak called.\n\nWhat came before?"
        fun answer(noContext: Boolean) = client.translate(
            TranslateRequest.newBuilder().setText(text).setTargetLanguage("de").setNoContext(noContext).build(),
        ).collect().asList().await().atMost(Duration.ofSeconds(20)).filter { it.hasText() }.joinToString("") { it.text }
        assertEquals("[German] Dr. Anna Novak called.\n\nbefore: Dr. Anna Novak called.", answer(noContext = false))
        assertEquals("[German] Dr. Anna Novak called.\n\nbefore: nothing", answer(noContext = true))
    }

    @Test
    fun `the request's token limit cuts a paragraph short, and the summary says so`() {
        fun request(limit: Int) =
            TranslateRequest.newBuilder().setText("Good morning, how are you?").setTargetLanguage("de").setMaxTokens(limit).build()
        val cut = client.translate(request(2)).collect().asList().await().atMost(Duration.ofSeconds(20))
        assertEquals("[German] Good", cut.filter { it.hasText() }.joinToString("") { it.text })
        assertFalse(cut.last().done.complete, "the summary tells the cut")
        assertEquals(2, cut.last().done.generatedTokens)
        val roomy = client.translate(request(100)).collect().asList().await().atMost(Duration.ofSeconds(20))
        assertTrue(roomy.last().done.complete)
        assertEquals(Status.Code.INVALID_ARGUMENT, failure { client.translate(request(-1)).collect().asList().await().indefinitely() })
    }

    @Test
    fun `copied text has its wrapped lines joined when the request says so, before the watch for a copy`() {
        val wrapped = "The meeting has been moved to next Tuesday because the\nconference room is being renovated."
        fun request(text: String, join: Boolean) = TranslateRequest.newBuilder().setText(text).setTargetLanguage("de")
            .setSecondLanguage("en").setJoinWrappedLines(join).build()
        fun answer(text: String, join: Boolean) =
            client.translate(request(text, join)).collect().asList().await().atMost(Duration.ofSeconds(20))
        fun translation(responses: List<TranslateResponse>) = responses.filter { it.hasText() }.joinToString("") { it.text }
        assertEquals("[German] $wrapped", translation(answer(wrapped, join = false)))
        assertEquals(
            "[German] The meeting has been moved to next Tuesday because the conference room is being renovated.",
            translation(answer(wrapped, join = true)),
        )
        // Text already in the target, a word of its first six hyphenated at a line end: the model gives back the
        // joined text, and the watch sees the copy only when it read the joined text too.
        val german = "German: Die Generalversammlungsvorbereitungsbe-\nsprechung wurde auf Dienstag verschoben, weil der Raum renoviert wird."
        val joined = answer(german, join = true)
        assertEquals("en", joined.last().done.language, translation(joined))
        assertEquals(
            "[English] German: Die Generalversammlungsvorbereitungsbesprechung wurde auf Dienstag verschoben, weil der Raum renoviert wird.",
            translation(joined),
        )
    }

    @Test
    fun `the form of address reaches a model that takes it`() {
        val request = TranslateRequest.newBuilder().setText("Can you send it?").setTargetLanguage("de")
        fun answer(formality: Formality) = client.translate(request.setFormality(formality).build())
            .collect().asList().await().atMost(Duration.ofSeconds(20)).filter { it.hasText() }.joinToString("") { it.text }
        assertEquals("[German formal] Can you send it?", answer(Formality.FORMALITY_FORMAL))
        assertEquals("[German informal] Can you send it?", answer(Formality.FORMALITY_INFORMAL))
        assertEquals("[German] Can you send it?", answer(Formality.FORMALITY_UNSPECIFIED))
    }

    @Test
    fun `text already in the target goes into the second language, and the summary names the language it is in`() {
        val text = "German: Guten Morgen, wie geht es Ihnen heute am Montag?"
        val request = TranslateRequest.newBuilder().setText(text).setTargetLanguage("de")
        fun call(second: String) = client.translate(request.setSecondLanguage(second).build())
            .collect().asList().await().atMost(Duration.ofSeconds(20))
        val redirected = call("English")
        assertEquals("[English] $text", redirected.filter { it.hasText() }.joinToString("") { it.text })
        assertEquals("en", redirected.last().done.language)
        val plain = call("")
        assertEquals(text, plain.filter { it.hasText() }.joinToString("") { it.text })
        assertEquals("de", plain.last().done.language)
        assertEquals(Status.Code.INVALID_ARGUMENT, failure { call("Klingon") })
    }

    @Test
    fun `the language the model took the text for is told when it is asked for, and only then`() {
        val request = TranslateRequest.newBuilder().setText("Slovak: Dobré ráno, ako sa máte dnes?").setTargetLanguage("de")
        fun done(change: TranslateRequest.Builder.() -> Unit) = client.translate(request.clone().apply(change).build())
            .collect().asList().await().atMost(Duration.ofSeconds(20)).last().done
        assertEquals("sk", done { setDetectSourceLanguage(true) }.sourceLanguage)
        assertEquals("", done {}.sourceLanguage)
        // a source that is given is not detected
        assertEquals("", done { setDetectSourceLanguage(true).setSourceLanguage("sk") }.sourceLanguage)
        // a text that came back as a copy was in the target
        val copied = client.translate(
            TranslateRequest.newBuilder().setText("German: Guten Morgen, wie geht es Ihnen heute am Montag?").setTargetLanguage("de")
                .setSecondLanguage("en").setDetectSourceLanguage(true).build(),
        ).collect().asList().await().atMost(Duration.ofSeconds(20)).last().done
        assertEquals("de", copied.sourceLanguage)
        assertEquals("en", copied.language)
    }

    @Test
    fun `paragraphs are translated one by one and keep the blank line between them, with no line break at the end`() {
        val pieces = translate("Good morning.\n\nThank you.").filter { it.hasText() }.joinToString("") { it.text }
        assertEquals("[German] Good morning.\n\n[German] Thank you.", pieces)
    }

    @Test
    fun `an error of the llama-server ends the call as unavailable`() {
        assertEquals(Status.Code.UNAVAILABLE, failure { translate("this will fail midway") })
    }

    @Test
    fun `an unavailable llama-server is told in the server's words, without its address or its answer`() {
        val description = assertThrows<StatusRuntimeException> { translate("this will fail midway") }.status.description.orEmpty()
        assertEquals("the llama-server failed during the translation", description)
        for (secret in listOf("127.0.0.1", "http", "fell over", "LINGOSMASH")) assertFalse(secret in description, description)
    }

    @Test
    fun `it lists the model's languages and tells what it runs`() {
        val languages = client.listLanguages(ListLanguagesRequest.getDefaultInstance()).await().atMost(Duration.ofSeconds(10)).languagesList
        assertTrue(languages.size > 30, "${languages.size} languages")
        assertTrue(languages.any { it.code == "sk" && it.name == "Slovak" })
        val info = client.getServerInfo(GetServerInfoRequest.getDefaultInstance()).await().atMost(Duration.ofSeconds(10))
        assertEquals("Hy-MT3-7B-IQ2.gguf", info.model)
        assertEquals("hymt3-7b", info.profile)
        assertEquals(false, info.needsSourceLanguage)
        assertEquals(true, info.takesFormality)
        assertEquals(true, info.detectsSourceLanguage)
        assertTrue(info.version.isNotEmpty())
        assertEquals("", info.licence, "it was given none")
    }

    /** A document's text from [pieces]: words, or words and their format; words of null are a thing between them. */
    private fun textOf(vararg pieces: Pair<String?, Int>): FormattedText =
        FormattedText.newBuilder().addAllPieces(pieces.map { (text, format) -> FormattedPiece.newBuilder().setText(text.orEmpty()).setFormat(format).build() }).build()

    private fun document(vararg texts: FormattedText, wishes: TranslateDocumentRequest.Builder.() -> Unit = {}): List<TranslatedText> =
        client.translateDocument(TranslateDocumentRequest.newBuilder().addAllTexts(texts.toList()).setTargetLanguage("de").apply(wishes).build())
            .collect().asList().await().atMost(Duration.ofSeconds(20)).filter { it.hasText() }.map { it.text }

    private fun FormattedText.shown() = piecesList.joinToString("") { if (it.format == 0) it.text else "{${it.format}:${it.text}}" }

    @Test
    fun `a document's texts come back in their order, each with the client's own numbers for its formats`() {
        val answers = document(
            textOf("The annual report" to 0),
            textOf("Pay the " to 0, "full amount" to 7, " today" to 0, null to 3, "." to 0),
        )
        assertEquals(listOf("[German] The annual report", "[German] Pay the {7:full amount} today{3:}."), answers.map { it.translation.shown() })
        assertTrue(answers.all { it.formattingKept && it.complete && !it.tooLong }, "$answers")
        assertTrue(answers.all { it.generatedTokens > 0 }, "$answers")
    }

    @Test
    fun `a document's text is read with the ones before it, those of the request before included`() {
        val question = textOf("What came before?" to 0)
        assertEquals(
            listOf("[German] Dr. Novak called.", "before: Dr. Novak called."),
            document(textOf("Dr. Novak called." to 0), question).map { it.translation.shown() },
        )
        assertEquals("before: Dr. Novak called.", document(question) { addTextsBefore("Dr. Novak called.") }.single().translation.shown())
        assertEquals("before: nothing", document(question) { addTextsBefore("Dr. Novak called.").setNoContext(true) }.single().translation.shown())
    }

    @Test
    fun `empty texts before a document's hide no other`() {
        val answer = document(textOf("What came before?" to 0)) { addTextsBefore("Dr. Novak called.").addAllTextsBefore(List(120_000) { "" }) }
        assertEquals("before: Dr. Novak called.", answer.single().translation.shown())
    }

    @Test
    fun `a document's text that is too long for the model is said to be, and the others are translated`() {
        // the fake's tokens are code points, and its context 4096
        val answers = document(textOf("One." to 0), textOf("x".repeat(5_000) to 0), textOf("Three." to 0))
        assertEquals(listOf(false, true, false), answers.map { it.tooLong })
        assertEquals(listOf("[German] One.", "", "[German] Three."), answers.map { it.translation.shown() })
        val cut = document(textOf("One two three." to 0)) { setMaxTokens(2) }.single()
        assertEquals("[German] One", cut.translation.shown())
        assertFalse(cut.complete, "cut by the request's limit")
    }

    @Test
    fun `what a document's request may not ask is INVALID_ARGUMENT, told without its text`() {
        fun refusal(vararg texts: FormattedText, wishes: TranslateDocumentRequest.Builder.() -> Unit = {}): String {
            val status = assertThrows<StatusRuntimeException> { document(*texts, wishes = wishes) }.status
            assertEquals(Status.Code.INVALID_ARGUMENT, status.code, "$status")
            return status.description.orEmpty()
        }
        assertEquals("there is no text to translate", refusal())
        assertEquals("text 2 has no words", refusal(textOf("One." to 0), textOf(" " to 0, null to 1)))
        for (wrong in listOf(textOf("One" to -1), textOf("One " to 1, "two" to 1), textOf("One" to 0, null to 0))) {
            assertEquals("the formats of text 2 are not numbers from 1 on, each on one piece", refusal(textOf("One." to 0), wrong))
        }
        val long = refusal(textOf("x".repeat(12_000) to 0), textOf("y".repeat(12_000) to 1))
        assertEquals("the texts have 24000 characters, more than 20000: send fewer at once", long)
        assertTrue("unknown target language" in refusal(textOf("One." to 0)) { setTargetLanguage("Klingon") })
        assertTrue("max_tokens" in refusal(textOf("One." to 0)) { setMaxTokens(-1) })
    }
}
