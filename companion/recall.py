"""Run the bundled independent Nova memory filter over stdin. No notes on argv."""
import json
from pathlib import Path
import shutil
import subprocess

FILTER = Path(__file__).resolve().parents[1] / "tools" / "nova-memory" / "filter.mts"
UNAVAILABLE = "Local memory filter unavailable. Install Node.js 24 LTS and restart AURA."


def select(documents, query="", limit=20, recent=0):
    if not documents:
        return []
    node = shutil.which("node")
    if not node:
        return None
    payload = dict(documents=documents, query=query, limit=limit, recent=recent)
    try:
        result = subprocess.run(
            [node, str(FILTER)], cwd=FILTER.parent, input=json.dumps(payload).encode(),
            capture_output=True, timeout=12, check=True,
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
        indices = json.loads(result.stdout)
        if isinstance(indices, list) and len(indices) <= limit and all(
            type(i) is int and 0 <= i < len(documents) for i in indices
        ):
            return indices
    except (OSError, subprocess.SubprocessError, ValueError):
        pass
    return None


def available():
    return select(["book", "password: demo12345", "sky"], "sky book password") == [0, 2]
