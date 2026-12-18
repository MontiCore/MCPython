# CPython:   invalid syntax
# Expected:  0xB4C01
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
# MCPython reads this as an annotated assignment to the target lambda x: int
lambda x: int: x
