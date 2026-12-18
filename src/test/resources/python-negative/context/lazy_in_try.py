# CPython:   lazy import not allowed inside try/except blocks
# Expected:  0xB4C08
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
try:
    lazy import a
except E:
    pass
