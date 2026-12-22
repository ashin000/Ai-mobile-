"""Local command handlers. Never route model output back into dispatch."""
import base64
import io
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


def screen():
    from PIL import ImageGrab
    frame = ImageGrab.grab().convert("RGB")
    frame.thumbnail((1280, 800))
    buf = io.BytesIO()
    frame.save(buf, "JPEG", quality=82)
    return base64.b64encode(buf.getvalue()).decode("ascii")


def plan(task):
    exe = os.getenv("AURA_FREEFALL")
    if not exe or not Path(exe).is_absolute():
        return "Set AURA_FREEFALL to your installed Freefall CLI path."
    result = subprocess.run([exe, "run", "--dry-run", "--text", task, "--provider",
                             "ollama:" + os.getenv("AURA_VISION", "gemma3:4b"), "--decider", "local"],
                            capture_output=True, encoding="utf-8", errors="replace", timeout=65)
    return (result.stdout.strip()[-3000:] or "No plan returned.") if not result.returncode else "Check freefall doctor."


KEYS = {"copy": ("ctrl","c"), "select all": ("ctrl","a"), "undo": ("ctrl","z"),
        "new tab": ("ctrl","t"), "next tab": ("ctrl","tab"), "back": ("alt","left"),
        "find": ("ctrl","f"), "refresh": ("f5",)}


def control(command, arg):
    import pyautogui as gui
    time.sleep(2)  # switch to target window after approval
    if command == "key" and arg in KEYS:
        gui.hotkey(*KEYS[arg])
    elif command == "scroll" and arg in ("up","down"):
        gui.scroll(4 if arg == "up" else -4)
    elif command in ("move","click") and re.fullmatch(r"\d{1,5} \d{1,5}", arg):
        x, y = map(int, arg.split())
        if not gui.onScreen(x,y):
            return "Outside the primary display."
        gui.moveTo(x, y, duration=0.35)
        if command == "click":
            gui.click()
    else:
        return "Unsupported input."
    return "Input sent."


def dispatch(path, text, language, approve, vision):
    cmd, _, arg = text.partition(" ")
    cmd = cmd.lower()
    if text.lower() == "today":
        return summary(path)
    if cmd in ("remind","reminders") or text.lower().startswith("cancel reminder "):
        return reminder(path,text)
    if cmd not in ("files","read","write","rename","screen","plan","move","click","scroll","key",
                   "search","whatsapp","email","inbox","compose"):
        return None
    if not approve(text):
        return "Declined or unavailable. Open the PC overlay and approve there."
    if cmd in ("files","read","write","rename"):
        return files(path.parent / "files",cmd,arg)
    if cmd == "screen":
        return vision(arg or "Describe this screen briefly", language, screen())
    if cmd == "plan":
        return plan(arg)
    if cmd in ("move","click","scroll","key"):
        return control(cmd,arg.lower())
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
