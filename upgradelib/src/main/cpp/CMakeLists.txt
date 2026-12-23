cmake_minimum_required(VERSION 3.22.1)

project(jack_patcher LANGUAGES C)

add_library(
    patcher
    SHARED
    patcher_jni.c
    bzip2/blocksort.c
    bzip2/bzlib.c
    bzip2/compress.c
    bzip2/crctable.c
    bzip2/decompress.c
    bzip2/huffman.c
    bzip2/randtable.c
)

target_include_directories(
    patcher
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/bzip2
)

target_compile_options(
    patcher
    PRIVATE
    -O2
    -Wall
    -Wno-unused-function
)

# Enforce 16 KB ELF LOAD segment alignment for Android 15/16/17+ devices
target_link_options(
    patcher
    PRIVATE
    "-Wl,-z,max-page-size=16384"
)

find_library(log-lib log)

target_link_libraries(
    patcher
    ${log-lib}
)
