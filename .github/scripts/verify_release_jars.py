#!/usr/bin/env python3
"""Checks a directory of jlibtorrent release jars before they are published.

Usage: verify_release_jars.py <dir> <version> [--checksums]

For each of the 12 jars a release ships it checks that the jar exists and, for the native jars,
that it holds exactly the native library NativeLibraryLoader looks for, at that path, built for
the right CPU, carrying <version> (the Java side refuses a library of another version), and, on
64-bit Android, with 16 KB aligned LOAD segments (required by Android 15+ devices with 16 KB
pages). It also checks the Android library (jlibtorrent-android-<version>.aar, built from those jars
by build_android_aar.py): its manifest, that classes.jar is the Java jar and each jni/<abi> library
is byte-identical to its Android jar's (so the checks above cover it), and its consumer keep rules.
Exits non-zero listing every problem.
"""

from pathlib import Path
import hashlib
import re
import struct
import sys
import zipfile

# ELF e_machine, PE Machine and Mach-O cputype values.
EM_386, EM_ARM, EM_X86_64, EM_AARCH64 = 3, 40, 62, 183
PE_AMD64 = 0x8664
MACHO_X86_64, MACHO_ARM64 = 0x01000007, 0x0100000C

# jar name prefix -> (path inside the jar, format, expected machine, needs 16 KB alignment)
NATIVE_JARS = {
    "jlibtorrent-macosx-arm64": ("lib/arm64/libjlibtorrent.arm64.dylib", "macho", MACHO_ARM64, False),
    "jlibtorrent-macosx-x86_64": ("lib/x86_64/libjlibtorrent.x86_64.dylib", "macho", MACHO_X86_64, False),
    "jlibtorrent-linux-x86_64": ("lib/x86_64/libjlibtorrent.so", "elf", EM_X86_64, False),
    "jlibtorrent-linux-arm64": ("lib/arm64/libjlibtorrent.so", "elf", EM_AARCH64, False),
    "jlibtorrent-windows": ("lib/x86_64/jlibtorrent.dll", "pe", PE_AMD64, False),
    "jlibtorrent-android-arm": ("lib/armeabi-v7a/libjlibtorrent.so", "elf", EM_ARM, False),
    "jlibtorrent-android-arm64": ("lib/arm64-v8a/libjlibtorrent.so", "elf", EM_AARCH64, True),
    "jlibtorrent-android-x86": ("lib/x86/libjlibtorrent.so", "elf", EM_386, False),
    "jlibtorrent-android-x86_64": ("lib/x86_64/libjlibtorrent.so", "elf", EM_X86_64, True),
}
NATIVE_SUFFIXES = (".so", ".dll", ".dylib")


def elf_info(data):
    """(e_machine, [p_align of each PT_LOAD segment]) of an ELF image."""
    is64 = data[4] == 2
    endian = "<" if data[5] == 1 else ">"
    machine = struct.unpack_from(endian + "H", data, 18)[0]
    if is64:
        phoff = struct.unpack_from(endian + "Q", data, 0x20)[0]
        phentsize, phnum = struct.unpack_from(endian + "HH", data, 0x36)
    else:
        phoff = struct.unpack_from(endian + "I", data, 0x1C)[0]
        phentsize, phnum = struct.unpack_from(endian + "HH", data, 0x2A)
    aligns = []
    for i in range(phnum):
        offset = phoff + i * phentsize
        if struct.unpack_from(endian + "I", data, offset)[0] != 1:  # PT_LOAD
            continue
        if is64:
            aligns.append(struct.unpack_from(endian + "Q", data, offset + 48)[0])
        else:
            aligns.append(struct.unpack_from(endian + "I", data, offset + 28)[0])
    return machine, aligns


def machine_of(data, fmt):
    if fmt == "elf":
        if data[:4] != b"\x7fELF":
            return None
        return elf_info(data)[0]
    if fmt == "pe":
        if data[:2] != b"MZ":
            return None
        pe = struct.unpack_from("<I", data, 0x3C)[0]
        if data[pe:pe + 4] != b"PE\0\0":
            return None
        return struct.unpack_from("<H", data, pe + 4)[0]
    if fmt == "macho":
        if data[:4] != b"\xcf\xfa\xed\xfe":  # 64-bit little-endian Mach-O
            return None
        return struct.unpack_from("<I", data, 4)[0]
    return None


def read_pins():
    swig = Path(__file__).resolve().parents[2] / "swig"
    scripts = [(swig / f).read_text() for f in ("build-utils.shinc", "Dockerfile")]
    pins = []
    for key, pattern in (("OPENSSL_VERSION", r"\d+\.\d+\.\d+"), ("LIBTORRENT_REVISION", "[0-9a-f]{40}")):
        values = [re.findall(rf'^(?:export|ENV) {key}="?({pattern})"?(?:\s|$)', s, re.M) for s in scripts]
        if len(values[0]) != 1 or values[0] != values[1]:
            raise ValueError(f"missing or inconsistent {key} in build-utils.shinc and Dockerfile")
        pins.append(values[0][0])
    return tuple(pins)


OPENSSL, LIBTORRENT = read_pins()


def check_versions(data, version, name, problems):
    for label, value in (("jlibtorrent", version), ("libtorrent", LIBTORRENT)):
        if not re.search(rb"(?<![0-9a-f.])" + re.escape(value.encode()) + rb"\0", data):
            problems.append(f"{name}: missing {label} {value}")
    versions = set(re.findall(rb"OpenSSL (\d+\.\d+\.\d+[a-z]*) ", data))
    if versions != {OPENSSL.encode()}:
        problems.append(f"{name}: expected OpenSSL {OPENSSL}, found {sorted(versions)}")


def check_thread_backend(data, fmt, name, problems):
    # OpenSSL 4.1 embeds the linked thread implementation's source filename
    # in its error strings, even after stripping. Reject missing or mixed evidence.
    expected = b"win" if fmt == "pe" else b"pthread"
    backends = set(re.findall(rb"threads_(none|pthread|win)\.c\x00", data))
    if backends != {expected}:
        problems.append(f"{name}: expected OpenSSL threads_{expected.decode()}.c, found {sorted(backends)}")


def check_native(directory, version, prefix, spec, problems):
    before = len(problems)
    path, fmt, machine, needs_16k = spec
    name = f"{prefix}-{version}.jar"
    try:
        jar = zipfile.ZipFile(f"{directory}/{name}")
    except FileNotFoundError:
        problems.append(f"{name}: missing")
        return
    with jar:
        natives = [n for n in jar.namelist() if n.endswith(NATIVE_SUFFIXES)]
        if natives != [path]:
            problems.append(f"{name}: expected only {path}, found {natives}")
            if path not in natives:
                return
        data = jar.read(path)
    found = machine_of(data, fmt)
    if found != machine:
        problems.append(f"{name}: {path} is not a {fmt} binary for machine {machine:#x} (found {found})")
        return
    check_versions(data, version, name, problems)
    check_thread_backend(data, fmt, name, problems)
    if needs_16k:
        aligns = elf_info(data)[1]
        if not aligns or min(aligns) < 16384:
            problems.append(f"{name}: LOAD segments aligned to {aligns}, Android needs 16384")
    if len(problems) == before:
        print(f"ok  {name}  {path}  {len(data)} bytes")


def check_java(directory, version, problems):
    for suffix in ("", "-sources", "-javadoc"):
        name = f"jlibtorrent-{version}{suffix}.jar"
        try:
            with zipfile.ZipFile(f"{directory}/{name}") as jar:
                names = set(jar.namelist())
                if not suffix:
                    jni = "com/frostwire/jlibtorrent/swig/libtorrent_jni.class"
                    # CONSTANT_Utf8 with the exact JNI version string.
                    expected = b"\x01" + struct.pack(">H", len(version)) + version.encode()
                    if jni not in names or expected not in jar.read(jni):
                        problems.append(f"{name}: missing JNI version {version}")
        except FileNotFoundError:
            problems.append(f"{name}: missing")
            continue
        wanted = {
            "": "com/frostwire/jlibtorrent/SessionManager.class",
            "-sources": "com/frostwire/jlibtorrent/SessionManager.java",
            "-javadoc": "com/frostwire/jlibtorrent/SessionManager.html",
        }[suffix]
        if wanted not in names:
            problems.append(f"{name}: has no {wanted}")
        else:
            print(f"ok  {name}")


AAR_ABIS = {  # ABI directory in the AAR -> the Android jar holding the same library
    "armeabi-v7a": "jlibtorrent-android-arm",
    "arm64-v8a": "jlibtorrent-android-arm64",
    "x86": "jlibtorrent-android-x86",
    "x86_64": "jlibtorrent-android-x86_64",
}


def check_aar(directory, version, problems):
    name = f"jlibtorrent-android-{version}.aar"
    try:
        aar = zipfile.ZipFile(f"{directory}/{name}")
    except FileNotFoundError:
        problems.append(f"{name}: missing")
        return
    with aar:
        names = set(aar.namelist())
        before = len(problems)
        for required in ("AndroidManifest.xml", "classes.jar", "proguard.txt", "R.txt"):
            if required not in names:
                problems.append(f"{name}: has no {required}")
        if "AndroidManifest.xml" in names:
            manifest = aar.read("AndroidManifest.xml").decode()
            if 'package="com.frostwire.jlibtorrent"' not in manifest or "minSdkVersion" not in manifest:
                problems.append(f"{name}: AndroidManifest.xml lacks the package or minSdkVersion")
        if "classes.jar" in names:
            with open(f"{directory}/jlibtorrent-{version}.jar", "rb") as f:
                if aar.read("classes.jar") != f.read():
                    problems.append(f"{name}: classes.jar differs from jlibtorrent-{version}.jar")
        if "proguard.txt" in names and "libtorrent_jni" not in aar.read("proguard.txt").decode():
            problems.append(f"{name}: proguard.txt doesn't keep libtorrent_jni")
        for abi, prefix in AAR_ABIS.items():
            entry = f"jni/{abi}/libjlibtorrent.so"
            if entry not in names:
                problems.append(f"{name}: has no {entry}")
                continue
            with zipfile.ZipFile(f"{directory}/{prefix}-{version}.jar") as jar:
                if aar.read(entry) != jar.read(NATIVE_JARS[prefix][0]):
                    problems.append(f"{name}: {entry} differs from {prefix}-{version}.jar")
        expected = {f"jni/{abi}/libjlibtorrent.so" for abi in AAR_ABIS}
        unexpected = [n for n in aar.namelist() if n.endswith(NATIVE_SUFFIXES)
                      and (n not in expected or aar.namelist().count(n) != 1)]
        if unexpected:
            problems.append(f"{name}: unexpected or duplicate native libraries: {unexpected}")
        if len(problems) == before:
            print(f"ok  {name}")


def release_files(version):
    files = {f"{prefix}-{version}.jar" for prefix in NATIVE_JARS}
    files.update(f"jlibtorrent-{version}{suffix}.jar" for suffix in ("", "-sources", "-javadoc"))
    files.add(f"jlibtorrent-android-{version}.aar")
    return files


def check_checksums(directory, version):
    """Require one matching entry per published file, using only expected filenames."""
    root = Path(directory)
    remaining = release_files(version)
    for line in (root / "SHA256SUMS.txt").read_text(encoding="ascii").splitlines():
        digest, _, name = line.partition("  ")
        if name not in remaining or not re.fullmatch("[0-9a-f]{64}", digest):
            raise ValueError(f"unexpected, duplicate or malformed SHA256SUMS entry: {line!r}")
        remaining.remove(name)
        if hashlib.sha256((root / name).read_bytes()).hexdigest() != digest:
            raise ValueError(f"checksum mismatch for {name}")
    if remaining:
        raise ValueError(f"missing checksums for {sorted(remaining)}")


def main():
    if len(sys.argv) != 3 and sys.argv[3:] != ["--checksums"]:
        sys.exit(__doc__)
    directory, version = sys.argv[1], sys.argv[2]
    if sys.argv[3:]:
        try:
            check_checksums(directory, version)
        except (ValueError, OSError) as error:
            sys.exit(str(error))
    problems = []
    check_java(directory, version, problems)
    for prefix, spec in NATIVE_JARS.items():
        check_native(directory, version, prefix, spec, problems)
    check_aar(directory, version, problems)
    if problems:
        print("\n".join(["", "PROBLEMS:"] + problems))
        sys.exit(1)
    print(f"\nAll 12 jlibtorrent {version} jars and the Android AAR check out.")


if __name__ == "__main__":
    main()
