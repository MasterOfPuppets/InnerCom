#include <jni.h>
#include <stdint.h>
#include <opus.h>

/*
 * Thin JNI bridge over libopus. Handles are native pointers passed to Kotlin as jlong.
 * Errors are returned as negative Opus error codes; Kotlin turns them into exceptions.
 */

#define FUNCTION(name) Java_com_innercom_data_codec_OpusNative_##name

static OpusEncoder *as_encoder(jlong handle) { return (OpusEncoder *) (intptr_t) handle; }

static OpusDecoder *as_decoder(jlong handle) { return (OpusDecoder *) (intptr_t) handle; }

static void store_error(JNIEnv *env, jintArray error_out, int error) {
    (*env)->SetIntArrayRegion(env, error_out, 0, 1, &error);
}

static int configure_encoder(OpusEncoder *encoder, jint bitrate, jint packet_loss_percent) {
    int result = opus_encoder_ctl(encoder, OPUS_SET_BITRATE(bitrate));
    if (result != OPUS_OK) return result;
    /* In-band FEC lets the receiver rebuild a lost frame from the next one. */
    result = opus_encoder_ctl(encoder, OPUS_SET_INBAND_FEC(1));
    if (result != OPUS_OK) return result;
    result = opus_encoder_ctl(encoder, OPUS_SET_PACKET_LOSS_PERC(packet_loss_percent));
    if (result != OPUS_OK) return result;
    return opus_encoder_ctl(encoder, OPUS_SET_SIGNAL(OPUS_SIGNAL_VOICE));
}

JNIEXPORT jlong JNICALL
FUNCTION(createEncoder)(JNIEnv *env, jclass clazz, jint sample_rate, jint channels, jint bitrate,
                        jint packet_loss_percent, jintArray error_out) {
    int error = OPUS_OK;
    OpusEncoder *encoder = opus_encoder_create(sample_rate, channels, OPUS_APPLICATION_VOIP, &error);
    if (error == OPUS_OK) error = configure_encoder(encoder, bitrate, packet_loss_percent);
    if (error != OPUS_OK && encoder != NULL) {
        opus_encoder_destroy(encoder);
        encoder = NULL;
    }
    store_error(env, error_out, error);
    return (jlong) (intptr_t) encoder;
}

JNIEXPORT jint JNICALL
FUNCTION(encode)(JNIEnv *env, jclass clazz, jlong handle, jshortArray pcm, jint frame_size,
                 jbyteArray output) {
    jshort *samples = (*env)->GetShortArrayElements(env, pcm, NULL);
    jbyte *bytes = (*env)->GetByteArrayElements(env, output, NULL);
    jsize capacity = (*env)->GetArrayLength(env, output);
    int result = opus_encode(as_encoder(handle), samples, frame_size, (unsigned char *) bytes, capacity);
    (*env)->ReleaseByteArrayElements(env, output, bytes, result > 0 ? 0 : JNI_ABORT);
    (*env)->ReleaseShortArrayElements(env, pcm, samples, JNI_ABORT);
    return result;
}

JNIEXPORT void JNICALL
FUNCTION(destroyEncoder)(JNIEnv *env, jclass clazz, jlong handle) {
    opus_encoder_destroy(as_encoder(handle));
}

JNIEXPORT jlong JNICALL
FUNCTION(createDecoder)(JNIEnv *env, jclass clazz, jint sample_rate, jint channels, jintArray error_out) {
    int error = OPUS_OK;
    OpusDecoder *decoder = opus_decoder_create(sample_rate, channels, &error);
    store_error(env, error_out, error);
    return (jlong) (intptr_t) (error == OPUS_OK ? decoder : NULL);
}

/* A null input runs packet loss concealment; use_fec decodes the FEC copy of the previous frame. */
JNIEXPORT jint JNICALL
FUNCTION(decode)(JNIEnv *env, jclass clazz, jlong handle, jbyteArray input, jint input_length,
                 jshortArray pcm, jint frame_size, jboolean use_fec) {
    jbyte *bytes = input == NULL ? NULL : (*env)->GetByteArrayElements(env, input, NULL);
    jshort *samples = (*env)->GetShortArrayElements(env, pcm, NULL);
    int result = opus_decode(as_decoder(handle), (const unsigned char *) bytes, bytes == NULL ? 0 : input_length,
                             samples, frame_size, use_fec ? 1 : 0);
    (*env)->ReleaseShortArrayElements(env, pcm, samples, result > 0 ? 0 : JNI_ABORT);
    if (bytes != NULL) (*env)->ReleaseByteArrayElements(env, input, bytes, JNI_ABORT);
    return result;
}

JNIEXPORT void JNICALL
FUNCTION(destroyDecoder)(JNIEnv *env, jclass clazz, jlong handle) {
    opus_decoder_destroy(as_decoder(handle));
}

JNIEXPORT jstring JNICALL
FUNCTION(errorString)(JNIEnv *env, jclass clazz, jint error) {
    return (*env)->NewStringUTF(env, opus_strerror(error));
}

JNIEXPORT jstring JNICALL
FUNCTION(version)(JNIEnv *env, jclass clazz) {
    return (*env)->NewStringUTF(env, opus_get_version_string());
}
