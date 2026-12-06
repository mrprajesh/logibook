// JNI bridge for app.logibook.voice.WhisperLib. Audio in: 16 kHz mono float PCM. Text out.
#include <jni.h>
#include <android/log.h>
#include <string>
#include "whisper.h"

#define TAG "LogiWhisper"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jlong JNICALL
Java_app_logibook_voice_WhisperLib_initContext(JNIEnv *env, jobject, jstring model_path) {
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    whisper_context *ctx = whisper_init_from_file_with_params(path, cparams);
    LOGI("init %s -> %p", path, ctx);
    env->ReleaseStringUTFChars(model_path, path);
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT void JNICALL
Java_app_logibook_voice_WhisperLib_freeContext(JNIEnv *, jobject, jlong ptr) {
    whisper_free(reinterpret_cast<whisper_context *>(ptr));
}

JNIEXPORT jstring JNICALL
Java_app_logibook_voice_WhisperLib_transcribe(JNIEnv *env, jobject, jlong ptr, jfloatArray audio,
                                              jint threads, jstring prompt) {
    auto *ctx = reinterpret_cast<whisper_context *>(ptr);
    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;
    params.translate = false;
    params.language = "en";
    params.n_threads = threads;
    params.no_context = true;
    params.single_segment = false;
    params.suppress_blank = true;

    const char *prompt_chars = prompt ? env->GetStringUTFChars(prompt, nullptr) : nullptr;
    params.initial_prompt = prompt_chars;

    jfloat *samples = env->GetFloatArrayElements(audio, nullptr);
    const jsize n = env->GetArrayLength(audio);
    const int rc = whisper_full(ctx, params, samples, n);
    env->ReleaseFloatArrayElements(audio, samples, JNI_ABORT);
    if (prompt_chars) env->ReleaseStringUTFChars(prompt, prompt_chars);
    if (rc != 0) return nullptr;

    std::string text;
    const int segments = whisper_full_n_segments(ctx);
    for (int i = 0; i < segments; ++i) text += whisper_full_get_segment_text(ctx, i);
    return env->NewStringUTF(text.c_str());
}

JNIEXPORT jstring JNICALL
Java_app_logibook_voice_WhisperLib_systemInfo(JNIEnv *env, jobject) {
    return env->NewStringUTF(whisper_print_system_info());
}

}
