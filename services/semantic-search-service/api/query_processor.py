from rapidfuzz import fuzz
from utils import normalize_title, get_depth
from config import db
import logging

logger = logging.getLogger(__name__)

def get_relevant_docs(query, all_docs, exact_map):
    q_norm = normalize_title(query.question)
    keywords = [w.lower() for w in query.question.split()]

    selected_docs = []
    prompt_intro = ""

    exact = exact_map.get((q_norm, query.course))
    if exact:
        meta, doc = exact
        base_chapter = meta.get("chapter", "").rstrip(".")
        base_depth = get_depth(base_chapter)
        prompt_intro = "Используй только предоставленные фрагменты текста. Если информации недостаточно — так и скажи."

        selected_docs = get_chapters_to_include(all_docs, query, base_chapter, base_depth)

    else:
        logger.info("Exact match не найден, пытаемся fuzzy match...")
        selected_docs, prompt_intro = fuzzy_or_boosted(all_docs, query, q_norm, keywords)

    return selected_docs, prompt_intro

def get_chapters_to_include(all_docs, query, base_chapter, base_depth):
    base_chapter_clean = base_chapter.rstrip(".")
    target_depth = base_depth + 1
    included = []

    for m, t in all_docs:
        if m.get("course") != query.course:
            continue
        m_chapter = m.get("chapter", "").rstrip(".")
        m_depth = get_depth(m_chapter)
        if m_chapter == base_chapter_clean or (m_chapter.startswith(base_chapter_clean) and m_depth == target_depth):
            included.append((m, t))

    included.sort(key=lambda d: (d[0].get("chapter"), d[0].get("chunk_index", 0)))
    seen = set()
    unique = []
    for m, t in included:
        key = (m.get("chapter"), m.get("chunk_index"))
        if key not in seen:
            seen.add(key)
            unique.append((m, t))
    return unique[:query.max_chunks]

def fuzzy_or_boosted(all_docs, query, q_norm, keywords):
    scored = []
    for m, doc in all_docs:
        if m.get("course") != query.course:
            continue
        section_norm = normalize_title(m.get("section_title", ""))
        score = max(fuzz.partial_ratio(q_norm, section_norm), fuzz.token_set_ratio(q_norm, section_norm))
        if score >= query.fuzz_threshold:
            depth = get_depth(m.get("chapter", ""))
            scored.append((score, depth, m.get("chapter", ""), m.get("section_title", ""), m, doc))

    if scored:
        scored.sort(key=lambda x: (-x[0], -x[1]))
        _, depth, chapter, _, meta, doc = scored[0]
        base_chapter = chapter.rstrip(".")
        base_depth = depth
        prompt_intro = "Используй только предоставленные фрагменты текста. Если информации недостаточно — так и скажи."

        selected_docs = []
        for m, t in all_docs:
            if m.get("course") != query.course:
                continue
            m_chapter = m.get("chapter", "").rstrip(".")
            m_depth = get_depth(m_chapter)
            if m_chapter == base_chapter or (m_chapter.startswith(base_chapter) and m_depth == base_depth + 1):
                selected_docs.append((m, t))
        selected_docs = selected_docs[:query.max_chunks]
        return selected_docs, prompt_intro

    import logging
    logger.info("Используем keyword boost + embedding fallback")
    boosted = []
    for m, doc in all_docs:
        if m.get("course") != query.course:
            continue
        text_to_check = f"{m.get('section_title','')} {m.get('chapter','')} {doc}".lower()
        if any(kw in text_to_check for kw in keywords):
            boosted.append((m, doc))

    embedding_docs = db.similarity_search(query.question, k=query.k * 2, filter={"course": query.course})
    selected_docs = boosted + [(d.metadata, d.page_content) for d in embedding_docs]
    selected_docs = selected_docs[:query.max_chunks]
    prompt_intro = "Отвечай строго на основе текста. Если данных недостаточно — сообщи об этом."

    return selected_docs, prompt_intro
