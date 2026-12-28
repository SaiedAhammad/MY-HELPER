cmake_minimum_required(VERSION 3.22.1)
project(myhelper_vpn_engine LANGUAGES C CXX)

get_filename_component(MH_THIRD_PARTY "${CMAKE_CURRENT_LIST_DIR}/.." ABSOLUTE)
set(MH_ABI "${ANDROID_ABI}" CACHE STRING "Android ABI")

if(NOT MH_ABI STREQUAL "arm64-v8a" AND NOT MH_ABI STREQUAL "armeabi-v7a")
    message(FATAL_ERROR "This build supports arm64-v8a and armeabi-v7a (got '${MH_ABI}')")
endif()

set(OPENVPN3_SOURCE "${MH_THIRD_PARTY}/src/openvpn3-4f3bdef73245d4ee9e8216c5d65baccc9568f6ef" CACHE PATH "OpenVPN 3 Core source root")
set(ASIO_INCLUDE "${MH_THIRD_PARTY}/src/asio-asio-1-24-0/asio/include" CACHE PATH "Standalone asio include directory")
set(LZ4_ROOT "${MH_THIRD_PARTY}/install/lz4-1.10.0/${MH_ABI}" CACHE PATH "lz4 install prefix")
set(JSONCPP_ROOT "${MH_THIRD_PARTY}/install/jsoncpp-1.9.8/${MH_ABI}" CACHE PATH "jsoncpp install prefix")
set(MBEDTLS_ROOT "${MH_THIRD_PARTY}/install/mbedtls-3.6.7/${MH_ABI}" CACHE PATH "mbed TLS install prefix")

foreach(required_path
        "${OPENVPN3_SOURCE}/client/ovpncli.cpp"
        "${OPENVPN3_SOURCE}/openvpn/crypto/data_epoch.cpp"
        "${ASIO_INCLUDE}/asio.hpp"
        "${LZ4_ROOT}/lib/liblz4.a"
        "${JSONCPP_ROOT}/lib/libjsoncpp.a"
        "${MBEDTLS_ROOT}/lib/libmbedtls.a")
    if(NOT EXISTS "${required_path}")
        message(FATAL_ERROR "Missing pinned dependency input: ${required_path}")
    endif()
endforeach()

add_library(myhelper_vpn_engine SHARED
    "${OPENVPN3_SOURCE}/client/ovpncli.cpp"
    "${OPENVPN3_SOURCE}/openvpn/crypto/data_epoch.cpp"
    "${CMAKE_CURRENT_LIST_DIR}/myhelper_vpn_engine_jni.cpp"
)

target_include_directories(myhelper_vpn_engine PRIVATE
    "${OPENVPN3_SOURCE}"
    "${ASIO_INCLUDE}"
    "${MBEDTLS_ROOT}/include"
    "${LZ4_ROOT}/include"
    "${JSONCPP_ROOT}/include"
)

target_compile_features(myhelper_vpn_engine PRIVATE cxx_std_17)
target_compile_definitions(myhelper_vpn_engine PRIVATE
    ASIO_STANDALONE
    USE_ASIO
    HAVE_LZ4
    USE_MBEDTLS
)

set_target_properties(myhelper_vpn_engine PROPERTIES
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN ON
)

target_link_options(myhelper_vpn_engine PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--exclude-libs,ALL"
)

target_link_libraries(myhelper_vpn_engine PRIVATE
    "${JSONCPP_ROOT}/lib/libjsoncpp.a"
    "${LZ4_ROOT}/lib/liblz4.a"
    "${MBEDTLS_ROOT}/lib/libmbedtls.a"
    "${MBEDTLS_ROOT}/lib/libmbedx509.a"
    "${MBEDTLS_ROOT}/lib/libmbedcrypto.a"
    "${MBEDTLS_ROOT}/lib/libeverest.a"
    "${MBEDTLS_ROOT}/lib/libp256m.a"
    log
)
