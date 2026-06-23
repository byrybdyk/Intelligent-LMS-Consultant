import base64
import logging
import re
import zipfile
from io import BytesIO
from pathlib import Path

from fastapi import FastAPI, HTTPException
from fastapi.responses import StreamingResponse
from pydantic import BaseModel
from config import collection, db
from utils import load_all_docs
from ollama_client import ask_ollama
from query_processor import get_relevant_docs
from fastapi.middleware.cors import CORSMiddleware
from langchain_core.documents import Document
from langchain_text_splitters import RecursiveCharacterTextSplitter
from pypdf import PdfReader
from xml.etree import ElementTree as ET

logger = logging.getLogger(__name__)
app = FastAPI()

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

logger.info("Загрузка документов в память...")
ALL_DOCS, EXACT_MAP = load_all_docs()
SPLITTER = RecursiveCharacterTextSplitter(chunk_size=1000, chunk_overlap=150)
MARKED_TXT_SECTION_PATTERN = re.compile(
    r"<SECTION>\s*<CHAPTERNAME>\s*(.*?)\s*</CHAPTERNAME>\s*(.*?)\s*</SECTION>",
    re.DOTALL,
)


class Query(BaseModel):
    course: str
    question: str
    k: int = 5
    fuzz_threshold: int = 85
    max_chunks: int = 8
    neighbor_chunks: int = 1


class IngestMaterial(BaseModel):
    fileId: str
    fileName: str
    contentBase64: str


class IngestRequest(BaseModel):
    courseId: int | None = None
    materials: list[IngestMaterial]


class CourseIndexResponse(BaseModel):
    courseId: int
    chunks: int
    indexed: bool


def reload_documents():
    global ALL_DOCS, EXACT_MAP
    ALL_DOCS, EXACT_MAP = load_all_docs()


def clean_text(text: str) -> str:
    return re.sub(r"\s+", " ", text).strip()


def split_chapter_name(chapter_name: str) -> tuple[str, str]:
    parts = chapter_name.strip().split(maxsplit=1)
    chapter = parts[0] if parts else chapter_name.strip()
    section_title = parts[1] if len(parts) > 1 else chapter_name.strip()
    return chapter, section_title


def build_chunk_documents(
    course_id: int,
    material: IngestMaterial,
    text: str,
    chapter: str,
    section_title: str,
    source_type: str,
    extra_metadata: dict | None = None,
    chunk_index_offset: int = 0,
) -> list[Document]:
    documents: list[Document] = []

    for chunk_index, chunk in enumerate(SPLITTER.split_text(text)):
        metadata = {
            "course": str(course_id),
            "file_id": material.fileId,
            "file_name": material.fileName,
            "chunk_index": chunk_index_offset + chunk_index,
            "chapter": chapter,
            "section_title": section_title,
            "source_type": source_type,
        }
        if extra_metadata:
            metadata.update(extra_metadata)

        documents.append(Document(page_content=chunk, metadata=metadata))

    return documents


def build_marked_txt_documents(
    course_id: int,
    material: IngestMaterial,
    text: str,
) -> list[Document]:
    documents: list[Document] = []
    next_chunk_index = 0

    for section_index, (chapter_name, section_text) in enumerate(
        MARKED_TXT_SECTION_PATTERN.findall(text)
    ):
        section_text = clean_text(section_text)
        if not section_text:
            continue

        chapter, section_title = split_chapter_name(chapter_name)
        section_documents = build_chunk_documents(
            course_id=course_id,
            material=material,
            text=section_text,
            chapter=chapter,
            section_title=section_title,
            source_type="marked_txt",
            extra_metadata={"section_index": section_index},
            chunk_index_offset=next_chunk_index,
        )
        documents.extend(section_documents)
        next_chunk_index += len(section_documents)

    return documents


def build_plain_text_documents(
    course_id: int,
    material: IngestMaterial,
    text: str,
    source_type: str,
) -> list[Document]:
    text = text.strip()
    if not text:
        return []

    file_stem = Path(material.fileName).stem
    return build_chunk_documents(
        course_id=course_id,
        material=material,
        text=text,
        chapter=file_stem,
        section_title=file_stem,
        source_type=source_type,
    )



def build_pdf_documents(
    course_id: int,
    material: IngestMaterial,
    file_bytes: bytes,
) -> list[Document]:
    reader = PdfReader(BytesIO(file_bytes))
    documents: list[Document] = []
    file_stem = Path(material.fileName).stem
    next_chunk_index = 0

    for page_index, page in enumerate(reader.pages):
        page_text = (page.extract_text() or "").strip()
        if not page_text:
            continue

        page_number = page_index + 1
        page_documents = build_chunk_documents(
            course_id=course_id,
            material=material,
            text=page_text,
            chapter=file_stem,
            section_title=f"{file_stem}, page {page_number}",
            source_type="pdf",
            extra_metadata={"page": page_number},
            chunk_index_offset=next_chunk_index,
        )
        documents.extend(page_documents)
        next_chunk_index += len(page_documents)

    return documents


def build_material_documents(course_id: int, material: IngestMaterial) -> list[Document]:
    file_bytes = base64.b64decode(material.contentBase64)
    suffix = Path(material.fileName).suffix.lower()

    if suffix == ".pdf":
        return build_pdf_documents(course_id, material, file_bytes)

    text = file_bytes.decode("utf-8", errors="ignore")
    if suffix == ".txt" and MARKED_TXT_SECTION_PATTERN.search(text):
        return build_marked_txt_documents(course_id, material, text)

    return build_plain_text_documents(course_id, material, text, "txt")


def index_course_materials(course_id: int, materials: list[IngestMaterial]):
    collection.delete(where={"course": str(course_id)})

    documents: list[Document] = []
    for material in materials:
        documents.extend(build_material_documents(course_id, material))

    if documents:
        db.add_documents(documents)

    reload_documents()


def build_prompt(query, selected_docs, prompt_intro):
    context = "\n\n".join(f"[{d[0].get('chapter')}] {d[1]}" for d in selected_docs)
    return f"""
Ты — интеллектуальный помощник LMS.
{prompt_intro}

Вопрос:
{query.question}

Материалы:
{context}

Ответ:
"""


@app.post("/ask")
@app.post("/v1/semantic-search-service/questions")
async def ask(query: Query):
    logger.info(f"Вопрос: {query.question} (курс: {query.course})")

    selected_docs, prompt_intro = get_relevant_docs(query, ALL_DOCS, EXACT_MAP)
    prompt = build_prompt(query, selected_docs, prompt_intro)

    answer = ask_ollama(prompt)

    sources = [
        {
            "chapter": d[0].get("chapter"),
            "section_title": d[0].get("section_title"),
            "chunk": d[0].get("chunk_index"),
            "text": d[1],
        }
        for d in selected_docs
    ]

    return {"answer": answer, "sources": sources}


@app.post("/ask/stream")
@app.post("/v1/semantic-search-service/questions/stream")
async def ask_stream(query: Query):
    logger.info(f"Потоковый вопрос: {query.question} (курс: {query.course})")
    selected_docs, prompt_intro = get_relevant_docs(query, ALL_DOCS, EXACT_MAP)
    prompt = build_prompt(query, selected_docs, prompt_intro)

    generator = ask_ollama(prompt, stream=True)
    return StreamingResponse(generator(), media_type="text/plain")


def ingest_course(course_id: int, materials: list[IngestMaterial]):
    try:
        index_course_materials(course_id, materials)
        return {
            "courseId": course_id,
            "accepted": True,
            "materials": len(materials),
        }
    except Exception as exception:
        logger.exception("INGEST FAILED")
        raise HTTPException(status_code=500, detail=str(exception)) from exception


@app.post("/courses/{course_id}/ingest", status_code=202)
@app.post("/v1/semantic-search-service/courses/{course_id}/ingest", status_code=202)
async def ingest_single_course(course_id: int, request: IngestRequest):
    if request.courseId is not None and request.courseId != course_id:
        raise HTTPException(
            status_code=400,
            detail=f"courseId in path and body must match: expected={course_id} actual={request.courseId}",
        )

    return ingest_course(course_id, request.materials)


@app.post("/ingest", status_code=202)
async def ingest(request: IngestRequest):
    if request.courseId is None:
        raise HTTPException(status_code=400, detail="courseId is required")

    return ingest_course(request.courseId, request.materials)


@app.get("/courses/{course_id}/index")
@app.get("/v1/semantic-search-service/courses/{course_id}/index")
async def get_course_index(course_id: int) -> CourseIndexResponse:
    results = collection.get(where={"course": str(course_id)}, include=["metadatas"])
    chunks = len(results.get("ids", []))
    return CourseIndexResponse(
        courseId=course_id,
        chunks=chunks,
        indexed=chunks > 0,
    )
