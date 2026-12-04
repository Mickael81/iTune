cmake_minimum_required(VERSION 3.22.1)
project(itune_native LANGUAGES CXX)

add_library(itune_artwork SHARED dynamic_artwork.cpp)
add_library(itune_audio SHARED bit_perfect_audio.cpp)

find_library(android-lib android)
find_library(jnigraphics-lib jnigraphics)

target_link_libraries(itune_artwork PRIVATE ${android-lib} ${jnigraphics-lib})
target_compile_options(itune_artwork PRIVATE -Wall -Wextra $<$<CONFIG:Release>:-O3>)

target_link_libraries(itune_audio PRIVATE ${android-lib})
target_compile_options(itune_audio PRIVATE -Wall -Wextra $<$<CONFIG:Release>:-O3>)
