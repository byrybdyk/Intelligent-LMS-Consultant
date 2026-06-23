import requests
from config import OLLAMA_URL
import json
import asyncio
import logging
import time

logger = logging.getLogger(__name__)
logging.basicConfig(level=logging.INFO)


def ask_ollama(prompt: str, model="mistral:7b-instruct", stream: bool = False):
    if not stream:
        start = time.perf_counter()

        r = requests.post(
            f"{OLLAMA_URL}/api/generate",
            json={"model": model, "prompt": prompt, "stream": False},
        )
        r.raise_for_status()

        elapsed = time.perf_counter() - start
        logger.info(f"Ollama ответила за {elapsed:.2f} сек")
        return r.json()["response"]

    async def stream_generator():
        start = time.perf_counter()
        r = requests.post(
            f"{OLLAMA_URL}/api/generate",
            json={"model": model, "prompt": prompt, "stream": True},
            stream=True,
        )
        for line in r.iter_lines():
            if line:
                try:
                    chunk = json.loads(line.decode())
                    text = chunk.get("response", "")
                    if text:
                        yield text
                        await asyncio.sleep(0.001)
                except Exception:
                    continue
        elapsed = time.perf_counter() - start
        logger.info(f"Ollama ответила за {elapsed:.2f} сек")

    return stream_generator
