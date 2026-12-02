# SPDX-License-Identifier: Apache-2.0
#
# Builds ONLY libwg-go.so. The stock WireGuard AAR ships this library built from
# upstream wireguard-go, which has no way to set the 3 header bytes Cloudflare WARP
# uses as its client id - so a WARP handshake is dropped by the edge and the tunnel
# never carries traffic. The vendored copy under libwg-go/wireguard-go adds a
# `reserved=` UAPI key and writes it into every handshake and transport header.
#
# libwg.so and libwg-quick.so are NOT built here: this app drives the tunnel through
# the Go backend only, so the wg(8) tools are dead weight.

cmake_minimum_required(VERSION 3.4.1)
project("WireGuardGo")

add_custom_target(libwg-go.so WORKING_DIRECTORY "${CMAKE_CURRENT_SOURCE_DIR}/libwg-go"
    COMMENT "Building patched wireguard-go (WARP reserved bytes)"
    VERBATIM COMMAND "${ANDROID_HOST_PREBUILTS}/bin/make"
    ANDROID_ARCH_NAME=${ANDROID_ARCH_NAME}
    ANDROID_PACKAGE_NAME=${ANDROID_PACKAGE_NAME}
    GRADLE_USER_HOME=${GRADLE_USER_HOME}
    CC=${CMAKE_C_COMPILER}
    CFLAGS=${CMAKE_C_FLAGS}
    LDFLAGS=${CMAKE_SHARED_LINKER_FLAGS}
    SYSROOT=${CMAKE_SYSROOT}
    TARGET=${CMAKE_C_COMPILER_TARGET}
    DESTDIR=${CMAKE_LIBRARY_OUTPUT_DIRECTORY}
    BUILDDIR=${CMAKE_LIBRARY_OUTPUT_DIRECTORY}/../generated-src
)
