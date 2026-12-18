# CPython:   'async for' outside async function
# Expected:  0xB4C08
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
def f():
    async for x in y:
        pass
