# Only amd64 ubuntu images have the cross compilers we need
ARG TARGETPLATFORM=linux/amd64
FROM ubuntu:24.04
ENV DEBIAN_FRONTEND=noninteractive
# Parallel jobs for the make steps below. docker_build_image.sh and the GitHub build-release
# workflow pass --build-arg CORES=$(nproc). Without this ARG the value was dropped and every
# "make -j${CORES}" ran with no job limit, fine on a 16-core builder, out of memory on a
# 4-core CI runner.
ARG CORES=4

RUN apt update -y
RUN apt-get install -y software-properties-common
RUN add-apt-repository ppa:ubuntu-toolchain-r/test -y
RUN apt update -y
# Common Java tooling
RUN apt install -y openjdk-17-jdk-headless
# Common tooling
RUN apt install -y wget
RUN apt install -y unzip
RUN apt install -y less
RUN apt install -y python3
RUN apt install -y perl
RUN apt install -y make
RUN apt install -y cmake
RUN apt install -y g++-11
RUN apt install -y git
RUN apt install -y ssh
RUN apt install -y build-essential
RUN apt install -y libtool
RUN apt install -y libpcre3-dev
RUN apt install -y libpcre3
RUN apt install -y libpcre2-dev
RUN apt install -y bison
RUN apt install -y pkg-config

# Windows toolchain
RUN apt install -y g++-mingw-w64-x86-64

# Linux ARM64 cross-compilation toolchain
RUN apt install -y gcc-aarch64-linux-gnu g++-aarch64-linux-gnu libc6-dev-arm64-cross g++-x86-64-linux-gnu gcc-x86-64-linux-gnu binutils-x86-64-linux-gnu

# For testing and debugging
RUN apt install -y emacs-nox

ENV LIBTORRENT_REVISION="a23acb7b5c71692b05170d26453c994084c14dfc"
ENV LIBTORRENT_BRANCH="RC_2_1"
ENV SWIG_VERSION="4.5.1"
# sha256 of swig-${SWIG_VERSION}.tar.gz (the SourceForge release, mirrored on dl.frostwire.com)
ENV SWIG_SHA256="7fec50b27deddab5455a9633780b6341eddfb96215a7619e93a76eb27178f653"
ENV BOOST_MAJOR="1"
ENV BOOST_VERSION="92"
ENV BOOST_MINOR="0"
ENV BOOST_DOT_VERSION="${BOOST_MAJOR}.${BOOST_VERSION}.${BOOST_MINOR}"
ENV BOOST_UNDERSCORE_VERSION="${BOOST_MAJOR}_${BOOST_VERSION}_${BOOST_MINOR}"
ENV BOOST_ROOT="/src/boost_${BOOST_UNDERSCORE_VERSION}"
# sha256 of boost_${BOOST_UNDERSCORE_VERSION}.tar.gz, as published next to it on archives.boost.io (.json)
ENV BOOST_SHA256="c4a3b310ddd2472416e091067166b0713be97c63f38c212c484ada022fd296ce"
ENV NDK_VERSION="r28c"
ENV ANDROID_API="26"
ENV ANDROID_NDK_HOME="/src/android-ndk"
ENV ANDROID_NDK_ROOT="/src/android-ndk"
ENV OPENSSL_VERSION="4.1.1"
# sha256 of openssl-${OPENSSL_VERSION}.tar.gz from https://github.com/openssl/openssl/releases
ENV OPENSSL_SHA256="cb6a1080edd2f71fd0cf785d57df479fe67998aa166151f407cb50e50db8fc62"
ENV GRADLE_VERSION="9.5.1"
ENV GRADLE_HOME="/src/gradle-${GRADLE_VERSION}"

RUN echo "CORES=$CORES" >> /etc/environment
RUN cat /etc/environment
#RUN CORES=$(nproc) && echo "CORES=$CORES" >> /etc/environment
#ENV CORES=$(nproc)

# build scripts don't stop
ENV PROCEED_WITH_BUILD=1
ENV PATH=${GRADLE_HOME}/bin:${PATH}

# third party SRC folder
RUN mkdir src

# prepare gradle
RUN cd /src \
    && wget https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip \
    && unzip gradle-${GRADLE_VERSION}-bin.zip

# prepare swig
RUN cd /src \
		&& wget -nv https://dl.frostwire.com/other/swig/swig-${SWIG_VERSION}.tar.gz \
		&& echo "${SWIG_SHA256}  swig-${SWIG_VERSION}.tar.gz" | sha256sum -c - \
		&& tar xzf swig-${SWIG_VERSION}.tar.gz \
		&& cd /src/swig-${SWIG_VERSION} \
		&& ./autogen.sh \
		&& ./configure --without-d --disable-ccache \
		&& make -j${CORES} \
    && make install

RUN swig -version

# prepare_boost
RUN cd /src \
    && wget -nv -O boost.tar.gz https://archives.boost.io/release/${BOOST_DOT_VERSION}/source/boost_${BOOST_UNDERSCORE_VERSION}.tar.gz \
    && echo "${BOOST_SHA256}  boost.tar.gz" | sha256sum -c - \
    && tar xzf boost.tar.gz \
    && cd boost_${BOOST_UNDERSCORE_VERSION} \
    && ./bootstrap.sh

# download android NDK
RUN cd /src \
    && wget -nv -O android-ndk-linux.zip https://dl.google.com/android/repository/android-ndk-${NDK_VERSION}-linux.zip \
    && unzip -qq android-ndk-linux.zip \
    && mv android-ndk-${NDK_VERSION} android-ndk

# Download OpenSSL
RUN cd /src \
    && wget -nv -O openssl.tar.gz https://www.openssl.org/source/openssl-${OPENSSL_VERSION}.tar.gz \
    && echo "${OPENSSL_SHA256}  openssl.tar.gz" | sha256sum -c - \
    && tar xzf openssl.tar.gz \
    && mv openssl-${OPENSSL_VERSION} openssl-src

# OpenSSL 4 trusts the kernel's SVE2 flag alone and, while the library loads, runs an SVE
# instruction to read the vector length. Some VMs report SVE2 without SVE, which no real CPU
# does: the Android emulator on Apple M4 Macs reports "sve2" but the chip can't run SVE outside
# streaming mode, so loading jlibtorrent died with SIGILL in _armv8_sve_get_vl_bytes. Count SVE2
# only when SVE is reported too. Affects the aarch64 builds (Android arm64, Linux arm64); the
# grep fails the build if the line it patches ever changes.
RUN cd /src/openssl-src \
    && sed -i 's/    if (getauxval(OSSL_HWCAP2) \& OSSL_HWCAP2_SVE2)/    if ((OPENSSL_armcap_P \& ARMV8_SVE) \&\& (getauxval(OSSL_HWCAP2) \& OSSL_HWCAP2_SVE2))/' crypto/armcap.c \
    && grep -q 'if ((OPENSSL_armcap_P & ARMV8_SVE) && (getauxval(OSSL_HWCAP2) & OSSL_HWCAP2_SVE2))' crypto/armcap.c

# Never add no-threads, here or for Windows below: it makes OpenSSL's locks no-ops and shares its error
# queue between threads, while libtorrent's network and disk threads and WebTorrent's DTLS threads all use
# OpenSSL at once. swig/libtorrent.hpp refuses to compile against such a build.
ENV OPENSSL_NO_OPTS="no-shared no-makedepend no-stdio no-posix-io no-ui-console no-zlib no-zlib-dynamic -fno-strict-aliasing -fvisibility=hidden -O3 -fPIC"

ENV ANDROID_TOOLCHAIN=${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64
ENV AR=${ANDROID_TOOLCHAIN}/bin/llvm-ar
ENV LD=${ANDROID_TOOLCHAIN}/bin/ld
ENV RANLIB=${ANDROID_TOOLCHAIN}/bin/llvm-ranlib

# Build OpenSSL Android arm
RUN export CC=${ANDROID_TOOLCHAIN}/bin/armv7a-linux-androideabi${ANDROID_API}-clang \
    && export PATH=${ANDROID_TOOLCHAIN}/bin:${PATH} \
    && cd /src/openssl-src \
    && ./Configure android-arm ${OPENSSL_NO_OPTS} --prefix=/openssl-android-arm \
    && make clean \
    && make -j${CORES} build_libs\
    && make install_sw \
    && cd /

# Build OpenSSL Android arm64
RUN export CC=${ANDROID_TOOLCHAIN}/bin/aarch64-linux-android${ANDROID_API}-clang \
    && export PATH=${ANDROID_TOOLCHAIN}/bin:${PATH} \
    && cd /src/openssl-src \
    && ./Configure android-arm64 ${OPENSSL_NO_OPTS} --prefix=/openssl-android-arm64 \
    && make clean \
    && make -j${CORES} build_libs \
    && make install_sw \
    && cd /

# Build OpenSSL Android x86
RUN export CC=${ANDROID_TOOLCHAIN}/bin/i686-linux-android${ANDROID_API}-clang \
    && export PATH=${ANDROID_TOOLCHAIN}/bin:${PATH} \
    && cd /src/openssl-src \
    && ./Configure android-x86 ${OPENSSL_NO_OPTS} --prefix=/openssl-android-x86 \
    && make clean \
    && make -j${CORES} build_libs \
    && make install_sw \
    && cd /

# Build OpenSSL Android x86_64
RUN export CC=${ANDROID_TOOLCHAIN}/bin/x86_64-linux-android${ANDROID_API}-clang \
    && export PATH=${ANDROID_TOOLCHAIN}/bin:${PATH} \
    && cd /src/openssl-src \
    && ./Configure android-x86_64 ${OPENSSL_NO_OPTS} --prefix=/openssl-android-x86_64 \
    && make clean \
    && make -j${CORES} build_libs \
    && make install_sw \
    && cd ..

#Build OpenSSL for Linux x86_64
ENV OPENSSL_NO_OPTS="no-tests no-shared no-comp no-dso no-egd no-makedepend no-multiblock no-nextprotoneg no-sctp no-ui-console no-zlib no-zlib-dynamic -fno-strict-aliasing -fvisibility=hidden -Os"
RUN export CC=gcc-11 \
    && cd /src/openssl-src \
    && ./Configure linux-x86_64 ${OPENSSL_NO_OPTS} -fPIC --prefix=/openssl-linux-x86_64 --libdir=lib \
    && make clean \
    && make -j${CORES} build_libs \
    && make install_sw

#Build OpenSSL for Linux ARM64
RUN export CC=aarch64-linux-gnu-gcc \
    && cd /src/openssl-src \
    && ./Configure linux-aarch64 ${OPENSSL_NO_OPTS} -fPIC --prefix=/openssl-linux-arm64 --libdir=lib \
    && make clean \
    && make -j${CORES} build_libs \
    && make install_sw

# Make clean
RUN cd /src/openssl-src \
    && make clean \
    && cd ..

#Build OpenSSL for Windows x86_64
ENV OPENSSL_NO_OPTS="no-shared no-makedepend no-stdio no-ui-console no-zlib no-zlib-dynamic no-legacy -fno-strict-aliasing -O3"
RUN cd /src \
    && mkdir windows \
    && tar xvfz openssl.tar.gz --directory windows \
    && cd /src/windows/openssl-${OPENSSL_VERSION} \
    && sed -i 's/if defined(_WIN32_WINNT) && _WIN32_WINNT *>= *0x0333/if 0/g' crypto/cryptlib.c \
    && sed -i 's/MessageBox.*//g' crypto/cryptlib.c \
    && export CC=x86_64-w64-mingw32-gcc-posix \
    && ./Configure mingw64 ${OPENSSL_NO_OPTS} --prefix=/openssl-windows-x86_64 --libdir=lib \
    && make clean \
    && make -j${CORES} build_libs \
    && make install_sw \
    && cd /openssl-windows-x86_64/lib \
    && cp libcrypto.a libcrypto.lib \
    && cp libssl.a libssl.lib

# Prepare latest version of libtorrent
ENV LIBTORRENT_REPO="https://github.com/arvidn/libtorrent"
RUN rm -fr /src/libtorrent
RUN cd /src \
    && git clone ${LIBTORRENT_REPO} \
    && cd libtorrent \
    && git fetch origin ${LIBTORRENT_BRANCH} \
    && git reset --hard ${LIBTORRENT_REVISION} \
    && git submodule update --init --recursive \
    && cd /

RUN mkdir frostwire-jlibtorrent
RUN echo "This folder will be mounted dynamically from the base of our repo every time the container is invoked via 'docker run'" > /frostwire-jlibtorrent/README.txt

# BUILD DESKTOP ARCHITECTURES (Windows and Linux x86_64 and ARM64)
RUN echo "cd /src/libtorrent && git checkout -- . && git status . && cd /frostwire-jlibtorrent/swig && ./build-windows-x86_64.sh && ./build-linux-x86_64.sh && ./build-linux-arm64.sh" > build_desktop.sh
RUN chmod +x /build_desktop.sh

# SCRIPT BUILD ANDROID X86 ONLY (ANDROID STUDIO'S EMULATOR ARCHITECTURE)
RUN echo "cd /frostwire-jlibtorrent/swig && ./build-android-x86.sh" > build_android_x86.sh
RUN chmod +x /build_android_x86.sh

# SCRIPT BUILD ANDROID X86 ONLY (ANDROID STUDIO'S EMULATOR ARCHITECTURE)
RUN echo "cd /frostwire-jlibtorrent/swig && ./build-android-x86_64.sh" > build_android_x86_64.sh
RUN chmod +x /build_android_x86_64.sh

# SCRIPT TO BUILD ANDROID ARM ONLY (armv7)
RUN echo "cd /frostwire-jlibtorrent/swig && ./build-android-arm.sh" > build_android_arm.sh
RUN chmod +x /build_android_arm.sh

# SCRIPT TO BUILD ANDROID ARM64 ONLY (armv8)
RUN echo "cd /frostwire-jlibtorrent/swig && ./build-android-arm64.sh" > build_android_arm64.sh
RUN chmod +x /build_android_arm64.sh

# SCRIPT TO BUILD ALL ANDROID ARCHITECTURES WITH ERROR CHECKING
RUN echo '#!/bin/bash\n\
set -e\n\
cd /frostwire-jlibtorrent/swig\n\
\n\
echo "========================================"\n\
echo "Building Android ARM..."\n\
echo "========================================"\n\
./build-android-arm.sh\n\
echo "✓ Android ARM build completed"\n\
ls -lh bin/release/android/armeabi-v7a/ || echo "WARNING: ARM build directory not found!"\n\
\n\
echo "========================================"\n\
echo "Building Android ARM64..."\n\
echo "========================================"\n\
./build-android-arm64.sh\n\
echo "✓ Android ARM64 build completed"\n\
ls -lh bin/release/android/arm64-v8a/ || echo "WARNING: ARM64 build directory not found!"\n\
\n\
echo "========================================"\n\
echo "Building Android x86..."\n\
echo "========================================"\n\
./build-android-x86.sh\n\
echo "✓ Android x86 build completed"\n\
ls -lh bin/release/android/x86/ || echo "WARNING: x86 build directory not found!"\n\
\n\
echo "========================================"\n\
echo "Building Android x86_64..."\n\
echo "========================================"\n\
./build-android-x86_64.sh\n\
echo "✓ Android x86_64 build completed"\n\
ls -lh bin/release/android/x86_64/ || echo "WARNING: x86_64 build directory not found!"\n\
\n\
echo "========================================"\n\
echo "All Android builds completed!"\n\
echo "========================================"\n\
ls -lh bin/release/android/*/*.so\n\
' > /build_android_all.sh
RUN chmod +x /build_android_all.sh

