#include <jni.h>
#include <string>
#include <vector>
#include <cstdlib>
#include "node.h"

extern "C"
JNIEXPORT jint JNICALL
Java_com_example_selfhost_SelfHostService_startNodeWithArguments(
        JNIEnv *env,
        jobject /* service */,
        jobjectArray arguments) {
    if (arguments == nullptr) return static_cast<jint>(1);

    const jsize count = env->GetArrayLength(arguments);
    if (count <= 0) return static_cast<jint>(1);

    std::vector<std::string> storage;
    storage.reserve(static_cast<size_t>(count));

    for (jsize i = 0; i < count; ++i) {
        auto value = static_cast<jstring>(env->GetObjectArrayElement(arguments, i));
        if (value == nullptr) return static_cast<jint>(1);

        const char *utf = env->GetStringUTFChars(value, nullptr);
        if (utf == nullptr) {
            env->DeleteLocalRef(value);
            return static_cast<jint>(1);
        }

        storage.emplace_back(utf);
        env->ReleaseStringUTFChars(value, utf);
        env->DeleteLocalRef(value);
    }

    std::vector<char *> argv;
    argv.reserve(storage.size());
    for (auto &arg : storage) {
        argv.push_back(arg.data());
    }

    return static_cast<jint>(node::Start(static_cast<int>(argv.size()), argv.data()));
}
