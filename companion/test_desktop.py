import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import aura
import desktop


class DesktopTests(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.db = Path(folder.name)/"memory.db"
        db = patch.object(aura,"DB",self.db)
        db.start()
        self.addCleanup(db.stop)

    def allow(self,text):
        return aura.ask(text,approve=lambda _: True)

    def test_denied(self):
        with patch("desktop.screen") as grab, patch("local_actions.WindowsExecutor.execute") as control:
            for text in ["click 1 1","key copy","screen","plan check","inbox","files","search test"]:
                self.assertIn("Declined",aura.ask(text))
            grab.assert_not_called()
            control.assert_not_called()

    def test_reminders(self):
        with patch("desktop.time.time",return_value=100):
            self.allow("remind me in 5 minutes rest")
            self.allow("remind in 2 hours email")
            self.assertIn("rest",aura.ask("reminders"))
            self.assertEqual(desktop.due(self.db),[])
        with patch("desktop.time.time",return_value=401):
            self.assertEqual(desktop.due(self.db),["rest"])
            self.assertEqual(desktop.due(self.db),[])
            self.assertEqual(aura.ask("cancel reminder 2"),"Cancelled.")

    def test_files(self):
        self.allow("write lab.txt hi")
        self.allow("write lab.txt changed")
        self.assertEqual(self.allow("read lab.txt"),"hi")
        self.allow("rename lab.txt new.txt")
        self.assertEqual(self.allow("files"),"new.txt")
        self.allow("write ../escape.txt test")
        self.assertFalse((self.db.parent/"escape.txt").exists())

    def test_counts(self):
        self.allow("remember secret")
        self.assertIn("memory 1",aura.ask("today"))
        self.assertNotIn("secret",aura.ask("today"))

    def test_drafts(self):
        with patch("desktop.webbrowser.open") as browser:
            self.allow("compose test@example.org Hi &bcc=other")
            self.assertIn("%26bcc%3D",browser.call_args.args[0])
            self.allow("whatsapp 919999999999 hello")
            self.assertEqual(browser.call_args.args[0],"https://wa.me/919999999999?text=hello")

    def test_vision(self):
        self.allow("remember private")
        with patch("desktop.screen",return_value="frame"), patch("urllib.request.build_opener") as opener:
            opener.return_value.open.return_value=io.BytesIO(b'{"message":{"content":"ok"}}')
            self.assertEqual(self.allow("screen explain"),"ok")
            request=opener.return_value.open.call_args.args[0]
            self.assertEqual(request.full_url,"http://127.0.0.1:11434/api/chat")
            self.assertNotIn(b"private",request.data)
            self.assertEqual(json.loads(request.data)["messages"][1]["images"],["frame"])

    def test_freefall(self):
        with patch.dict("os.environ", AURA_OFFLINE="0", AURA_FREEFALL=str(self.db.absolute())), patch("desktop.subprocess.run") as run:
            run.return_value.returncode=0
            run.return_value.stdout="demo"
            self.assertEqual(self.allow("plan show settings"),"demo")
            args=run.call_args.args[0]
            self.assertIn("--dry-run",args)
            self.assertNotIn("--live",args)
            self.assertIn("local",args)

    def test_input(self):
        from vendor.miniskydive.types import ActionResult
        with patch("local_actions.WindowsExecutor.execute") as execute, patch("local_actions.time.sleep"):
            execute.side_effect = lambda cmd, frame: ActionResult(command=cmd, ok=True)
            self.assertEqual(self.allow("key copy"), "Input sent.")
            self.assertEqual(execute.call_args.args[0].args["keys"], ["control", "c"])
            self.allow("click 23 55")
            self.assertEqual(execute.call_args.args[0].args, {"x":23,"y":55})
            self.assertEqual(self.allow("key win r"),"Unsupported input.")
            self.assertEqual(execute.call_count, 2)
