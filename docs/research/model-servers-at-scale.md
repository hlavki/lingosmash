# llama-server, vLLM and SGLang: what runs the model when 10 to 1000 requests arrive at once

December 2026. Read on 20 December 2026: a thesis and three articles that compare the engines, a paper on
llama.cpp's KV cache, the documentation and sources of llama.cpp b13368, vLLM v0.35.0 and SGLang v1.0.0, and
Hy-MT3's model cards and files on Hugging Face. Counted: the two corpora proposed below. Measured, on an
integrated GPU only: llama-server with up to 32 clients, on 21 December 2026. vLLM and SGLang are not measured,
nor is any discrete GPU. This note says what the reading gives, what a second engine would change for
LingoSmash, and how to measure it, so that the plan can be run later and decide.

## The question

The LingoSmash server schedules no inference of its own: a llama-server does, and `Backends` spreads the work
over several of them. When 10 to 1000 translation requests arrive at once, should llama-server keep running
the model, or should vLLM or SGLang?

For now llama-server stays, and nothing is built. The comparisons that were read say that vLLM and SGLang
pull ahead where many sequences share a GPU with memory to spare. The two that show llama.cpp standing still
under load ran it with one slot and with four. None used a translation model, and none ran llama.cpp above
32 requests. Whether the gain is worth a second backend for translations, which are short, is what the plan
measures; "How the numbers decide" states the criterion before the run.

## What is measured so far

`server/README.md`, "Scaling": Hy-MT3 7B Q4_K_M on an Intel Arc B390 integrated GPU with Vulkan, 96 tokens per
request.

| llama-server | Requests at once | Tokens/s in all | Tokens/s per request |
|---|---|---|---|
| `-np 1` | 4 (one after another) | 16.2 | 16.7 |
| `-np 4` | 1 | 15.6 | 16.0 |
| `-np 4` | 4 (in one batch) | 43.3 | 11.7 |

Four slots made 2.7 times the tokens of one, and each request lost a third of its speed. Nothing was run on a
discrete GPU (`app/README.md`, "Not done").

### Measured on 21 December 2026

Through the LingoSmash server, with `server/scripts/load-test.sh`: llama-server b13368 with Vulkan and
Hy-MT3 7B Q4_K_M on the same integrated GPU, 2048 tokens of context a slot. The texts are 32 segments of WMT24++
drawn at random with a fixed seed from English into Slovak, German, Czech and French, 102 tokens each on average
in translation. A closed loop: every client asks again at once. Times are median and 95 %.

| `-np` | Clients | Tokens/s in all | Per request | First word | Whole text | Changed |
|---|---|---|---|---|---|---|
| 4 | 1 | 15.6 | 16.2 | 0.40 s, 0.49 s | 7.4 s, 13.5 s | |
| 4 | 4 | 44.1 | 11.9 | 0.62 s, 1.04 s | 10.0 s, 17.7 s | 2 |
| 4 | 8 | 44.0 | 11.8 | 8.81 s, 14.12 s | 16.8 s, 29.1 s | 4 |
| 4 | 16 | 45.6 | 12.2 | 23.01 s, 30.07 s | 26.3 s, 45.5 s | 4 |
| 8 | 8 | 57.7 | 7.7 | 0.72 s, 2.64 s | 14.9 s, 30.2 s | 3 |
| 8 | 16 | 58.4 | 8.0 | 11.04 s, 17.88 s | 22.3 s, 40.1 s | 4 |
| 8 | 32 | 57.9 | 7.7 | 21.66 s, 45.83 s | 35.3 s, 62.7 s | 1 |
| 16 | 16 | 58.3 | 4.0 | 1.16 s, 6.03 s | 31.0 s, 59.1 s | 5 |
| 16 | 32 | 63.7 | 4.3 | 4.69 s, 32.31 s | 35.0 s, 70.9 s | 4 |

- **This GPU is busy at about eight slots.** Sixteen made as much, up to a tenth more, at half the speed for each
  request. No request failed.
- **Clients beyond the slots add waiting, not speed**: they wait in the llama-server's queue, which has no limit
  and tells nobody how long it is.
- **A translation can change with what else is in the batch**: "Changed" counts the texts, of 32, that were not
  word for word the one made alone with `-np 4`, compared afterwards from the results' files (the script itself
  compares within one run). Ten other wordings of eight texts in all, most of them one word for
  a synonym (*gewaltigen* and *großen*); once a grammatical gender changed (*Die Feueranwenderin* and
  *Der Feueranwender*). Quality was not scored.

This is less than the plan below asks of this computer: each point once, not three times, 32 texts, no `-np 1`,
no open loop, and only through the server, so what the server itself adds was not separated. With 32 texts the
95 % is the second slowest.

## What was read

### Comparisons of the engines

| Source | Setup | Result | What it does not tell |
|---|---|---|---|
| [Liu, bachelor's thesis, Göttingen](https://hps.vi4io.org/_media/research/theses/yining_liu_performance_evaluation_of_llm_inference_engines.pdf), 18 August 2026 | A100 80 GB. vLLM v0.17.0, SGLang v0.5.10, llama.cpp b9115. Six models of 3B to 20B: BF16 for vLLM and SGLang, Q4_K_M for llama.cpp. Prompts of up to 128, up to 512 and of 20,000 tokens, 256 tokens out; 1, 4 and 16 requests at once | vLLM: the lowest time to first token in most settings with 4 and 16 requests. SGLang: the highest throughput with long prompts under load. llama.cpp: the best at one request with short prompts, and 3 to 28 GiB of GPU memory against about 66 (vLLM) and 60 (SGLang), which take a set share of the card when they start; behind them as requests are added | llama-server ran with its default of four slots, so at 16 requests twelve waited. The thesis says so and limits its conclusion on llama.cpp under load to that configuration. Its test without a limit on requests left llama.cpp out |
| [Red Hat, vLLM or llama.cpp](https://developers.redhat.com/articles/2025/09/30/vllm-or-llamacpp-choosing-right-llm-inference-engine-your-use-case), 30 September 2025 | H200. vLLM v0.10.0, llama.cpp b6100. Llama 3.1 8B, BF16 against an F16 GGUF. 1 to 64 users, 300 s each | vLLM's throughput rises with the users; llama.cpp's "remains almost perfectly flat". At the peak vLLM made more than 35 times the requests and more than 44 times the output tokens per second, and llama.cpp's time to first token grew with its queue | The tuning it names is `-ngl 99` and 64 for `--threads` and `--threads-batch`. It names no `--parallel`, whose default in b6100 was 1 (the server's README at that tag). One slot is a queue: this is not llama.cpp's batching |
| [ComputingForGeeks, Ollama vs vLLM vs llama.cpp](https://computingforgeeks.com/ollama-vs-vllm-vs-llama-cpp/), updated 19 December 2026, run in October | RTX 4090 24 GB, L40S 48 GB, RTX 5090 32 GB. vLLM 0.31.0, llama.cpp v0.6.0, Ollama 0.35.1. Qwen3.8-27B in 4 bits for each: a Q4_K_M GGUF of 16.5 GB, an INT4 file of 19.5 GB for vLLM. `llama-server -np 32`, `vllm serve --max-num-seqs 32`. 474 prompt tokens, 256 out, 1 to 32 requests | Tokens/s at 32 requests, vLLM / llama.cpp / Ollama: 300 / 306 / 39 on the 4090, 554 / 241 / 20 on the L40S, 936 / 369 / 74 on the 5090. One request: 54.3 / 49.5 / 39.9 on the 4090. On the 4090 vLLM's KV cache had room for few requests beside the weights. Ollama started its llama-server with `-np 1` for this model | One model, four times the size of ours; nothing above 32 requests; one author's article |
| [Red Hat, Ollama vs. vLLM](https://developers.redhat.com/articles/2025/08/08/ollama-vs-vllm-deep-dive-performance-benchmarking), 8 August 2025 | A100 40 GB. vLLM 0.9.1, Ollama 0.9.2 with `OLLAMA_NUM_PARALLEL=32`. Llama 3.1 8B in 16 bits | At its peak vLLM made 793 tokens/s, Ollama 41 | No llama.cpp of its own |
| [arXiv 2612.02487](https://arxiv.org/abs/2612.02487), 27 November 2026 | llama.cpp's server on Intel and ARM CPUs, models of 1B to 14B | llama.cpp commits its whole KV cache before a request uses it: unchanged, it needed 12.3 times the peak memory of a server changed to commit on first write (Qwen2.5-1.5B, 16k tokens of context per slot), at the same throughput | CPUs only |
| [Towards AI, vLLM vs Ollama vs llama.cpp vs SGLang](https://pub.towardsai.net/vllm-vs-ollama-vs-llama-cpp-vs-sglang-ollama-collapses-to-41-tokens-under-load-8f7a850d1e07) | Not read: it is for members only and answered 403 | The source for "Ollama gets about a third of plain llama.cpp's throughput under load" | The claim stays unconfirmed. The 41 tokens/s of its title are those of Red Hat's article |

Read together:

- **With one slot or four, llama-server queues**, and both studies that show it standing still measured
  that. With 32 slots, in the one comparison that set them, it made five to six times the tokens of one
  request and matched vLLM on a 24 GB card; on the cards with more memory vLLM made 2.3 and 2.5 times as many.
- **None ran llama.cpp above 32 requests**, so nothing read covers 100 to 1000.
- **None is our workload.** The nearest is the thesis's short prompts with 256 tokens out; its result for
  prompts of 20,000 tokens, where SGLang leads, says little about a paragraph and its translation.
- **The weights differ in each of them**: 4 bits against 16, or two kinds of 4 bits. No source separates the
  engine from the weights.

### How each engine batches and holds the KV cache, and what it needs

From the projects' own documentation and sources at the versions named: llama.cpp
[b13368](https://github.com/ggml-org/llama.cpp/blob/b13368/tools/server/README.md) (16 December 2026, the
repository's pin), vLLM [v0.35.0](https://github.com/vllm-project/vllm/tree/v0.35.0/docs) (8 December 2026),
SGLang [v1.0.0](https://github.com/sgl-project/sglang/tree/v1.0.0/docs/docs) (4 December 2026).

| | llama-server | vLLM | SGLang |
|---|---|---|---|
| Batching | Continuous batching (`-cb`, on): each step computes the next token of every slot under way. A request beyond the `-np` slots waits | Continuous batching: up to `--max-num-seqs` sequences run together (by default 256, or 1024 on a card of 70 GiB or more that is not an A100), the rest wait. When the KV cache runs out, a request is preempted and computed again later | Continuous batching: up to `--max-running-requests`. It admits a request by the KV pool and the request's token limit (`--schedule-conservativeness`) and retracts requests when the pool is full |
| KV cache | A context of `-c` tokens, reserved at start and divided among the slots; with `--kv-unified` one pool the slots share, `--kv-unified-per-slot` limiting each. Without `-np`: 4 slots and the shared pool | A pool sized at start and handed out in blocks as sequences grow. On CUDA and ROCm it is all the memory left free after warm-up (`--gpu-memory-utilization` is 1.0 there) | A pool sized at start: `--mem-fraction-static` is the share of the GPU's memory for the weights and the pool |
| Reuse of an earlier prompt | `cache_prompt`, per slot; core turns it off | Prefix caching, on by default (`--no-enable-prefix-caching`) | The radix cache, on by default (`--disable-radix-cache`) |
| Sampling when the request names none | llama.cpp's defaults | The model's `generation_config.json`, unless `--generation-config vllm` | The model's `generation_config.json`, unless `--sampling-defaults openai` |
| The same text whatever shares the batch | Not promised: by its README the logits "are not guaranteed to be bit-for-bit identical for different batch sizes", depending on the backend | Not by default: "does not guarantee the reproducibility of the results by default, for the sake of performance". Batch invariance (`VLLM_BATCH_INVARIANT=1`) is in beta | Nothing found either way |
| Runs on | CPUs; Vulkan, CUDA, ROCm, SYCL, Metal and OpenVINO, each a prebuilt archive of the release | CUDA (compute capability 7.5 or higher), ROCm 6.3 or above, Intel GPUs ("basic model inference and serving"), CPUs | NVIDIA and AMD GPUs, Intel GPUs from source, and others |
| Weights | GGUF: the app's files | safetensors: BF16, FP8 and others. GGUF through a plugin, "highly experimental and under-optimized" | safetensors: BF16, FP8 and others. GGUF is in its table of quantizations; not looked at further |
| To install | The CUDA 13.5 archive, 228 MB, and its CUDA runtime, 444 MB. `ghcr.io/ggml-org/llama.cpp:server-cuda`, as it was on 20 December: 2.7 GB compressed | `vllm/vllm-openai:v0.35.0`: 10.0 GB compressed | `lmsysorg/sglang:v1.0.0`: 16.2 GB compressed |

Hy-MT3's cards on Hugging Face (read: [7B](https://huggingface.co/tencent/Hy-MT3-7B), its FP8 files, 1.8B
and 30B-A3B) each give a command for transformers 5.6.0 or later, for vLLM and for SGLang, the two built from
source: `vllm serve tencent/Hy-MT3-7B --tensor-parallel-size 1` and
`python3 -m sglang.launch_server --model tencent/Hy-MT3-7B --tp 1`. The
[README on GitHub](https://github.com/Tencent-Hunyuan/Hy-MT3) shows them for the 30B-A3B only. The 7B and the
1.8B are `HunYuanDenseV1ForCausalLM` and the 30B-A3B is `HYV3ForCausalLM`; vLLM v0.35.0 lists both classes
among its supported models and SGLang v1.0.0 has both in `python/sglang/srt/models`, neither with Hy-MT3 by
name. That the releases run Hy-MT3 without a build from source is likely and not confirmed.

### What that should mean between 10 and 1000 requests

An expectation, from arithmetic and from the table above, not a measurement.

The KV cache of Hy-MT3 7B takes 128 KiB per token of context: 32 layers, 8 key-value heads of 128 numbers,
keys and values, 2 bytes each (`config.json`; all three engines keep it in 16-bit floats unless told
otherwise). The 1.8B takes 64 KiB. A slot of 2048 tokens, the size `server/README.md` advises, is 256 MiB.

| On a 24 GB card | Weights | Left for the KV cache, before working memory | That is |
|---|---|---|---|
| llama-server, Q4_K_M | 5.1 GB | about 19 GiB | fewer than 80 slots of 2048 tokens, or about 157,000 tokens in a shared pool |
| vLLM or SGLang, FP8 | 8.0 GB | about 16 GiB | about 135,000 tokens |
| vLLM or SGLang, BF16 | 15.0 GB | about 10 GiB | about 82,000 tokens |

- **At 10 requests** everything fits everywhere. What differs is the speed of a batch of ten, and llama-server
  needs `-np` raised to at least ten: with its four slots, six wait.
- **At 32 to 100** all three fit on 24 GB, llama-server only with the shared pool (`--kv-unified`) or with
  smaller slots: 100 slots of 2048 tokens are 25 GiB. This is the range where the one comparison with slots
  found the engines equal on 24 GB and vLLM ahead by 2.3 to 2.5 times with memory to spare.
- **At 300 to 1000** memory decides before speed does. A thousand paragraphs with their context and
  translations, if each holds some 450 tokens (to be counted on the corpus), are 55 GiB of KV cache for the
  7B: a card of the 80 GB class, on any engine. vLLM and SGLang are built for that many sequences (SGLang's
  tuning guide shows a log with 233 running requests); whether llama-server takes `-np` in the hundreds is
  not known.

Translations are short, so most of a request's time is the tokens it writes, not its prompt: the throughput
of a full batch counts, and the time to first token is mostly the wait for a place in it.

## What differs for LingoSmash

### The weights are not the app's

The app pins GGUF files (`KnownModel`): Hy-MT3 7B and 1.8B as Q4_K_M from Tencent's GGUF repositories. vLLM
and SGLang are built for safetensors: Tencent's BF16 files, or its FP8 files (compressed-tensors: the weights
and the inputs of the linear layers in 8-bit floats, `lm_head` left out).

Other weights compute other numbers, and greedy decoding turns a small difference into another word.
`app/README.md` records that for one file on two devices: the quick-start sentence begins *Schôdza bola
presunutá* on the GPU and *Zasadnutie bolo presunuté* on the CPU. So through vLLM or SGLang the same sentence
no longer comes out word for word as in the app. Today the build requires the opposite: `linux-smoke` in
`.github/workflows/app.yml` fails unless a llama-server of the same llama.cpp release gives the same text as
the model in the app's process, and `server/README.md` records that the server gave the same German as
`lingosmash --server`.

FP8 and BF16 are nearer to the model as it was trained than Q4_K_M, so the translations should be no worse.
That is an expectation: the plan measures it. One more thing to record there: where a GPU has no kernel for
8-bit activations, vLLM runs an FP8 file with a weight-only kernel instead (unless
`VLLM_STRICT_QUANT_SCHEME=1`), so the same file can compute differently on two cards.

### The same text, the same translation

`desktop-translators.md` kept greedy decoding because it is deterministic. With several requests in one batch
that is no longer sure on any of the three. vLLM says so: what else is in the batch can change a result,
unless batch invariance is on, and then only "on the same hardware and the same vLLM version". llama.cpp
does not promise the same numbers for different batch sizes either, which is why core already turns off the
reuse of an earlier prompt on llama-server. Four slots do change a word of ours now and then ("Measured on
21 December 2026"). The plan counts, for every engine, the translations that differ between a request alone and the
same request under load.

### The server's code

Core's `Generator` is what continues a prompt, and the server has one: `LlamaServer`. A second backend is a
second `Generator`, and something in place of what `Backends` and `LlamaServerBackend` read from `/props`.
Certain is what the engines' sources and documentation say at the versions above; to check is what only a
run tells.

| What the server does today | vLLM | SGLang | Certain, and to check |
|---|---|---|---|
| Sends the prompt as tokens: `/completion` with `prompt` as an array of ids | `/v1/completions` takes `prompt` as a list of ids. `/inference/v1/generate` takes `token_ids` and can return text, with `--enable-scale-out` | `/generate` takes `input_ids`; `/v1/completions` takes a list of ids | Certain. To check: that nothing is added in front of the ids. llama-server's own `/v1/completions` takes ids too (read in its source; its README does not say) |
| Tokenizes the text without special tokens (`/tokenize`, `parse_special` false), so that a text cannot pose as the model's own markers | `/tokenize` takes `prompt` and `add_special_tokens` | `/tokenize` takes `prompt` and `add_special_tokens` | Certain: neither has such a field. To check: what each makes of `<\|extra_0\|>` inside a text. If it becomes the control token, the text must be tokenized elsewhere, and where is a design's question |
| Reads the stream: `data:` lines with `content`, then `stop`, `stop_type` and `tokens_predicted` | OpenAI's stream: `choices[0].text`, `finish_reason`, the token counts in a last piece when asked for, `data: [DONE]` | `/generate`: each piece carries the whole text so far (pieces with `--incremental-streaming-output`), `meta_info`, `data: [DONE]` | Certain: a reader of its own for each. To check: whole characters in every piece, and how a limit is told from an end |
| Asks for greedy: `temperature` 0, `top_k` 1, `repeat_penalty` 1.0 | The same by its names; `repetition_penalty` 1.0 must be said | The same by its names | Certain: Hy-MT3 7B's `generation_config.json` has sampling on, temperature 0.7 and `repetition_penalty` 1.05, and both engines take their defaults from it |
| Tells the model from its chat template (`/props`, `Profile.detect`) | No `/props`. `/v1/models` names the model as it is served; `/tokenizer_info` only with `--enable-tokenizer-info-endpoint` | `/get_model_info`: `model_path`, `model_type`, `architectures` | Certain: no template to read as today. A design decides between the model's name and a setting |
| Knows the context of one request (`/props`: `-c` divided by `-np`) | `--max-model-len` | `--context-length` | To check: where each tells it over HTTP |
| Counts slots (`/props`, `total_slots`) for "half the slots" and for the least busy llama-server | No slots: `--max-num-seqs`. `/load` tells the requests under way | No slots: `--max-running-requests`. `/server_info`, and `sglang:num_running_reqs` in `/metrics` | Certain: no slots. `Backends` counts its own requests under way, which needs none; what it divides by, and the default of `parallel-paragraphs`, need another number |
| Stops an answer by closing the connection | | | To check for both |

Besides the code: a fake of each engine beside `FakeLlamaServer`, read from the real one as that was, and a
translation through the real engine in `.github/workflows/server.yml`, which today starts a llama-server on
the runner's CPU. Whether vLLM or SGLang can do that on a runner without a GPU is to check.

### Weighed and refused

- **llama.cpp in the server's process, through FFM, as in the app.** Three reasons. The batching that made 2.7
  times the tokens is llama-server's, not the library's: a context per request on one model (the context pool
  of `server/README.md`) gives each its own KV cache and buffers, and the GPU computes them one after another;
  to keep the batch, the server would have to do what `tools/server/server-context.cpp` does (7,336 lines at
  b13368) and follow it at every bump. A crash in native code takes the process with it (`app/README.md`:
  misuse of the C API "aborts the whole JVM"): here that is the gRPC server with its keys and limits, while a
  llama-server crashes alone and `Backends` leaves it out. And llama.cpp's builds for each GPU would ship with
  the server, whose image is a JRE today; llama.cpp publishes its server per backend already. What FFM would
  save is HTTP on one computer, and the plan's second layer measures what that costs.
- **Ollama.** By ComputingForGeeks' account it starts a llama-server of its own, so at best it is as fast as
  what it wraps, and under load it was measured far slower twice (the table above: 39 tokens/s against 306,
  and 41 against vLLM's 793). Its API takes a prompt as text only, formatted or `raw`, and has no tokenizer to
  ask ([`docs/api.md`](https://github.com/ollama/ollama/blob/main/docs/api.md), 20 December 2026): core's
  prompts as tokens could not be sent.
- **TensorRT-LLM.** For NVIDIA GPUs; its [README](https://github.com/NVIDIA/TensorRT-LLM) names no Tencent
  model, and Hy-MT3's cards do not name it. Possible later if that changes.

Not looked at: other servers (TGI, LMDeploy) and TranslateGemma on any of these.

## The measurement plan

### Hardware

- **A CUDA GPU of the 24 GB class** (such as an RTX 4090): what one strong computer in a network has. All
  four sets of weights of the 7B fit; with BF16 the KV cache is the tight part.
- **A CUDA GPU of the 80 GB class** (such as an A100 or H100 with 80 GB): for 300 and 1000 requests, which by
  the arithmetic above do not fit on 24 GB with the 7B, and to see the engines where memory does not decide.
- **The Intel Arc B390 here, with Vulkan**, for the low end: llama-server only, `-np` 1, 4, 8 and 16 at 1, 4,
  10 and 32 requests, extending the README's table. vLLM on an integrated Intel GPU is not confirmed.

The load generator runs on the same computer, as in the thesis, on cores of its own; its CPU time is
recorded, and a point where it kept more than 70 % of its cores busy is not believed. The grid below is about
30 hours on each of the two cards, and as much again to set up: an estimate from the run times below; no
prices were looked up. Who provides the cards is an open question, the first of those at the end.

### Engines, versions and settings

| Engine | Version | Settings tried |
|---|---|---|
| llama-server | b13368 (7b923e6), the release's own `llama-b13368-bin-ubuntu-cuda-13.5-x64.tar.gz` (or `-cuda-12.8-`, by the card's driver) with its `cudart-` archive, checked by SHA-256; on the Arc the Vulkan archive `app/get-llama.sh` pins | `-np` 4, 16, 32, 64, 128 and as many as the requests where memory allows; `-c` as `-np` times 2048, against `--kv-unified` with `--kv-unified-per-slot 2048`; `-b` and `-ub` (2048 and 512 by default, `-ub 2048`); `--threads-http` for as many connections as the load. Always `-ngl all` and a `-c` of ours, so that `--fit` changes nothing unseen |
| vLLM | v0.35.0; if it does not load Hy-MT3, `main` of the day (140918c on 20 December), the commit recorded | `--max-num-seqs` 256, 512 and 1024; `--max-model-len` 2048 and 8192; `--gpu-memory-utilization` left alone and 0.9; `VLLM_BATCH_INVARIANT=1` once, for what it costs. Always `--generation-config vllm` |
| SGLang | v1.0.0; if it does not load Hy-MT3, `main` of the day (754bf0f on 20 December), the commit recorded | `--max-running-requests` 256, 512 and 1024; `--mem-fraction-static`; `--context-length` 2048 and 8192; `--schedule-conservativeness` (our token limit is 8 times the text and an answer is about as long as the text: the case its tuning guide names). Always `--sampling-defaults openai` |

The budget is the same for each engine and each set of weights: its defaults and at most eight other
settings, one run each at 100 requests on the 24 GB card. The best one without errors goes through the
whole grid; the defaults go through 1, 10 and 100 and are always reported beside it.

- **Defaults** are the model and the port, and for vLLM and SGLang the context: Hy-MT3's files give the model
  262,144 positions (`config.json`, `tokenizer_config.json`) where its card says a context of 8192. SGLang
  takes the context from `config.json` unless told, and vLLM is expected to; llama-server fits its own to
  the memory (`--fit`).
- **In the main runs no engine reuses an earlier prompt**, as core has it on llama-server (`cache_prompt`
  false, `--no-enable-prefix-caching`, `--disable-radix-cache`): a server does not see the same text twice,
  and a long run repeats the corpus. The runs with defaults keep the engines' reuse and say so.

### Models

| Model | llama-server | vLLM and SGLang |
|---|---|---|
| Hy-MT3 7B | `Hy-MT3-7B-Q4_K_M.gguf`, the app's file (5.1 GB, `KnownModel`), and `Hy-MT3-7B-Q8_0.gguf` from the same revision (8.7 GB, SHA-256 f116ef733c802630375183ba5f6c8f92506f2d354ed708f5b2b9efb7cf621849) | `tencent/Hy-MT3-7B-FP8` (8.0 GB, revision 890a023b5ab94a5be510892d68ea2de81865fffd) and `tencent/Hy-MT3-7B` (BF16, 15.0 GB, revision 769b1a2c00af445807aa1b623a43f21549b9feae) |
| Hy-MT3 1.8B, a second point | `Hy-MT3-1.8B-Q4_K_M.gguf`, the app's file (1.3 GB) | `tencent/Hy-MT3-1.8B-FP8` (2.0 GB, revision dbb191678ccb915dffcb1405d25429706ebe2895) |

Q8_0 is there because it is the GGUF of FP8's size: it separates the engine from the weights. The 1.8B runs
the closed loop only. The 30B-A3B (BF16: 60 GB) is out unless the owner wants it: the app does not offer it
and core has no `Profile` for it. All are Apache-2.0 by their cards.

### Workload

- **The prompts are core's.** Each request of the engine layer is one paragraph's prompt as `Translator`
  makes it (`Translator.prompt`), with the paragraphs before as its background (the server's default), the
  token limit of the server (8 times the paragraph's tokens, at least 128), greedy. The ids are made once
  per model with a llama-server b13368 and kept in a file with its SHA-256; every engine gets the same ids.
- **Checked before any timing**: that the engines' own `/tokenize` gives the same ids for the same parts
  (the differences counted; llama-server's ids are sent either way); that `/detokenize` gives the text back;
  that the Q4_K_M and Q8_0 files have one vocabulary; and that all three end an answer at the same token
  (`generation_config.json` names two end tokens for the 7B), or their token counts cannot be compared.
- **A public parallel corpus, never anyone's own text**, among the eight languages the window speaks, all of
  which Hy-MT3 translates:

  | Corpus | Licence | Pairs | What it gives |
  |---|---|---|---|
  | [WMT24++](https://huggingface.co/datasets/google/wmt24pp), revision fd7405c06494bc66a57b25f55d217a72f96e60dc | Apache-2.0 | English into Slovak, German, Czech and French | Posts, news, speech and literature in paragraphs, with post-edited references, the paragraphs of one document in order. `en-sk_SK.jsonl`: 960 usable rows in 170 documents; by the words of the source 202 short strings (up to 8), 444 sentences (9 to 40) and 314 paragraphs (41 to 176) |
  | [FLORES-200](https://github.com/facebookresearch/flores/tree/main/flores200), devtest | CC BY-SA 4.0 | Slovak and German into English, German and Czech into Slovak | 1012 sentences of 281 articles in every language (English: 7 to 60 words, median 21). As paragraphs, the sentences of one article joined: 231 articles have three or more (38 to 177 words, median 82). No short strings |

  Both are downloaded and checked, not committed: FLORES-200's archive
  (`https://dl.fbaipublicfiles.com/nllb/flores200_dataset.tar.gz`, 25,585,843 bytes) has the SHA-256
  b8b0b76783024b85797e5cc75064eb83fc5288b41e9654dabc7be6ae944011f6, and `en-sk_SK.jsonl` (915,685 bytes)
  dc4b5e84e7bbb3a0ddd31846c83be2214456f5f3637a3301b1d762396a9bb98f; the other three files get theirs when
  they are fetched at that revision.
- **Two mixes.** All pairs and lengths drawn at random with a fixed seed, in the corpus's own proportions;
  and each of the three lengths alone, at 100 requests. The prompt and answer tokens of each length are
  counted and reported: the three classes are by words, and the engines count tokens.

### Load

- **Closed loop**: 1, 10, 32, 100, 300 and 1000 requests under way at all times, each followed by the next at
  once. 30 s of warm-up are thrown away, then 150 s are measured, or as long as five times the requests
  under way take to finish, up to 600 s. Each point three times; the median is reported, with the lowest and
  the highest.
- **Open loop**: requests arrive at random (Poisson) at a rate of their own, whatever is still under way.
  The rate starts at a quarter of the closed loop's best requests per second and rises by another quarter of
  it every 120 s. It has saturated when fewer than 95 % of a step's requests are done within it, or when the
  step misses the bound of "How the numbers decide"; the last rate before that is the result.
- A request that fails, or sends nothing for 120 s (when core gives an answer up), is counted as an error or
  a timeout and never left out.

### Two layers

- **The engine alone.** The load generator speaks to it directly: llama-server's `/completion` as
  `LlamaServer` does, vLLM's `/v1/completions` with the ids as `prompt`, SGLang's `/generate` with
  `input_ids`.
- **Through the LingoSmash server**, in front of llama-server, which is what exists: `Translate` over gRPC
  with one paragraph, and with a whole document, whose paragraphs `LlamaServerBackend` translates at the same
  time (`parallel-paragraphs`: its default of half the slots, and all of them). The difference from the
  first layer is what the server adds: for every paragraph a new connection, `/props` and several
  `/tokenize` calls before `/completion`, and a worker thread for every call. Two settings decide what is
  measured there and are recorded: `LINGOSMASH_RATE_LIMIT_PER_MINUTE=0`, or the limit answers after a burst
  of 60, and Quarkus's worker pool (`quarkus.thread-pool.max-threads`, by default the greater of 200 and
  8 times the processors), which is expected to hold back the points at 300 and 1000.

### What is measured

| | How |
|---|---|
| Tokens/s in all, requests/s | Output tokens and requests finished in the measured time, by the engine's own count of tokens, checked once against llama-server's `/tokenize` |
| Time to first token | From sending the request to the first piece of text; p50, p95 and p99 |
| Time per output token | From the first piece to the last, divided by the tokens after the first; p50, p95 and p99 |
| End-to-end time | From sending the request to the last piece; p50, p95 and p99 |
| Errors and timeouts | Counted, by kind |
| GPU memory | The highest of `nvidia-smi --query-gpu=memory.used` taken every second, and what the engine reserved at start |
| Start time | From starting the process to its first healthy answer (`/health`) and to the first token of a translation: the model's load and, on vLLM and SGLang, compiling and capturing CUDA graphs. With empty caches and again. `vllm bench startup` does the same for vLLM, as a check |
| Size | The archive or image, and the weights |
| Word for word | The share of translations identical to those of llama-server b13368 with the app's Q4_K_M file, one request at a time, on the same GPU; and for every engine, the share identical between a request alone and under load (600 prompts) |
| Quality | chrF++ against the references, by pair and by length, with [sacrebleu](https://github.com/mjpost/sacrebleu) 2.6.0 (`-m chrf --chrf-word-order 2`, its signature recorded), and its paired bootstrap test (`--paired-bs`) between the app's file and every other set of weights; 300 prompts per pair, in equal parts of the lengths its corpus has |

chrF++ compares characters and words with a reference: it needs no tokenizer and no second model, and suits
languages with many word forms, Slovak among them. It can miss a difference a reader would see. A learned
metric (COMET) follows readers more closely and needs a GPU, a Python stack and a model whose licence is to
check; it is worth the effort only where chrF++ shows a difference.

### The load generator

`vllm bench serve` and SGLang's `python -m sglang.benchmark.serving` are the existing clients, and neither
does what the plan needs:

- **Neither sends our ids.** `vllm bench serve --dataset-name custom` reads a JSONL of `prompt` strings.
  SGLang's `--tokenize-prompt` sends ids to `--backend sglang` only, and its custom dataset refuses the
  option. Sent as strings, the markers of core's prompts go through each engine's own tokenizer, the thing
  core's prompts as tokens avoid.
- **Neither speaks to the LingoSmash server**, so the second layer needs a client of ours anyway.
  llama-server they reach as an OpenAI server (`vllm bench serve --backend openai --endpoint
  /v1/completions`), not by the `/completion` core uses.
- **SGLang's client ignores the end of an answer** unless told not to (`--disable-ignore-eos`); a
  translation's length is its own.

Recommended: a small load generator of ours in Kotlin, in the server module's test sources, so that it is in
no jar and no image, started by a script beside `server/scripts/end-to-end.sh` and skipped by a normal
`./mvnw verify`. It uses core's `Translator` for the prompts, the JDK's HTTP client as `LlamaServer` does,
virtual threads as `LlamaServerBackend` does, and the gRPC classes the module already generates: no new
dependency and no new language. sacrebleu is run from outside the repository, and nothing of Python is
committed. As a check on our own client, one point per engine is repeated with `vllm bench serve` and the
prompts as strings: where the two differ by more than a tenth in tokens/s, ours is looked at before any
number is believed. A new tool in the repository is the owner's call (`CLAUDE.md`, "Ask first"); the
question is below.

### What is recorded, and where the results go

With every run: the engine's version and commit and its whole command line, and the LingoSmash server's
settings; the weights' file, revision and SHA-256; the GPU, its memory, driver and CUDA version, its power
limit, temperature and clocks at the start and the end (`nvidia-smi -q`), so that a throttled run is seen;
the computer or the rented instance, its CPU, memory and kernel; the load generator's commit, its seed and
the clock it timed with; the date. The load generator writes times and counts, and the translations of the
public corpus for the quality columns.

The results go into this note, each run as a section with its date, as `desktop-translators.md` has them;
"Scaling" in `server/README.md` changes in the same commit where its advice does.

## How the numbers decide

Stated before the run, to be confirmed by the owner (below):

- **The bound of a usable answer**: a p95 time to first token of at most 2 s, and a p95 time per output token
  of at most 100 ms: 10 tokens/s for one request, about what four slots gave each request on the integrated
  GPU (11.7).
- **A second backend is worth a design note** when, on the 24 GB card, at 100 requests of the mixed
  workload, vLLM or SGLang with its best weights and settings makes at least twice the tokens/s of
  llama-server with its best, at an equal or better p95 end-to-end time, within the bound, with no more
  errors, and with a chrF++ that is not lower than the app's file by more than 1 point on any pair nor lower
  overall by the paired test.
- **Otherwise the server stays with llama-server** and scales by more slots and then more llama-servers,
  which it does already, and "Scaling" gets the settings that were best.

Twice, because a second backend is not a faster llama-server: it is a second `Generator` with its fake and
its tests, translations that no longer match the app's word for word, and perhaps not the same from one
moment to the next. What it costs to run is weighed with the factor: a build from source or a release, the
start time, an image of 10 or 16 GB against 2.7, a Python stack beside the JVM, and NVIDIA or AMD GPUs, while
llama-server also serves the Vulkan and CPU computers the server runs on today. So a second backend would be
an addition for large installations, never a replacement. The points at 10 and 32 are reported for that
reason: where llama-server is as good there, the small installation keeps its one engine.

## Questions for the owner

1. **The GPU, and who pays for it.** Recommended: rent by the hour, the 24 GB card first, since the criterion
   is decided there. The 80 GB card only if the 24 GB results come near the criterion, or if 300 and 1000
   requests are wanted for their own sake. About 30 hours of each, and as much again to set up.
2. **The corpus.** Recommended: WMT24++ for English into Slovak, German, Czech and French, and FLORES-200's
   devtest for Slovak and German into English and German and Czech into Slovak; downloaded and checked by
   SHA-256, never committed.
3. **Is the 30B-A3B in scope?** Recommended: no. The app does not offer it, core has no profile for it, and
   its BF16 weights need the 80 GB card. Whether LingoSmash wants that model is a question before the one
   about its engine.
4. **The load generator.** Recommended: ours, in Kotlin, in the server module's test sources, with a script
   beside `end-to-end.sh`; `vllm bench serve` as a check of it, sacrebleu from outside the repository. Agreed on
   21 December 2026 and built for the layer through the LingoSmash server: `LoadGenerator`, `load-test.sh`.
5. **The criterion's numbers.** Recommended as stated: twice the tokens/s at 100 requests on 24 GB, an equal
   or better p95, chrF++ within 1 point, a first token within 2 s and 10 tokens/s per request at p95.
6. **May a server's translation differ from the app's?** A second backend's would, word for word, and under
   load perhaps from one moment to the next. Recommended: decide after the run has counted how often, and
   say it in `server/README.md` if such a backend is ever built.

## Not confirmed

- That "Ollama gets a third of plain llama.cpp's throughput": its source could not be read.
- That vLLM v0.35.0 and SGLang v1.0.0 as released load Hy-MT3 7B and 1.8B and their FP8 files, and with
  which kernel the FP8 files run on each card.
- That the tokenizer the two engines load gives the ids of the GGUF files' vocabulary, and what their
  `/tokenize` makes of a marker inside a text.
- That llama-server takes `-np` in the hundreds.
- How often an answer of SGLang changes with what else is in the batch, and one of llama-server on another GPU.
- That vLLM's Intel build runs on the Arc B390.
- ComputingForGeeks' numbers are one author's and were taken as published.
