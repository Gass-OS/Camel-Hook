#include <dlfcn.h>
#define _POSIX_C_SOURCE 200809L
#include <stdlib.h>
#include <jni.h>
#include <aaudio/AAudio.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <fcntl.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/syscall.h>
#include <sys/un.h>
#include <unistd.h>

#ifndef MFD_CLOEXEC
#define MFD_CLOEXEC 0x0001U
#endif

static ANativeWindow *gWindow = NULL;
static int gTouchX = 300, gTouchY = 200;

#define RING_SIZE 65536
static uint8_t gRing[RING_SIZE];
static uint32_t gHead = 0, gTail = 0;
static volatile int gAudioRun = 0;
static int gAudioFd = -1;
static pthread_t gAudioThread;
static AAudioStream *gAudioStream = NULL;

static aaudio_data_callback_result_t audioCb(
        AAudioStream *stream, void *userData, void *audioData, int32_t numFrames) {
    (void)stream; (void)userData;
    uint32_t need = (uint32_t)numFrames * 4;
    uint8_t *out = (uint8_t *)audioData;
    uint32_t head = __atomic_load_n(&gHead, __ATOMIC_ACQUIRE);
    uint32_t tail = __atomic_load_n(&gTail, __ATOMIC_RELAXED);
    uint32_t avail = head - tail;
    uint32_t take = avail < need ? avail : need;
    for (uint32_t i = 0; i < take; i++) {
        out[i] = gRing[(tail + i) & (RING_SIZE - 1)];
    }
    if (take < need) memset(out + take, 0, need - take);
    __atomic_store_n(&gTail, tail + take, __ATOMIC_RELEASE);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

static void *fifoReader(void *arg) {
    (void)arg;
    if (gAudioFd < 0) return NULL;
    uint8_t buf[4096];
    while (gAudioRun) {
        ssize_t n = read(gAudioFd, buf, sizeof(buf));
        if (n <= 0) { usleep(5000); continue; }
        for (ssize_t i = 0; i < n; ) {
            uint32_t head = __atomic_load_n(&gHead, __ATOMIC_RELAXED);
            uint32_t tail = __atomic_load_n(&gTail, __ATOMIC_ACQUIRE);
            if ((head - tail) < RING_SIZE - 1) {
                gRing[head & (RING_SIZE - 1)] = buf[i++];
                __atomic_store_n(&gHead, head + 1, __ATOMIC_RELEASE);
            } else {
                if (!gAudioRun) break;
                usleep(2000);
            }
        }
    }
    close(gAudioFd);
    gAudioFd = -1;
    return NULL;
}

JNIEXPORT jstring JNICALL
Java_com_camelos_app_CamelNative_startAudio(JNIEnv *env, jobject thiz, jstring pipePathJ) {
    (void)thiz;
    if (gAudioRun) return (*env)->NewStringUTF(env, "AAudio:RUNNING");
    const char *p = (*env)->GetStringUTFChars(env, pipePathJ, NULL);
    mkfifo(p, 0666);
    chmod(p, 0666);
    gAudioFd = open(p, O_RDWR);
    (*env)->ReleaseStringUTFChars(env, pipePathJ, p);

    __atomic_store_n(&gHead, 0, __ATOMIC_RELAXED);
    __atomic_store_n(&gTail, 0, __ATOMIC_RELAXED);
    gAudioRun = 1;
    pthread_create(&gAudioThread, NULL, fifoReader, NULL);

    AAudioStreamBuilder *b = NULL;
    if (AAudio_createStreamBuilder(&b) == AAUDIO_OK) {
        AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
        AAudioStreamBuilder_setChannelCount(b, 2);
        AAudioStreamBuilder_setSampleRate(b, 48000);
        AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
        AAudioStreamBuilder_setDataCallback(b, audioCb, NULL);
        aaudio_result_t r = AAudioStreamBuilder_openStream(b, &gAudioStream);
        if (r != AAUDIO_OK) {
            AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_NONE);
            r = AAudioStreamBuilder_openStream(b, &gAudioStream);
        }
        aaudio_result_t sr = (r == AAUDIO_OK && gAudioStream) ? AAudioStream_requestStart(gAudioStream) : r;
        int32_t rate = gAudioStream ? AAudioStream_getSampleRate(gAudioStream) : 0;
        AAudioStreamBuilder_delete(b);
        char msg[96];
        snprintf(msg, sizeof(msg), "AAudio:%s (%dHz, fd=%d)", (r == AAUDIO_OK && sr == AAUDIO_OK) ? "OK" : "ERR", rate, gAudioFd);
        return (*env)->NewStringUTF(env, msg);
    }
    return (*env)->NewStringUTF(env, "AAudio:BUILDER_ERR");
}

JNIEXPORT void JNICALL
Java_com_camelos_app_CamelNative_stopAudio(JNIEnv *env, jobject thiz) {
    (void)env; (void)thiz;
    if (!gAudioRun) return;
    gAudioRun = 0;
    if (gAudioFd >= 0) write(gAudioFd, "", 1);
    pthread_join(gAudioThread, NULL);
    if (gAudioStream) {
        AAudioStream_requestStop(gAudioStream);
        AAudioStream_close(gAudioStream);
        gAudioStream = NULL;
    }
}

JNIEXPORT jstring JNICALL
Java_com_camelos_app_CamelNative_getRuntimeInfo(JNIEnv *env, jobject thiz) {
    (void)thiz;
    char buf[128];
    snprintf(buf, sizeof(buf), "ARM64 Native + AAudio | PageSize: %ldB", sysconf(_SC_PAGESIZE));
    return (*env)->NewStringUTF(env, buf);
}

JNIEXPORT jstring JNICALL
Java_com_camelos_app_CamelNative_initIpcProbe(JNIEnv *env, jobject thiz, jstring sockPathJ) {
    (void)thiz;
    int mfd = (int)syscall(__NR_memfd_create, "camel_shm", MFD_CLOEXEC);
    int shmOk = (mfd >= 0); if (mfd >= 0) close(mfd);
    const char *path = (*env)->GetStringUTFChars(env, sockPathJ, NULL);
    int fd = socket(AF_UNIX, SOCK_STREAM, 0), sockOk = 0;
    if (fd >= 0) {
        struct sockaddr_un addr = {0}; addr.sun_family = AF_UNIX;
        snprintf(addr.sun_path, sizeof(addr.sun_path), "%s", path);
        unlink(path);
        if (bind(fd, (struct sockaddr *)&addr, sizeof(addr)) == 0 && listen(fd, 4) == 0) sockOk = 1;
        close(fd);
    }
    (*env)->ReleaseStringUTFChars(env, sockPathJ, path);
    char out[96];
    snprintf(out, sizeof(out), "SHM:%s | UnixSock:%s", shmOk ? "OK" : "FAIL", sockOk ? "OK" : "FAIL");
    return (*env)->NewStringUTF(env, out);
}

JNIEXPORT void JNICALL
Java_com_camelos_app_CamelNative_onSurfaceCreated(JNIEnv *env, jobject thiz, jobject surface) {
    (void)thiz;
    if (gWindow) ANativeWindow_release(gWindow);
    gWindow = ANativeWindow_fromSurface(env, surface);
}
JNIEXPORT void JNICALL Java_com_camelos_app_CamelNative_onTouchEvent(JNIEnv *e, jobject t, jint x, jint y) { (void)e;(void)t;gTouchX=x;gTouchY=y; }
JNIEXPORT void JNICALL Java_com_camelos_app_CamelNative_onSurfaceDestroyed(JNIEnv *e, jobject t) { (void)e;(void)t; if(gWindow){ANativeWindow_release(gWindow);gWindow=NULL;} }

JNIEXPORT jstring JNICALL
Java_com_camelos_app_CamelNative_dlCheck(JNIEnv* env, jobject thiz, jstring jpath, jstring jlibs) {
    const char* libs = (*env)->GetStringUTFChars(env, jlibs, NULL);
    const char* pre[] = {
        "libandroid-support.so", "libandroid-shmem.so", "libXau.so.6", "libXdmcp.so.6",
        "libxcb.so.1", "libX11.so.6", "libXext.so.6", "libXfixes.so.3", "libXrender.so.1",
        "libXrandr.so.2", "libXcursor.so.1", "libXi.so.6", "libXxf86vm.so.1",
        "libXcomposite.so.1", "libXdamage.so.1", "libXinerama.so.1", NULL
    };
    char buf[512];
    const char* fail = "X11_LIBS_OK";
    for (int i = 0; pre[i]; i++) {
        snprintf(buf, sizeof(buf), "%s/%s", libs, pre[i]);
        if (!dlopen(buf, RTLD_NOW | RTLD_GLOBAL)) {
            fail = dlerror();
            break;
        }
    }
    jstring res = (*env)->NewStringUTF(env, fail ? fail : "unknown");
    (*env)->ReleaseStringUTFChars(env, jlibs, libs);
    return res;
}
