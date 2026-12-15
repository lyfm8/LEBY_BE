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
2. [Hướng dẫn cài đặt](#2-hướng-dẫn-cài-đặt)
   - [Yêu cầu môi trường](#21-yêu-cầu-môi-trường)
   - [Bước 1 — Clone mã nguồn](#22-bước-1--clone-mã-nguồn)
   - [Bước 2 — Cấu hình biến môi trường (.env)](#23-bước-2--cấu-hình-biến-môi-trường-env)
   - [Bước 3 — Khởi tạo Database & Chạy Backend](#24-bước-3--khởi-tạo-database--chạy-backend)
   - [Bước 4 — Cài đặt & Chạy Frontend](#25-bước-4--cài-đặt--chạy-frontend)
   - [Bước 5 — Chạy kiểm thử tự động (Unit Tests)](#26-bước-5--chạy-kiểm-thử-tự-động-unit-tests)
   - [Triển khai bằng Docker Compose (Production)](#27-triển-khai-bằng-docker-compose-production)
3. [Sơ đồ triển khai](#3-sơ-đồ-triển-khai)
   - [Kiến trúc triển khai hệ thống Production](#31-kiến-trúc-triển-khai-hệ-thống-production)
   - [Quy trình CI/CD tự động 4 chặng](#32-quy-trình-cicd-tự-động-4-chặng)
   - [Mô tả thành phần hạ tầng & Cổng kết nối](#33-mô-tả-thành-phần-hạ-tầng--cổng-kết-nối)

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

## 2. Hướng dẫn cài đặt

### 2.1. Yêu cầu môi trường

| Thành phần | Phiên bản tối thiểu / Khuyến nghị | Ghi chú |
| :--- | :--- | :--- |
| **Java Development Kit (JDK)** | JDK **17** (Eclipse Temurin / Oracle JDK) | Bắt buộc để chạy và biên dịch `LEBY_BE` (đã tích hợp sẵn Maven Wrapper `mvnw`). |
| **Node.js & npm** | Node.js **22.x LTS**, npm **10.x+** | Bắt buộc để cài đặt và chạy `LEBY_FE` (Vite 8 + React 19). |
| **Cơ sở dữ liệu** | **MySQL 8.0+** hoặc **TiDB Cloud Serverless** | Encoding `utf8mb4_unicode_ci`. Flyway tự tạo toàn bộ 28 bảng và dữ liệu mẫu. |
| **Redis / Valkey** | **Redis 7.x** / **Aiven Valkey** / **Upstash Redis** | Dùng lưu OTP xác thực (TTL 10 phút) và kiểm tra sức khỏe hệ thống. |
| **Git** | Git **2.30+** | Clone mã nguồn từ GitHub. |
| **Docker & Docker Compose** *(tùy chọn)* | Docker **24.x+**, Compose v2 | Chỉ cần khi đóng gói container hoặc triển khai Production. |
| **Dịch vụ bên thứ ba** | **Gmail SMTP** (App Password) & **Cloudinary** | Dùng cho luồng gửi Email OTP và tải lên tệp ảnh/âm thanh/video. |

### 2.2. Bước 1 — Clone mã nguồn

Mở terminal (PowerShell / Bash) và clone đồng thời hai repository vào cùng một thư mục làm việc:

```bash
mkdir leby-project && cd leby-project

# 1. Clone Backend (nhánh ổn định main)
git clone https://github.com/lyfm8/LEBY_BE.git be

# 2. Clone Frontend (nhánh ổn định main)
git clone https://github.com/lyfm8/LEBY_FE.git fe
```

> **Lưu ý về nhánh Git:** Nhánh mặc định triển khai ổn định là `main` (đồng bộ với CI/CD lên Production). Nếu phát triển tính năng mới, kiểm tra nhánh `dev` (Backend) và `UI` (Frontend).

### 2.3. Bước 2 — Cấu hình biến môi trường (`.env`)

#### a) Backend (`be/.env`)

Tạo file `.env` tại thư mục gốc `be/` (Spring Boot tự động nạp file này qua `spring-dotenv` và `spring.config.import`):

```env
# Cổng chạy ứng dụng Backend (mặc định 8080 nếu không khai báo)
SERVER_PORT=8081

# Cơ sở dữ liệu (MySQL 8 local hoặc TiDB Cloud Serverless)
DB_HOST=localhost
DB_PORT=3306
DB_USER=root
DB_PASS=<your_db_password>
DB_NAME=lebydb
DB_USE_SSL=false
# Bật true ở lần khởi chạy đầu tiên để Flyway tự động tạo 28 bảng & nạp dữ liệu mẫu V1..V12
FLYWAY_ENABLED=true

# Khóa bí mật ký JWT (tối thiểu 32 ký tự ngẫu nhiên, sinh bằng: openssl rand -base64 32)
JWT_ACCESS_SECRET=<your_jwt_access_secret_min_32_chars>
JWT_REFRESH_SECRET=<your_jwt_refresh_secret_min_32_chars>

# Bảo mật Cookie & CORS cho môi trường Local HTTP
COOKIE_SECURE=false
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:5174
FRONTEND_URL=http://localhost:5173

# Email SMTP (Gmail App Password lấy tại https://myaccount.google.com/apppasswords)
MAIL_USERNAME=<your_gmail_address>
MAIL_PASSWORD=<your_16_char_gmail_app_password>

# Redis / Valkey (lưu mã OTP 10 phút)
REDIS_HOST=<your_redis_host>
REDIS_PORT=6379
REDIS_PASSWORD=<your_redis_password>

# Cloudinary (lưu trữ ảnh, audio, video bài giảng)
CLOUDINARY_CLOUD_NAME=<your_cloudinary_cloud_name>
CLOUDINARY_API_KEY=<your_cloudinary_api_key>
CLOUDINARY_API_SECRET=<your_cloudinary_api_secret>
CLOUDINARY_SIGNATURE_EXPIRES_IN=3600

# Ngưỡng % thời lượng xem video tích lũy tối thiểu để tự động hoàn thành bài học (mặc định 60)
LESSON_VIDEO_COMPLETION_THRESHOLD=60
```

> **Lưu ý quan trọng khi chạy Redis Local (không có SSL/TLS):**
> File `application.properties` mặc định bật `spring.data.redis.ssl.enabled=true` để kết nối an toàn tới Aiven Valkey / Upstash Redis trên cloud. Nếu dùng Redis cài cục bộ không bật TLS (`localhost:6379`), hãy truyền thêm cờ `--spring.data.redis.ssl.enabled=false` khi khởi chạy Spring Boot.

#### b) Frontend (`fe/.env`)

Tạo file `.env` tại thư mục gốc `fe/`:

```env
# Địa chỉ Backend API (khớp với SERVER_PORT của Backend)
VITE_API_URL=http://localhost:8081
# Thời gian chờ tối đa mỗi request API (ms)
VITE_API_TIMEOUT=30000
```

### 2.4. Bước 3 — Khởi tạo Database & Chạy Backend

1. Tạo database rỗng tên `lebydb` trên MySQL 8 (hoặc TiDB Cloud):

   ```sql
   CREATE DATABASE IF NOT EXISTS lebydb CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

2. Di chuyển vào thư mục `be/` và khởi chạy Backend bằng Maven Wrapper:

   ```bash
   cd be

   # Trên Linux / macOS:
   chmod +x mvnw
   ./mvnw spring-boot:run

   # Trên Windows (PowerShell / CMD):
   .\mvnw.cmd spring-boot:run

   # Nếu dùng Redis local không bật SSL/TLS:
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--spring.data.redis.ssl.enabled=false"
   ```

   > Ở lần chạy đầu tiên với `FLYWAY_ENABLED=true`, Flyway sẽ tự động thực thi tuần tự `V1` → `V12` (khởi tạo 28 bảng và nạp toàn bộ dữ liệu mẫu câu hỏi, bài học, đề thi và tài khoản). Quá trình này có thể mất khoảng 1–2 phút tùy tốc độ mạng tới database.

3. Kiểm chứng Backend hoạt động và kết nối thành công tới Database + Redis:

   ```bash
   curl http://localhost:8081/api/public/health
   ```

   Kết quả trả về HTTP `200 OK` kèm `"status": "UP"`, `"database": "UP"`, `"redis": "UP"` là sẵn sàng.

### 2.5. Bước 4 — Cài đặt & Chạy Frontend

Mở một cửa sổ terminal mới, di chuyển vào thư mục `fe/`:

```bash
cd fe

# Cài đặt chính xác các gói phụ thuộc theo package-lock.json
npm ci

# Khởi chạy máy chủ phát triển Vite
npm run dev
```

Mở trình duyệt và truy cập **`http://localhost:5173`** để sử dụng hệ thống.

### 2.6. Bước 5 — Chạy kiểm thử tự động (Unit Tests)

- **Backend (JUnit 5 + Mockito):**
  ```bash
  cd be
  ./mvnw test -Dtest='!BeApplicationTests' -B
  ```
- **Frontend (Oxlint + TypeScript Build + Vitest):**
  ```bash
  cd fe
  npm run lint
  npm run test
  npm run build
  ```

### 2.7. Triển khai bằng Docker Compose (Production)

Hệ thống được đóng gói sẵn 3 container đồng bộ qua `be/docker-compose.prod.yml`:

1. Chuẩn bị máy chủ Linux (AWS EC2 Ubuntu) đã cài Docker Engine, Docker Compose v2 và chứng chỉ SSL Let's Encrypt tại `/etc/letsencrypt/live/leby-toeic.duckdns.org/`.
2. Đặt file `docker-compose.prod.yml`, `deploy/nginx/default.conf` và file `.env` (với `SERVER_PORT=8080`, `COOKIE_SECURE=true`, `CORS_ALLOWED_ORIGINS=https://leby-toeic.duckdns.org`, `FRONTEND_URL=https://leby-toeic.duckdns.org`) vào thư mục `~/leby/`.
3. Kéo image từ GHCR và khởi chạy toàn bộ cụm dịch vụ:
   ```bash
   cd ~/leby
   docker compose -f docker-compose.prod.yml pull
   docker compose -f docker-compose.prod.yml up -d --remove-orphans
   ```
4. Kiểm tra trạng thái container và Health Check:
   ```bash
   docker compose -f docker-compose.prod.yml ps
   curl https://leby-toeic.duckdns.org/api/public/health
   ```

---

## 3. Sơ đồ triển khai

### 3.1. Kiến trúc triển khai hệ thống Production

```mermaid
flowchart TB
    subgraph Client["Người dùng cuối (Client)"]
        Browser["Trình duyệt Web
        Desktop / Mobile"]
    end

    subgraph DNS_SSL["Tên miền & Bảo mật truyền tải"]
        DuckDNS["DuckDNS
        leby-toeic.duckdns.org"]
        Certbot["Chứng chỉ SSL/TLS
        Let's Encrypt (/etc/letsencrypt)"]
    end

    subgraph EC2["Máy chủ AWS EC2 (t3.micro - 1GB RAM) — Docker Compose"]
        subgraph DockerNet["Mạng nội bộ Docker (leby-net - bridge)"]
            Nginx["Container: nginx (nginx:alpine)
            Reverse Proxy | Port 80 -> 301 HTTPS | Port 443 SSL
            client_max_body_size 25M"]
            FE["Container: leby-fe (nginx:alpine)
            ghcr.io/lyfm8/leby-fe:latest
            React 19 + Vite SPA | Internal Port 80"]
            BE["Container: leby-be (JRE 17 Alpine)
            ghcr.io/lyfm8/leby-be:latest
            Spring Boot 4.1.0 | Internal Port 8080
            JVM: MaxRAMPercentage=70%, SerialGC, Xss256k
            Healthcheck: GET /api/public/health"]
        end
    end

    subgraph Cloud["Dịch vụ Cloud quản lý bên ngoài (Managed Services)"]
        TiDB[("TiDB Cloud Serverless
        MySQL 8 | Port 4000 (SSL)
        HikariCP max-pool=5 | Flyway V1-V12")]
        Redis[("Aiven Valkey / Redis
        TLS/SSL
        Cache OTP (TTL 10 phút)")]
        Cloudinary["Cloudinary CDN & Media
        Ảnh, Audio ETS, Video HD
        Signed Direct Upload"]
        SMTP["Gmail SMTP
        smtp.gmail.com:587
        STARTTLS - Gửi OTP Email"]
    end

    Browser -- "HTTPS (443) / HTTP (80)" --> DuckDNS
    DuckDNS --> Nginx
    Certbot -. "Mount :ro" .-> Nginx

    Nginx -- "Route /* (SPA & Static)" --> FE
    Nginx -- "Route /api/* (proxy_pass)" --> BE

    BE -- "JDBC over TLS" --> TiDB
    BE -- "Redis Protocol over TLS" --> Redis
    BE -- "HTTPS API (Sign & Manage)" --> Cloudinary
    BE -- "SMTP STARTTLS (587)" --> SMTP
    Browser -. "Upload trực tiếp & Stream Video/Audio" .-> Cloudinary
```

### 3.2. Quy trình CI/CD tự động 4 chặng

```mermaid
flowchart LR
    Dev["Developer
    Push / Merge -> main
    (LEBY_BE / LEBY_FE)"]
    S1["Chặng 1: Build & Lint
    BE: mvnw test-compile
    FE: npm ci + oxlint + vite build"]
    S2["Chặng 2: Unit Tests
    BE: JUnit 5 + Mockito
    FE: Vitest"]
    S3["Chặng 3: Docker Build & Push
    Multi-stage Dockerfile
    -> ghcr.io/lyfm8/leby-*:latest"]
    S4["Chặng 4: Auto Deploy EC2
    SCP config + SSH docker compose
    + Post-deploy Health Check"]
    Prod["Production Live
    https://leby-toeic.duckdns.org
    HTTP 200 & Health UP"]

    Dev --> S1 --> S2 --> S3 --> S4 --> Prod
```

> **Cơ chế an toàn Pull Request:** Khi mở Pull Request vào nhánh `main`, GitHub Actions chỉ chạy **Chặng 1 (Build & Lint)** và **Chặng 2 (Unit Tests)** để kiểm định chất lượng mã nguồn; chỉ khi code được merge/push chính thức vào `main` mới kích hoạt Chặng 3 và Chặng 4 triển khai lên EC2.

### 3.3. Mô tả thành phần hạ tầng & Cổng kết nối

| Thành phần | Image / Dịch vụ | Cổng mở ra ngoài | Cổng nội bộ | Vai trò chính |
| :--- | :--- | :---: | :---: | :--- |
| **`nginx`** | `nginx:alpine` | `80`, `443` | — | Reverse Proxy duy nhất tiếp xúc Internet, ép chuyển HTTP → HTTPS, chấm dứt SSL, giới hạn upload 25MB, định tuyến `/api/` và `/`. |
| **`leby-be`** | `ghcr.io/lyfm8/leby-be:latest` | Không mở | `8080` | Xử lý toàn bộ REST API, xác thực JWT Cookie, bộ máy thích ứng 2 tầng, chấm thi, upload media và quản trị. |
| **`leby-fe`** | `ghcr.io/lyfm8/leby-fe:latest` | Không mở | `80` | Phục vụ tệp tĩnh React SPA (`dist/`) với cấu hình `try_files $uri $uri/ /index.html` chống lỗi 404 khi tải lại trang. |
| **TiDB Cloud** | Managed MySQL 8 | Cloud TLS | `4000` | Lưu trữ bền vững toàn bộ dữ liệu học thuật, người dùng, ngân hàng câu hỏi và lịch sử học tập. |
| **Aiven Valkey** | Managed Redis (TLS) | Cloud TLS | `TLS Port` *(mặc định `6379` ở local)* | Lưu mã OTP 6 số dạng distributed cache có tự động hết hạn sau 10 phút. |
| **Cloudinary** | Media Cloud & CDN | HTTPS | `443` | Lưu trữ và phân phối ảnh đại diện, ảnh câu hỏi, file âm thanh Listening và video bài giảng HD 720p. |
| **Gmail SMTP** | `smtp.gmail.com` | STARTTLS | `587` | Gửi email chứa mã OTP phục vụ đăng ký tài khoản và đặt lại mật khẩu. |
