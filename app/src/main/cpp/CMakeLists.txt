cmake_minimum_required(VERSION 3.22.1)
project(CarGame LANGUAGES C CXX)

include(FetchContent)

FetchContent_Declare(
    SDL2
    URL https://github.com/libsdl-org/SDL/releases/download/release-2.30.9/SDL2-2.30.9.tar.gz
)

set(SDL_SHARED OFF CACHE BOOL "" FORCE)
set(SDL_STATIC ON CACHE BOOL "" FORCE)
set(SDL_TEST_LIBRARY OFF CACHE BOOL "" FORCE)

FetchContent_MakeAvailable(SDL2)

add_library(main SHARED main.cpp)
target_link_libraries(main PRIVATE SDL2::SDL2-static)
