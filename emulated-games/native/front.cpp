// SPDX-License-Identifier: GPL-2.0-only
// Each package has one process. Only the emulation worker calls this interface.
#include <jni.h>
#include <cstdint>
#include <cstring>
#include <libretro.h>

namespace {
constexpr size_t screenBytes = 160 * 144 * 2;
constexpr size_t soundCapacity = 4096;
uint8_t *video;
int16_t sound[soundCapacity];
size_t count;
int pad;
bool goodFrame, dirty;

bool environment(unsigned cmd, void *data) {
    switch (cmd) {
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            *static_cast<bool*>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            return *static_cast<retro_pixel_format*>(data) == RETRO_PIXEL_FORMAT_RGB565;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:
            // No firmware, file system or network access is exposed to a cartridge.
            if (!strcmp(static_cast<retro_variable*>(data)->key, "gambatte_gb_colorization")) {
                static_cast<retro_variable*>(data)->value = "auto";
                return true;
            }
            static_cast<retro_variable*>(data)->value = nullptr;
            return false;
        default:
            return false;
    }
}

void paint(const void *data, unsigned w, unsigned h, size_t pitch) {
    if (!data) return; // Repeat previous frame.
    if (w != 160 || h != 144 || pitch < 320 || !video) { goodFrame = false; return; }
    for (unsigned y=0; y<h; ++y) {
        const uint8_t *row = static_cast<const uint8_t*>(data) + y*pitch;
        if (!memcmp(video + y*320, row, 320)) continue;
        dirty = true;
        memcpy(video + y*320, row, 320);
    }
}

size_t samples(const int16_t *data, size_t frames) {
    if (frames <= (soundCapacity-count)/2) {
        memcpy(sound+count, data, frames*4);
        count += frames*2;
    } else goodFrame = false;
    return frames;
}

int16_t input(unsigned port, unsigned device, unsigned, unsigned id) {
    if (port || device != RETRO_DEVICE_JOYPAD) return 0;
    if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return pad;
    return id < 16 && (pad & (1<<id)) ? 1 : 0;
}

size_t batterySize() {
    return retro_get_memory_size(RETRO_MEMORY_SAVE_RAM) + retro_get_memory_size(RETRO_MEMORY_RTC);
}

// The RTC uses the core's native epoch. Keep it alongside the battery RAM.
void battery(uint8_t *p, bool writeToCore) {
    const unsigned types[] = { RETRO_MEMORY_SAVE_RAM, RETRO_MEMORY_RTC };
    for (unsigned id : types) {
        size_t n = retro_get_memory_size(id);
        if (!n) continue;
        void *memory = retro_get_memory_data(id);
        if (writeToCore) memcpy(memory, p, n); else memcpy(p, memory, n);
        p += n;
    }
}
}

#define JNI_FN(f) extern "C" JNIEXPORT f JNICALL
#define CORE(f) Java_com_ksu_cartridge_Core_##f
JNI_FN(jint) CORE(boot)(JNIEnv *env, jclass, jbyteArray rom, jobject screen) {
    if (env->GetDirectBufferCapacity(screen) != screenBytes) return 0;
    video = static_cast<uint8_t*>(env->GetDirectBufferAddress(screen));
    if (!video) return 0;
    dirty = true;
    retro_set_environment(environment);
    retro_set_video_refresh(paint);
    retro_set_audio_sample_batch(samples);
    retro_set_input_poll([](){});
    retro_set_input_state(input);
    retro_init();
    jbyte *data = env->GetByteArrayElements(rom, nullptr);
    if (!data) { retro_deinit(); return 0; }
    retro_game_info game = { "game.gbc", data, static_cast<size_t>(env->GetArrayLength(rom)), nullptr };
    bool ok = retro_load_game(&game);
    env->ReleaseByteArrayElements(rom, data, JNI_ABORT);
    if (!ok) { retro_deinit(); return 0; }
    retro_system_av_info info{};
    retro_get_system_av_info(&info);
    return static_cast<jint>(info.timing.sample_rate + 0.5);
}

JNI_FN(jint) CORE(frame)(JNIEnv *env, jclass, jint keys, jshortArray audio) {
    pad = keys;
    count = 0;
    goodFrame = true;
    retro_run();
    if (!goodFrame || count > env->GetArrayLength(audio)) return -1;
    if (count) env->SetShortArrayRegion(audio, 0, count, sound);
    return static_cast<jint>(count);
}

JNI_FN(jbyteArray) CORE(snapshot)(JNIEnv *env, jclass, jboolean ram) {
    size_t size = ram ? batterySize() : retro_serialize_size();
    if (!size || size > 1024*1024) return nullptr;
    jbyteArray out = env->NewByteArray(size);
    if (!out) return nullptr;
    jbyte *p = env->GetByteArrayElements(out, nullptr);
    if (!p) return nullptr;
    bool ok = true;
    if (ram) battery(reinterpret_cast<uint8_t*>(p), false);
    else ok = retro_serialize(p, size);
    env->ReleaseByteArrayElements(out, p, 0);
    return ok ? out : nullptr;
}

JNI_FN(jboolean) CORE(restore)(JNIEnv *env, jclass, jbyteArray bytes, jboolean ram) {
    size_t size = ram ? batterySize() : retro_serialize_size();
    if (!size || size != env->GetArrayLength(bytes)) return false;
    jbyte *p = env->GetByteArrayElements(bytes, nullptr);
    if (!p) return false;
    bool ok = true;
    if (ram) battery(reinterpret_cast<uint8_t*>(p), true);
    else ok = retro_unserialize(p, size);
    env->ReleaseByteArrayElements(bytes, p, JNI_ABORT);
    return ok;
}

JNI_FN(void) CORE(reset)(JNIEnv*, jclass) { retro_reset(); }
JNI_FN(void) CORE(close)(JNIEnv*, jclass) {
    retro_unload_game();
    retro_deinit();
    video = nullptr;
}

JNI_FN(jboolean) CORE(changed)(JNIEnv*, jclass) {
    const bool result = dirty;
    dirty = false;
    return result;
}
