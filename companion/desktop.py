"""Local command handlers. Never route model output back into dispatch."""
import base64
import json
import urllib.request
import local_actions
import recall
from vendor.freefall.capture.gate import downscale, encode_jpeg, ChangeGate
from vendor.miniskydive.actions.windows_executor import enable_windows_dpi_awareness
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import time
import urllib.parse
import webbrowser
from contextlib import closing
from datetime import date


def database(path):
    path.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
    db = sqlite3.connect(path, timeout=5)
    db.executescript("""
        CREATE TABLE IF NOT EXISTS reminders(id INTEGER PRIMARY KEY, due INTEGER, body TEXT);
        CREATE TABLE IF NOT EXISTS counts(day TEXT, category TEXT, total INTEGER,
            PRIMARY KEY(day, category));
    """)
    return db


def record(path, category):
    with closing(database(path)) as db, db:
        db.execute("INSERT INTO counts VALUES(?,?,1) ON CONFLICT(day, category) DO UPDATE SET total=total+1",
                   (date.today().isoformat(), category))


def summary(path):
    with closing(database(path)) as db:
        rows = db.execute("SELECT category,total FROM counts WHERE day=? ORDER BY total DESC",
                          (date.today().isoformat(),)).fetchall()
    return "Today · " + (" · ".join(f"{k} {v}" for k,v in rows) or "No AURA requests yet")


def due(path):
    with closing(database(path)) as db, db:
        db.execute("BEGIN IMMEDIATE")
        rows = db.execute("SELECT id,body FROM reminders WHERE due<=? ORDER BY due", (time.time(),)).fetchall()
        db.executemany("DELETE FROM reminders WHERE id=?", [(i,) for i,_ in rows])
        return [body for _,body in rows]


def reminder(path, text):
    with closing(database(path)) as db, db:
        if text.lower() == "reminders":
            return "\n".join(f"{i}. {time.ctime(t)} · {body}" for i,t,body in
                             db.execute("SELECT * FROM reminders ORDER BY due LIMIT 12")) or "No reminders."
        match = re.fullmatch(r"cancel reminder (\d{1,9})", text, re.I)
        if match:
            changed = db.execute("DELETE FROM reminders WHERE id=?", match.groups()).rowcount
            return "Cancelled." if changed else "Unknown reminder."
        match = re.fullmatch(r"remind(?: me)? in ([1-9]\d{0,4}) (minutes?|hours?) (.{1,250})", text, re.I)
        if not match:
            return "Try remind me in 20 minutes check the oven"
        number, unit, body = match.groups()
        when = int(time.time()) + int(number) * (60 if unit.lower().startswith("m") else 3600)
        rid = db.execute("INSERT INTO reminders(due,body) VALUES(?,?)", (when, body)).lastrowid
        return f"Reminder {rid} · {time.ctime(when)} · keep the overlay running."


def files(folder, command, arg):
    folder.mkdir(mode=0o700, exist_ok=True, parents=True)
    if command == "files":
        return "\n".join(sorted(p.name for p in folder.glob("*.txt") if p.is_file())[:60]) or "No text files."
    name, _, body = arg.partition(" ")
    if not re.fullmatch(r"[a-zA-Z0-9_-]{1,64}\.txt", name) or Path(name).is_reserved():
        return "Choose a simple filename like lab.txt"
    path = folder / name
    if path.is_symlink() or path.resolve().parent != folder.resolve():
        return "Invalid file."
    if command == "write" and body:
        try:
            with path.open("x", encoding="utf-8") as f:
                f.write(body)
            return "Created " + name
        except FileExistsError:
            return "Already exists. Choose another name."
    if command == "read" and path.is_file():
        with path.open(encoding="utf-8") as f:
            return f.read(3500) or "(empty)"
    if command == "rename" and path.is_file() and re.fullmatch(r"[a-zA-Z0-9_-]{1,64}\.txt", body):
        dest = folder / body
        if not dest.exists() and not dest.is_symlink() and not dest.is_reserved():
            os.link(path, dest)
            path.unlink()
            return "Renamed to " + body
    return "Check filename and command."


def offline():
    return os.getenv("AURA_OFFLINE") == "1"


def status():
    """Only inspect loopback. Never pull models or follow a redirect."""
    flags = ["Offline mode" if offline() else "Hybrid mode"]
    memory_ready = recall.available()
    flags.append("Nova memory ready" if memory_ready else recall.UNAVAILABLE)
    flags.append("Freefall + MiniSkydive parser ready" if local_actions.compile_action("page down")
                 else "Local action parser unavailable")
    class LocalOnly(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, *args):
            return None
    try:
        client = urllib.request.build_opener(urllib.request.ProxyHandler({}), LocalOnly())
        with client.open("http://127.0.0.1:11434/api/tags", timeout=3) as resp:
            installed = {m["name"] for m in json.load(resp)["models"]}
        for name, default in [("AURA_MODEL","qwen2.5:3b"), ("AURA_VISION","gemma3:4b")]:
            model = default if offline() else os.getenv(name, default)
            flags.append(f"{model} installed" if model in installed else f"Missing local model {model}")
    except (OSError, KeyError, ValueError, TypeError):
        flags.append("Ollama unavailable. Reminders and input still work.")
    return "\n".join(flags)


def screen(gate=None):
    from PIL import ImageGrab
    enable_windows_dpi_awareness()
    frame = ImageGrab.grab()
    if gate is not None and not gate.check(frame, time.monotonic())[0]:
        return None
    return base64.b64encode(encode_jpeg(downscale(frame, 1280), quality=82)).decode("ascii")


def observe(gate, vision):
    image = screen(gate)
    if image is None:
        return None
    return vision("Summarize visible work in one sentence", "English", image)


def plan(task):
    exe = os.getenv("AURA_FREEFALL")
    if not exe or not Path(exe).is_absolute():
        return "Set AURA_FREEFALL to your installed Freefall CLI path."
    result = subprocess.run([exe, "run", "--dry-run", "--text", task, "--provider",
                             "ollama:" + os.getenv("AURA_VISION", "gemma3:4b"), "--decider", "local"],
                            capture_output=True, encoding="utf-8", errors="replace", timeout=65)
    return (result.stdout.strip()[-3000:] or "No plan returned.") if not result.returncode else "Check freefall doctor."


def control(text, approve):
    return local_actions.perform(text, approve)


def dispatch(path, text, language, approve, vision):
    cmd, _, arg = text.partition(" ")
    cmd = cmd.lower()
    if text.lower() == "today":
        return summary(path)
    if cmd in ("remind","reminders") or text.lower().startswith("cancel reminder "):
        return reminder(path,text)
    if cmd in ("search","whatsapp","email","inbox","compose") and offline():
        return "Web actions are disabled in offline mode."
    if cmd in ("move", "click", "scroll", "key", "browser", "page", "press", "do"):
        return control(arg if cmd == "do" else text, approve)
    if cmd == "plan":
        preview = local_actions.perform(arg, approve, preview=True)
        if preview.startswith("Preview"):
            return preview
    if cmd not in ("files","read","write","rename","screen","plan",
                   "search","whatsapp","email","inbox","compose"):
        return None
    if not approve(text):
        return "Declined or unavailable. Open the PC overlay and approve there."
    if cmd in ("files","read","write","rename"):
        return files(path.parent / "files",cmd,arg)
    if cmd == "screen":
        return vision(arg or "Describe this screen briefly", language, screen())
    if cmd == "plan":
        if not offline() and os.getenv("AURA_FREEFALL"):
            return plan(arg)
        return vision("Explain how to do this on the shown screen. Give instructions only: " + arg,
                      language, screen())
    quote = lambda s: urllib.parse.quote(s,safe="")
    if cmd == "search":
        url = "https://www.google.com/search?q=" + quote(arg)
    elif cmd == "inbox":
        url = "https://mail.google.com/mail/u/0/#inbox"
    elif cmd == "email":
        url = "https://mail.google.com/mail/u/0/#search/" + quote(arg)
    else:
        recipient, _, body = arg.partition(" ")
        if cmd == "whatsapp" and re.fullmatch(r"[1-9]\d{7,14}", recipient):
            url = "https://wa.me/" + recipient + "?text=" + quote(body)
        elif cmd == "compose" and re.fullmatch(r"[\w.+-]+@[\w.-]+\.[A-Za-z]+", recipient):
            url = "https://mail.google.com/mail/?view=cm&fs=1&to=" + quote(recipient) + "&body=" + quote(body)
        else:
            return "Check recipient. Use a full international number or email address."
    return "Browser opened. Review any draft before sending." if webbrowser.open(url) else "Browser unavailable."
