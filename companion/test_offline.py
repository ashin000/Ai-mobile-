"""Exercise the actual bundled code without model downloads or physical input."""
import base64
import io
import json
import os
from pathlib import Path
import sqlite3
import socket
from contextlib import closing
import tempfile
import unittest
from unittest.mock import Mock, patch

from PIL import Image
import aura
import desktop
import local_actions
import recall
from vendor.miniskydive.actions import windows_executor as win
from vendor.miniskydive.types import ActionResult


class OfflineTests(unittest.TestCase):
    def setUp(self):
        tmp = self.enterContext(tempfile.TemporaryDirectory())
        self.enterContext(patch.object(aura, "DB", Path(tmp)/"notes.db"))
        self.enterContext(patch.dict(os.environ, AURA_OFFLINE="1",
                                     AURA_FREEFALL="unused", AURA_SKYDIVE="unused"))
        # Windows asyncio constructs its internal socket pair on loopback.
        connect = socket.socket.connect

        def local_only(sock, address):
            if isinstance(address, tuple) and address[0] in ("127.0.0.1", "::1"):
                return connect(sock, address)
            raise AssertionError("Unexpected external connection")

        self.enterContext(patch.object(socket.socket, "connect", local_only))
        self.enterContext(patch("local_actions.time.sleep"))

    def test_external_connections_remain_blocked(self):
        with socket.socket() as sock, self.assertRaisesRegex(AssertionError, "external connection"):
            sock.connect(("192.0.2.1", 443))

    def test_nova_ranks_old_tamil_and_english_notes(self):
        self.assertTrue(recall.available())
        aura.ask("remember கல்லூரி lab Friday")
        with closing(sqlite3.connect(aura.DB)) as db, db:
            db.executemany("INSERT INTO notes(body) VALUES (?)", [(f"Test {i}",) for i in range(25)])
        self.assertNotIn("Friday", aura.ask("memory"))
        self.assertIn("Friday", aura.ask("recall கல்லூரி"))
        self.assertIn("Friday", aura.notes(query="which day is lab", context=True))
        aura.ask("forget 1")
        self.assertEqual(aura.ask("recall lab"), "No matching notes.")

    def test_sensitive_note_is_not_written(self):
        self.assertIn("not saved", aura.ask("remember password: example1234"))
        with closing(sqlite3.connect(aura.DB)) as db, db:
            self.assertIsNone(db.execute("SELECT name FROM sqlite_master WHERE name='notes'").fetchone())
        with patch("recall.shutil.which",return_value=None):
            self.assertIn("Node.js", aura.ask("remember example"))

    def test_no_external_adapters_or_browser(self):
        with patch("desktop.webbrowser.open") as browser, patch("desktop.plan") as planner, \
                patch("desktop.screen",return_value="test"), patch("aura.chat",return_value="advice"), \
                patch("aura.skydive") as mcp, patch("aura.subprocess.Popen"):
            for text in ("inbox", "compose user@example.org hi", "search Python", "whatsapp 919999999999 hi"):
                self.assertIn("disabled", aura.ask(text, approve=lambda _: True))
            self.assertEqual(aura.ask("plan locate settings",approve=lambda _:True), "advice")
            aura.ask("open paint")
            browser.assert_not_called()
            planner.assert_not_called()
            mcp.assert_not_called()

    def test_gate_avoids_duplicate_inference_and_refreshes(self):
        gate = desktop.ChangeGate(heartbeat_s=60)
        frame = Image.new("RGB", (1920,1080), "white")
        dark = Image.new("RGB", frame.size, "black")
        vision = Mock(return_value="view")
        with patch("PIL.ImageGrab.grab", side_effect=[frame,frame,frame,dark]), \
                patch("desktop.time.monotonic",side_effect=[0,8,61,69]):
            self.assertEqual(desktop.observe(gate,vision),"view")
            self.assertIsNone(desktop.observe(gate,vision))
            self.assertEqual(desktop.observe(gate,vision),"view")
            self.assertEqual(desktop.observe(gate,vision),"view")
        image = Image.open(io.BytesIO(base64.b64decode(vision.call_args.args[2])))
        self.assertEqual(image.size,(1280,720))
        self.assertEqual(vision.call_count,3)

    def test_preview_never_moves_cursor(self):
        with patch("local_actions.WindowsExecutor.execute") as run, patch("aura.chat") as chat:
            result = aura.ask("plan page down then next tab")
            self.assertIn("scroll",result)
            self.assertIn("control+tab",result)
            run.assert_not_called()
            chat.assert_not_called()

    def test_stop_before_second_step(self):
        approve = Mock(side_effect=[True,False])
        with patch("local_actions.WindowsExecutor.execute") as run:
            run.side_effect = lambda cmd, frame: ActionResult(command=cmd)
            result = aura.ask("do page down then key copy", approve=approve)
            self.assertIn("before step 2",result)
            self.assertEqual(approve.call_count,2)
            self.assertEqual(run.await_count,1)

    def test_reject_whole_invalid_sequence(self):
        approve = Mock(return_value=True)
        for text in ("do page up then press win+r", "do type hello", "do press alt+f4",
                     "click 99999 12345", "do page up then open paint", "key copy\nclick 2 4"):
            self.assertIn(aura.ask(text, approve=approve), ("Unsupported input.", "Use one to four printable input commands."))
        approve.assert_not_called()

    def test_win32_packet_generation_without_desktop(self):
        executor = win.WindowsExecutor()
        packets = []
        with patch.object(executor,"_send_inputs",side_effect=packets.extend), \
                patch.object(win,"check_windows_uipi_target",return_value=(True,"")):
            executor._exec_win32_sync(local_actions.compile_action("key copy"),None)
            self.assertEqual([p.u.ki.wVk for p in packets],[17,67,67,17])
            packets.clear()
            executor._exec_win32_sync(local_actions.compile_action("scroll down"),None)
            self.assertEqual(packets[-1].u.mi.dwFlags, win.MOUSEEVENTF_WHEEL)

    def test_local_chat_endpoint_and_ranked_context(self):
        aura.ask("remember Study Tamil")
        with patch.dict(os.environ,AURA_MODEL="remote:cloud"), patch("urllib.request.build_opener") as opener:
            opener.return_value.open.return_value = io.BytesIO(b'{"message":{"content":"hi"}}')
            self.assertEqual(aura.ask("What to study?"),"hi")
            request = opener.return_value.open.call_args.args[0]
            self.assertEqual(request.full_url,"http://127.0.0.1:11434/api/chat")
            payload = json.loads(request.data)
            self.assertEqual(payload["model"],"qwen2.5:3b")
            self.assertIn("Study Tamil",payload["messages"][0]["content"])
