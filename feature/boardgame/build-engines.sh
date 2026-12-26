#!/usr/bin/env bash
# 在独立构建目录中编译 arm64 子进程，源码包可提前放进缓存以离线构建。
set -eu
export SOURCE_DATE_EPOCH=0
export PATH="$SDK/cmake/3.22.1/bin:$(echo "$NDK"/toolchains/llvm/prebuilt/*/bin):$PATH"
mkdir -p "$CACHE" "$OUT" "$WORK"
cd "$WORK"
source_archive() {
    local archive="$CACHE/$2.tar.gz"
    if [ ! -f "$archive" ]; then
        curl --retry 3 -fsSL "https://codeload.github.com/$1/tar.gz/$2" -o "$archive.part"
        echo "$3  $archive.part" | shasum -a 256 -c -
        mv "$archive.part" "$archive"
    fi
    echo "$3  $archive" | shasum -a 256 -c -
    if [ ! -d "$4" ]; then
        mkdir -p "$4.tmp"
        tar -xzf "$archive" -C "$4.tmp" --strip-components=1
        mv "$4.tmp" "$4"
    fi
}
source_archive official-stockfish/Stockfish sf_16 a1600ebdaf4e324ba3e10cec2e0c9a810dc64c6f0db5cc955b2fd5e1eefa1cc6 stockfish
source_archive dhbloo/rapfi 1387d11312190ec66665d361ff07a7c70221b78a a12ab91d2bd14cd34ba31ac22cada55a54869286cc88f07ddd00bce7fea4a108 rapfi
source_archive eigenteam/eigen-git-mirror 3.3.7 a8d87c8df67b0404e97bcef37faf3b140ba467bc060e2b883192165b319cea8d eigen
source_archive lightvector/KataGo v1.16.3 3e9764cd9900a660ba2f87945167ed47fe1f38167498c91253ca865d00acf5c7 katago

# Bionic 自带 pthread，Eigen 使用上方固定版本的头文件。
sed -i.bak 's/PRIVATE pthread/PRIVATE/' rapfi/Rapfi/CMakeLists.txt
sed -i.bak 's/find_package(Eigen3 REQUIRED)//' katago/cpp/CMakeLists.txt
for file in katago/cpp/core/sha2.cpp katago/cpp/dataio/numpywrite.cpp katago/cpp/neuralnet/desc.cpp; do
    grep -q '^#include <endian.h>' "$file" || sed -i.bak '1i\
#include <endian.h>
' "$file"
done
build_engine() {
    cmake -GNinja -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
        -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-24 -DCMAKE_BUILD_TYPE=Release \
        -DCMAKE_C_FLAGS="-ffile-prefix-map=$PWD=." -DCMAKE_CXX_FLAGS="-ffile-prefix-map=$PWD=." \
        -DCMAKE_EXE_LINKER_FLAGS="-Wl,-z,max-page-size=16384 -Wl,--build-id=none" -B "$@"
    cmake --build "$1" -j6
}
build_engine go-build -S katago/cpp -DUSE_BACKEND=EIGEN -DNO_GIT_REVISION=1 -DEIGEN3_INCLUDE_DIRS="$PWD/eigen"
build_engine rapfi-build -S rapfi/Rapfi -DNO_COMMAND_MODULES=ON -DUSE_NEON=ON -DUSE_NEON_DOTPROD=OFF
make -C stockfish/src -j6 stockfish GIT_SHA= GIT_DATE= ARCH=armv8 COMP=ndk KERNEL=Linux OS=Android \
    CXX=aarch64-linux-android24-clang++ EXTRACXXFLAGS=-DNNUE_EMBEDDING_OFF \
    EXTRALDFLAGS="-static-libstdc++ -Wl,-z,max-page-size=16384 -Wl,--build-id=none"
llvm-strip --remove-section=.comment -o "$OUT/libkatago.so" go-build/katago
llvm-strip --remove-section=.comment -o "$OUT/librapfi.so" rapfi-build/pbrain-rapfi
llvm-strip --remove-section=.comment -o "$OUT/libstockfish.so" stockfish/src/stockfish
