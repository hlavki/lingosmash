package eu.hlavki.lingosmash.server

import io.smallrye.config.ConfigMapping
import io.smallrye.config.WithDefault
import java.net.URI
import java.util.Optional

/** `lingosmash.*` of application.properties (or the environment: LINGOSMASH_LLAMA_SERVER_URL, ...). */
@ConfigMapping(prefix = "lingosmash")
interface ServerConfig {
    fun llamaServer(): LlamaServer

    fun auth(): Auth

    fun rateLimit(): RateLimit

    fun queue(): Queue

    /** The licence of LingoSmash Enterprise that the clients check, given to them as it is; none: no word of one. */
    fun licence(): Optional<String>

    interface LlamaServer {
        /**
         * The llama-servers that translate, comma-separated, e.g. http://localhost:8080: a request goes to the
         * least busy one (its requests under way per slot, `-np`). They must run the same model.
         */
        fun url(): List<URI>

        /**
         * How many paragraphs of one text are translated at the same time, on as many slots; 0: half the slots
         * of the llama-servers that are up, at least 1.
         */
        @WithDefault("0")
        fun parallelParagraphs(): Int

        /** Its `--api-key`, sent as a bearer token. */
        fun apiKey(): Optional<String>
    }

    interface Auth {
        /** The keys clients may send; none: every client may call. */
        fun apiKeys(): Optional<List<String>>
    }

    interface RateLimit {
        /** Requests per minute and caller; 0: no limit. */
        @WithDefault("60")
        fun perMinute(): Int
    }

    interface Queue {
        /** A request that would wait longer than this for its first words is refused as busy; 0: none is. */
        @WithDefault("30")
        fun maxWaitSeconds(): Int
    }
}
