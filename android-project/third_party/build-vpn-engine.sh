#!/usr/bin/env bash
set -euo pipefail

# Builds libmyhelper_vpn_engine.so (OpenVPN 3 Core 3.11.8 + mbed TLS 3.6.7)
# for arm64-v8a and armeabi-v7a on Linux and installs into app/src/main/jniLibs.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

NDK_ROOT="${1:-${ANDROID_NDK_HOME:-${ANDROID_HOME}/ndk/27.0.12077973}}"
CMAKE_BIN="${2:-${ANDROID_HOME}/cmake/3.22.1/bin/cmake}"
NINJA_BIN="${3:-${ANDROID_HOME}/cmake/3.22.1/bin/ninja}"
ANDROID_PLATFORM="android-26"
ABIS=("arm64-v8a" "armeabi-v7a")

if [ ! -f "${NDK_ROOT}/build/cmake/android.toolchain.cmake" ]; then
  echo "ERROR: Android NDK toolchain not found at ${NDK_ROOT}" >&2
  exit 1
fi
if [ ! -x "${CMAKE_BIN}" ]; then
  CMAKE_BIN="$(command -v cmake)"
fi
if [ ! -x "${NINJA_BIN}" ]; then
  NINJA_BIN="$(command -v ninja)"
fi

TOOLCHAIN="${NDK_ROOT}/build/cmake/android.toolchain.cmake"
DOWNLOADS="${SCRIPT_DIR}/downloads"
SRC_ROOT="${SCRIPT_DIR}/src"
BUILD_ROOT="${SCRIPT_DIR}/build"
INSTALL_ROOT="${SCRIPT_DIR}/install"
JNILIBS_ROOT="${APP_ROOT}/app/src/main/jniLibs"

mkdir -p "${DOWNLOADS}" "${SRC_ROOT}" "${BUILD_ROOT}" "${INSTALL_ROOT}" "${JNILIBS_ROOT}"

download_verify() {
  local name="$1" url="$2" sha256="$3" out="$4"
  if [ ! -f "${out}" ]; then
    echo "Downloading ${name}..."
    curl -fSL --retry 3 --connect-timeout 30 -o "${out}" "${url}"
  fi
  local actual
  actual="$(sha256sum "${out}" | awk '{print $1}')"
  if [ "${actual}" != "${sha256}" ]; then
    echo "ERROR: SHA-256 mismatch for ${name}. expected=${sha256} actual=${actual}" >&2
    rm -f "${out}"
    exit 1
  fi
  echo "SHA-256 verified: ${name}"
}

download_verify "mbedtls-3.6.7" \
  "https://github.com/Mbed-TLS/mbedtls/releases/download/mbedtls-3.6.7/mbedtls-3.6.7.tar.bz2" \
  "a7e8bcbec0e6f761b4af24f25677626b35f762f68eef79c08677a363212d11f6" \
  "${DOWNLOADS}/mbedtls-3.6.7.tar.bz2"

download_verify "openvpn3-4f3bdef" \
  "https://codeload.github.com/OpenVPN/openvpn3/tar.gz/4f3bdef73245d4ee9e8216c5d65baccc9568f6ef" \
  "522faf3f7485117423a9c398606062105c4453c11d4d5ebab45e7c209cc3a9ef" \
  "${DOWNLOADS}/openvpn3-4f3bdef.tar.gz"

download_verify "asio-1.24.0" \
  "https://codeload.github.com/chriskohlhoff/asio/tar.gz/asio-1-24-0" \
  "cbcaaba0f66722787b1a7c33afe1befb3a012b5af3ad7da7ff0f6b8c9b7a8a5b" \
  "${DOWNLOADS}/asio-1.24.0.tar.gz"

download_verify "lz4-1.10.0" \
  "https://codeload.github.com/lz4/lz4/tar.gz/v1.10.0" \
  "537512904744b35e232912055ccf8ec66d768639ff3abe5788d90d792ec5f48b" \
  "${DOWNLOADS}/lz4-1.10.0.tar.gz"

download_verify "jsoncpp-1.9.8" \
  "https://codeload.github.com/open-source-parsers/jsoncpp/tar.gz/1.9.8" \
  "51828cf3574281d2b79ec2a1c56a9e4c20cc1103711321ea96384cffb8d2d904" \
  "${DOWNLOADS}/jsoncpp-1.9.8.tar.gz"

if [ ! -f "${SRC_ROOT}/mbedtls-3.6.7/include/mbedtls/build_info.h" ]; then
  tar -xjf "${DOWNLOADS}/mbedtls-3.6.7.tar.bz2" -C "${SRC_ROOT}"
fi
if [ ! -f "${SRC_ROOT}/openvpn3-4f3bdef73245d4ee9e8216c5d65baccc9568f6ef/client/ovpncli.cpp" ]; then
  tar -xzf "${DOWNLOADS}/openvpn3-4f3bdef.tar.gz" -C "${SRC_ROOT}"
fi
if [ ! -f "${SRC_ROOT}/asio-asio-1-24-0/asio/include/asio.hpp" ]; then
  tar -xzf "${DOWNLOADS}/asio-1.24.0.tar.gz" -C "${SRC_ROOT}"
fi
if [ ! -d "${SRC_ROOT}/lz4-1.10.0" ]; then
  tar -xzf "${DOWNLOADS}/lz4-1.10.0.tar.gz" -C "${SRC_ROOT}"
fi
if [ ! -d "${SRC_ROOT}/jsoncpp-1.9.8" ]; then
  tar -xzf "${DOWNLOADS}/jsoncpp-1.9.8.tar.gz" -C "${SRC_ROOT}"
fi

# Apply mbed TLS 3.6 client hostname patch directly (immune to parent git repo / .gitignore)
OPENVPN_SRC="${SRC_ROOT}/openvpn3-4f3bdef73245d4ee9e8216c5d65baccc9568f6ef"
SSLCTX_HPP="${OPENVPN_SRC}/openvpn/mbedtls/ssl/sslctx.hpp"
python3 - "${SSLCTX_HPP}" << 'PYEOF'
import sys
from pathlib import Path

path = Path(sys.argv[1])
if not path.is_file():
    sys.exit(f"ERROR: Missing expected OpenVPN3 file: {path}")

text = path.read_text(encoding="utf-8")
marker = "if (mbedtls_ssl_set_hostname(ssl, nullptr))"

if marker in text:
    print(f"Verified patch already present in {path}")
    sys.exit(0)

target = """                if (hostname && ((c.flags & SSLConst::ENABLE_CLIENT_SNI) || c.ca_chain))
                {
                    if (mbedtls_ssl_set_hostname(ssl, hostname))
                        throw MbedTLSException("mbedtls_ssl_set_hostname failed");
                }"""

replacement = target + """
                else if (c.mode.is_client())
                {
                    // mbed TLS 3.6+ refuses to verify a client's peer certificate unless
                    // the application has made an explicit hostname decision
                    // (MBEDTLS_ERR_SSL_CERTIFICATE_VERIFICATION_WITHOUT_HOSTNAME).
                    // OpenVPN verifies peer identity through remote-cert-tls and
                    // verify-x509-name in verify_callback_client(), so record that no
                    // CN/SAN check is desired here. Chain and trust verification, key
                    // usage and OpenVPN's own identity checks are unchanged.
                    if (mbedtls_ssl_set_hostname(ssl, nullptr))
                        throw MbedTLSException("mbedtls_ssl_set_hostname failed");
                }"""

if text.count(target) != 1:
    sys.exit(f"ERROR: Expected exactly 1 hostname block in {path}, found {text.count(target)}")

updated = text.replace(target, replacement, 1)
if marker not in updated:
    sys.exit("ERROR: Patch verification failed after replacement")

path.write_text(updated, encoding="utf-8")
print(f"Applied and verified mbed TLS 3.6 hostname patch in {path}")
PYEOF

# Hard guard: never compile OpenVPN3 without the mbed TLS 3.6 hostname fix
if ! grep -Fq "if (mbedtls_ssl_set_hostname(ssl, nullptr))" "${SSLCTX_HPP}"; then
  echo "ERROR: mbed TLS 3.6 hostname patch is NOT applied in ${SSLCTX_HPP}" >&2
  exit 1
fi

JOBS="$(nproc || echo 2)"

for ABI in "${ABIS[@]}"; do
  echo "=== Building OpenVPN 3 native engine for ${ABI} ==="

  "${CMAKE_BIN}" -S "${SRC_ROOT}/mbedtls-3.6.7" -B "${BUILD_ROOT}/mbedtls-${ABI}" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="${TOOLCHAIN}" \
    -DANDROID_ABI="${ABI}" \
    -DANDROID_PLATFORM="${ANDROID_PLATFORM}" \
    -DCMAKE_BUILD_TYPE=Release \
    -DENABLE_TESTING=OFF \
    -DENABLE_PROGRAMS=OFF \
    -DCMAKE_INSTALL_PREFIX="${INSTALL_ROOT}/mbedtls-3.6.7/${ABI}" \
    -DCMAKE_MAKE_PROGRAM="${NINJA_BIN}"
  "${CMAKE_BIN}" --build "${BUILD_ROOT}/mbedtls-${ABI}" --target install -j "${JOBS}"

  "${CMAKE_BIN}" -S "${SRC_ROOT}/lz4-1.10.0/build/cmake" -B "${BUILD_ROOT}/lz4-${ABI}" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="${TOOLCHAIN}" \
    -DANDROID_ABI="${ABI}" \
    -DANDROID_PLATFORM="${ANDROID_PLATFORM}" \
    -DANDROID_STL=c++_static \
    -DCMAKE_BUILD_TYPE=Release \
    -DBUILD_SHARED_LIBS=OFF \
    -DLZ4_BUILD_CLI=OFF \
    -DCMAKE_INSTALL_PREFIX="${INSTALL_ROOT}/lz4-1.10.0/${ABI}" \
    -DCMAKE_MAKE_PROGRAM="${NINJA_BIN}"
  "${CMAKE_BIN}" --build "${BUILD_ROOT}/lz4-${ABI}" --target install -j "${JOBS}"

  "${CMAKE_BIN}" -S "${SRC_ROOT}/jsoncpp-1.9.8" -B "${BUILD_ROOT}/jsoncpp-${ABI}" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="${TOOLCHAIN}" \
    -DANDROID_ABI="${ABI}" \
    -DANDROID_PLATFORM="${ANDROID_PLATFORM}" \
    -DANDROID_STL=c++_static \
    -DCMAKE_BUILD_TYPE=Release \
    -DBUILD_SHARED_LIBS=OFF \
    -DJSONCPP_WITH_TESTS=OFF \
    -DJSONCPP_WITH_POST_BUILD_UNITTEST=OFF \
    -DCMAKE_INSTALL_PREFIX="${INSTALL_ROOT}/jsoncpp-1.9.8/${ABI}" \
    -DCMAKE_MAKE_PROGRAM="${NINJA_BIN}"
  "${CMAKE_BIN}" --build "${BUILD_ROOT}/jsoncpp-${ABI}" --target install -j "${JOBS}"

  "${CMAKE_BIN}" -S "${SCRIPT_DIR}/openvpn3" -B "${BUILD_ROOT}/openvpn3-${ABI}" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="${TOOLCHAIN}" \
    -DANDROID_ABI="${ABI}" \
    -DANDROID_PLATFORM="${ANDROID_PLATFORM}" \
    -DANDROID_STL=c++_static \
    -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_MAKE_PROGRAM="${NINJA_BIN}"
  "${CMAKE_BIN}" --build "${BUILD_ROOT}/openvpn3-${ABI}" -j "${JOBS}"

  mkdir -p "${JNILIBS_ROOT}/${ABI}"
  cp "${BUILD_ROOT}/openvpn3-${ABI}/libmyhelper_vpn_engine.so" "${JNILIBS_ROOT}/${ABI}/libmyhelper_vpn_engine.so"
  ls -lh "${JNILIBS_ROOT}/${ABI}/libmyhelper_vpn_engine.so"
done

echo "Done! Native VPN engine libraries installed under ${JNILIBS_ROOT}"
