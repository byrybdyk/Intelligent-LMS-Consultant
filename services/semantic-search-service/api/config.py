import os
import logging
from langchain_ollama import OllamaEmbeddings
from langchain_chroma import Chroma as LCChroma

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

CHROMA_DIR = "/app/chroma_db"
OLLAMA_URL = os.getenv("OLLAMA_URL", "http://newdex-ollama:11434")

embedding = OllamaEmbeddings(model="nomic-embed-text", base_url=OLLAMA_URL)
db = LCChroma(
    collection_name="lms_docs",
    embedding_function=embedding,
    persist_directory=CHROMA_DIR,
)
collection = db._collection
