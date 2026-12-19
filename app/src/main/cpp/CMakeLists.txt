cmake_minimum_required(VERSION 3.22.1)
project(innercom_native C)

set(OPUS_SOURCE_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party/opus)

set(OPUS_BUILD_SHARED_LIBRARY OFF CACHE BOOL "" FORCE)
set(OPUS_BUILD_TESTING OFF CACHE BOOL "" FORCE)
set(OPUS_BUILD_PROGRAMS OFF CACHE BOOL "" FORCE)
set(OPUS_INSTALL_PKG_CONFIG_MODULE OFF CACHE BOOL "" FORCE)
set(OPUS_INSTALL_CMAKE_CONFIG_MODULE OFF CACHE BOOL "" FORCE)

add_subdirectory(${OPUS_SOURCE_DIR} opus EXCLUDE_FROM_ALL)

# Unoptimized Opus is too slow for real-time audio, which would distort latency tests on debug builds.
target_compile_options(opus PRIVATE -O2)

add_library(opus_jni SHARED opus_jni.c)
target_link_libraries(opus_jni PRIVATE opus)
