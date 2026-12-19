"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  AlertTriangle,
  BookOpen,
  Bot,
  ChevronDown,
  ChevronUp,
  DatabaseZap,
  FileWarning,
  Loader2,
  LogIn,
  RefreshCw,
  Send,
  Sparkles,
  Trash2,
} from "lucide-react";
import { toast } from "sonner";
import ReactMarkdown from "react-markdown";
import type {
  AiCitationDto,
  AiIndexStatusResponse,
  ChatMessageItem,
} from "@/types";
import { aiApi } from "@/services/ai.api";
import { ApiError } from "@/lib/api-client";
import { useAuth } from "@/contexts/auth-context";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { cn } from "@/lib/utils";

interface DocumentAiChatPanelProps {
  documentId: number;
  documentTitle: string;
  isPdfFile: boolean;
  onSelectPage?: (pageNumber: number) => void;
  className?: string;
}

const SUGGESTED_QUESTIONS = [
  "Tóm tắt nội dung chính của tài liệu này?",
  "Các khái niệm hoặc điểm quan trọng nhất là gì?",
  "Tài liệu này đề cập đến những kết luận nào?",
];

function CitationCard({
  citation,
  onSelectPage,
}: {
  citation: AiCitationDto;
  onSelectPage?: (pageNumber: number) => void;
}) {
  const [expanded, setExpanded] = useState(false);
  const similarityPercent = Math.round(citation.score * 100);

  return (
    <div className="rounded-lg border border-indigo-100 bg-indigo-50/50 p-2.5 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => onSelectPage?.(citation.pageNumber)}
            title={`Chuyển tới trang ${citation.pageNumber} trên trình xem PDF`}
            className="inline-flex items-center gap-1 rounded-md bg-indigo-600 px-2 py-0.5 text-[11px] font-semibold text-white transition-colors hover:bg-indigo-700"
          >
            <BookOpen className="h-3 w-3" />
            Trang {citation.pageNumber}
          </button>
          <span className="text-[11px] font-medium text-indigo-700/80">
            Độ khớp {similarityPercent}%
          </span>
        </div>

        <button
          type="button"
          onClick={() => setExpanded((prev) => !prev)}
          className="inline-flex items-center gap-0.5 text-[11px] font-medium text-muted-foreground hover:text-foreground"
        >
          {expanded ? (
            <>
              Thu gọn <ChevronUp className="h-3 w-3" />
            </>
          ) : (
            <>
              Xem trích đoạn <ChevronDown className="h-3 w-3" />
            </>
          )}
        </button>
      </div>

      <p
        className={cn(
          "mt-1.5 leading-relaxed text-slate-700",
          !expanded && "line-clamp-2"
        )}
      >
        “{citation.snippet}”
      </p>
    </div>
  );
}

export function DocumentAiChatPanel({
  documentId,
  documentTitle,
  isPdfFile,
  onSelectPage,
  className,
}: DocumentAiChatPanelProps) {
  const { isAuthenticated, isAdmin, isLoading: authLoading } = useAuth();
  const pathname = usePathname();
  const loginRedirectHref = `/login?redirect=${encodeURIComponent(
    pathname || `/documents/${documentId}`
  )}`;

  const [status, setStatus] = useState<AiIndexStatusResponse | null>(null);
  const [loadingStatus, setLoadingStatus] = useState(false);
  const [statusError, setStatusError] = useState<string | null>(null);

  const [ingesting, setIngesting] = useState(false);
  const [sending, setSending] = useState(false);
  const [question, setQuestion] = useState("");
  const [messages, setMessages] = useState<ChatMessageItem[]>([]);

  const chatContainerRef = useRef<HTMLDivElement | null>(null);
  const activeDocIdRef = useRef(documentId);

  const loadStatus = useCallback(async () => {
    if (!isPdfFile || !isAuthenticated) {
      setStatus(null);
      setStatusError(null);
      return;
    }

    setLoadingStatus(true);
    setStatusError(null);
    try {
      const { data } = await aiApi.getStatus(documentId);
      setStatus(data);
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể kiểm tra trạng thái AI của tài liệu.";
      setStatusError(msg);
    } finally {
      setLoadingStatus(false);
    }
  }, [documentId, isPdfFile, isAuthenticated]);

  useEffect(() => {
    activeDocIdRef.current = documentId;
    setMessages([]);
    setQuestion("");
  }, [documentId]);

  useEffect(() => {
    if (!authLoading) {
      void loadStatus();
    }
  }, [authLoading, loadStatus]);

  useEffect(() => {
    const container = chatContainerRef.current;
    if (!container) return;
    container.scrollTo({
      top: container.scrollHeight,
      behavior: "smooth",
    });
  }, [messages, sending]);

  const handleIngest = async () => {
    if (ingesting || !isAdmin) return;
    setIngesting(true);
    try {
      const { data, message } = await aiApi.ingestDocument(documentId);
      toast.success(
        message ||
          `Đã lập chỉ mục thành công ${data.totalPages} trang (${data.totalChunks} đoạn).`
      );
      setStatus((prev) => ({
        documentId: data.documentId,
        pdfSupported: true,
        indexed: true,
        aiConfigured: prev?.aiConfigured ?? true,
        totalPages: data.totalPages,
        totalChunks: data.totalChunks,
        indexedAt: data.indexedAt,
      }));
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể lập chỉ mục AI cho tài liệu.";
      toast.error(msg);
    } finally {
      setIngesting(false);
    }
  };

  const handleSendQuestion = async (rawQuestion?: string) => {
    const trimmed = (rawQuestion ?? question).trim();
    if (!trimmed || sending) return;

    const requestDocId = documentId;
    const fromComposer = rawQuestion === undefined;

    const userMsg: ChatMessageItem = {
      id: `user-${Date.now()}`,
      role: "user",
      content: trimmed,
      timestamp: new Date().toISOString(),
    };

    setMessages((prev) => [...prev, userMsg]);
    if (fromComposer) {
      setQuestion("");
    }
    setSending(true);

    try {
      const { data } = await aiApi.chatWithDocument(requestDocId, {
        question: trimmed,
      });
      if (activeDocIdRef.current !== requestDocId) return;

      const assistantMsg: ChatMessageItem = {
        id: `ai-${Date.now()}`,
        role: "assistant",
        content: data.answer,
        citations: data.citations,
        model: data.model,
        timestamp: data.timestamp || new Date().toISOString(),
      };
      setMessages((prev) => [...prev, assistantMsg]);
    } catch (error) {
      if (activeDocIdRef.current !== requestDocId) return;
      if (fromComposer) {
        setQuestion((prev) => (prev.trim() ? prev : trimmed));
      }

      const msg =
        error instanceof ApiError
          ? error.message
          : error instanceof Error
            ? error.message
            : "Đã xảy ra lỗi khi gửi câu hỏi tới AI.";
      toast.error(msg);

      const errorMsg: ChatMessageItem = {
        id: `err-${Date.now()}`,
        role: "assistant",
        content: msg,
        timestamp: new Date().toISOString(),
        isError: true,
      };
      setMessages((prev) => [...prev, errorMsg]);
    } finally {
      setSending(false);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.nativeEvent.isComposing) return;
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      void handleSendQuestion();
    }
  };

  const renderBody = () => {
    // Trạng thái 1: Tài liệu không phải PDF
    if (!isPdfFile) {
      return (
        <div className="flex flex-col items-center justify-center px-4 py-10 text-center">
          <div className="mb-3 flex h-11 w-11 items-center justify-center rounded-full bg-slate-100 text-slate-500">
            <FileWarning className="h-5 w-5" />
          </div>
          <p className="text-sm font-medium text-foreground">
            Chưa hỗ trợ định dạng tệp này
          </p>
          <p className="mt-1 max-w-xs text-xs text-muted-foreground">
            Tính năng Hỏi đáp AI (RAG) hiện hỗ trợ đọc và trích dẫn trực tiếp
            cho tài liệu định dạng PDF.
          </p>
        </div>
      );
    }

    // Trạng thái 2: Chưa đăng nhập
    if (!authLoading && !isAuthenticated) {
      return (
        <div className="flex flex-col items-center justify-center px-4 py-10 text-center">
          <div className="mb-3 flex h-11 w-11 items-center justify-center rounded-full bg-indigo-50 text-indigo-600">
            <LogIn className="h-5 w-5" />
          </div>
          <p className="text-sm font-semibold text-foreground">
            Đăng nhập để sử dụng Trợ lý AI
          </p>
          <p className="mt-1 max-w-xs text-xs text-muted-foreground">
            Đặt câu hỏi trực tiếp về nội dung tài liệu và nhận câu trả lời kèm
            trích dẫn số trang chính xác.
          </p>
          <Button size="sm" className="mt-4" asChild>
            <Link href={loginRedirectHref}>
              <LogIn className="h-3.5 w-3.5" />
              Đăng nhập ngay
            </Link>
          </Button>
        </div>
      );
    }

    // Đang tải trạng thái
    if (authLoading || loadingStatus) {
      return (
        <div className="space-y-3 p-4">
          <Skeleton className="h-8 w-2/3" />
          <Skeleton className="h-24 w-full rounded-xl" />
          <Skeleton className="h-16 w-full rounded-xl" />
        </div>
      );
    }

    // Lỗi kết nối khi kiểm tra trạng thái
    if (statusError) {
      return (
        <div className="flex flex-col items-center justify-center px-4 py-10 text-center">
          <AlertTriangle className="mb-2 h-8 w-8 text-amber-500" />
          <p className="text-sm font-medium text-foreground">
            Không thể tải trạng thái AI
          </p>
          <p className="mt-1 text-xs text-muted-foreground">{statusError}</p>
          <Button
            variant="outline"
            size="sm"
            className="mt-3"
            onClick={() => void loadStatus()}
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Thử lại
          </Button>
        </div>
      );
    }

    if (!status) return null;

    // Trạng thái 3: Backend chưa cấu hình GEMINI_API_KEY
    if (!status.aiConfigured) {
      return (
        <div className="flex flex-col items-center justify-center px-4 py-10 text-center">
          <div className="mb-3 flex h-11 w-11 items-center justify-center rounded-full bg-amber-50 text-amber-600">
            <AlertTriangle className="h-5 w-5" />
          </div>
          <p className="text-sm font-semibold text-foreground">
            Dịch vụ AI chưa được kích hoạt
          </p>
          <p className="mt-1 max-w-xs text-xs text-muted-foreground">
            Máy chủ hiện chưa cấu hình khóa API Gemini (GEMINI_API_KEY). Vui
            lòng liên hệ Quản trị viên để bật tính năng này.
          </p>
        </div>
      );
    }

    // Trạng thái 4: Tài liệu chưa được lập chỉ mục AI
    if (!status.indexed) {
      return (
        <div className="flex flex-col items-center justify-center px-4 py-10 text-center">
          <div className="mb-3 flex h-11 w-11 items-center justify-center rounded-full bg-indigo-50 text-indigo-600">
            <DatabaseZap className="h-5 w-5" />
          </div>
          <p className="text-sm font-semibold text-foreground">
            Tài liệu chưa được lập chỉ mục AI
          </p>
          {isAdmin ? (
            <>
              <p className="mt-1 max-w-xs text-xs text-muted-foreground">
                Nhấn nút bên dưới để trích xuất nội dung PDF và tạo chỉ mục
                vector bằng Gemini AI trước khi hỏi đáp.
              </p>
              <Button
                size="sm"
                className="mt-4"
                onClick={handleIngest}
                disabled={ingesting}
              >
                {ingesting ? (
                  <>
                    <Loader2 className="h-3.5 w-3.5 animate-spin" />
                    Đang lập chỉ mục PDF...
                  </>
                ) : (
                  <>
                    <Sparkles className="h-3.5 w-3.5" />
                    Lập chỉ mục AI (Index PDF)
                  </>
                )}
              </Button>
            </>
          ) : (
            <p className="mt-1 max-w-xs text-xs text-muted-foreground">
              Tài liệu này đang chờ Quản trị viên lập chỉ mục AI. Vui lòng quay
              lại sau.
            </p>
          )}
        </div>
      );
    }

    // Trạng thái 5: Sẵn sàng hỏi đáp
    return (
      <div className="flex h-[540px] flex-col">
        {/* Khung hội thoại cuộn */}
        <div
          ref={chatContainerRef}
          className="flex-1 space-y-4 overflow-y-auto p-4"
        >
          {messages.length === 0 ? (
            <div className="flex h-full flex-col items-center justify-center text-center">
              <div className="mb-2.5 flex h-10 w-10 items-center justify-center rounded-full bg-indigo-50 text-indigo-600">
                <Bot className="h-5 w-5" />
              </div>
              <p className="text-sm font-semibold text-foreground">
                Hỏi đáp thông minh trên tài liệu
              </p>
              <p className="mt-1 max-w-sm text-xs text-muted-foreground">
                Đặt câu hỏi về{" "}
                <span className="font-medium text-foreground">
                  {documentTitle}
                </span>
                . AI chỉ trả lời dựa trên nội dung tài liệu và kèm trích dẫn số
                trang.
              </p>

              <div className="mt-4 flex flex-wrap justify-center gap-1.5">
                {SUGGESTED_QUESTIONS.map((q) => (
                  <button
                    key={q}
                    type="button"
                    disabled={sending}
                    onClick={() => void handleSendQuestion(q)}
                    className="rounded-full border border-indigo-200 bg-indigo-50/70 px-3 py-1.5 text-xs font-medium text-indigo-700 transition-colors hover:bg-indigo-100 disabled:opacity-50"
                  >
                    {q}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            messages.map((msg) => (
              <div
                key={msg.id}
                className={cn(
                  "flex flex-col gap-1.5",
                  msg.role === "user" ? "items-end" : "items-start"
                )}
              >
                <div
                  className={cn(
                    "max-w-[92%] rounded-2xl px-3.5 py-2.5 text-sm leading-relaxed",
                    msg.role === "user"
                      ? "rounded-br-sm bg-indigo-600 text-white"
                      : msg.isError
                        ? "rounded-bl-sm border border-rose-200 bg-rose-50 text-rose-700"
                        : "rounded-bl-sm border border-border bg-slate-50 text-foreground"
                  )}
                >
                  {msg.role === "assistant" && !msg.isError ? (
                    <div className="break-words text-sm leading-relaxed">
                      <ReactMarkdown
                        components={{
                          p: ({ children }) => (
                            <p className="mb-2 leading-relaxed last:mb-0">
                              {children}
                            </p>
                          ),
                          ul: ({ children }) => (
                            <ul className="mb-2 ml-4 list-disc space-y-1 last:mb-0">
                              {children}
                            </ul>
                          ),
                          ol: ({ children }) => (
                            <ol className="mb-2 ml-4 list-decimal space-y-1 last:mb-0">
                              {children}
                            </ol>
                          ),
                          li: ({ children }) => (
                            <li className="leading-relaxed">{children}</li>
                          ),
                          strong: ({ children }) => (
                            <strong className="font-semibold text-foreground">
                              {children}
                            </strong>
                          ),
                          a: ({ href, children }) => (
                            <a
                              href={href}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="font-medium text-indigo-600 underline underline-offset-2 hover:text-indigo-800"
                            >
                              {children}
                            </a>
                          ),
                          code: ({ children }) => (
                            <code className="rounded bg-slate-200/70 px-1 py-0.5 font-mono text-[0.85em] text-slate-800">
                              {children}
                            </code>
                          ),
                          pre: ({ children }) => (
                            <pre className="mb-2 overflow-x-auto rounded-lg bg-slate-200/60 p-2.5 font-mono text-xs last:mb-0 [&>code]:bg-transparent [&>code]:p-0">
                              {children}
                            </pre>
                          ),
                        }}
                      >
                        {msg.content}
                      </ReactMarkdown>
                    </div>
                  ) : (
                    <p className="whitespace-pre-line">{msg.content}</p>
                  )}
                </div>

                {msg.role === "assistant" &&
                  msg.citations &&
                  msg.citations.length > 0 && (
                    <div className="w-full max-w-[95%] space-y-1.5 pl-1">
                      <span className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                        Trích dẫn nguồn ({msg.citations.length})
                      </span>
                      <div className="grid grid-cols-1 gap-1.5">
                        {msg.citations.map((cit, idx) => (
                          <CitationCard
                            key={`${msg.id}-cit-${cit.pageNumber}-${cit.chunkIndex}-${idx}`}
                            citation={cit}
                            onSelectPage={onSelectPage}
                          />
                        ))}
                      </div>
                    </div>
                  )}
              </div>
            ))
          )}

          {sending && (
            <div className="flex items-start gap-2">
              <div className="flex items-center gap-2 rounded-2xl rounded-bl-sm border border-border bg-slate-50 px-3.5 py-2.5 text-xs text-muted-foreground">
                <Loader2 className="h-3.5 w-3.5 animate-spin text-indigo-600" />
                <span>Đang phân tích tài liệu và tạo câu trả lời...</span>
              </div>
            </div>
          )}
        </div>

        {/* Thanh nhập câu hỏi */}
        <div className="border-t border-border bg-slate-50/70 p-3">
          <div className="flex items-end gap-2">
            <Textarea
              value={question}
              onChange={(e) => setQuestion(e.target.value)}
              onKeyDown={handleKeyDown}
              placeholder="Nhập câu hỏi về nội dung tài liệu (Enter để gửi)..."
              rows={2}
              maxLength={2000}
              disabled={sending}
              className="min-h-[44px] max-h-28 resize-none bg-white text-sm"
            />
            <Button
              type="button"
              size="icon"
              onClick={() => void handleSendQuestion()}
              disabled={sending || !question.trim()}
              className="h-10 w-10 shrink-0"
              title="Gửi câu hỏi"
            >
              {sending ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <Send className="h-4 w-4" />
              )}
            </Button>
          </div>
        </div>
      </div>
    );
  };

  return (
    <Card className={cn("overflow-hidden border-border shadow-xs", className)}>
      <CardHeader className="flex flex-row flex-wrap items-center justify-between gap-2 border-b border-border bg-slate-50/90 px-4 py-3">
        <div className="flex items-center gap-2">
          <div className="flex h-7 w-7 items-center justify-center rounded-lg bg-indigo-600 text-white">
            <Sparkles className="h-4 w-4" />
          </div>
          <div>
            <CardTitle className="text-sm font-semibold text-foreground">
              Trợ lý Hỏi đáp AI (RAG)
            </CardTitle>
          </div>
          {status?.indexed && (
            <Badge variant="accent" className="ml-1 text-[11px]">
              Sẵn sàng • {status.totalChunks} đoạn
            </Badge>
          )}
        </div>

        <div className="flex items-center gap-1.5">
          {isAdmin && status?.pdfSupported && status?.aiConfigured && status?.indexed && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={handleIngest}
              disabled={ingesting || sending}
              className="h-7 px-2.5 text-xs"
              title="Lập lại chỉ mục AI cho tài liệu này"
            >
              {ingesting ? (
                <Loader2 className="h-3 w-3 animate-spin" />
              ) : (
                <RefreshCw className="h-3 w-3" />
              )}
              Cập nhật chỉ mục
            </Button>
          )}

          {messages.length > 0 && (
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={() => setMessages([])}
              disabled={sending}
              className="h-7 px-2 text-xs text-muted-foreground hover:text-destructive"
              title="Xóa lịch sử hội thoại"
            >
              <Trash2 className="h-3.5 w-3.5" />
              Xóa hội thoại
            </Button>
          )}
        </div>
      </CardHeader>

      <CardContent className="p-0">{renderBody()}</CardContent>
    </Card>
  );
}
