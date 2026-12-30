cmake_minimum_required(VERSION 3.22.1)
project(swciputih_node CXX)

add_library(libnode SHARED IMPORTED)
set_target_properties(libnode PROPERTIES
    IMPORTED_LOCATION "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libnode.so"
)

add_library(statusdrop_node SHARED native-lib.cpp)
target_include_directories(statusdrop_node PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/../../../libnode/include/node"
)
target_compile_features(statusdrop_node PRIVATE cxx_std_17)
find_library(log-lib log)
target_link_libraries(statusdrop_node PRIVATE libnode ${log-lib})
