"""Small always-on-top Windows command bar. Only Tk's main thread touches widgets."""
from queue import Queue, Empty
from threading import Event, Thread
import time
import tkinter as tk
from tkinter import messagebox

import desktop


def run(host, serve, ask, db, vision):
    desktop.enable_windows_dpi_awareness()
    root = tk.Tk()
    root.title("AURA")
    root.configure(bg="#12161d")
    root.overrideredirect(True)
    root.attributes("-topmost", True)
    root.geometry(f"410x166+{max(0,root.winfo_screenwidth()//2-205)}+48")
    events = Queue()
    live = None
    working = False
    origin = [0,0]
    bar = tk.Frame(root, bg="#12161d")
    bar.pack(fill="x", padx=10, pady=6)
    title = tk.Label(bar, text="◉   A U R A    /    " + ("OFFLINE" if desktop.offline() else "LOCAL"), bg="#12161d", fg="#7ce7d5",
                     font=("Segoe UI",10,"bold"), cursor="fleur")
    title.pack(side="left")

    def drag(e):
        origin[:] = [e.x_root-root.winfo_x(), e.y_root-root.winfo_y()]

    title.bind("<Button-1>", drag)
    title.bind("<B1-Motion>",lambda e:root.geometry(f"+{max(0,e.x_root-origin[0])}+{max(0,e.y_root-origin[1])}"))
    field = tk.Entry(root, bg="#222b36", fg="white", insertbackground="white",
                     font=("Segoe UI",12), relief="flat")
    field.pack(fill="x", padx=12, ipady=5)
    output = tk.Text(root, wrap="word", font=("Segoe UI",10), bg="#12161d", fg="#cfdbea",
                     relief="flat", height=4)
    output.pack(fill="both", expand=True, padx=12, pady=6)

    def show(value):
        output.configure(state="normal")
        output.delete("1.0","end")
        output.insert("end",value)
        output.configure(state="disabled")

    def button(text, action):
        b = tk.Button(bar,text=text,command=action,relief="flat",bg="#222b36",fg="white",padx=8)
        b.pack(side="right",padx=2)
        return b

    def approve(text):
        done = Event()
        result = []
        events.put(("approval",(text,done,result,time.monotonic()+35)))
        return done.wait(35) and result[0]

    def worker(text, watch):
        try:
            reply = desktop.observe(watch, vision) if watch else ask(text, approve=approve)
        except Exception as exc:
            reply = f"Request failed ({type(exc).__name__}). Check local setup."
        events.put(("answer",(reply,watch)))

    def send(event=None, watch=False):
        nonlocal working
        text = "live" if watch else field.get().strip()
        if not text or working:
            return
        working = True
        if not watch:
            field.delete(0,"end")
            show("Working locally…")
        Thread(target=worker,args=(text,watch),daemon=True).start()

    def observe():
        if live:
            send(watch=live)

    def toggle():
        nonlocal live
        if not live and not messagebox.askyesno("Screen analysis",
                "Send repeated full primary-screen snapshots to local Ollama until you stop? Close sensitive windows first.",parent=root):
            return
        live = None if live else desktop.ChangeGate(threshold=1.5, heartbeat_s=60)
        watch_button.configure(text="Stop live" if live else "Live",bg="#974239" if live else "#222b36")
        if live and not working:
            observe()
        elif not live:
            show("Screen monitoring stopped.")

    def poll():
        nonlocal working
        try:
            kind, data = events.get_nowait()
            if kind == "approval":
                text,done,result,expires = data
                if time.monotonic() < expires:
                    ok = messagebox.askyesno("AURA · approve once",
                        "Run this request on the PC? Screen and plan capture the display. Input starts after 2 seconds.\n\n"+text,
                        default="no",parent=root)
                    result.append(ok and time.monotonic()<expires)
                    done.set()
            elif kind == "answer":
                working = False
                reply,watch = data
                if reply and (not watch or watch is live):
                    show(reply)
                if live:
                    root.after(8000,observe)
            else:
                messagebox.showinfo("AURA",data,parent=root)
        except Empty:
            pass
        root.after(100,poll)

    def clock():
        for body in desktop.due(db):
            events.put(("notice","Reminder · "+body))
        root.after(5000,clock)

    def listen():
        try:
            serve(host,approve)
        except Exception as exc:
            events.put(("notice",f"Phone link unavailable ({type(exc).__name__}). Check IP and port."))

    button("×",root.destroy)
    button("Ask",send)
    watch_button = button("Live",toggle)
    button("Today",lambda:show(desktop.summary(db)))
    field.bind("<Return>",send)
    field.focus_set()
    show("Try “offline status”, “recall lab” or “plan page down”. Drag the title to move.")
    if host:
        Thread(target=listen,daemon=True).start()
    poll()
    clock()
    root.mainloop()
