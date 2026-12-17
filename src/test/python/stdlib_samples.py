# (c) https://github.com/MontiCore/monticore
"""Copies the files of a Python standard library that the running Python compiles.

Usage: python stdlib_samples.py <Lib folder> <target folder> [--with-tests]

Files that do not compile are left out (e.g. deliberately broken ones). Without --with-tests the
tests of the library are left out too.
"""
import shutil
import sys
import warnings
from pathlib import Path


def is_test(path):
    return any(part in ("test", "tests", "idle_test") for part in path.parts[:-1])


def main(lib, target, with_tests):
    warnings.simplefilter("ignore")
    copied = 0
    invalid = []
    for source in sorted(lib.rglob("*.py")):
        relative = source.relative_to(lib)
        if is_test(relative) and not with_tests:
            continue
        try:
            compile(source.read_bytes(), str(relative), "exec")
        except (SyntaxError, ValueError):
            invalid.append(relative.as_posix())
            continue
        copy = target / relative
        copy.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, copy)
        copied += 1
    print(f"{copied} files are valid Python {sys.version.split()[0]}, "
          f"{len(invalid)} are not: {', '.join(invalid) or '-'}")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]), "--with-tests" in sys.argv[3:])
