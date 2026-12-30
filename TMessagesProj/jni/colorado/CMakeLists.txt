add_library(colorado STATIC
        colorado/cert.cpp
        colorado/colorado.cpp
        colorado/utils.cpp
)
target_include_directories(colorado PUBLIC colorado/)
target_compile_options(colorado PUBLIC -Oz -fvisibility=hidden)
target_include_directories(colorado PUBLIC integrity)
if(NOT NEBULA_PACKAGE OR NOT NEBULA_SIGNER)
    message(FATAL_ERROR "Missing Nebulagram package or signing certificate. Check local.properties.")
endif()
target_compile_definitions(colorado PRIVATE
        NEBULA_PACKAGE="${NEBULA_PACKAGE}"
        NEBULA_SIGNER="${NEBULA_SIGNER}")
target_include_directories(colorado PRIVATE third_party/boringssl/include)
target_link_libraries(colorado PRIVATE crypto)
