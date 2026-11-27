import { describe, expect, it } from "vitest";
import { analysisOpenTail, analysisSections, groupNotesByBook, noteHeading, sentenceAround, shareText } from "./readingNotes";

describe("sentenceAround", () => {
  it("expands a selected word to the sentence that contains it", () => {
    const context = "She paused. Michelle was already practicing law. The room was quiet.";
    expect(sentenceAround(context, "practicing")).toBe("Michelle was already practicing law.");
  });

  it("keeps the selection when the surrounding text is missing", () => {
    expect(sentenceAround("", "congressman")).toBe("congressman");
  });
});

describe("analysis sections", () => {
  it("keeps a numbered heading with its paragraph and hides the unfinished tail", () => {
    const text = "一、已经写完\n\n正文\n\n二、还在写";
    expect(analysisSections(text, false)).toEqual(["一、已经写完\n\n正文"]);
    expect(analysisOpenTail(text)).toBe("二、还在写");
  });

  it("does not split one item on blank lines", () => {
    expect(analysisSections("第一段\n\n\n\n仍在这一条", true)).toEqual(["第一段\n\n仍在这一条"]);
  });

  it("uses the item name without the number or bold marks", () => {
    expect(noteHeading("**1. Wickedly smart**\n\n释义")).toBe("Wickedly smart");
  });

  it("starts a share with the book title", () => {
    expect(shareText("Emma", "这一段")).toBe("Emma\n这一段");
    expect(shareText("  ", "这一段")).toBe("这一段");
    expect(shareText("Emma", "这一段", "解释")).toBe("Emma\n这一段\n\n解释");
  });
});

describe("groupNotesByBook", () => {
  it("groups reading notes by book and leaves other notes aside", () => {
    const grouped = groupNotesByBook([
      { id: "1", book_title: "Emma", content: "词" },
      { id: "2", title: "聊天", content: "别的" },
      { id: "3", book_title: "Emma", content: "句" },
    ]);
    expect(grouped.books).toEqual([
      {
        book: "Emma",
        notes: [
          { id: "1", book_title: "Emma", content: "词" },
          { id: "3", book_title: "Emma", content: "句" },
        ],
      },
    ]);
    expect(grouped.other.map((note) => note.id)).toEqual(["2"]);
  });
});
