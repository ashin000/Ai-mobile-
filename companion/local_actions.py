"""Freefall phrase -> MiniSkydive line parser -> reviewed Windows input."""
import asyncio
import re
import threading
import time

from vendor.freefall import instant
from vendor.miniskydive.actions.parser import parse_action_line
from vendor.miniskydive.actions.windows_executor import WindowsExecutor, get_windows_primary_bounds

KEYS = {"copy": "ctrl+c", "select all": "ctrl+a", "undo": "ctrl+z",
        "new tab": "ctrl+t", "next tab": "ctrl+tab", "previous tab": "ctrl+shift+tab",
        "back": "alt+left", "find": "ctrl+f", "refresh": "f5"}
CHORDS = frozenset(KEYS.values()) | {"ctrl+r", "alt+right"}
INPUT_LOCK = threading.Lock()


def compile_action(text):
    phrase = text.strip().lower().rstrip(".!?")
    _, _, width, height = get_windows_primary_bounds()
    if re.fullmatch(r"(move|click) [0-9]{1,5} [0-9]{1,5}", phrase):
        _, x, y = phrase.split()
        if int(x) >= width or int(y) >= height or max(int(x),int(y)) > 10000:
            return None
        return parse_action_line(phrase)
    if phrase.startswith("key "):
        shortcut = KEYS.get(phrase[4:])
        if not shortcut:
            return None
        phrase = "press " + shortcut
    # The user can explicitly identify a browser target. Never guess the focused app.
    browser = phrase.startswith("browser ")
    if browser:
        phrase = phrase[8:]
    try:
        intent = instant.match(phrase, platform="windows", app="chrome" if browser else None)
        if not intent or intent.kind not in ("press", "scroll"):
            return None
        lines = instant.plan(intent, width, height)
    except (ValueError, OverflowError):
        return None
    if len(lines) != 1:
        return None
    action = parse_action_line(lines[0])
    if not action:
        return None
    if action.verb == "press":
        normalized = [{"control": "ctrl", "option": "alt"}.get(k,k) for k in action.args["keys"]]
        if "+".join(normalized) in CHORDS:
            return action
    if action.verb == "scroll" and not action.args["dx"] and 0 < abs(action.args["dy"]) <= 10000:
        return action
    return None


def perform(text, approve, preview=False):
    phrases = re.split(r"\s+then\s+", text.strip(), flags=re.I)
    if len(phrases) > 4 or any(not p.isprintable() for p in phrases):
        return "Use one to four printable input commands."
    steps = [compile_action(phrase) for phrase in phrases]
    if any(step is None for step in steps):
        return "Unsupported input."
    if preview:
        return "Preview only\n" + "\n".join(step.raw for step in steps)
    if not INPUT_LOCK.acquire(blocking=False):
        return "Another input request is pending."
    try:
        deadline = time.monotonic() + 78
        for i, step in enumerate(steps, 1):
            if time.monotonic() >= deadline:
                return "Request expired. No further input sent."
            if not approve(f"Step {i}/{len(steps)} · {step.raw}\nSwitch to the target within 2 seconds."):
                return f"Declined or timed out before step {i}. No further input sent."
            time.sleep(2)
            if time.monotonic() >= deadline:
                return "Request expired. No further input sent."
            result = asyncio.run(WindowsExecutor().execute(step, None))
            if not result.ok:
                return f"Stopped at step {i}. " + (result.error or "Windows input unavailable.")
        return "Input sent."
    finally:
        INPUT_LOCK.release()
