# LEBY — Nền tảng học TOEIC cá nhân hóa thích ứng (Adaptive TOEIC Learning Platform)

> **Hệ thống Web Full-Stack hỗ trợ chẩn đoán năng lực TOEIC 2 tầng, sinh lộ trình học tập thích ứng theo mục tiêu điểm số (AIM), học tập đa phương tiện, kiểm tra vượt ải chuyên đề và thi thử chuẩn ETS 200 câu.**

- **Bản triển khai trực tuyến (Production):** `https://leby-toeic.duckdns.org`
- **Repository Backend (`LEBY_BE`):** `https://github.com/lyfm8/LEBY_BE.git`
- **Repository Frontend (`LEBY_FE`):** `https://github.com/lyfm8/LEBY_FE.git`

---

## Mục lục

1. [Tổng quan dự án](#1-tổng-quan-dự-án)
   - [Bối cảnh & Mục tiêu](#11-bối-cảnh--mục-tiêu)
   - [Cơ chế thích ứng 2 tầng (2-Tier Adaptive Engine)](#12-cơ-chế-thích-ứng-2-tầng-2-tier-adaptive-engine)
   - [Phân hệ chức năng theo vai trò (RBAC)](#13-phân-hệ-chức-năng-theo-vai-trò-rbac)
   - [Công nghệ sử dụng (Tech Stack)](#14-công-nghệ-sử-dụng-tech-stack)
   - [Cấu trúc dự án & Dữ liệu khởi tạo](#15-cấu-trúc-dự-án--dữ-liệu-khởi-tạo)

---

## 1. Tổng quan dự án

### 1.1. Bối cảnh & Mục tiêu

Người học TOEIC thường gặp hai vấn đề lớn: học dàn trải tất cả các phần mà không biết mình đang hổng kỹ năng nào, và thiếu cơ chế đánh giá đầu ra bám sát mục tiêu điểm số cụ thể. **LEBY** được xây dựng nhằm cá nhân hóa toàn bộ hành trình ôn luyện TOEIC thông qua chu trình khép kín:

1. **Thiết lập mục tiêu điểm số (AIM):** Học viên chọn một trong 5 mốc chuẩn (`450`, `550`, `650`, `750`, `850`).
2. **Thi chẩn đoán đầu vào (Diagnostic Test):** Đánh giá phủ kín 7 Part TOEIC và 16 năng lực vi mô chuẩn ETS (45 phút, tự động lưu nháp & đồng bộ đồng hồ thời gian thực).
3. **Sinh lộ trình học tập thích ứng (Adaptive Learning Path):** Tự động lọc các chuyên đề (Module) cần học, miễn học các phần đã đạt chuẩn và sắp xếp theo thứ tự sư phạm (`Module.sequence`).
4. **Học tập & Vượt ải:** Học video bài giảng HD có phụ đề song ngữ theo mốc thời gian và cơ chế giám sát chống tua (tự hoàn thành khi tích lũy đủ ngưỡng xem, mặc định 60%), làm bài luyện tập củng cố, ôn lại câu sai trong Sổ tay câu sai và thi vượt ải Module Test để mở khóa chặng tiếp theo.
5. **Thi thử & Nghiệm thu đầu ra (Full Mock Exam 200 câu):** Trải nghiệm bộ đề ETS chuẩn 120 phút (đề luyện tập & đề đánh giá đầu ra), nhận báo cáo đối sánh năng lực Trước – Sau.

### 1.2. Cơ chế thích ứng 2 tầng (2-Tier Adaptive Engine)

Toàn bộ ngưỡng đánh giá được quản trị động trong cơ sở dữ liệu (không hardcode), cho phép Quản trị viên tinh chỉnh linh hoạt:

- **Tầng 1 — Điều hướng theo Part (`target_part_thresholds`, 35 cấu hình = 7 Part × 5 AIM):**
  - `PASS`: Điểm Part đạt ngưỡng mục tiêu → **Miễn học** toàn bộ mô-đun của Part đó.
  - `CONFIRM`: Điểm cận chuẩn → Chuyển xuống Tầng 2, lọc khắt khe bằng `developingThreshold` (~50%).
  - `ABILITY_DIAGNOSTIC`: Điểm dưới chuẩn → Chuyển xuống Tầng 2, lọc an toàn bằng `stableThreshold` (~75%).
  - `FULL_PART`: Dưới ngưỡng nền tảng (`fullPartThreshold`) → Đưa **100% mô-đun** của Part vào lộ trình.
- **Tầng 2 — Đánh giá năng lực vi mô (`ability_evaluation_rules`, 16 năng lực chuẩn ETS):**
  - Phân loại trạng thái năng lực (`WEAK`, `STABLE`, `UNCERTAIN`) theo độ chính xác và số câu bằng chứng tối thiểu (`minEvidenceCount`).
  - Hỗ trợ **đổi mục tiêu AIM** mà không cần thi lại chẩn đoán: tự động lưu trữ lộ trình cũ (`ARCHIVED`), tăng `version`, sinh lộ trình mới và bảo lưu tiến độ bài học / bài thi vượt ải đã đạt (`module_target_thresholds`).

### 1.3. Phân hệ chức năng theo vai trò (RBAC)

Hệ thống áp dụng xác thực **JWT Stateless lưu trong HttpOnly Cookie (`SameSite=Strict`)** kết hợp cơ chế `tokenVersion` (vô hiệu hóa ngay token cũ khi đổi vai trò/mật khẩu) và phân quyền 3 vai trò qua `@PreAuthorize`:

| Vai trò | Phạm vi & Chức năng chính |
| :--- | :--- |
| **`STUDENT`** *(Học viên)* | Đăng ký/xác thực OTP qua Email, chọn & đổi mục tiêu AIM, thi chẩn đoán đầu vào, xem báo cáo Radar năng lực & giải thích chi tiết, theo dõi Dashboard & Lộ trình học cá nhân hóa, học Video bài giảng (chống tua + phụ đề song ngữ), làm bài Practice, thi vượt ải Module Test, thi thử ETS 200 câu (Luyện tập & Đầu ra), quản lý Hồ sơ năng lực, Lịch sử lộ trình và Sổ tay câu sai. |
| **`TEACHER`** *(Giảng viên)* | Truy cập Cổng Giảng viên (`/admin/modules`), quản lý Phần thi & Năng lực, biên soạn Ngân hàng câu hỏi (câu đơn, chùm câu hỏi cha-con, upload Media lên Cloudinary, nhập hàng loạt từ file Excel kèm báo cáo lỗi), thiết kế Mô-đun & Bài học (Video, Script song ngữ, câu hỏi Practice), cấu hình Bài thi vượt ải, tạo/chỉnh sửa bản nháp Đề thi (hỗ trợ chọn câu hỏi tự động theo ma trận), tra cứu Mục tiêu điểm số và Ngưỡng đánh giá (chế độ chỉ xem với cấu hình ngưỡng). |
| **`ADMIN`** *(Quản trị viên)* | Toàn quyền hệ thống: xem Dashboard thống kê tổng quan & xuất CSV, quản lý tài khoản người dùng (lọc, xem tiến độ học tập, khóa/mở khóa kiểm tra phiên thi đang chạy, đổi vai trò, cấp lại mật khẩu, xuất Excel `.xlsx`), quản trị Mục tiêu AIM, cấu hình Ma trận điểm đỗ Module / Quy tắc đánh giá năng lực / Ngưỡng Part Diagnostic, phê duyệt kích hoạt (`ACTIVE`), lưu trữ (`ARCHIVE`) hoặc xóa đề thi, cùng toàn bộ quyền quản lý học liệu của Giảng viên. |

### 1.4. Công nghệ sử dụng (Tech Stack)

| Tầng | Công nghệ & Phiên bản thực tế |
| :--- | :--- |
| **Backend (`LEBY_BE`)** | Java 17 (Eclipse Temurin), Spring Boot `4.1.0`, Spring WebMVC, Spring Data JPA + Hibernate (Batch Fetching `50`, JDBC Batching `50`), Spring Security, JJWT `0.11.5`, Flyway (`V1`–`V12`), Spring Mail (Gmail SMTP), Spring Data Redis, Cloudinary Java SDK `2.0.0`, Apache POI `5.3.0` (Excel), `spring-dotenv 4.0.0`, Lombok, JUnit 5 + Mockito. |
| **Frontend (`LEBY_FE`)** | Node.js `22`, React `19.2.7`, TypeScript `~6.0.2`, Vite `8.1.1`, React Router DOM `7.18.3`, Axios `1.20.0`, React Hook Form `7.87.0`, Zod `4.5.4`, Lucide React `1.41.0`, Oxlint `1.71.0`, Vitest `5.1.2`. |
| **Cơ sở dữ liệu & Cloud** | TiDB Cloud Serverless (tương thích MySQL 8, TLS/SSL), Aiven Valkey / Redis (TLS, lưu OTP TTL 10 phút), Cloudinary (lưu trữ ảnh, âm thanh, video HD & Signed Upload), Gmail SMTP (gửi OTP đăng ký/quên mật khẩu). |
| **Triển khai & CI/CD** | Docker Multi-stage Build, Docker Compose, Nginx Reverse Proxy + Let's Encrypt SSL (Certbot), DuckDNS, AWS EC2 (`t3.micro`), GitHub Actions (4 chặng), GitHub Container Registry (`GHCR`). |

### 1.5. Cấu trúc dự án & Dữ liệu khởi tạo

```text
├── LEBY_BE/                                 # Backend Spring Boot 4.1.0 (Java 17)
│   ├── .github/workflows/deploy-be.yml      # CI/CD 4 chặng (Build -> Test -> Docker -> EC2)
│   ├── deploy/nginx/default.conf            # Cấu hình Nginx Reverse Proxy HTTPS ngoài cùng
│   ├── docker-compose.prod.yml              # Điều phối 3 container: nginx, leby-be, leby-fe
│   ├── Dockerfile                           # Multi-stage build (Maven JDK 17 -> JRE 17 Alpine)
│   ├── pom.xml                              # Khai báo thư viện Maven
│   └── src/
│       ├── main/java/com/example/be/
│       │   ├── common/                      # ApiResponse chuẩn hóa
│       │   ├── config/                      # Cấu hình Redis Cache, Cloudinary
│       │   ├── controller/                  # Phân tách admin/, auth/, media/, publicapi/, user/
│       │   ├── dto/                         # Request & Response DTO tách biệt hoàn toàn Entity
│       │   ├── entity/                      # 28 JPA Entity khớp 100% Flyway DDL
│       │   ├── enums/                       # Enum nghiệp vụ (ERole, EPartDirective, EAbilityStatus...)
│       │   ├── exception/                   # GlobalExceptionHandler & mã lỗi chuẩn
│       │   ├── mapper/                      # Mapper chuyển đổi Entity <-> DTO
│       │   ├── repository/                  # Spring Data JPA Repositories
│       │   ├── security/                    # SecurityConfig, JwtAuthenticationFilter, Roles
│       │   └── service/                     # Tách interface (service/) & implementation (implement/)
│       └── main/resources/
│           ├── application.properties       # Cấu hình Spring, HikariCP, Flyway, JWT, Redis, Mail
│           └── db/migration/                # V1__init_schema.sql .. V12__seed_student_learning_journeys.sql
│
└── LEBY_FE/                                 # Frontend React 19 + TypeScript + Vite 8
    ├── .github/workflows/deploy-fe.yml      # CI/CD 4 chặng (Lint/Build -> Vitest -> Docker -> EC2)
    ├── Dockerfile                           # Multi-stage build (Node 22 -> Nginx Alpine)
    ├── nginx.conf                           # Nginx nội bộ phục vụ SPA (try_files -> /index.html)
    ├── package.json                         # Scripts dev/build/lint/test
    └── src/
        ├── core/                            # Axios client, interceptors, AuthGuard, Toast UI
        ├── features/                        # Kiến trúc theo tính năng (auth, target, diagnostic,
        │                                    # dashboard, roadmap, lesson, practice, module-test,
        │                                    # mock-exam, profile, landing, media, admin/*)
        ├── routes/index.tsx                 # Định tuyến & bảo vệ quyền theo vai trò
        └── shared/                          # Component & tiện ích dùng chung (phòng thi, formatters)
```

Bộ migration **Flyway (`V1`–`V12`)** tự động khởi tạo hoàn chỉnh **28 bảng** cùng dữ liệu thực tế chuẩn ETS:
- **5** mốc mục tiêu AIM (`450` – `850`), **7** Part TOEIC, **16** năng lực vi mô ETS.
- **35** ngưỡng Part Diagnostic, **16** quy tắc đánh giá năng lực, **150** ngưỡng điểm đỗ Module theo AIM.
- **30** chuyên đề (28 đã xuất bản, 2 bản nháp), **88** bài học (Video bài giảng HD & Practice).
- **7.260** câu hỏi TOEIC (đơn lập & chùm cha-con), **34** bộ đề (Diagnostic & Full Mock Exam 200 câu), **2.330** tệp media trên Cloudinary và **30** tài khoản mẫu ban đầu (2 Admin, 5 Teacher, 23 Student).

---
