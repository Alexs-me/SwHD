// Embedded nodejs-mobile runner adapted from the WAstatus Android runtime.
// Node is started once in the dedicated :selfhost process. stdout/stderr are
// forwarded to logcat so startup failures are diagnosable from Android logs.
#include <android/log.h>
#include <jni.h>
#include <pthread.h>
#include <unistd.h>

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

#include "node.h"

namespace {
const char *kTag = "SwCiputihNode";
int stdout_pipe[2] = {-1, -1};
int stderr_pipe[2] = {-1, -1};

void *pump(void *arg) {
    const int fd = *static_cast<int *>(arg);
    const int priority = (fd == stderr_pipe[0]) ? ANDROID_LOG_WARN : ANDROID_LOG_INFO;
    char buffer[2048];
    ssize_t count;
    while ((count = read(fd, buffer, sizeof(buffer) - 1)) > 0) {
        if (buffer[count - 1] == '\n') --count;
        buffer[count] = '\0';
        __android_log_write(priority, kTag, buffer);
    }
    return nullptr;
}

void redirect_output_to_logcat() {
    setvbuf(stdout, nullptr, _IONBF, 0);
    setvbuf(stderr, nullptr, _IONBF, 0);
    if (pipe(stdout_pipe) != 0) {
        __android_log_write(ANDROID_LOG_ERROR, kTag, "Could not create stdout pipe.");
        return;
    }
    if (pipe(stderr_pipe) != 0) {
        close(stdout_pipe[0]);
        close(stdout_pipe[1]);
        stdout_pipe[0] = stdout_pipe[1] = -1;
        __android_log_write(ANDROID_LOG_ERROR, kTag, "Could not create stderr pipe.");
        return;
    }
    dup2(stdout_pipe[1], STDOUT_FILENO);
    dup2(stderr_pipe[1], STDERR_FILENO);
    close(stdout_pipe[1]);
    close(stderr_pipe[1]);
    stdout_pipe[1] = stderr_pipe[1] = -1;

    pthread_t out_thread;
    pthread_t err_thread;
    if (pthread_create(&out_thread, nullptr, pump, &stdout_pipe[0]) == 0) {
        pthread_detach(out_thread);
    }
    if (pthread_create(&err_thread, nullptr, pump, &stderr_pipe[0]) == 0) {
        pthread_detach(err_thread);
    }
}
}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_com_example_selfhost_NodeRunner_startNode(
        JNIEnv *env, jobject /* this */, jobjectArray arguments) {
    static bool started = false;
    if (started) {
        __android_log_write(ANDROID_LOG_ERROR, kTag, "Node was already started in this process.");
        return -1;
    }
    started = true;

    if (arguments == nullptr) return -1;
    const jsize count = env->GetArrayLength(arguments);
    if (count <= 0) return -1;

    std::vector<std::string> values;
    values.reserve(static_cast<size_t>(count));
    size_t total = 0;
    for (jsize i = 0; i < count; ++i) {
        auto item = static_cast<jstring>(env->GetObjectArrayElement(arguments, i));
        if (item == nullptr) return -1;
        const char *chars = env->GetStringUTFChars(item, nullptr);
        if (chars == nullptr) {
            env->DeleteLocalRef(item);
            return -1;
        }
        values.emplace_back(chars);
        env->ReleaseStringUTFChars(item, chars);
        env->DeleteLocalRef(item);
        total += values.back().size() + 1;
    }

    // libuv expects argv strings in one contiguous allocation.
    char *block = static_cast<char *>(calloc(total, 1));
    if (block == nullptr) return -1;
    std::vector<char *> argv(static_cast<size_t>(count));
    char *cursor = block;
    for (jsize i = 0; i < count; ++i) {
        memcpy(cursor, values[static_cast<size_t>(i)].c_str(),
               values[static_cast<size_t>(i)].size() + 1);
        argv[static_cast<size_t>(i)] = cursor;
        cursor += values[static_cast<size_t>(i)].size() + 1;
    }

    redirect_output_to_logcat();
    __android_log_write(ANDROID_LOG_INFO, kTag, "Calling node::Start().");
    const int exit_code = node::Start(static_cast<int>(count), argv.data());
    __android_log_print(ANDROID_LOG_INFO, kTag, "Node exited with code %d", exit_code);
    free(block);
    return exit_code;
}
