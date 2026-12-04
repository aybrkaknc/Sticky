cmake_minimum_required(VERSION 3.22.1)
project(stickyanim C CXX)

set(WEBP ${CMAKE_CURRENT_SOURCE_DIR}/libwebp)

file(GLOB WEBP_SOURCES
    ${WEBP}/src/dec/*.c
    ${WEBP}/src/dsp/*.c
    ${WEBP}/src/enc/*.c
    ${WEBP}/src/utils/*.c
    ${WEBP}/src/demux/*.c
    ${WEBP}/src/mux/*.c
    ${WEBP}/sharpyuv/*.c
)

add_library(stickyanim SHARED anim.cpp ${WEBP_SOURCES})

target_include_directories(stickyanim PRIVATE ${WEBP} ${WEBP}/src)
target_compile_options(stickyanim PRIVATE -O2 -fvisibility=hidden)
target_link_options(stickyanim PRIVATE -Wl,-z,max-page-size=16384)
target_link_libraries(stickyanim log)
