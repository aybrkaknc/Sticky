#include <jni.h>
#include <cstdint>
#include <cstdlib>
#include <cstring>

#include "src/webp/encode.h"
#include "src/webp/demux.h"
#include "src/webp/mux.h"

#define JNI(ret, name) extern "C" JNIEXPORT ret JNICALL Java_com_aybrkaknc_sticky_stickers_animated_AnimWebp_##name

namespace {

struct Encoder {
    WebPAnimEncoder *enc;
    WebPConfig config;
    int width;
    int height;
    int lastTimestamp;
};

struct Decoder {
    WebPAnimDecoder *dec;
    uint8_t *data;
    int width;
    int height;
    int frameCount;
};

}  // namespace

JNI(jlong, encoderCreate)(JNIEnv *, jclass, jint width, jint height, jint quality, jint method) {
    auto *e = new Encoder();
    WebPAnimEncoderOptions options;
    if (!WebPAnimEncoderOptionsInit(&options) || !WebPConfigInit(&e->config)) {
        delete e;
        return 0;
    }
    options.anim_params.loop_count = 0;
    options.allow_mixed = 1;
    options.minimize_size = 0;
    e->config.quality = (float) quality;
    e->config.method = method;
    e->config.thread_level = 1;
    e->config.alpha_quality = 80;
    e->config.exact = 0;
    if (!WebPValidateConfig(&e->config)) {
        delete e;
        return 0;
    }
    e->enc = WebPAnimEncoderNew(width, height, &options);
    if (e->enc == nullptr) {
        delete e;
        return 0;
    }
    e->width = width;
    e->height = height;
    e->lastTimestamp = 0;
    return reinterpret_cast<jlong>(e);
}

JNI(jboolean, encoderAdd)(JNIEnv *env, jclass, jlong handle, jintArray argb, jint timestampMs) {
    auto *e = reinterpret_cast<Encoder *>(handle);
    if (e == nullptr) return JNI_FALSE;
    WebPPicture pic;
    if (!WebPPictureInit(&pic)) return JNI_FALSE;
    pic.use_argb = 1;
    pic.width = e->width;
    pic.height = e->height;
    if (!WebPPictureAlloc(&pic)) return JNI_FALSE;
    jint *pixels = env->GetIntArrayElements(argb, nullptr);
    if (pixels == nullptr) {
        WebPPictureFree(&pic);
        return JNI_FALSE;
    }
    int ok = WebPPictureImportBGRA(&pic, reinterpret_cast<const uint8_t *>(pixels), e->width * 4);
    env->ReleaseIntArrayElements(argb, pixels, JNI_ABORT);
    if (ok) ok = WebPAnimEncoderAdd(e->enc, &pic, timestampMs, &e->config);
    WebPPictureFree(&pic);
    e->lastTimestamp = timestampMs;
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNI(jbyteArray, encoderFinish)(JNIEnv *env, jclass, jlong handle, jint endTimestampMs) {
    auto *e = reinterpret_cast<Encoder *>(handle);
    if (e == nullptr) return nullptr;
    if (!WebPAnimEncoderAdd(e->enc, nullptr, endTimestampMs, nullptr)) return nullptr;
    WebPData data;
    WebPDataInit(&data);
    if (!WebPAnimEncoderAssemble(e->enc, &data)) return nullptr;
    jbyteArray out = env->NewByteArray((jsize) data.size);
    if (out != nullptr) {
        env->SetByteArrayRegion(out, 0, (jsize) data.size, reinterpret_cast<const jbyte *>(data.bytes));
    }
    WebPDataClear(&data);
    return out;
}

JNI(void, encoderRelease)(JNIEnv *, jclass, jlong handle) {
    auto *e = reinterpret_cast<Encoder *>(handle);
    if (e == nullptr) return;
    WebPAnimEncoderDelete(e->enc);
    delete e;
}

JNI(jlong, decoderCreate)(JNIEnv *env, jclass, jbyteArray bytes) {
    jsize size = env->GetArrayLength(bytes);
    auto *d = new Decoder();
    d->data = static_cast<uint8_t *>(malloc((size_t) size));
    if (d->data == nullptr) {
        delete d;
        return 0;
    }
    env->GetByteArrayRegion(bytes, 0, size, reinterpret_cast<jbyte *>(d->data));
    WebPAnimDecoderOptions options;
    if (!WebPAnimDecoderOptionsInit(&options)) {
        free(d->data);
        delete d;
        return 0;
    }
    options.color_mode = MODE_BGRA;
    options.use_threads = 1;
    WebPData webp = {d->data, (size_t) size};
    d->dec = WebPAnimDecoderNew(&webp, &options);
    if (d->dec == nullptr) {
        free(d->data);
        delete d;
        return 0;
    }
    WebPAnimInfo info;
    if (!WebPAnimDecoderGetInfo(d->dec, &info)) {
        WebPAnimDecoderDelete(d->dec);
        free(d->data);
        delete d;
        return 0;
    }
    d->width = (int) info.canvas_width;
    d->height = (int) info.canvas_height;
    d->frameCount = (int) info.frame_count;
    return reinterpret_cast<jlong>(d);
}

JNI(jintArray, decoderInfo)(JNIEnv *env, jclass, jlong handle) {
    auto *d = reinterpret_cast<Decoder *>(handle);
    jintArray out = env->NewIntArray(3);
    jint values[3] = {d->width, d->height, d->frameCount};
    env->SetIntArrayRegion(out, 0, 3, values);
    return out;
}

// Returns the end timestamp of the frame in ms, or -1 when there are no more frames.
JNI(jint, decoderNext)(JNIEnv *env, jclass, jlong handle, jintArray out) {
    auto *d = reinterpret_cast<Decoder *>(handle);
    if (!WebPAnimDecoderHasMoreFrames(d->dec)) return -1;
    uint8_t *buf = nullptr;
    int timestamp = 0;
    if (!WebPAnimDecoderGetNext(d->dec, &buf, &timestamp)) return -1;
    env->SetIntArrayRegion(out, 0, d->width * d->height, reinterpret_cast<const jint *>(buf));
    return timestamp;
}

JNI(void, decoderRelease)(JNIEnv *, jclass, jlong handle) {
    auto *d = reinterpret_cast<Decoder *>(handle);
    if (d == nullptr) return;
    WebPAnimDecoderDelete(d->dec);
    free(d->data);
    delete d;
}
