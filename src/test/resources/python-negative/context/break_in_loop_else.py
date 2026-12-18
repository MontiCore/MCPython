# CPython:   'break' outside loop
# Expected:  0xB4C08
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
for x in y:
    pass
else:
    break
