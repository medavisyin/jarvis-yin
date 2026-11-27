import { useState } from "react";
import { apiJson } from "@/lib/api";
import { renderAnalysisHtml } from "@/lib/analysisMarkdown";
import { formatExplainNote } from "@/lib/explainNote";
import { analysisOpenTail, analysisSections, noteHeading } from "@/lib/readingNotes";
import { Button } from "@/components/ui/button";

export function VocabSections({
  text,
  running,
  bookId,
  bookTitle,
  chunkTitle,
  chunkIndex,
}: {
  text: string;
  running: boolean;
  bookId: string;
  bookTitle?: string;
  chunkTitle?: string;
  chunkIndex?: number;
}) {
  const [hint, setHint] = useState("");
  const [busy, setBusy] = useState("");
  const sections = analysisSections(text, !running);
  const tail = running ? analysisOpenTail(text) : "";

  async function save(paragraph: string) {
    const heading = noteHeading(paragraph);
    setBusy(paragraph);
    setHint("");
    try {
      await apiJson("/api/notes", {
        method: "POST",
        body: JSON.stringify(
          formatExplainNote({
            selected: heading,
            explanation: paragraph,
            bookId,
            bookTitle,
            chunkTitle,
            chunkIndex,
          }),
        ),
      });
      setHint("已保存");
    } catch (e) {
      setHint(e instanceof Error ? e.message : String(e));
    } finally {
      setBusy("");
    }
  }

  if (!text.trim()) {
    return <p>{running ? "分析中…" : "点 Generate 生成本页分析（好词好句等）"}</p>;
  }

  return (
    <div className="space-y-3">
      {hint ? <p className="text-muted-foreground text-xs">{hint}</p> : null}
      {sections.map((paragraph) => (
        <div key={paragraph} className="border-border rounded-lg border p-2">
          <div dangerouslySetInnerHTML={{ __html: renderAnalysisHtml(paragraph) }} />
          <div className="mt-1 flex gap-1">
            <Button type="button" size="xs" variant="outline" disabled={busy === paragraph} onClick={() => void save(paragraph)}>
              笔记
            </Button>
          </div>
        </div>
      ))}
      {tail ? <div className="whitespace-pre-wrap">{tail}</div> : null}
    </div>
  );
}
