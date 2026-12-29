#include <jni.h>
#include <android/log.h>
#include <llama.h>

#include <atomic>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "AetherLiveTwin"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
std::mutex g_mutex;
std::once_flag g_backend_once;
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
llama_sampler * g_sampler = nullptr;
std::atomic<bool> g_cancelled{false};

void release_locked() {
    if (g_sampler) { llama_sampler_free(g_sampler); g_sampler = nullptr; }
    if (g_context) { llama_free(g_context); g_context = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
}

std::string to_string(JNIEnv * env, jstring value) {
    if (!value) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

jstring make_string(JNIEnv * env, const std::string & value) {
    return env->NewStringUTF(value.c_str());
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_aether_livetwin_runtime_NativeLlamaCppBackend_nativeLoad(
    JNIEnv * env, jobject, jstring model_path, jint context_tokens, jint threads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_locked();
    const std::string path = to_string(env, model_path);
    if (path.empty() || context_tokens < 256 || context_tokens > 1024 || threads < 1 || threads > 4) {
        return make_string(env, "Invalid model path or runtime profile.");
    }

    std::call_once(g_backend_once, [] { llama_backend_init(); });
    auto model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path.c_str(), model_params);
    if (!g_model) {
        return make_string(env, "llama.cpp could not open this GGUF model.");
    }

    auto context_params = llama_context_default_params();
    context_params.n_ctx = static_cast<uint32_t>(context_tokens);
    context_params.n_batch = 128;
    context_params.n_ubatch = 128;
    context_params.n_threads = threads;
    context_params.n_threads_batch = threads;
    context_params.offload_kqv = false;
    g_context = llama_init_from_model(g_model, context_params);
    if (!g_context) {
        release_locked();
        return make_string(env, "Not enough memory to create the inference context.");
    }

    auto sampler_params = llama_sampler_chain_default_params();
    g_sampler = llama_sampler_chain_init(sampler_params);
    if (!g_sampler) {
        release_locked();
        return make_string(env, "Unable to create the token sampler.");
    }
    llama_sampler_chain_add(g_sampler, llama_sampler_init_greedy());
    g_cancelled.store(false);
    return nullptr;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_aether_livetwin_runtime_NativeLlamaCppBackend_nativeGenerate(
    JNIEnv * env, jobject, jstring prompt_value, jint max_new_tokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_cancelled.store(false);
    if (!g_model || !g_context || !g_sampler) return nullptr;
    const std::string prompt = to_string(env, prompt_value);
    if (prompt.empty() || max_new_tokens < 1 || max_new_tokens > 96) return nullptr;

    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    std::vector<llama_token> tokens(prompt.size() + 16);
    int32_t token_count = llama_tokenize(
        vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
        tokens.data(), static_cast<int32_t>(tokens.size()), true, true);
    if (token_count < 0) {
        tokens.resize(static_cast<size_t>(-token_count));
        token_count = llama_tokenize(
            vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
            tokens.data(), static_cast<int32_t>(tokens.size()), true, true);
    }
    if (token_count <= 0 || static_cast<uint32_t>(token_count + max_new_tokens) >= llama_n_ctx(g_context)) return nullptr;
    tokens.resize(static_cast<size_t>(token_count));

    llama_memory_clear(llama_get_memory(g_context), true);
    llama_sampler_reset(g_sampler);
    auto batch = llama_batch_get_one(tokens.data(), token_count);
    if (llama_decode(g_context, batch) != 0) return nullptr;

    std::string output;
    std::vector<char> piece(256);
    for (int i = 0; i < max_new_tokens && !g_cancelled.load(); ++i) {
        const llama_token token = llama_sampler_sample(g_sampler, g_context, -1);
        if (llama_vocab_is_eog(vocab, token)) break;
        const int32_t length = llama_token_to_piece(vocab, token, piece.data(),
            static_cast<int32_t>(piece.size()), 0, true);
        if (length > 0) output.append(piece.data(), static_cast<size_t>(length));
        batch = llama_batch_get_one(const_cast<llama_token *>(&token), 1);
        if (llama_decode(g_context, batch) != 0) break;
    }
    return make_string(env, output);
}

extern "C" JNIEXPORT void JNICALL
Java_com_aether_livetwin_runtime_NativeLlamaCppBackend_nativeCancel(JNIEnv *, jobject) {
    g_cancelled.store(true);
}

extern "C" JNIEXPORT void JNICALL
Java_com_aether_livetwin_runtime_NativeLlamaCppBackend_nativeRelease(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_cancelled.store(true);
    release_locked();
}
