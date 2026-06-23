import re
from config import collection

def normalize_title(title: str) -> str:
    return re.sub(r'^[\d\.\| ]+', '', title).strip().lower()

def get_depth(chapter: str) -> int:
    return len([x for x in chapter.strip(".").split(".") if x])

def load_all_docs():
    """Возвращает список (metadata, doc_text) и EXACT_MAP"""
    results = collection.get(include=["metadatas", "documents"])
    all_docs = list(zip(results["metadatas"], results["documents"]))

    exact_map = {
        (normalize_title(m.get("section_title", "")), m.get("course")): (m, doc)
        for m, doc in all_docs
    }

    return all_docs, exact_map
