package eu.hlavki.lingosmash

import org.json.JSONArray
import org.json.JSONObject

/**
 * One golden translation from `oracle.json`: a prompt, its token ids and the text that the pinned
 * llama.cpp tools (llama-tokenize, llama-completion) produced for it with greedy sampling on the CPU.
 */
class OracleEntry(json: JSONObject) {
    val id: String = json.getString("id")
    val modelFile: String = json.getString("model_file")
    val profile: Profile = Profile.byId(json.getString("profile"))!!
    val source: Language = profile.languages.resolve(json.getString("src_lang"))
    val target: Language = profile.languages.resolve(json.getString("tgt_lang"))
    val text: String = json.getString("text")
    val rawPrompt: String = json.getString("raw_prompt")
    val promptTokenIds: List<Int> = json.getJSONArray("prompt_token_ids").map { it as Int }
    val expectedOutput: String = json.getString("expected_output")

    // The output depends on these, down to single words.
    val threads: Int = json.getJSONObject("decode").getInt("threads")
    val contextSize: Int = json.getJSONObject("decode").getInt("n_ctx")
}

object Oracle {
    val entries: List<OracleEntry> =
        JSONArray(Oracle::class.java.getResource("/oracle.json")!!.readText()).map { OracleEntry(it as JSONObject) }
}
