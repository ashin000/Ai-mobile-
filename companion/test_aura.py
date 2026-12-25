import asyncio
import hashlib
import http.client
import json
import os
from pathlib import Path
import ssl
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client

import aura


class CompanionTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.home = tmp.name
        self.env = dict(os.environ, HOME=self.home, USERPROFILE=self.home)
        db = patch.object(aura, "DB", Path(self.home) / ".aura/memory.db")
        db.start()
        self.addCleanup(db.stop)

    def test_memory(self):
        aura.ask("remember தமிழ்")
        aura.ask("remember தமிழ்")
        self.assertEqual(aura.ask("memory"), "1. தமிழ்")
        aura.ask("forget 1")
        self.assertEqual(aura.ask("memory"), "Memory is empty.")

    def test_actions(self):
        with patch.object(aura, "launch", wraps=aura.launch) as launch:
            self.assertIn("Choose", aura.ask("open calc.exe & whoami"))
            launch.assert_called_once()
        with patch.object(aura, "chat", return_value="open paint"), patch.object(aura, "launch") as launch:
            self.assertEqual(aura.ask("what next?"), "open paint")
            launch.assert_not_called()

    def test_mcp(self):
        async def check():
            params = StdioServerParameters(command=sys.executable, args=[aura.__file__, "--mcp"], env=self.env)
            async with stdio_client(params) as streams, ClientSession(*streams) as client:
                await client.initialize()
                await client.call_tool("remember", {"note": "Maths at six"})
                self.assertIn("Maths at six", aura.ask("memory"))
                aura.ask("remember Study Tamil")
                reply = await client.call_tool("recall", {})
                self.assertIn("Study Tamil", reply.content[0].text)
        asyncio.run(check())

    def test_tls(self):
        proc = subprocess.Popen([sys.executable, aura.__file__, "--offline", "--serve", "127.0.0.1"],
                                env=self.env, stdout=subprocess.PIPE, text=True)
        try:
            proc.stdout.readline()
            host, pin, token = proc.stdout.readline().strip().split("|")
            pem = ssl.get_server_certificate((host, 8743))
            self.assertEqual(hashlib.sha256(ssl.PEM_cert_to_DER_cert(pem)).hexdigest(), pin)
            ctx = ssl.create_default_context(cadata=pem)
            for auth, expected in [("bad", 401), (token, 200)]:
                conn = http.client.HTTPSConnection(host, 8743, context=ctx, timeout=4)
                conn.request("POST", "/ask", json.dumps(dict(text="remember blue", language="Tamil")),
                             {"Authorization": "Bearer " + auth})
                response = conn.getresponse()
                self.assertEqual(response.status, expected)
                response.read()
                conn.close()
                self.assertEqual("blue" in aura.ask("memory"), expected == 200)
            for text, expected in [("recall blue", "1. blue"), ("plan page down", "Preview only"),
                                   ("inbox", "disabled in offline mode")]:
                conn = http.client.HTTPSConnection(host, 8743, context=ctx, timeout=5)
                conn.request("POST", "/ask", json.dumps(dict(text=text, language="English")),
                             {"Authorization": "Bearer " + token})
                response = conn.getresponse()
                self.assertEqual(response.status, 200)
                self.assertIn(expected, json.load(response)["answer"])
                conn.close()
        finally:
            proc.terminate()
            proc.wait(timeout=5)
            proc.stdout.close()


if __name__ == "__main__":
    unittest.main()
