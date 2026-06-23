
import os
from io import BytesIO
from pathlib import Path
import re
import logging
from tqdm import tqdm

from langchain_text_splitters import RecursiveCharacterTextSplitter
from langchain_ollama import OllamaEmbeddings
from langchain_chroma import Chroma
from langchain_core.documents import Document
from pypdf import PdfReader

TXT_DIR = "/app/materials"
CHROMA_DIR = "/app/chroma_db"
OLLAMA_URL = os.getenv("OLLAMA_URL", "http://ollamaV2:11434")

CHUNK_SIZE = 1000
CHUNK_OVERLAP = 150

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

embedding = OllamaEmbeddings(model="nomic-embed-text", base_url=OLLAMA_URL)
splitter = RecursiveCharacterTextSplitter(chunk_size=CHUNK_SIZE, chunk_overlap=CHUNK_OVERLAP)
MARKED_TXT_SECTION_PATTERN = re.compile(
    r"<SECTION>\s*<CHAPTERNAME>\s*(.*?)\s*</CHAPTERNAME>\s*(.*?)\s*</SECTION>",
    re.DOTALL,
)


def clean_text(text: str) -> str:
    return re.sub(r"\s+", " ", text).strip()


def split_chapter_name(chapter_name: str) -> tuple[str, str]:
    parts = chapter_name.strip().split(maxsplit=1)
    chapter = parts[0] if parts else chapter_name.strip()
    section_title = parts[1] if len(parts) > 1 else chapter_name.strip()
    return chapter, section_title


def add_section_doc(section_docs: list[Document], course: str, chapter: str, section_title: str):
    max_section_text = 128
    section_docs.append(
        Document(
            page_content=f"{chapter} {section_title}"[:max_section_text],
            metadata={
                "course": course,
                "chapter": chapter,
                "section_title": section_title,
            },
        )
    )


def append_chunk_docs(
    chunk_docs: list[Document],
    course: str,
    text: str,
    chapter: str,
    section_title: str,
    source_type: str,
    extra_metadata: dict | None = None,
    chunk_index_offset: int = 0,
) -> int:
    chunks = splitter.split_text(text)

    for idx, chunk in enumerate(chunks):
        metadata = {
            "course": course,
            "chapter": chapter,
            "section_title": section_title,
            "chunk_index": chunk_index_offset + idx,
            "source_type": source_type,
        }
        if extra_metadata:
            metadata.update(extra_metadata)

        chunk_docs.append(Document(page_content=chunk, metadata=metadata))

    return len(chunks)


def ingest_marked_txt(course: str, content: str, chunk_docs: list[Document], section_docs: list[Document]):
    next_chunk_index = 0
    for section_index, (chapter_name, section_text) in enumerate(
        MARKED_TXT_SECTION_PATTERN.findall(content)
    ):
        section_text = clean_text(section_text)
        if not section_text:
            continue

        chapter, section_title = split_chapter_name(chapter_name)
        add_section_doc(section_docs, course, chapter, section_title)
        next_chunk_index += append_chunk_docs(
            chunk_docs=chunk_docs,
            course=course,
            text=section_text,
            chapter=chapter,
            section_title=section_title,
            source_type="marked_txt",
            extra_metadata={"section_index": section_index},
            chunk_index_offset=next_chunk_index,
        )


def ingest_plain_txt(course: str, txt_file: Path, content: str, chunk_docs: list[Document], section_docs: list[Document]):
    content = content.strip()
    if not content:
        return

    chapter = txt_file.stem
    add_section_doc(section_docs, course, chapter, chapter)
    append_chunk_docs(
        chunk_docs=chunk_docs,
        course=course,
        text=content,
        chapter=chapter,
        section_title=chapter,
        source_type="txt",
    )


def ingest_pdf(course: str, pdf_file: Path, chunk_docs: list[Document], section_docs: list[Document]):
    chapter = pdf_file.stem
    add_section_doc(section_docs, course, chapter, chapter)

    reader = PdfReader(BytesIO(pdf_file.read_bytes()))
    next_chunk_index = 0
    for page_index, page in enumerate(reader.pages):
        page_text = (page.extract_text() or "").strip()
        if not page_text:
            continue

        page_number = page_index + 1
        next_chunk_index += append_chunk_docs(
            chunk_docs=chunk_docs,
            course=course,
            text=page_text,
            chapter=chapter,
            section_title=f"{chapter}, page {page_number}",
            source_type="pdf",
            extra_metadata={"page": page_number},
            chunk_index_offset=next_chunk_index,
        )


def ingest_txt_courses():
    chunk_db = Chroma(
        collection_name="lms_docs",
        embedding_function=embedding,
        persist_directory=CHROMA_DIR,
    )

    section_db = Chroma(
        collection_name="lms_sections",
        embedding_function=embedding,
        persist_directory=CHROMA_DIR,
    )

    chunk_db.reset_collection()
    section_db.reset_collection()

    chunk_docs = []
    section_docs = []

    for course_dir in Path(TXT_DIR).iterdir():
        if not course_dir.is_dir():
            continue
        course = course_dir.name
        logger.info(f"\n=== Курс: {course} ===")

        for material_file in course_dir.iterdir():
            if not material_file.is_file():
                continue

            suffix = material_file.suffix.lower()
            if suffix == ".txt":
                with open(material_file, "r", encoding="utf-8") as f:
                    content = f.read()

                if MARKED_TXT_SECTION_PATTERN.search(content):
                    ingest_marked_txt(course, content, chunk_docs, section_docs)
                else:
                    ingest_plain_txt(course, material_file, content, chunk_docs, section_docs)
                continue

            if suffix == ".pdf":
                ingest_pdf(course, material_file, chunk_docs, section_docs)


    logger.info(f"Sections: {len(section_docs)} | Chunks: {len(chunk_docs)}")

    for i in tqdm(range(0, len(section_docs), 20), desc="Embedding sections"):
        section_db.add_documents(section_docs[i:i+20])

    for i in tqdm(range(0, len(chunk_docs), 20), desc="Embedding chunks"):
        chunk_db.add_documents(chunk_docs[i:i+20])

    logger.info("INGEST COMPLETE")


if __name__ == "__main__":
    ingest_txt_courses()
