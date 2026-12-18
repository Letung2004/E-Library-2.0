#!/usr/bin/env node
/**
 * E-Library 2.0 — Standalone Seed Data Script
 *
 * Fetches real book metadata from Open Library Search API, generates minimal
 * valid PDF 1.4 files, downloads cover images (with fallback), and uploads
 * them to the E-Library Spring Boot Backend API idempotently.
 *
 * Usage:
 *   node scripts/seed-library.mjs [--limit=40] [--dry-run]
 *
 * Environment variables:
 *   API_URL     (default: http://localhost:8080/api)
 *   ADMIN_USER  (default: admin)
 *   ADMIN_PASS  (default: admin123)
 */

const API_URL = (process.env.API_URL || "http://localhost:8080/api").replace(
  /\/+$/,
  ""
);
const ADMIN_USER = process.env.ADMIN_USER || "admin";
const ADMIN_PASS = process.env.ADMIN_PASS || "admin123";

const REQUEST_TIMEOUT_MS = 10000;
const COVER_TIMEOUT_MS = 5000;

const CATEGORIES_CONFIG = [
  {
    categoryName: "Công nghệ thông tin",
    description:
      "Tài liệu về lập trình, khoa học máy tính, kiến trúc phần mềm và công nghệ thông tin.",
    query: "computer science programming",
  },
  {
    categoryName: "Kinh tế & Quản trị",
    description:
      "Giáo trình và sách tham khảo về kinh tế học, tài chính và quản trị doanh nghiệp.",
    query: "economics management",
  },
  {
    categoryName: "Khoa học tự nhiên",
    description:
      "Tài liệu toán học, vật lý và các ngành khoa học tự nhiên nền tảng.",
    query: "physics mathematics",
  },
  {
    categoryName: "Ngoại ngữ",
    description:
      "Sách học ngoại ngữ, ngữ pháp tiếng Anh và kỹ năng giao tiếp học thuật.",
    query: "english grammar language",
  },
  {
    categoryName: "Văn học cổ điển",
    description:
      "Các tác phẩm văn học cổ điển kinh điển và nghiên cứu văn học.",
    query: "classic literature",
  },
];

function parseArgs(argv) {
  let limit = 40;
  let dryRun = false;

  for (const arg of argv) {
    if (arg === "--dry-run") {
      dryRun = true;
    } else if (arg.startsWith("--limit=")) {
      const parsed = Number.parseInt(arg.slice("--limit=".length), 10);
      if (!Number.isNaN(parsed) && parsed > 0) {
        limit = parsed;
      } else {
        console.warn(`⚠️  Giá trị --limit không hợp lệ ("${arg}"), dùng mặc định 40.`);
      }
    }
  }

  return { limit, dryRun };
}

function foldToAscii(input) {
  return String(input || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D")
    .replace(/[^\x20-\x7E]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function escapePdfText(text) {
  return foldToAscii(text)
    .replace(/\\/g, "\\\\")
    .replace(/\(/g, "\\(")
    .replace(/\)/g, "\\)");
}

function wrapText(text, maxLen = 74) {
  const words = foldToAscii(text).split(" ").filter(Boolean);
  const lines = [];
  let current = "";
  for (const word of words) {
    if (!current) {
      current = word;
    } else if (current.length + 1 + word.length <= maxLen) {
      current += " " + word;
    } else {
      lines.push(current);
      current = word;
    }
  }
  if (current) lines.push(current);
  return lines;
}

/**
 * Builds a minimal, standards-compliant PDF 1.4 buffer with exact xref byte offsets.
 */
function createMinimalPdfBuffer({
  title,
  author,
  publishYear,
  categoryName,
  description,
}) {
  const lines = [
    "E-Library 2.0 - Sample Digital Document",
    "======================================================================",
    "",
    ...wrapText(`Title: ${title}`, 72),
    ...wrapText(`Author: ${author}`, 72),
    `Publish Year: ${publishYear}`,
    ...wrapText(`Category: ${categoryName}`, 72),
    "",
    "Description:",
    ...wrapText(description, 72),
    "",
    "----------------------------------------------------------------------",
    "This PDF was generated automatically by scripts/seed-library.mjs",
    "for E-Library 2.0 demonstration and PDF viewer testing.",
  ];

  const textOps = ["BT", "/F1 12 Tf", "50 760 Td", "16 TL"];
  lines.forEach((line, idx) => {
    const escaped = escapePdfText(line);
    if (idx === 0) {
      textOps.push(`(${escaped}) Tj`);
    } else {
      textOps.push(`T* (${escaped}) Tj`);
    }
  });
  textOps.push("ET");
  const streamContent = textOps.join("\n") + "\n";

  const objects = [
    "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
    "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
    "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
    "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
    `5 0 obj\n<< /Length ${Buffer.byteLength(streamContent, "utf8")} >>\nstream\n${streamContent}endstream\nendobj\n`,
  ];

  let pdf = "%PDF-1.4\n";
  const offsets = [0];

  for (const obj of objects) {
    offsets.push(Buffer.byteLength(pdf, "utf8"));
    pdf += obj;
  }

  const xrefOffset = Buffer.byteLength(pdf, "utf8");
  pdf += `xref\n0 ${objects.length + 1}\n`;
  pdf += "0000000000 65535 f \n";
  for (let i = 1; i < offsets.length; i += 1) {
    pdf += `${String(offsets[i]).padStart(10, "0")} 00000 n \n`;
  }
  pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`;

  return Buffer.from(pdf, "utf8");
}

function slugifyFileName(title) {
  const ascii = foldToAscii(title)
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 60);
  return `${ascii || "document"}.pdf`;
}

function normalizeTitle(title) {
  return String(title || "").trim().toLowerCase();
}

async function fetchOpenLibraryBooks(categoryConfig, targetCount, seenKeys) {
  const url = new URL("https://openlibrary.org/search.json");
  url.searchParams.set("q", categoryConfig.query);
  url.searchParams.set("limit", String(Math.max(25, targetCount * 3)));
  url.searchParams.set(
    "fields",
    "key,title,author_name,first_publish_year,cover_i,subject"
  );

  const response = await fetch(url.toString(), {
    headers: {
      Accept: "application/json",
      "User-Agent": "E-Library-2.0-Seeder/1.0 (local-dev)",
    },
    signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
  });

  if (!response.ok) {
    throw new Error(
      `Open Library API HTTP ${response.status} (${categoryConfig.query})`
    );
  }

  const payload = await response.json();
  const docs = Array.isArray(payload.docs) ? payload.docs : [];
  const selected = [];

  for (const item of docs) {
    if (selected.length >= targetCount) break;

    const rawTitle = typeof item.title === "string" ? item.title.trim() : "";
    const authors = Array.isArray(item.author_name)
      ? item.author_name.filter((a) => typeof a === "string" && a.trim())
      : [];
    const year = item.first_publish_year;

    if (!rawTitle || authors.length === 0) continue;
    if (
      typeof year !== "number" ||
      !Number.isInteger(year) ||
      year < 1900 ||
      year > 2030
    ) {
      continue;
    }

    const title = rawTitle.slice(0, 500);
    const author = authors.slice(0, 2).join(", ").slice(0, 255);
    const dedupKey = normalizeTitle(title);
    if (seenKeys.has(dedupKey)) continue;
    seenKeys.add(dedupKey);

    const subjects = Array.isArray(item.subject)
      ? item.subject.slice(0, 4).join(", ")
      : "";
    const description = (
      subjects
        ? `Tài liệu thuộc danh mục ${categoryConfig.categoryName}. Chủ đề: ${subjects}. Xuất bản lần đầu năm ${year}.`
        : `Tài liệu tham khảo thuộc danh mục ${categoryConfig.categoryName} của tác giả ${author}, xuất bản năm ${year}.`
    ).slice(0, 2000);

    selected.push({
      title,
      author,
      publishYear: year,
      description,
      coverId: typeof item.cover_i === "number" ? item.cover_i : null,
      categoryName: categoryConfig.categoryName,
    });
  }

  return selected;
}

async function downloadCoverImage(coverId) {
  if (!coverId) return null;
  const coverUrl = `https://covers.openlibrary.org/b/id/${coverId}-M.jpg`;
  try {
    const res = await fetch(coverUrl, {
      signal: AbortSignal.timeout(COVER_TIMEOUT_MS),
    });
    if (!res.ok) return null;
    const contentType = res.headers.get("content-type") || "image/jpeg";
    if (!contentType.startsWith("image/")) return null;
    const arrayBuffer = await res.arrayBuffer();
    if (arrayBuffer.byteLength < 100) return null;
    return {
      buffer: Buffer.from(arrayBuffer),
      contentType,
      fileName: `cover_${coverId}.jpg`,
    };
  } catch {
    return null;
  }
}

async function apiJson(path, { method = "GET", token, body } = {}) {
  const headers = { Accept: "application/json" };
  if (token) headers["Authorization"] = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  const res = await fetch(`${API_URL}${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
    signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
  });

  const text = await res.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    json = null;
  }

  if (!res.ok) {
    const detail = json?.message || text || `HTTP ${res.status}`;
    throw new Error(`${method} ${path} -> ${res.status}: ${detail}`);
  }

  return json;
}

async function fetchExistingDocumentTitles(token) {
  const existingTitles = new Set();
  let page = 0;
  let totalPages = 1;

  while (page < totalPages) {
    const res = await apiJson(`/documents?page=${page}&size=100`, { token });
    const pageData = res?.data;
    const content = Array.isArray(pageData?.content) ? pageData.content : [];
    for (const doc of content) {
      if (doc?.title) {
        existingTitles.add(normalizeTitle(doc.title));
      }
    }
    totalPages = typeof pageData?.totalPages === "number" ? pageData.totalPages : 1;
    page += 1;
  }

  return existingTitles;
}

async function main() {
  const { limit, dryRun } = parseArgs(process.argv.slice(2));

  console.log("============================================================");
  console.log("📚 E-Library 2.0 — Seed Data Script");
  console.log(`   API URL   : ${API_URL}`);
  console.log(`   Limit     : ${limit} tài liệu`);
  console.log(`   Mode      : ${dryRun ? "DRY-RUN (không ghi vào Backend)" : "LIVE UPLOAD"}`);
  console.log("============================================================\n");

  const perCategory = Math.max(1, Math.ceil(limit / CATEGORIES_CONFIG.length));
  const seenKeys = new Set();
  const books = [];

  console.log("1. Đang lấy dữ liệu sách từ Open Library Search API...");
  for (const cat of CATEGORIES_CONFIG) {
    const remaining = limit - books.length;
    if (remaining <= 0) break;
    const target = Math.min(perCategory, remaining);

    try {
      const fetched = await fetchOpenLibraryBooks(cat, target, seenKeys);
      books.push(...fetched);
      console.log(
        `   ✓ [${cat.categoryName}] lấy được ${fetched.length}/${target} đầu sách hợp lệ`
      );
    } catch (err) {
      console.error(`   ✗ [${cat.categoryName}] lỗi lấy dữ liệu: ${err.message}`);
    }
  }

  console.log(`\nTổng số đầu sách chuẩn bị được: ${books.length}\n`);

  if (dryRun) {
    console.log("2. Kiểm tra sinh PDF 1.4 mẫu & hiển thị dữ liệu xem trước (Dry-Run):");
    const sampleCount = Math.min(5, books.length);
    for (let i = 0; i < sampleCount; i += 1) {
      const b = books[i];
      const pdfBuf = createMinimalPdfBuffer(b);
      const isValidPdf =
        pdfBuf.subarray(0, 8).toString("utf8") === "%PDF-1.4" &&
        pdfBuf.includes("%%EOF");
      console.log(
        `   [${i + 1}] "${b.title}" — ${b.author} (${b.publishYear}) | ${b.categoryName} | cover_i=${b.coverId ?? "none"} | PDF=${pdfBuf.length}B (${isValidPdf ? "OK" : "INVALID"})`
      );
    }

    console.log("\n=== TỔNG KẾT DRY-RUN ===");
    console.table([
      {
        "Danh mục cấu hình": CATEGORIES_CONFIG.length,
        "Sách hợp lệ lấy được": books.length,
        "Ghi vào Backend": "0 (Dry-Run)",
      },
    ]);
    return;
  }

  // LIVE MODE
  console.log(`2. Đăng nhập Admin (${ADMIN_USER}) tại ${API_URL}/auth/login...`);
  const loginRes = await apiJson("/auth/login", {
    method: "POST",
    body: { username: ADMIN_USER, password: ADMIN_PASS },
  });
  const token = loginRes?.data?.accessToken;
  if (!token) {
    throw new Error("Không nhận được accessToken từ /auth/login");
  }
  console.log("   ✓ Đăng nhập thành công.\n");

  console.log("3. Đồng bộ danh mục (Idempotent)...");
  const existingCatRes = await apiJson("/categories", { token });
  const existingCategories = Array.isArray(existingCatRes?.data)
    ? existingCatRes.data
    : [];
  const categoryMap = new Map(
    existingCategories.map((c) => [c.categoryName.trim().toLowerCase(), c.categoryId])
  );

  const catSummary = { created: 0, skipped: 0 };
  for (const cat of CATEGORIES_CONFIG) {
    const key = cat.categoryName.trim().toLowerCase();
    if (categoryMap.has(key)) {
      catSummary.skipped += 1;
      console.log(`   - Bỏ qua danh mục đã có: ${cat.categoryName} (ID=${categoryMap.get(key)})`);
    } else {
      const createdRes = await apiJson("/categories", {
        method: "POST",
        token,
        body: {
          categoryName: cat.categoryName,
          description: cat.description,
        },
      });
      const newId = createdRes?.data?.categoryId;
      categoryMap.set(key, newId);
      catSummary.created += 1;
      console.log(`   ✓ Đã tạo danh mục mới: ${cat.categoryName} (ID=${newId})`);
    }
  }

  console.log("\n4. Kiểm tra tài liệu hiện có trên Backend...");
  const existingTitles = await fetchExistingDocumentTitles(token);
  console.log(`   - Đang có ${existingTitles.size} tài liệu trong hệ thống.\n`);

  console.log("5. Bắt đầu tải ảnh bìa, tạo PDF & upload tài liệu...");
  const docSummary = { uploaded: 0, skipped: 0, failed: 0 };

  for (let i = 0; i < books.length; i += 1) {
    const book = books[i];
    const normTitle = normalizeTitle(book.title);

    if (existingTitles.has(normTitle)) {
      docSummary.skipped += 1;
      console.log(`   [${i + 1}/${books.length}] ↷ Bỏ qua (đã tồn tại): "${book.title}"`);
      continue;
    }

    try {
      const categoryId = categoryMap.get(book.categoryName.trim().toLowerCase());
      if (!categoryId) {
        throw new Error(`Không tìm thấy ID danh mục "${book.categoryName}"`);
      }

      const [pdfBuffer, cover] = await Promise.all([
        Promise.resolve(createMinimalPdfBuffer(book)),
        downloadCoverImage(book.coverId),
      ]);

      const fileName = slugifyFileName(book.title);
      const docInfo = {
        title: book.title,
        author: book.author,
        publishYear: book.publishYear,
        description: book.description,
        categoryIds: [categoryId],
        fileName,
      };

      const formData = new FormData();
      formData.append(
        "docInfo",
        new Blob([JSON.stringify(docInfo)], { type: "application/json" })
      );
      formData.append(
        "file",
        new Blob([pdfBuffer], { type: "application/pdf" }),
        fileName
      );
      if (cover) {
        formData.append(
          "coverImage",
          new Blob([cover.buffer], { type: cover.contentType }),
          cover.fileName
        );
      }

      const uploadRes = await fetch(`${API_URL}/documents`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${token}`,
        },
        body: formData,
        signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
      });

      if (!uploadRes.ok) {
        const errBody = await uploadRes.text();
        throw new Error(`HTTP ${uploadRes.status}: ${errBody}`);
      }

      existingTitles.add(normTitle);
      docSummary.uploaded += 1;
      console.log(
        `   [${i + 1}/${books.length}] ✓ Đã tải lên: "${book.title}" (${cover ? "có ảnh bìa" : "không ảnh bìa"})`
      );
    } catch (err) {
      docSummary.failed += 1;
      console.error(
        `   [${i + 1}/${books.length}] ✗ Lỗi "${book.title}": ${err.message}`
      );
    }
  }

  console.log("\n=== TỔNG KẾT SEED DATA ===");
  console.table([
    {
      "Loại dữ liệu": "Danh mục",
      "Tạo mới / Thành công": catSummary.created,
      "Bỏ qua (đã có)": catSummary.skipped,
      Lỗi: 0,
    },
    {
      "Loại dữ liệu": "Tài liệu",
      "Tạo mới / Thành công": docSummary.uploaded,
      "Bỏ qua (đã có)": docSummary.skipped,
      Lỗi: docSummary.failed,
    },
  ]);
}

main().catch((err) => {
  console.error(`\n❌ Lỗi nghiêm trọng: ${err.message}`);
  process.exit(1);
});
