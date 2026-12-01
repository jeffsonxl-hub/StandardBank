import collections
import json
import re
from pathlib import Path

import pdfplumber


ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "Full-Stack技术手册.pdf"
TARGET = ROOT / "Full-Stack技术手册.md"


def inside(line, box):
    center_x = (line["x0"] + line["x1"]) / 2
    center_y = (line["top"] + line["bottom"]) / 2
    return box[0] - 1 <= center_x <= box[2] + 1 and box[1] - 1 <= center_y <= box[3] + 1


def code_text(line):
    characters = sorted(line["chars"], key=lambda character: character["x0"])
    result = " " * max(0, round((characters[0]["x0"] - 56.25) / 5.28))
    previous = None
    for character in characters:
        if previous is not None:
            gap = character["x0"] - previous["x1"]
            if gap > 2.7:
                result += " " * round(gap / 5.28)
        result += character["text"]
        previous = character
    return result.rstrip()


def join_text(left, right):
    if not left:
        return right
    if re.search(r"[\u3400-\u9fff，。；：（]$", left) and re.match(r"[\u3400-\u9fff，。；：）]", right):
        return left + right
    return left + " " + right


def table_cell(value):
    return (value or "").strip().replace("|", "\\|").replace("\n", "<br>")


blocks = []
stats = collections.Counter()
source_characters = collections.Counter()
repeated_headers = collections.Counter()
with pdfplumber.open(SOURCE) as document:
    for page_number, page in enumerate(document.pages, 1):
        tables = [table for table in page.find_tables() if table.bbox[0] > 20 and len(table.columns) > 1 and len(table.rows) > 1]
        events = []
        for table in tables:
            rows = [[table_cell(cell) for cell in row] for row in table.extract(x_tolerance=2, y_tolerance=3)]
            events.append({"kind": "table", "top": table.bbox[1], "bottom": table.bbox[3], "rows": rows, "columns": [round(column.bbox[0], 1) for column in table.columns], "page": page_number})
            stats["table_fragments"] += 1
        bullets = [shape for shape in page.curves + page.rects if 1 < shape["width"] < 6 and 1 < shape["height"] < 6]
        for line in page.extract_text_lines(x_tolerance=2, y_tolerance=3):
            if any(inside(line, table.bbox) for table in tables):
                continue
            characters = line["chars"]
            text = line["text"].strip()
            if not text:
                continue
            size = max(character["size"] for character in characters)
            mono = sum("LucidaConsole" in character["fontname"] or "NSimSun" in character["fontname"] for character in characters)
            bold = sum("Bold" in character["fontname"] for character in characters) / len(characters)
            event = {"kind": "text", "text": text, "top": line["top"], "bottom": line["bottom"], "page": page_number, "x0": line["x0"], "x1": line["x1"]}
            if mono / len(characters) > 0.5 and size < 9.2:
                event.update(kind="code", text=code_text(line))
            elif size > 11:
                event.update(kind="heading", level=1 if size > 20 else 2 if size > 16 else 3 if size > 13 else 4)
            elif bold > 0.85 and line["x0"] < 55 and re.match(r"\d+\.\d+(?:\.\d+)*\s", text):
                event.update(kind="heading", level=5)
            elif any(abs((bullet["top"] + bullet["bottom"]) / 2 - (line["top"] + line["bottom"]) / 2) < 6 and 0 < line["x0"] - bullet["x1"] < 20 for bullet in bullets):
                event.update(kind="list", text=" " * (4 * max(0, round((line["x0"] - 76.5) / 30))) + "- " + text)
            elif re.match(r"\d+[.)]\s", text):
                event.update(kind="list", text=" " * (4 * max(0, round((line["x0"] - 65.8) / 30))) + text)
            elif bold > 0.85:
                event.update(kind="label")
            events.append(event)
        events.sort(key=lambda event: event["top"])
        for event in events:
            previous = blocks[-1] if blocks else None
            same_page = previous and previous["page"] == page_number
            gap = event["top"] - previous["bottom"] if same_page else 0
            if previous and event["kind"] == previous["kind"] == "code":
                if gap > 18:
                    previous["text"] += "\n"
                previous["text"] += "\n" + event["text"]
                previous.update(bottom=event["bottom"], page=page_number)
            elif previous and event["kind"] == previous["kind"] == "heading" and event["level"] == previous["level"] and same_page and gap < 8:
                previous["text"] = join_text(previous["text"], event["text"])
                previous["bottom"] = event["bottom"]
            elif previous and event["kind"] == previous["kind"] == "table" and not same_page and event["columns"] == previous["columns"]:
                rows = event["rows"]
                if rows and rows[0] == previous["rows"][0]:
                    repeated_headers.update("".join(rows[0]).replace("<br>", "").replace("\\|", "|"))
                    rows = rows[1:]
                previous["rows"].extend(rows)
                previous.update(bottom=event["bottom"], page=page_number)
                stats["merged_table_fragments"] += 1
            elif previous and event["kind"] == "text" and previous["kind"] in {"text", "list"} and (not same_page or gap < 7 and previous["x1"] > 480) and (previous["kind"] != "list" or event["x0"] > 64):
                previous["text"] = join_text(previous["text"], event["text"])
                previous.update(bottom=event["bottom"], page=page_number, x1=event["x1"])
            else:
                blocks.append(event)
        stats["source_characters"] += len(page.chars)
        source_characters.update(character["text"] for character in page.chars if not character["text"].isspace())
        stats["pages"] += 1
        page.close()
        if page_number % 25 == 0:
            print(f"Processed {page_number} pages", flush=True)


output = []
for block in blocks:
    kind = block["kind"]
    stats[kind] += 1
    if kind == "heading":
        output.append("#" * block["level"] + " " + block["text"])
    elif kind == "code":
        fence = "`" * max(3, max((len(match.group()) + 1 for match in re.finditer(r"`+", block["text"])), default=3))
        output.append(fence + "\n" + block["text"] + "\n" + fence)
    elif kind == "table":
        rows = block["rows"]
        if rows:
            output.append("\n".join(["| " + " | ".join(rows[0]) + " |", "| " + " | ".join("---" for cell in rows[0]) + " |"] + ["| " + " | ".join(row) + " |" for row in rows[1:]]))
    elif kind == "label":
        output.append("**" + block["text"] + "**")
    else:
        output.append(block["text"])

TARGET.write_text("\n\n".join(output) + "\n", encoding="utf-8")
missing = source_characters - repeated_headers - collections.Counter(TARGET.read_text(encoding="utf-8"))
stats["missing_character_count"] = sum(missing.values())
(ROOT / "tmp/pdfs/missing-characters.json").write_text(json.dumps(missing, ensure_ascii=False, indent=2), encoding="utf-8")
(ROOT / "tmp/pdfs/conversion-stats.json").write_text(json.dumps(stats, ensure_ascii=False, indent=2), encoding="utf-8")
print(json.dumps(stats, ensure_ascii=False))
print(str(TARGET))
