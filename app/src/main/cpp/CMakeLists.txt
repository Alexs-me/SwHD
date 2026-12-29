cmake_minimum_required(VERSION 3.22.1)
project(swciputih_node_runtime LANGUAGES CXX)

add_library(node SHARED IMPORTED)
set_target_properties(node PROPERTIES
    IMPORTED_LOCATION
    "${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libnode.so"
)

add_library(native-lib SHARED native-lib.cpp)
target_include_directories(native-lib PRIVATE "${CMAKE_SOURCE_DIR}/../../../libnode/include/node")
target_compile_features(native-lib PRIVATE cxx_std_17)
find_library(log-lib log)

target_link_libraries(native-lib PRIVATE node ${log-lib})
