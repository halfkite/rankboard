"""Fail CI if any reflection, MethodHandle, or dynamic class lookup appears in production source."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "src" / "main" / "java"
PATTERN = re.compile(
    r"java\.lang\.reflect|MethodHandles?|Class\.forName|"
    r"getDeclaredMethod|getDeclaredField|getDeclaredConstructor|"
    r"getMethod\(|getConstructor\(|getMethods\(|getFields\("
)


def main():
    hits = []
    for path in sorted(SRC.rglob("*.java")):
        text = path.read_text(encoding="utf-8")
        for lineno, line in enumerate(text.splitlines(), 1):
            if PATTERN.search(line):
                hits.append(f"{path.relative_to(ROOT)}:{lineno}: {line.strip()}")
    if hits:
        raise SystemExit("Zero-reflection check failed:\n" + "\n".join(hits))
    file_count = sum(1 for _ in SRC.rglob("*.java"))
    print(f"ZERO_REFLECTION_OK: {file_count} Java files scanned")


if __name__ == "__main__":
    main()
