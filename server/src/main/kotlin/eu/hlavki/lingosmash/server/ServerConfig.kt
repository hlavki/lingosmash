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

    interface LlamaServer {
        /** The llama-server that translates, e.g. http://localhost:8080. */
        fun url(): URI

        /** Its `--api-key`, sent as a bearer token. */
        fun apiKey(): Optional<String>

        /** The most tokens one translation may generate. */
        @WithDefault("2048")
        fun maxTokens(): Int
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
}
