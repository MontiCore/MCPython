# CPython:   multiple starred names in sequence pattern
# Expected:  0xB4C06
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
match x:
    case [*a, *b]:
        pass
