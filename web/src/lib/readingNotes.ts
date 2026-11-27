const SECTION_START = /^(?:#+\s*)?(?:\*{1,2})?\s*(?:\d+|[一二三四五六七八九十百千]+)[.、]/;
const SENTENCE_MARK = ".?!。！？";

export function sentenceAround(context: string, selected: string): string {
  const needle = selected.trim();
  if (!needle) return "";
  const text = context.replace(/\s+/g, " ").trim();
  const at = text.indexOf(needle);
  if (at < 0) return needle;
  let from = at;
  while (from > 0 && !SENTENCE_MARK.includes(text[from - 1] || "")) from -= 1;
  while (from < text.length && /\s/.test(text[from] || "")) from += 1;
  let to = at;
  while (to < text.length && !SENTENCE_MARK.includes(text[to] || "")) to += 1;
  if (to < text.length) to += 1;
  return text.slice(from, to).trim() || needle;
}

export function analysisSections(text: string, includeTail: boolean): string[] {
  const sections = splitSections(text);
  if (includeTail || sections.length === 0) return sections;
  return sections.slice(0, -1);
}

export function analysisOpenTail(text: string): string {
  const all = analysisSections(text, true);
  const closed = analysisSections(text, false);
  if (all.length === closed.length) return "";
  return all[all.length - 1] || "";
}

export function noteHeading(paragraph: string): string {
  const line = (paragraph.split("\n")[0] || paragraph).replace(/[*#]/g, "");
  const cleaned = line.replace(/^\s*(?:\d+|[一二三四五六七八九十百千]+)[.、]\s*/, "").trim();
  return (cleaned || paragraph).slice(0, 80);
}

export function shareText(title: string, content: string, explanation = ""): string {
  const name = title.trim();
  const base = name ? `${name}\n${content}` : content;
  const extra = explanation.trim();
  return extra ? `${base}\n\n${extra}` : base;
}

export type GroupedNote = {
  book: string;
  notes: ReadingNote[];
};

export type ReadingNote = {
  id: string;
  title?: string;
  content?: string;
  book_title?: string;
  explanation?: string;
};

export function groupNotesByBook(notes: ReadingNote[]): { books: GroupedNote[]; other: ReadingNote[] } {
  const books: GroupedNote[] = [];
  const other: ReadingNote[] = [];
  for (const note of notes) {
    const book = (note.book_title || "").trim();
    if (!book) {
      other.push(note);
      continue;
    }
    const found = books.find((item) => item.book === book);
    if (found) found.notes.push(note);
    else books.push({ book, notes: [note] });
  }
  return { books, other };
}

function splitSections(text: string): string[] {
  const blocks: string[][] = [];
  let headed = false;
  for (const line of text.replace(/\r\n/g, "\n").split("\n")) {
    if (!line.trim()) {
      if (blocks.length) blocks[blocks.length - 1].push("");
      continue;
    }
    const trimmed = line.trim();
    if (SECTION_START.test(trimmed) && headed) blocks.push([]);
    if (!blocks.length) blocks.push([]);
    if (SECTION_START.test(trimmed)) headed = true;
    blocks[blocks.length - 1].push(trimmed);
  }
  return blocks.map(joinLines).filter(Boolean);
}

function joinLines(lines: string[]): string {
  let out = "";
  let blank = false;
  for (const line of lines) {
    if (!line.trim()) {
      blank = true;
      continue;
    }
    if (out) out += blank ? "\n\n" : "\n";
    blank = false;
    out += line;
  }
  return out;
}
