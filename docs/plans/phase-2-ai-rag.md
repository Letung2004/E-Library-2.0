# Kế Hoạch Triển Khai Phase 2 — Chat Hỏi Đáp Tài Liệu (AI RAG với Gemini API)

> **Nhánh làm việc:** `feat/ai-rag`  
> **Phạm vi:** Module độc lập `com.example.elibrary.ai` (Backend) + Panel Chat AI tại trang chi tiết tài liệu (Frontend Web)  
> **Nguyên tắc:** Không thay đổi logic nghiệp vụ, URL hay lược đồ CSDL (Database Schema) của Phase 1.

---

## 1. Mục tiêu (Goal)

Xây dựng tính năng **Chat hỏi đáp trực tiếp trên nội dung tài liệu PDF (Retrieval-Augmented Generation — RAG)** sử dụng **Google Gemini API** (`GEMINI_API_KEY`), được chia thành **5 đợt (batches) độc lập** có cổng kiểm thử (build & test gate) sau mỗi đợt:

1. **Kiến trúc Modular Monolith sạch:** Toàn bộ mã nguồn AI nằm gọn trong package mới `com.example.elibrary.ai/` (`config/`, `controller/`, `service/`, `dto/`), chỉ gọi sang đúng 2 thành phần có sẵn của Phase 1 là `DocumentService` (xác thực tài liệu & lấy metadata/đường dẫn file) và `FileStorageService` (đọc stream tệp PDF từ `uploads/`).
2. **Bảo toàn 100% Phase 1:** Không sửa bảng Database, không sửa Entity/Repository của Phase 1, không thay đổi hợp đồng JSON/URL của 28 REST API hiện có.
3. **Tương thích tuyệt đối `pom.xml` (Spring Boot 3.2.12 + Java 17):** Chọn giải pháp tích hợp ổn định nhất, **không xung đột dependency**, không phải nâng cấp Spring Boot hay cài thêm Docker/Vector DB bên ngoài ở giai đoạn MVP.
4. **Chuẩn hóa API & Bảo mật:** Mọi endpoint mới đều bọc trong `ApiResponse<T>`, có `@Valid`, phân quyền rõ ràng trong `SecurityConfig` (đăng nhập để chat, chỉ `QUAN_TRI_VIEN` mới được trigger ingest/re-index), đọc `GEMINI_API_KEY` từ biến môi trường `.env`, tuyệt đối không hardcode.
5. **Trải nghiệm người dùng gọn nhẹ:** Bổ sung khung **Hỏi đáp AI** tại trang chi tiết tài liệu (`/documents/[id]`) hiển thị câu trả lời kèm **trích dẫn số trang (`Trang X`)** và đoạn trích nguồn; hỗ trợ nhảy trực tiếp đến trang PDF khi bấm vào trích dẫn.

---

### 1.1. Đánh giá tương thích `pom.xml` & Lựa chọn Giải pháp Kỹ thuật

Qua khảo sát [pom.xml](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/pom.xml), Backend hiện đang dùng:
- **Java 17**, **Spring Boot `3.2.12`** (khai báo version trực tiếp trên từng starter, không dùng parent BOM)
- **`spring-boot-starter-web:3.2.12`** → Đã có sẵn **Spring Framework 6.1 `RestClient`** (HTTP Client đồng bộ hiện đại, nhẹ, dễ mock/test)
- **`org.apache.pdfbox:pdfbox:2.0.32`** → **Đã cài sẵn** trong `pom.xml`!
- **`com.fasterxml.jackson.core:jackson-databind:2.15.2`** → Đã cài sẵn (dùng parse JSON từ Gemini API và đọc/ghi Vector Store JSON)
- **`springdoc-openapi-starter-webmvc-ui:2.5.0`** → Khóa tương thích với Spring Boot 3.2.x

#### So sánh nhanh 2 phương án tích hợp

| Tiêu chí | Phương án A: Spring AI (`spring-ai-*`) | Phương án B: Gemini REST API (`RestClient`) + `Apache PDFBox 2.0.32` *(Đề xuất)* |
| :--- | :--- | :--- |
| **Tương thích Spring Boot 3.2.12** | **Kém / Xung đột cao.** Spring AI 1.0 GA yêu cầu **Spring Boot 3.4+**; nâng cấp Boot sẽ kéo theo xung đột `springdoc-openapi 2.5.0`, `jjwt` và cấu hình Security/Jackson. | **Tuyệt đối 100%.** Tận dụng ngay `RestClient` có sẵn trong `spring-boot-starter-web:3.2.12`. |
| **Hỗ trợ `GEMINI_API_KEY` (AI Studio)** | `spring-ai-vertex-ai-gemini` yêu cầu **Google Cloud Project + Vertex AI Service Account**, không chạy trực tiếp với `GEMINI_API_KEY` đơn giản (chỉ các bản mới 1.1+ hoặc workaround OpenAI-compat mới hỗ trợ). | **Trực tiếp & chuẩn gốc.** Gọi `generativelanguage.googleapis.com/v1beta` qua header `x-goog-api-key` (an toàn hơn query param `?key=...`, không lộ key trong log URL). |
| **Đọc PDF (`PDFBox`)** | `spring-ai-pdf-document-reader` kéo theo `pdfbox 3.x`, **xung đột trực tiếp** với `pdfbox 2.0.32` đang có trong `pom.xml`. | **0 dependency mới.** Tái sử dụng trực tiếp `org.apache.pdfbox:pdfbox:2.0.32` sẵn có để trích xuất văn bản chính xác từng trang (`pageNumber`). |
| **Kích thước JAR & Độ dễ debug** | Kéo thêm hàng chục dependency (gRPC, Netty, Protobuf, Guava, Reactor). | **0 dependency bổ sung**, lỗi HTTP/JSON từ Gemini minh bạch, dễ viết Unit Test với Mockito/MockRestServiceServer. |
| **Khả năng mở rộng sau này** | Khóa vào API nội bộ của Spring AI (hay đổi giữa các phiên bản). | Tách rõ interface/service (`GeminiClientService`, `VectorStoreService`, `PdfTextExtractorService`). Khi nâng cấp Boot 3.5+ hoặc chuyển sang Qdrant/pgvector chỉ cần thay lớp cài đặt, giữ nguyên Controller & Frontend. |

> [!IMPORTANT]
> **Quyết định kỹ thuật đề xuất:** Chọn **Phương án B — Gemini REST API (`RestClient`) + `Apache PDFBox 2.0.32` sẵn có**, kết hợp **Vector Store nhẹ dạng In-Memory (`ConcurrentHashMap`) + lưu bền vững JSON theo từng tài liệu (`vector-store/doc-{documentId}.json`)**.
>
> **Cấu hình Model Gemini mặc định (đều tùy biến qua `.env`):**
> - **Chat / LLM:** `gemini-2.5-flash` (nhanh, chi phí thấp, hỗ trợ tiếng Việt xuất sắc)
> - **Embedding:** `gemini-embedding-001` kèm `outputDimensionality=768` (lưu ý: `text-embedding-004` đã bị Google ngừng hỗ trợ trên `v1beta`; `gemini-embedding-001` hỗ trợ Matryoshka 768 chiều giúp file JSON Vector nhỏ gọn ~6KB/chunk và tính cosine similarity dưới 1ms trong RAM). Sử dụng `taskType=RETRIEVAL_DOCUMENT` khi ingest (gọi theo lô `:batchEmbedContents`) và `taskType=RETRIEVAL_QUERY` khi tìm kiếm câu hỏi.

---

### 1.2. Kiến trúc Luồng Dữ liệu RAG (Overview)

```mermaid
flowchart LR
    subgraph Phase1["Phase 1 (Read-Only Dependencies)"]
        DocSvc["DocumentService"]
        FileSvc["FileStorageService (uploads/)"]
    end

    subgraph AIModule["Module com.example.elibrary.ai"]
        Ctrl["AiDocumentController\n/api/ai/documents/{id}/*"]
        RagSvc["RagChatService"]
        PdfSvc["PdfTextExtractorService\n(PDFBox 2.0.32)"]
        ChunkSvc["TextChunkerService"]
        VecSvc["VectorStoreService\n(RAM + vector-store/*.json)"]
        GemSvc["GeminiClientService\n(RestClient -> Gemini v1beta)"]
    end

    subgraph Frontend["library-frontend-web"]
        UI["DocumentAiChatPanel\n(/documents/[id])"]
    end

    UI <-->|"JWT Bearer + ApiResponse"| Ctrl
    Ctrl --> RagSvc
    RagSvc --> DocSvc
    RagSvc --> FileSvc
    RagSvc --> PdfSvc --> ChunkSvc
    RagSvc --> GemSvc
    RagSvc --> VecSvc
```

---

## 2. Danh sách file thay đổi (Target Files)

### Đợt 1 — Hạ tầng Cấu hình, Bảo mật, Ngoại lệ & DTO nền (14 files)
- `[MODIFY]` [.gitignore](file:///d:/Du_an/E-Library-main/E-Library-main/.gitignore) — Thêm `vector-store/` và `**/vector-store/` để tuyệt đối không commit dữ liệu vector runtime lên Git.
- `[MODIFY]` [library-backend/.env.example](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/.env.example) — Bổ sung mẫu biến môi trường `GEMINI_API_KEY` và các tham số AI/RAG (`GEMINI_CHAT_MODEL`, `GEMINI_EMBEDDING_MODEL`, `AI_VECTOR_STORE_DIR`, ...).
- `[MODIFY]` [application.properties](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/resources/application.properties) — Khai báo nhóm thuộc tính `ai.gemini.*` và `ai.rag.*` đọc từ biến môi trường (mặc định `GEMINI_API_KEY` rỗng, không hardcode).
- `[MODIFY]` [application-prod.properties](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/resources/application-prod.properties) — Đồng bộ nhóm thuộc tính `ai.gemini.*` và `ai.rag.*` cho môi trường production.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/common/exception/AiServiceException.java` — Exception chuyên biệt cho lỗi dịch vụ AI (thiếu API key, lỗi kết nối/quota Gemini) kèm `HttpStatus` (`503 Service Unavailable` / `502 Bad Gateway`).
- `[MODIFY]` [GlobalExceptionHandler.java](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/common/exception/GlobalExceptionHandler.java) — Bổ sung `@ExceptionHandler(AiServiceException.class)` trả về chuẩn `ErrorResponse`.
- `[MODIFY]` [SecurityConfig.java](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/common/config/SecurityConfig.java) — Bổ sung rule phân quyền cho `/ai/documents/*/ingest` (`QUAN_TRI_VIEN`) và `/ai/**` (`authenticated()`), giữ nguyên toàn bộ rule Phase 1.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/config/GeminiProperties.java` — `@ConfigurationProperties(prefix = "ai")` quản lý cấu hình Gemini & tham số RAG (chunkSize, overlap, topK, minScore, vectorStoreDir, timeout).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/config/AiRestClientConfig.java` — Khởi tạo bean `RestClient` riêng (`geminiRestClient`) có cấu hình `SimpleClientHttpRequestFactory` connect/read timeout phù hợp cho tác vụ LLM & Embedding.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/dto/ChatRequest.java` — Request DTO (`@NotBlank @Size(max = 2000) question`, tùy chọn `@Min(1) @Max(10) topK`).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/dto/CitationDto.java` — DTO trích dẫn (`pageNumber`, `chunkIndex`, `snippet`, `score`).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/dto/ChatResponse.java` — Response DTO (`documentId`, `question`, `answer`, `citations`, `model`, `timestamp`).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/dto/IngestResponse.java` — Response DTO kết quả lập chỉ mục (`documentId`, `documentTitle`, `totalPages`, `totalChunks`, `embeddingModel`, `indexedAt`).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/dto/IndexStatusResponse.java` — Response DTO kiểm tra trạng thái sẵn sàng AI của tài liệu (`documentId`, `pdfSupported`, `indexed`, `aiConfigured`, `totalPages`, `totalChunks`, `indexedAt`).

### Đợt 2 — Lõi Trích xuất PDF, Chia Chunk & Vector Store Nhẹ + Unit Tests (7 files)
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/dto/DocumentChunk.java` — Model lưu trữ 1 đoạn văn bản kèm metadata (`chunkId`, `documentId`, `pageNumber`, `chunkIndex`, `content`, `embedding`).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/dto/DocumentVectorIndex.java` — Wrapper lưu JSON ra đĩa (`documentId`, `filePath`, `embeddingModel`, `totalPages`, `indexedAt`, `chunks`).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/service/PdfTextExtractorService.java` — Đọc từng trang PDF qua `Apache PDFBox 2.0.32`, trả về danh sách `PageContent(pageNumber, text)`.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/service/TextChunkerService.java` — Thuật toán chia chunk dạng Sliding Window có overlap, ưu tiên ngắt tại ranh giới đoạn/câu/từ, bảo toàn chính xác `pageNumber`.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/service/VectorStoreService.java` — Lưu/đọc chỉ mục `vector-store/doc-{documentId}.json` (ghi nguyên tử qua file tạm), cache RAM bằng `ConcurrentHashMap`, hàm `cosineSimilarity` và tìm kiếm Top-K theo ngưỡng điểm.
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/ai/service/TextChunkerServiceTest.java` — Unit Test cho thuật toán chia chunk (văn bản ngắn, dài, overlap, giữ đúng số trang, bỏ qua trang trắng).
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/ai/service/VectorStoreServiceTest.java` — Unit Test cho `cosineSimilarity` (vector giống nhau, trực giao, ngược hướng, vector 0, lệch chiều), tìm kiếm Top-K và lưu/nạp lại JSON trên `@TempDir`.

### Đợt 3 — Gemini REST Client, Dịch vụ RAG, Controller & Unit Tests (5 files)
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/service/GeminiClientService.java` — Giao tiếp Gemini REST API (`:embedContent`, `:batchEmbedContents`, `:generateContent`), kiểm tra `GEMINI_API_KEY`, gửi key qua header `x-goog-api-key`, ánh xạ lỗi HTTP sang `AiServiceException`.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/service/RagChatService.java` — Tầng điều phối nghiệp vụ RAG (`getIndexStatus`, `ingestDocument`, `chatWithDocument`), chỉ phụ thuộc `DocumentService` + `FileStorageService` + các service nội bộ của `ai/`.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/ai/controller/AiDocumentController.java` — Cung cấp 3 REST endpoints dưới `/ai/documents` (đường dẫn đầy đủ `/api/ai/documents/...`), chuẩn `ApiResponse<T>` & `@Valid` & OpenAPI `@Tag`.
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/ai/service/GeminiClientServiceTest.java` — Unit Test kiểm tra lỗi khi chưa cấu hình `GEMINI_API_KEY`, parse response Embedding & GenerateContent và xử lý lỗi API (401/429/500).
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/ai/service/RagChatServiceTest.java` — Unit Test toàn diện cho `ingestDocument` và `chatWithDocument` (tài liệu chưa tồn tại, tệp không phải PDF, tài liệu chưa được ingest, thiếu API key, luồng thành công trả về `answer` + `citations`).

### Đợt 4 — Giao diện Hỏi Đáp AI trên Frontend Web (5 files)
- `[NEW]` `library-frontend-web/src/types/ai.types.ts` — Định nghĩa TypeScript interfaces khớp 100% với DTO Backend (`AiChatRequest`, `AiChatResponse`, `AiCitationDto`, `AiIngestResponse`, `AiIndexStatusResponse`, `ChatMessageItem`).
- `[MODIFY]` [library-frontend-web/src/types/index.ts](file:///d:/Du_an/E-Library-main/E-Library-main/library-frontend-web/src/types/index.ts) — Export thêm `./ai.types`.
- `[NEW]` `library-frontend-web/src/services/ai.api.ts` — Tầng gọi API domain AI (`getStatus`, `ingestDocument`, `chatWithDocument`) dùng `apiClient` hiện có.
- `[NEW]` `library-frontend-web/src/components/features/documents/document-ai-chat.tsx` — Component khung chat AI gọn nhẹ (gợi ý câu hỏi, khung tin nhắn, danh sách trích dẫn `Trang X` có thể bấm, nút Lập chỉ mục / Re-index dành riêng cho Admin, trạng thái mời đăng nhập cho khách).
- `[MODIFY]` [library-frontend-web/src/components/features/documents/document-viewer.tsx](file:///d:/Du_an/E-Library-main/E-Library-main/library-frontend-web/src/components/features/documents/document-viewer.tsx) — Thêm prop tùy chọn `targetPage?: number | null` để tự động cuộn/nhảy iframe PDF tới `#page=X` khi người dùng bấm vào trích dẫn (không ảnh hưởng hành vi mặc định).
- `[MODIFY]` [library-frontend-web/src/app/documents/[id]/page.tsx](file:///d:/Du_an/E-Library-main/E-Library-main/library-frontend-web/src/app/documents/[id]/page.tsx) — Tích hợp nút mở nhanh **"Hỏi đáp AI"** và panel `DocumentAiChatPanel` cạnh/phía dưới `DocumentViewer` mà vẫn giữ bố cục đọc tài liệu thoáng đãng.

### Đợt 5 — Kiểm thử Tích hợp & Cập nhật Tài liệu Kỹ thuật (4 files)
- `[MODIFY]` [docs/01-architecture.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/01-architecture.md) — Bổ sung module `com.example.elibrary.ai` vào sơ đồ kiến trúc và bảng phân rã package.
- `[MODIFY]` [docs/03-api-reference.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/03-api-reference.md) — Bổ sung đặc tả 3 endpoint mới nhóm AI RAG (`/api/ai/documents/{documentId}/status`, `ingest`, `chat`).
- `[MODIFY]` [docs/04-testing-qa.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/04-testing-qa.md) — Cập nhật danh sách 4 lớp Unit Test mới của module `ai/`.
- `[MODIFY]` [docs/05-deployment.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/05-deployment.md) — Bổ sung hướng dẫn lấy và cấu hình biến môi trường `GEMINI_API_KEY`.

---

## 3. Các bước thực hiện chi tiết (Step-by-Step Changes)

### Đợt 1 — Hạ tầng Cấu hình, Bảo mật, Ngoại lệ & DTO nền

1. **Cấu hình môi trường & `.gitignore`:**
   - Thêm `vector-store/` và `**/vector-store/` vào `.gitignore`.
   - Bổ sung vào `library-backend/.env.example`:
     ```properties
     # --- Phase 2: AI RAG (Google Gemini API) ---
     # Lấy API Key tại https://aistudio.google.com/apikey — TUYỆT ĐỐI KHÔNG commit key thật
     GEMINI_API_KEY=
     GEMINI_BASE_URL=https://generativelanguage.googleapis.com/v1beta
     GEMINI_CHAT_MODEL=gemini-2.5-flash
     GEMINI_EMBEDDING_MODEL=gemini-embedding-001
     GEMINI_EMBEDDING_DIMENSIONS=768
     AI_VECTOR_STORE_DIR=vector-store
     ```
   - Thêm khai báo tương ứng vào `application.properties` và `application-prod.properties` với tiền tố `ai.gemini.*` và `ai.rag.*`:
     - `ai.gemini.api-key=${GEMINI_API_KEY:}`
     - `ai.gemini.base-url=${GEMINI_BASE_URL:https://generativelanguage.googleapis.com/v1beta}`
     - `ai.gemini.chat-model=${GEMINI_CHAT_MODEL:gemini-2.5-flash}`
     - `ai.gemini.embedding-model=${GEMINI_EMBEDDING_MODEL:gemini-embedding-001}`
     - `ai.gemini.embedding-dimensions=${GEMINI_EMBEDDING_DIMENSIONS:768}`
     - `ai.gemini.connect-timeout-ms=${GEMINI_CONNECT_TIMEOUT_MS:10000}`
     - `ai.gemini.read-timeout-ms=${GEMINI_READ_TIMEOUT_MS:60000}`
     - `ai.rag.vector-store-dir=${AI_VECTOR_STORE_DIR:vector-store}`
     - `ai.rag.chunk-size=${AI_RAG_CHUNK_SIZE:1000}`
     - `ai.rag.chunk-overlap=${AI_RAG_CHUNK_OVERLAP:200}`
     - `ai.rag.default-top-k=${AI_RAG_DEFAULT_TOP_K:5}`
     - `ai.rag.min-similarity-score=${AI_RAG_MIN_SIMILARITY_SCORE:0.25}`
     - `ai.rag.embed-batch-size=${AI_RAG_EMBED_BATCH_SIZE:50}`
2. **Xử lý Ngoại lệ chuẩn hóa:**
   - Tạo `AiServiceException extends RuntimeException` lưu kèm `HttpStatus status` (mặc định `HttpStatus.SERVICE_UNAVAILABLE` — `503`).
   - Thêm `@ExceptionHandler(AiServiceException.class)` vào `GlobalExceptionHandler` trả về `ErrorResponse` thống nhất (tránh trả `500` chung chung khi chưa cấu hình `GEMINI_API_KEY` hoặc khi Gemini bị giới hạn rate limit `429`).
3. **Phân quyền trong `SecurityConfig`:**
   - Nhớ rằng ứng dụng dùng `server.servlet.context-path=/api`, nên đường dẫn matcher trong `SecurityConfig` là đường dẫn tương đối không có `/api`:
     ```java
     // 3b. AI RAG endpoints (Admin-only ingest; authenticated users for status & chat)
     .requestMatchers(HttpMethod.POST, "/ai/documents/*/ingest").hasRole("QUAN_TRI_VIEN")
     .requestMatchers("/ai/**").authenticated()
     ```
   - Không sửa đổi bất kỳ matcher nào hiện có của Phase 1.
4. **Tạo cấu hình `GeminiProperties`, `AiRestClientConfig` và 5 Public DTO** (`ChatRequest`, `ChatResponse`, `CitationDto`, `IngestResponse`, `IndexStatusResponse`).
5. **Chốt kiểm tra Đợt 1:** Chạy `.\mvnw.cmd test` tại `library-backend/` → đảm bảo `BUILD SUCCESS` và 26/26 bài test Phase 1 vẫn xanh.

---

### Đợt 2 — Lõi Trích xuất PDF, Chia Chunk & Vector Store Nhẹ (Offline Engine)

1. **`PdfTextExtractorService` (`ai/service/`):**
   - Nhận `Resource` (từ `FileStorageService.loadFileAsResource(filePath)`) và đọc bằng `try (InputStream is = resource.getInputStream(); PDDocument pdDoc = PDDocument.load(is))`.
   - Khởi tạo `PDFTextStripper`, lặp `page = 1` đến `pdDoc.getNumberOfPages()`, đặt `stripper.setStartPage(page); stripper.setEndPage(page);` và trích xuất văn bản của từng trang.
   - Chuẩn hóa ký tự thừa (loại bỏ ký tự điều khiển NULL, gộp khoảng trắng thừa nhưng giữ ngắt dòng đoạn văn).
   - Nếu toàn bộ tài liệu không có chữ nào (PDF scan ảnh chưa OCR), ném `BadRequestException` với thông báo rõ ràng bằng tiếng Việt.
2. **`TextChunkerService` (`ai/service/`):**
   - Nhận `documentId` và danh sách `PageContent(pageNumber, text)` cùng `chunkSize` (1000) và `chunkOverlap` (200).
   - Bỏ qua các trang trống; với từng trang, cắt thành các chunk nối tiếp nhau:
     - Nếu trang ngắn hơn hoặc bằng `chunkSize`, giữ nguyên thành 1 chunk.
     - Nếu trang dài hơn `chunkSize`, ưu tiên tìm điểm ngắt tự nhiên gần cuối cửa sổ (`\n\n`, `. `, `? `, `! `, hoặc dấu cách) trong phạm vi 20% cuối cửa sổ để **không cắt đứt giữa từ tiếng Việt**.
     - Lùi con trỏ đi `chunkOverlap` ký tự cho chunk tiếp theo để giữ ngữ cảnh liền mạch giữa 2 đoạn.
   - Gán cho mỗi chunk: `chunkId = "doc-" + documentId + "-p" + pageNumber + "-c" + chunkIndex`, `documentId`, `pageNumber`, `chunkIndex`, `content`.
3. **`VectorStoreService` (`ai/service/`):**
   - Quản lý thư mục lưu trữ `Path storeDir = Paths.get(properties.getRag().getVectorStoreDir()).toAbsolutePath().normalize()` (tự động `Files.createDirectories` khi khởi tạo).
   - Lưu trữ 1 file JSON độc lập cho mỗi tài liệu: `doc-{documentId}.json`.
   - **Cache RAM (`ConcurrentHashMap<Integer, DocumentVectorIndex>`):**
     - `saveIndex(DocumentVectorIndex index)`: ghi JSON ra file tạm `doc-{id}.json.tmp` rồi `Files.move(..., REPLACE_EXISTING)` để chống hỏng file khi ghi đồng thời; cập nhật ngay vào map RAM.
     - `getIndex(Integer documentId)`: ưu tiên đọc từ RAM; nếu chưa có trong RAM thì nạp lười (lazy-load) từ `doc-{id}.json` trên đĩa vào RAM.
     - `isIndexed(Integer documentId)`: kiểm tra nhanh sự tồn tại trong RAM hoặc trên đĩa.
   - **Thuật toán tìm kiếm Cosine Similarity:**
     - Hàm tĩnh/public `cosineSimilarity(double[] a, double[] b)`:
       $$\text{cosine}(a, b) = \frac{\sum_{i} a_i b_i}{\sqrt{\sum_{i} a_i^2} \cdot \sqrt{\sum_{i} b_i^2}}$$
     - Kiểm tra an toàn: trả về `0.0` nếu một trong hai vector `null`, rỗng, khác chiều dài, hoặc có chuẩn (norm) bằng `0`.
     - `searchTopK(Integer documentId, double[] queryVector, int topK, double minScore)`: duyệt toàn bộ chunk của tài liệu, tính điểm similarity, lọc `score >= minScore`, sắp xếp giảm dần theo `score` và trả về tối đa `topK` kết quả (`ScoredChunk`).
4. **Unit Tests Đợt 2:**
   - `TextChunkerServiceTest`: kiểm thử cắt chunk dài có overlap, không cắt ngang từ, bảo toàn `pageNumber` chính xác, bỏ qua trang trống, bảo vệ tham số `overlap >= chunkSize`.
   - `VectorStoreServiceTest`: kiểm thử `cosineSimilarity` (trùng nhau = `1.0`, trực giao = `0.0`, ngược hướng = `-1.0`, vector 0 = `0.0`, lệch độ dài = `0.0`), kiểm thử `searchTopK` xếp hạng đúng thứ tự + lọc theo `minScore`, và kiểm thử ghi/đọc bền vững JSON trên `@TempDir` (giả lập restart app với instance `VectorStoreService` mới).
5. **Chốt kiểm tra Đợt 2:** Chạy `.\mvnw.cmd test` → toàn bộ test cũ + test Đợt 2 phải pass 100%.

---

### Đợt 3 — Gemini REST Client, Dịch vụ RAG & Controller

1. **`GeminiClientService` (`ai/service/`):**
   - Hàm `isConfigured()`: kiểm tra `StringUtils.hasText(properties.getGemini().getApiKey())`.
   - Hàm `requireApiKey()`: nếu chưa cấu hình, ném ngay `AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "Tính năng AI chưa được cấu hình (thiếu GEMINI_API_KEY). Vui lòng liên hệ Quản trị viên.")` **trước khi gửi bất kỳ HTTP request nào**.
   - **Gọi Embedding API:**
     - `embedQuery(String text)`: gọi `POST /models/{embeddingModel}:embedContent` với header `x-goog-api-key`, body chứa `model`, `content.parts[0].text`, `taskType: "RETRIEVAL_QUERY"`, `outputDimensionality: 768`.
     - `embedDocumentsBatch(List<String> texts)`: chia lô theo `embedBatchSize` (mặc định 50 chunk/lô) và gọi `POST /models/{embeddingModel}:batchEmbedContents` với `taskType: "RETRIEVAL_DOCUMENT"` để tối ưu tốc độ ingest và hạn chế chạm rate-limit miễn phí của Gemini.
   - **Gọi GenerateContent API:**
     - `generateAnswer(String systemInstruction, String userPrompt)`: gọi `POST /models/{chatModel}:generateContent` với `systemInstruction`, `contents`, `generationConfig` (`temperature: 0.2` để câu trả lời bám sát tài liệu, ít bịa đặt).
   - **Xử lý lỗi chuẩn xác:**
     - `401`/`403` từ Gemini → `AiServiceException(503, "GEMINI_API_KEY không hợp lệ hoặc không có quyền truy cập model.")`
     - `429` (Rate limit / Quota) → `AiServiceException(503, "Dịch vụ AI tạm thời quá tải hoặc vượt hạn mức. Vui lòng thử lại sau ít phút.")`
     - Lỗi mạng / timeout / 5xx → `AiServiceException(502, "Không thể kết nối tới dịch vụ Gemini AI.")`
     - Tuyệt đối **không log** giá trị `apiKey` ở bất kỳ cấp log nào.
2. **`RagChatService` (`ai/service/`):**
   - Chỉ inject: `DocumentService`, `FileStorageService`, `PdfTextExtractorService`, `TextChunkerService`, `GeminiClientService`, `VectorStoreService`, `GeminiProperties`.
   - **`getIndexStatus(Integer documentId)`:**
     - Gọi `documentService.findById(documentId)` (tự động trả `404` nếu tài liệu không tồn tại).
     - Kiểm tra đuôi `.pdf` của `doc.getFilePath()`, trạng thái `geminiClientService.isConfigured()`, và metadata từ `vectorStoreService.getIndex(documentId)`.
   - **`ingestDocument(Integer documentId)`:**
     1. Kiểm tra `geminiClientService.requireApiKey()`.
     2. Gọi `Document doc = documentService.findById(documentId)` và xác thực `filePath` là `.pdf` (nếu không phải PDF ném `BadRequestException`).
     3. Gọi `Resource resource = fileStorageService.loadFileAsResource(doc.getFilePath())`.
     4. Trích xuất từng trang bằng `pdfTextExtractorService.extractPages(resource)` và chia chunk bằng `textChunkerService.chunkPages(documentId, pages)`.
     5. Sinh vector embedding theo lô bằng `geminiClientService.embedDocumentsBatch(...)` và gắn vector vào từng `DocumentChunk`.
     6. Lưu bền vững vào `VectorStoreService` (ghi đè sạch chỉ mục cũ của `documentId` nếu là re-index) và trả về `IngestResponse`.
   - **`chatWithDocument(Integer documentId, ChatRequest request)`:**
     1. Kiểm tra `geminiClientService.requireApiKey()`.
     2. Xác nhận tài liệu tồn tại qua `documentService.findById(documentId)`.
     3. Lấy chỉ mục từ `vectorStoreService.getIndex(documentId)`; nếu chưa tồn tại → ném `ResourceConflictException("Tài liệu này chưa được lập chỉ mục AI. Vui lòng yêu cầu Quản trị viên lập chỉ mục trước khi hỏi đáp.")` (trả `409 Conflict` rất rõ ràng cho Frontend).
     4. Sinh vector cho câu hỏi bằng `geminiClientService.embedQuery(request.getQuestion())`.
     5. Truy xuất Top-K chunk liên quan bằng `vectorStoreService.searchTopK(...)`.
     6. Nếu danh sách chunk rỗng (không có đoạn nào vượt ngưỡng tương đồng `minScore`): trả về câu trả lời trung thực *"Không tìm thấy thông tin liên quan đến câu hỏi của bạn trong tài liệu này."* kèm `citations: []` (tiết kiệm 1 lượt gọi LLM và chống hallucination).
     7. Ngược lại, dựng **Grounded RAG Prompt** đính kèm tiêu đề tài liệu + từng đoạn trích gắn nhãn `[Trang X]` và hướng dẫn model **chỉ trả lời dựa trên ngữ cảnh được cung cấp, trả lời bằng tiếng Việt rõ ràng và trích dẫn `[Trang X]`**.
     8. Gọi `geminiClientService.generateAnswer(...)`, đóng gói `citations` (cắt gọn `snippet` ~240 ký tự, làm tròn `score` 4 chữ số thập phân) và trả về `ChatResponse`.
3. **`AiDocumentController` (`ai/controller/`):**
   - `@RestController`, `@RequestMapping("/ai/documents")`, `@Validated`, `@Tag(name = "AI RAG Chat")`.
   - `GET /{documentId}/status` → `ResponseEntity<ApiResponse<IndexStatusResponse>>` (yêu cầu đăng nhập).
   - `POST /{documentId}/ingest` → `@PreAuthorize("hasRole('QUAN_TRI_VIEN')")` → `ResponseEntity<ApiResponse<IngestResponse>>`.
   - `POST /{documentId}/chat` → `ResponseEntity<ApiResponse<ChatResponse>>` nhận `@RequestBody @Valid ChatRequest`.
4. **Unit Tests Đợt 3:**
   - `GeminiClientServiceTest`: test báo lỗi `503` khi `apiKey` rỗng/blank, test ánh xạ JSON response thành `double[]` / `String`, test xử lý HTTP `401` / `429`.
   - `RagChatServiceTest`: mock `DocumentService`, `FileStorageService`, `PdfTextExtractorService`, `GeminiClientService`, `VectorStoreService` để kiểm thử:
     - `ingestDocument`: thành công với PDF hợp lệ, thất bại `400` với file `.docx`/`.png`, thất bại `404` khi `documentId` không tồn tại, thất bại `503` khi thiếu API key.
     - `chatWithDocument`: thất bại `409` khi tài liệu chưa được ingest, thất bại `503` khi thiếu API key, trả câu trả lời an toàn khi không tìm thấy chunk liên quan, và happy path trả về `answer` + `citations` đúng `pageNumber` & `snippet`.
5. **Chốt kiểm tra Đợt 3:** Chạy `.\mvnw.cmd test` → toàn bộ Unit Test Phase 1 + Phase 2 pass 100%.

---

### Đợt 4 — Giao diện Hỏi Đáp AI trên Frontend Web (`library-frontend-web`)

1. **Types & API Service (tách riêng theo domain theo đúng `AGENTS.md`):**
   - Tạo `src/types/ai.types.ts` và export qua `src/types/index.ts`.
   - Tạo `src/services/ai.api.ts`:
     - `getStatus(documentId: number)` → `apiClient.get<AiIndexStatusResponse>(\`/ai/documents/\${documentId}/status\`)`
     - `ingestDocument(documentId: number)` → `apiClient.post<AiIngestResponse>(\`/ai/documents/\${documentId}/ingest\`)`
     - `chatWithDocument(documentId: number, payload: AiChatRequest)` → `apiClient.post<AiChatResponse>(\`/ai/documents/\${documentId}/chat\`, payload)`
2. **Component `DocumentAiChatPanel` (`src/components/features/documents/document-ai-chat.tsx`):**
   - Thiết kế gọn nhẹ bằng Tailwind CSS + Shadcn/UI (`Card`, `Button`, `Badge`, `Textarea`, `Skeleton`), đồng bộ màu Indigo chủ đạo của E-Library 2.0.
   - **Xử lý trọn vẹn 5 trạng thái UX:**
     1. **Tệp không phải PDF:** Thông báo nhẹ nhàng tính năng Hỏi đáp AI hiện hỗ trợ định dạng PDF.
     2. **Chưa đăng nhập (`!isAuthenticated`):** Hiển thị card mời đăng nhập kèm nút chuyển sang `/login`.
     3. **Backend chưa cấu hình `GEMINI_API_KEY` (`!status.aiConfigured`):** Hiển thị thông báo bảo trì/chưa kích hoạt AI, vô hiệu hóa ô nhập.
     4. **Tài liệu chưa lập chỉ mục (`!status.indexed`):**
        - Với **Admin (`isAdmin`)**: Hiển thị nút **"Lập chỉ mục AI (Index PDF)"** kèm trạng thái loading; sau khi ingest xong tự động chuyển sang khung chat + toast thông báo số trang/đoạn đã lập chỉ mục.
        - Với **Độc giả**: Hiển thị thông báo tài liệu đang chờ Quản trị viên lập chỉ mục AI.
     5. **Sẵn sàng hỏi đáp (`status.indexed`):**
        - Header hiển thị badge `Sẵn sàng • N đoạn` + nút nhỏ **"Cập nhật chỉ mục"** (chỉ hiện với Admin) + nút **"Xóa hội thoại"**.
        - 2–3 chip câu hỏi gợi ý nhanh khi hội thoại còn trống (*"Tóm tắt nội dung chính"*, *"Các khái niệm quan trọng nhất là gì?"*).
        - Khung hội thoại cuộn mượt, hiển thị câu hỏi người dùng, câu trả lời AI (giữ ngắt dòng rõ ràng) và khối **Trích dẫn nguồn** gồm từng thẻ `Trang X` (kèm điểm tương đồng % và đoạn trích ngắn có thể mở rộng).
        - Bấm vào badge **`Trang X`** sẽ gọi callback `onSelectPage(pageNumber)` để `DocumentViewer` nhảy ngay tới trang tương ứng (`#page=X`).
3. **Tích hợp vào trang chi tiết tài liệu (`/documents/[id]`):**
   - Trong `DocumentViewer`, bổ sung prop tùy chọn `targetPage?: number | null` (nối `#page=${targetPage}` vào `iframe src` cho PDF khi có `targetPage`).
   - Trong `src/app/documents/[id]/page.tsx`:
     - Thêm nút **"Hỏi đáp AI với tài liệu"** nổi bật ở cột thao tác bên trái (với tệp PDF) để bật/tắt nhanh panel chat và cuộn tới khung chat.
     - Tại cột phải (`lg:col-span-8`), dùng cơ chế chuyển đổi gọn gàng hoặc mở rộng panel **`DocumentAiChatPanel`** ngay phía trên/dưới hoặc song song cạnh `DocumentViewer` (sử dụng Tabs/Toggle nút **"Trình xem PDF" / "Hỏi đáp AI" / "Xem song song"** trên desktop rộng) giúp người dùng vừa đọc PDF vừa hỏi AI mà không vỡ layout trên màn hình nhỏ.
4. **Chốt kiểm tra Đợt 4:** Chạy `npm run lint` và `npm run build` tại `library-frontend-web/` → 0 lỗi TypeScript Strict, 0 lỗi ESLint.

---

### Đợt 5 — Kiểm thử Tích hợp End-to-End & Cập nhật Tài liệu Kỹ thuật

1. Cập nhật đồng bộ 4 tài liệu trong `docs/` (`01-architecture.md`, `03-api-reference.md`, `04-testing-qa.md`, `05-deployment.md`).
2. Thực hiện kiểm thử tích hợp end-to-end với Backend + MySQL + Frontend + `GEMINI_API_KEY` thật (nếu người dùng đã cấu hình trong `.env`).
3. Dọn artifact biên dịch bằng `.\mvnw.cmd clean` theo đúng guardrail trong `AGENTS.md`.

---

## 4. Tiêu chí nghiệm thu (Verification)

### 4.1. Kiểm thử Tự động (Automated Test Gates)
- **Backend (`library-backend/`):**
  ```powershell
  .\mvnw.cmd test
  ```
  - **Yêu cầu:** 100% bài test Phase 1 (26/26) **và** toàn bộ Unit Test mới của Phase 2 (`TextChunkerServiceTest`, `VectorStoreServiceTest`, `GeminiClientServiceTest`, `RagChatServiceTest`) đều `PASS`, `Failures: 0, Errors: 0`.
  - Xác nhận Unit Test bao phủ tối thiểu các tình huống bắt buộc:
    1. Chia chunk PDF dài có overlap và gắn đúng `pageNumber`.
    2. Tính `cosineSimilarity` (chuẩn xác, vector 0, lệch kích thước) & truy xuất Top-K.
    3. Xử lý lỗi khi chưa cấu hình `GEMINI_API_KEY` (`503 Service Unavailable`).
    4. Xử lý lỗi khi tài liệu chưa được ingest (`409 Conflict`) hoặc không phải tệp PDF (`400 Bad Request`).
- **Frontend (`library-frontend-web/`):**
  ```powershell
  npm run lint
  npm run build
  ```
  - **Yêu cầu:** 0 lỗi TypeScript Strict, 0 lỗi ESLint, build production thành công.

### 4.2. Kiểm thử Thủ công & Bảo mật (Manual & Security Checklist)
1. **Không rò rỉ bí mật:**
   - Kiểm tra `git status` & `git diff`: không có `.env`, không có `GEMINI_API_KEY` hardcode, không có thư mục `vector-store/` hay `target/` được theo dõi bởi Git.
2. **Phân quyền API (`SecurityConfig`):**
   - Gọi `POST /api/ai/documents/{id}/chat` khi **chưa đăng nhập** → trả `401` / `403`.
   - Gọi `POST /api/ai/documents/{id}/ingest` bằng tài khoản **`DOC_GIA`** → trả `403 Forbidden`.
   - Gọi `POST /api/ai/documents/{id}/ingest` bằng tài khoản **`QUAN_TRI_VIEN`** → trả `200 OK` kèm `ApiResponse<IngestResponse>`, tạo thành công tệp `vector-store/doc-{id}.json`.
3. **Luồng RAG thực tế trên UI (`/documents/[id]`):**
   - Mở một tài liệu PDF đã ingest bằng tài khoản đã đăng nhập → đặt câu hỏi tiếng Việt → nhận được `answer` bám sát nội dung PDF kèm danh sách `citations` có **số trang** và **đoạn trích**.
   - Bấm vào badge `Trang X` trong trích dẫn → `DocumentViewer` chuyển tới đúng trang X của tệp PDF.
   - Khởi động lại Backend → hỏi đáp lại trên cùng tài liệu mà **không cần ingest lại** (xác nhận nạp bền vững từ file JSON trong `vector-store/`).
4. **Không hồi quy Phase 1:**
   - Các luồng đăng nhập, danh sách tài liệu, yêu thích, xem/tải PDF và trang Admin hoạt động nguyên vẹn như Phase 1.

---

## 5. Điểm cần xác nhận trước khi triển khai (Open Decisions)

1. **Giải pháp tích hợp:** Xác nhận chọn **Gemini REST API (`RestClient` sẵn trong Boot 3.2.12) + `Apache PDFBox 2.0.32` sẵn có** (0 dependency mới) thay vì Spring AI.
2. **Thay đổi `SecurityConfig` & `GlobalExceptionHandler`:** Xác nhận cho phép bổ sung rule `/ai/documents/*/ingest` (`QUAN_TRI_VIEN`), `/ai/**` (`authenticated()`) và handler `AiServiceException` (`503`/`502`).
3. **Vị trí kích hoạt Ingest cho Admin:** Kế hoạch đặt nút **"Lập chỉ mục AI / Re-index"** ngay trong panel AI ở trang chi tiết tài liệu (`/documents/[id]`, chỉ hiển thị khi đăng nhập Admin) để giữ phạm vi MVP gọn nhẹ. Anh/chị có muốn giữ như vậy hay muốn thêm thêm nút Index ngay trong bảng `/admin/documents` ở Đợt 4 luôn không?
