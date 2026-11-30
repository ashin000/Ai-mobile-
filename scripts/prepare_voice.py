"""Fetch and verify the build-time inputs for the offline recognizer."""
import hashlib
import os
from pathlib import Path
import shutil
import tarfile
import tempfile
import urllib.request

root = Path(__file__).resolve().parents[1] / "app" / "build" / "voice"
root.mkdir(parents=True, exist_ok=True)

def fetch(url, dest, sha):
    if dest.is_file() and hashlib.sha256(dest.read_bytes()).hexdigest() == sha:
        return
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=dest.parent, delete=False) as tmp:
        try:
            with urllib.request.urlopen(url, timeout=120) as response:
                shutil.copyfileobj(response, tmp)
            tmp.close()
            if hashlib.sha256(Path(tmp.name).read_bytes()).hexdigest() != sha:
                raise RuntimeError("Voice input checksum mismatch")
            os.replace(tmp.name, dest)
        finally:
            Path(tmp.name).unlink(missing_ok=True)

archive = root / "whisper.tgz"
fetch("https://codeload.github.com/ggml-org/whisper.cpp/tar.gz/refs/tags/v1.7.6", archive,
      "166140e9a6d8a36f787a2bd77f8f44dd64874f12dd8359ff7c1f4f9acb86202e")
if not (root / "whisper.cpp-1.7.6/CMakeLists.txt").exists():
    with tarfile.open(archive) as tar:
        tar.extractall(root, filter="data")
fetch("https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/ggml-tiny-q5_1.bin",
      root / "assets/tiny.bin", "818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7")

test_assets = root / "test-assets"
test_assets.mkdir(exist_ok=True)
shutil.copyfile(root / "whisper.cpp-1.7.6/samples/jfk.wav", test_assets / "jfk.wav")
