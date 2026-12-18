cmake_minimum_required(VERSION 3.22.1)

project(camel_core C)

add_library(
    camel_core
    SHARED
    camel_core.c
)

target_compile_options(
    camel_core
    PRIVATE
    -Wall
    -Wextra
)

target_link_options(
    camel_core
    PRIVATE
    "-Wl,-z,max-page-size=16384"
)

target_link_libraries(
    camel_core
    android
    log
)
