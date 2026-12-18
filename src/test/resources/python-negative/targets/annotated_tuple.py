# CPython:   only single target (not tuple) can be annotated
# Expected:  parse error
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
a, b: int = 1, 2
