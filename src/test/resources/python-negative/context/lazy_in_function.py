# CPython:   lazy import not allowed inside functions
# Expected:  0xB4C08
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
def f():
    lazy import a
