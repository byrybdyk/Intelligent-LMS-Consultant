import hashlib
from config import collection
from utils import normalize_title

def get_chunk_hash(course: str, section_title: str) -> str:
    hash_input = f"{normalize_title(section_title)}_{course}".encode('utf-8')
    return hashlib.md5(hash_input).hexdigest()[:8]

def view_all_chunks():
    results = collection.get(include=["metadatas", "documents"])
    
    all_chunks = list(zip(results["metadatas"], results["documents"]))
    
    print(f"\nВсего чанков: {len(all_chunks)}\n")
    
    by_course = {}
    for metadata, doc in all_chunks:
        course = metadata.get("course", "Unknown")
        if course not in by_course:
            by_course[course] = []
        by_course[course].append((metadata, doc))
    
    for course in sorted(by_course.keys()):
        chunks = by_course[course]
        print(f"\n{'='*80}")
        print(f"КУРС: {course}")
        print(f"{'='*80}")
        print(f"   Всего чанков в курсе: {len(chunks)}")
        
        by_chapter = {}
        for metadata, doc in chunks:
            chapter = metadata.get("chapter", "No chapter")
            if chapter not in by_chapter:
                by_chapter[chapter] = []
            by_chapter[chapter].append((metadata, doc))
        
        for chapter in sorted(by_chapter.keys()):
            chapter_chunks = by_chapter[chapter]
            print(f"\n   📖 Глава: {chapter}")
            
            by_section = {}
            for metadata, doc in chapter_chunks:
                section = metadata.get("section_title", "No section")
                if section not in by_section:
                    by_section[section] = []
                by_section[section].append((metadata, doc))
            
            for section in sorted(by_section.keys()):
                section_chunks = by_section[section]
                chunk_hash = get_chunk_hash(course, section)
                
                print(f"      🔹 {section}")
                print(f"         Чанков: {len(section_chunks)}")
                print(f"         Номер курса: {course}")
                print(f"         Хэш для поиска: {chunk_hash}")
                
                for idx, (metadata, doc) in enumerate(section_chunks):
                    chunk_idx = metadata.get("chunk_index", idx)
                    preview = doc[:100].replace("\n", " ")
                    print(f"            [{chunk_idx}] {preview}...")

def list_chunks_compact():
    results = collection.get(include=["metadatas"])
    metadatas = results["metadatas"]
    
    seen = set()
    
    print(f"\nКОМПАКТНЫЙ СПИСОК РАЗДЕЛОВ\n")
    print(f"{'Курс':<20} | {'Глава':<15} | {'Раздел':<30} | {'Хэш':<8}")
    print("-" * 80)
    
    for metadata in metadatas:
        course = metadata.get("course", "?")
        chapter = metadata.get("chapter", "?")
        section = metadata.get("section_title", "?")
        
        key = (course, chapter, section)
        if key not in seen:
            seen.add(key)
            chunk_hash = get_chunk_hash(course, section)
            print(f"{course:<20} | {chapter:<15} | {section:<30} | {chunk_hash:<8}")

if __name__ == "__main__":
    print("\nПРОСМОТР ДОБАВЛЕННЫХ ЧАНКОВ\n")
    
    list_chunks_compact()
    
