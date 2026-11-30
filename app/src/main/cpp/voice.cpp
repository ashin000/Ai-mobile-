#include <jni.h>
#include <whisper.h>
#include <string>
#include <vector>
extern "C" JNIEXPORT jlong JNICALL Java_dev_aura_voice_OfflineEar_open(JNIEnv *env,jobject,jstring path) {
    const char *name = env->GetStringUTFChars(path,nullptr);
    auto params = whisper_context_default_params();
    params.use_gpu = false;
    auto ctx = whisper_init_from_file_with_params(name,params);
    env->ReleaseStringUTFChars(path,name);
    return reinterpret_cast<jlong>(ctx);
}
extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_aura_voice_OfflineEar_decode(JNIEnv *env,jobject,jlong ptr,jshortArray audio,jboolean translate) {
    auto ctx = reinterpret_cast<whisper_context*>(ptr);
    auto n = env->GetArrayLength(audio);
    std::vector<jshort> raw(n);
    env->GetShortArrayRegion(audio,0,n,raw.data());
    std::vector<float> samples(n);
    for(int i=0;i<n;++i) samples[i]=raw[i]/32768.f;
    auto p=whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.language="auto"; p.translate=translate; p.no_context=true; p.no_timestamps=true;
    p.print_progress=false; p.print_realtime=false; p.print_timestamps=false; p.n_threads=3;
    std::string text;
    if(whisper_full(ctx,p,samples.data(),n)==0) {
        for(int i=0;i<whisper_full_n_segments(ctx);++i) text+=whisper_full_get_segment_text(ctx,i);
    }
    auto result=env->NewByteArray(text.size());
    if(result) env->SetByteArrayRegion(result,0,text.size(),reinterpret_cast<const jbyte*>(text.data()));
    return result;
}
extern "C" JNIEXPORT void JNICALL Java_dev_aura_voice_OfflineEar_close(JNIEnv*,jobject,jlong ptr) {
    whisper_free(reinterpret_cast<whisper_context*>(ptr));
}
