# HƯỚNG DẪN VÀ QUY CHUẨN PHÁT TRIỂN PHẦN MỀM (ENTERPRISE STANDARDS)
> **Dự án**: LEBY - Nền tảng học TOEIC cá nhân hóa thích ứng (Adaptive Learning Platform)  
> **Kiến trúc**: Full-stack Monorepo (`LEBY_BE`: Java Spring Boot 3.x | `LEBY_FE`: React 19 + TypeScript + Vite)  
> **Tài liệu nghiệp vụ chính thức**: CHỈ đọc tại thư mục `docs/` ở thư mục gốc dự án (cùng cấp với `LEBY_BE/` và `LEBY_FE/`).  
> **CẤM TUYỆT ĐỐI ĐỌC `LEBY_BE/docs/`**: Thư mục `LEBY_BE/docs/` là tài liệu cũ/riêng của đồng đội, KHÔNG đúng thiết kế hiện tại — Agent **TUYỆT ĐỐI KHÔNG đọc, KHÔNG tham khảo, KHÔNG sửa và KHÔNG xóa** thư mục này (coi như không tồn tại, để nguyên vị trí).  
> **Nguyên tắc phân chia Agent**:  
> - **Agent Văn**: Sở hữu Trục Học tập & Nội dung (`content`, `learningpath`, `roadmap`, `lesson`, `profile`, `admin-module`, `admin-threshold`).  
> - **Agent Khoa**: Sở hữu Trục Chẩn đoán & Khảo thí (`diagnostic`, `question`, `module-test`, `admin-question`, `admin-diagnostic`, `admin-user`, `auth`).  
> - **File dùng chung `src/routes/index.tsx`**: Cả hai đều được phép thêm/sửa đúng các route thuộc domain của mình để tự test (không sửa hoặc xóa route của đồng đội).  
> **Nguyên tắc cốt lõi**: Mọi câu trả lời, thiết kế kiến trúc, và đoạn code được sinh ra từ Agent BẮT BUỘC phải tuân thủ nghiêm ngặt các tiêu chuẩn dưới đây.

---

## 1. KIẾN TRÚC & CLEAN CODE (SOLID PRINCIPLES)

### 1.1. Backend (Java / Spring Boot)
- **Kiến trúc phân tầng nghiêm ngặt (Strict Layered Architecture)**:
  - `Controller` (Chỉ định tuyến HTTP, validate request, gọi Service, trả `ApiResponse<T>`).
  - `Service` (Chứa toàn bộ Business Logic, giao tiếp qua Interface).
  - `Repository` (Chỉ tương tác database qua Spring Data JPA / QueryDSL / Specifications).
  - `Entity / Domain` (Lưu trữ trạng thái và quan hệ dữ liệu).
  - **CẤM**: Không bao giờ gọi trực tiếp `Repository` từ `Controller`. Không đặt business logic trong `Controller` hay `Entity`.
- **Quy tắc Import & Tổ chức Mã nguồn (Clean Imports & Code Organization)**:
  - **CẤM TUYỆT ĐỐI Fully Qualified Name (FQN) trong thân code**:
    - ❌ CẤM viết trực tiếp trong code: `@org.springframework.data.jpa.repository.Query`, `java.util.Optional`, `java.util.List`, `@org.springframework.data.repository.query.Param`.
    -  BẮT BUỘC: Khai báo `import` tường minh, gọn gàng ở đầu file (ví dụ: `import org.springframework.data.jpa.repository.Query;`, `import java.util.Optional;`).
    - *Ngoại lệ duy nhất*: Chỉ dùng FQN khi xảy ra xung đột trùng tên class giữa 2 package trong cùng một file (ví dụ: `java.util.Date` và `java.sql.Date`).
  - **CẤM Wildcard Import**: Tuyệt đối không dùng `import java.util.*`, `import org.springframework.*`. Phải import chính xác class cần dùng.
  - **Xóa Unused Imports**: Luôn dọn dẹp các import dư thừa, không sử dụng.
- **Tiêu chuẩn Clean Code Chuyên nghiệp (Clean Code Standards)**:
  - **Tránh Magic Numbers & Magic Strings**: Tất cả hằng số nghiệp vụ (thời gian timeout, số lần retry, regex, trạng thái mặc định) BẮT BUỘC định nghĩa bằng `public static final` hoặc `Enum`.
  - **Quy tắc Đặt tên chuẩn mực (Naming Conventions)**:
    - Class/Interface/Enum/Record: `PascalCase` (Danh từ, ví dụ: `LessonRepository`, `PaymentService`).
    - Method/Biến: `camelCase` (Động từ, ví dụ: `findLessonById`, `calculateFinalScore`).
    - Hằng số: `UPPER_SNAKE_CASE` (ví dụ: `MAX_RETRY_ATTEMPTS`, `DEFAULT_PAGE_SIZE`).
    - Method/Biến Boolean: BẮT BUỘC có tiền tố khẳng định: `is`, `has`, `can`, `should`, `exists` (ví dụ: `isCompleted`, `hasAccessPermission`, `canEnrollCourse`).
  - **Guard Clauses & Early Return**: Tránh lồng `if/else` quá 2 tầng (chống Arrow Anti-pattern). Luôn kiểm tra điều kiện ngoại lệ/biên trước và return sớm hoặc ném exception.
- **Dependency Injection**:
  - BẮT BUỘC dùng **Constructor Injection** với `final` field (kết hợp Lombok `@RequiredArgsConstructor`).
  - **CẤM**: Tuyệt đối không dùng `@Autowired` trực tiếp trên field.
- **Data Transfer Object (DTO)**:
  - BẮT BUỘC phân tách rõ: `CreateXRequest`, `UpdateXRequest`, `XResponse`.
  - **CẤM**: Không bao giờ trả trực tiếp JPA `Entity` ra ngoài `Controller` (tránh rò rỉ dữ liệu nhạy cảm, vòng lặp Jackson serialization, và vô tình trigger Lazy Loading).
  - Sử dụng MapStruct hoặc mapping method chuẩn hóa.
- **SOLID**:
  - *Single Responsibility*: Mỗi class, mỗi method chỉ giải quyết duy nhất 1 nhiệm vụ.
  - *Interface Segregation*: Định nghĩa các interface vừa đủ, không nhồi nhét.
  - *Dependency Inversion*: Phụ thuộc vào interface abstractions, không phụ thuộc cụ thể vào implementation.
- **5 Chuẩn Kiến trúc Backend Bắt buộc (Mandatory Architecture Standards)**:
  1. **Tầng Service chia 2 thư mục**: BẮT BUỘC tách thành 2 package con: `service` (Interface) + `implement` (chứa class triển khai).
  2. **Chuẩn hóa Response**: 100% các endpoint trong Controller BẮT BUỘC bọc trong `ApiResponse<T>`.
  3. **Mapper chuyên biệt**: BẮT BUỘC sử dụng `@Component` Mapper (hoặc MapStruct) riêng biệt để chuyển đổi giữa Entity $\leftrightarrow$ DTO; cấm viết logic mapping rải rác trong Service hay Controller.
  4. **Rà soát cấu trúc thư mục**: Luôn rà soát cấu trúc package/thư mục hiện có trước khi tạo file mới để đảm bảo tính đồng bộ toàn dự án.
  5. **Thống nhất tiền tố URL**: CẤM dùng prefix `/api/v1/`, toàn bộ API quản trị hệ thống thống nhất dùng chuẩn `/api/admin/...`.
- **Đồng bộ Quy tắc Ngưỡng Ability (Binary 2-Threshold Standard)**:
  - Bảng `ability_evaluation_rules` trong Database và mã nguồn chỉ quản lý ĐÚNG 2 trường ngưỡng cắt nhị phân: `developingThreshold` (50% cho nhánh CONFIRM) và `stableThreshold` (75% cho nhánh WEAK). CẤM tự ý thêm cột `stable_min`.

### 1.2. Frontend (React / TypeScript / Vite)
- **Cấu trúc thư mục theo tính năng (Feature-based Architecture)**:
  - Mỗi feature nằm trong thư mục riêng: `src/features/<feature-name>/{components, hooks, services, types}`.
  - Tách bạch rõ ràng: **Container (Smart) Components / Custom Hooks** (xử lý logic, fetch API, state) và **Presentational (Dumb) Components** (chỉ nhận props và render UI).
- **Strict Typing**:
  - BẬT strict mode trong TypeScript.
  - **CẤM**: Tuyệt đối không dùng kiểu `any`. Dùng `unknown` kèm type guards, Discriminated Unions hoặc Generic.
- **Clean State Management**:
  - Không lạm dụng Global State cho state cục bộ. Tối ưu Server State bằng TanStack Query (React Query) hoặc RTK Query.
- **16 Quy Chuẩn Phát Triển Frontend (Enterprise React/TypeScript Clean Standards)**:
  1. **Component-based**: Mỗi UI feature xây dựng bằng component rõ ràng; UI dùng $\ge 2$ nơi phải tách thành shared component; không tạo component quá lớn (monolith).
  2. **DRY (Don't Repeat Yourself)**: Không duplicate UI, business logic hoặc utils. Logic xuất hiện $\ge 2$ lần phải đưa vào function/hook/shared component.
  3. **Single Responsibility**: Mỗi component/hook/function chỉ có 1 trách nhiệm chính. Tách business logic phức tạp khỏi UI JSX.
  4. **Responsive**: UI hoạt động tốt trên mobile, tablet, desktop bằng Flexbox/Grid/breakpoints. Không hardcode kích thước cố định.
  5. **Consistent UI**: Sử dụng thống nhất Design Tokens/Design System (colors, typography, spacing, border-radius, buttons, inputs).
  6. **State Management**: Chỉ tạo state khi cần thiết; ưu tiên local state; không lưu state phái sinh (derived state) có thể tính toán được; phân định rõ Server State và UI State.
  7. **API Separation**: Không gọi API trực tiếp trong component; gom vào service layer; định nghĩa rõ Request/Response types; không hardcode API URL trong component.
  8. **Loading / Error / Empty States**: Mọi UI có tương tác API phải xử lý đủ 4 trạng thái: Loading, Success, Error, Empty. Không để màn hình trắng hoặc loading vô hạn.
  9. **Form Validation**: Validate trước khi submit qua Zod/form hook; hiển thị lỗi gần field tương ứng; xử lý cả validation error trả về từ backend.
  10. **Type Safety**: Bật strict mode; cấm `any`; định nghĩa types/interfaces tường minh cho props, DTOs, state; không dùng type assertion để bypass compiler.
  11. **Security**: Không hardcode secret/token; sanitize dữ liệu đầu vào; không dùng `dangerouslySetInnerHTML` khi chưa kiểm soát; kiểm soát authorization chặt chẽ ở backend.
  12. **Naming Convention**: Component dùng `PascalCase`, function/variable dùng `camelCase`, constant dùng `UPPER_SNAKE_CASE`, boolean có prefix (`is`, `has`, `can`, `should`). Tránh tên chung chung.
  13. **Clean Code**: Code dễ đọc trước khi tối ưu; xóa dead code, unused import, console log; tránh nested condition (ưu tiên early return); comment giải thích WHY, không lặp lại WHAT.
  14. **URL / State Synchronization**: Đồng bộ state quan trọng (filter, sort, search, pagination, tab) lên URL search params để hỗ trợ bookmark và reload.
  15. **Reuse Before Create**: Kiểm tra thư viện component/util dùng chung trước khi tạo mới. Chỉ tạo component mới khi trách nhiệm thực sự khác biệt.
  16. **Avoid Over-engineering**: Áp dụng YAGNI; ưu tiên giải pháp đơn giản nhất đáp ứng đúng yêu cầu; không tạo generic component phức tạp cho use case đơn giản; working simple code > complex architecture without need.

---

## 2. BẢO MẬT DOANH NGHIỆP (ENTERPRISE SECURITY FIRST)

- **Quản lý Secrets & Credentials**:
  - **CẤM**: Tuyệt đối không hardcode mật khẩu, API keys, JWT secret, database connection string trong source code.
  - Tất cả phải đưa vào file `.env` hoặc hệ thống quản lý Secret và đọc qua biến môi trường.
- **Chống SQL Injection**:
  - 100% truy vấn cơ sở dữ liệu phải dùng Parameterized Queries (Spring Data JPA method names, `@Query` với named parameters `:param`).
  - **CẤM**: Ghép chuỗi SQL thủ công (String concatenation).
- **Xác thực & Phân quyền (Authentication & Authorization)**:
  - Sử dụng JWT Stateless: Access Token (thời hạn ngắn, lưu memory), Refresh Token (HttpOnly Cookie, có cơ chế Revocation/Blacklist).
  - Bảo vệ Endpoint: Phân quyền theo vai trò (RBAC) chặt chẽ ở cấp độ method bằng `@PreAuthorize("hasRole('ADMIN')")` hoặc `@Secured`.
  - **Cấm IDOR (Insecure Direct Object References)**: Khi cập nhật/truy vấn resource theo ID, luôn kiểm tra quyền sở hữu của user đối với resource đó (`userId` từ JWT context).
- **Validation dữ liệu đầu vào & Chống JSON Payload DoS / Injection**:
  - BẮT BUỘC dùng `@Valid` kèm Jakarta Bean Validation (`@NotNull`, `@NotBlank`, `@Size`, `@Email`, `@Min`, `@Max`, `@Pattern`).
  - **Chống Payload DoS**: BẮT BUỘC dùng `@Size(max = ...)` trên mọi trường Collection/List nhận từ client (ví dụ: mảng scripts, câu hỏi, media) để ngăn chặn kẻ xấu gửi mảng hàng triệu phần tử làm tràn RAM (OOM).
  - **Chống Data Tampering & Tràn số**: BẮT BUỘC đặt giới hạn `@Min` và `@Max` cho các trường thời lượng (`durationSeconds`), số điểm (`passScore`), thứ tự (`orderNo`, `sequence`).
  - **Ép chuẩn định dạng (Regex Time/Date)**: Không nhận String tự do cho các trường thời gian; BẮT BUỘC dùng `@Pattern` (ví dụ: `^\\d{2}:\\d{2}(:\\d{2})?$` cho `startTime`, `endTime`).
  - Frontend cũng phải validate lại form trước khi gửi (qua Zod / Yup), nhưng Backend luôn là chốt chặn cuối cùng ("Never Trust Client Input").
- **Chống XSS & CSRF**:
  - Frontend: Không dùng `dangerouslySetInnerHTML`. Sanitize toàn bộ rich text input nếu có.
  - Backend: Cấu hình CORS chặt chẽ (chỉ cho phép các origin được chỉ định, không dùng wildcard `*` khi `allowCredentials = true`).

---

## 3. HIỆU NĂNG & KHẢ NĂNG MỞ RỘNG (PERFORMANCE & SCALABILITY)

### 3.1. Database & JPA Performance
- **Xử lý triệt để bài toán N+1 Query**:
  - Luôn sử dụng `JOIN FETCH`, `@EntityGraph`, hoặc DTO Projection khi cần lấy dữ liệu quan hệ.
  - Cấu hình batch fetching: `spring.jpa.properties.hibernate.default_batch_fetch_size: 50`.
  - Không dùng `FetchType.EAGER` trên quan hệ `@OneToMany` hoặc `@ManyToMany` (luôn đặt `LAZY`).
- **Phân trang bắt buộc (Mandatory Pagination)**:
  - Mọi API trả về danh sách dữ liệu có khả năng tăng trưởng BẮT BUỘC phải nhận `Pageable` (`page`, `size`, `sort`) và trả về `Page<T>` hoặc `Slice<T>`.
  - **CẤM**: Không bao giờ gọi `findAll()` trên bảng dữ liệu nghiệp vụ (orders, users, products, audit_logs).
- **Database Indexing**:
  - Đánh index trên: Foreign Keys (khoá ngoại), các cột thường xuyên xuất hiện trong mệnh đề `WHERE`, `JOIN`, `ORDER BY`, và các trường tìm kiếm/lọc (`status`, `created_at`, `sku`, `email`).
- **Caching**:
  - Ứng dụng Redis / In-memory Cache cho các dữ liệu đọc nhiều, ít thay đổi (danh mục, cài đặt hệ thống, chi tiết sản phẩm hot) thông qua `@Cacheable`, `@CacheEvict`.

### 3.2. Frontend Performance
- **Tránh Re-render thừa**: Sử dụng `useMemo`, `useCallback`, `React.memo` đúng mục đích (khi computation nặng hoặc truyền callback xuống pure component con).
- **Code Splitting & Lazy Loading**: Sử dụng `React.lazy()` và `Suspense` cho các Route trang chính để giảm bundle size ban đầu.
- **Virtualization**: Dùng virtualized list (TanStack Virtual) khi hiển thị bảng hoặc danh sách từ 100+ phần tử trở lên.

---

## 4. XỬ LÝ LỖI CHUẨN MỰC & GIÁM SÁT (ERROR HANDLING & LOGGING)

### 4.1. Chuẩn hóa Response & Exception
- **Global Exception Handler**:
  - Bắt toàn bộ ngoại lệ bằng `@RestControllerAdvice`.
  - Định nghĩa Custom Business Exceptions: `ResourceNotFoundException`, `BadRequestException`, `UnauthorizedException`, `DuplicateResourceException`.
- **Cấu trúc JSON Response thống nhất**:
  - Thành công:
    ```json
    {
      "success": true,
      "code": 200,
      "message": "Chi tiết thao tác thành công",
      "data": { ... },
      "timestamp": "2026-09-23T09:30:00Z"
    }
    ```
  - Thất bại:
    ```json
    {
      "success": false,
      "code": 400,
      "message": "Thông điệp lỗi thân thiện với người dùng",
      "errors": [
        { "field": "email", "detail": "Email không hợp lệ" }
      ],
      "timestamp": "2026-09-23T09:30:00Z"
    }
    ```
- **Tuyệt đối không để lộ Stack Trace**: Không bao giờ gửi raw exception stack trace về client trên production.

### 4.2. Logging Chuẩn Doanh nghiệp
- BẮT BUỘC dùng **SLF4J** (`@Slf4j` của Lombok).
- **CẤM**: Tuyệt đối không dùng `System.out.println()` hoặc `e.printStackTrace()`.
- Phân chia log level chính xác:
  - `INFO`: Các sự kiện nghiệp vụ quan trọng (bắt đầu job, hoàn thành order, login thành công).
  - `WARN`: Các trường hợp bất thường nhưng hệ thống vẫn tự phục hồi được (retry connection, cache miss).
  - `ERROR`: Lỗi hệ thống nghiêm trọng, ngoại lệ chưa xử lý, thất bại giao dịch.
- Đính kèm Correlation ID / Trace ID trong MDC (Mapped Diagnostic Context) để trace luồng request xuyên suốt hệ thống.

---

## 5. KIỂM THỬ & CHẤT LƯỢNG MÃ NGUỒN (TESTING & QA)

- **Quy tắc khi viết logic mới**:
  - BẮT BUỘC phải đi kèm Unit Test hoặc Integration Test tương ứng cho các luồng chính và edge cases (luồng ngoại lệ, null, giá trị biên).
- **Backend Testing Stack**:
  - JUnit 5, Mockito, AssertJ.
  - Sử dụng `@ExtendWith(MockitoExtension.class)` cho Service unit tests.
  - `@WebMvcTest` cho Controller tests.
  - `@DataJpaTest` hoặc Testcontainers cho Repository query tests.
- **Frontend Testing Stack**:
  - Vitest + React Testing Library (RTL).
  - Viết test mô phỏng hành vi người dùng, không test implementation details.

---

## 6. QUY TẮC COMMIT & REVIEW CODE (GIT & WORKFLOW)

- **Conventional Commits & Tiêu chuẩn Ngôn từ Commit (Human-like & Simple English)**:
  - Format: `<type>(<scope>): <mô tả>` hoặc `<type>: <mô tả ngắn>`
  - Types: `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `chore`.
  - **Ngôn từ thông dụng, tự nhiên, chuẩn người thật (Human Developer)**:
    - BẮT BUỘC viết commit bằng **tiếng Anh thông dụng, ngắn gọn, dễ hiểu**, tuyệt đối tránh từ vựng chuyên ngành quá cao siêu, hàn lâm hoặc hoa mỹ khiến người đọc cảm giác là AI sinh ra (như *orchestrate*, *synthesize*, *leverage*, *paradigm*, *ameliorate*, *scaffolding*).
    - Ưu tiên các động từ quen thuộc trong lập trình: `add`, `fix`, `update`, `remove`, `split`, `clean`, `change`, `extract`.
    - Ví dụ chuẩn người thật:
      -  `fix: fix EPartDirective enum in AdaptivePathGenerator` (thay vì ❌ `fix: remediate architectural enum discrepancy in path orchestrator`)
      -  `feat: add complete seed data for database` (thay vì ❌ `feat: synthesize comprehensive pedagogical database persistence seed`)
      -  `refactor: split admin API services into separate files` (thay vì ❌ `refactor: modularize request interception to mitigate concurrency conflicts`)
      -  `fix: update admin types and fix form schemas` (thay vì ❌ `fix: harmonize administrative schema constraints and type definitions`)
  - **CẤM TUYỆT ĐỐI dấu hiệu AI**: Không thêm `Co-authored-by: AI`, không chèn watermark hay metadata liên quan đến agent/AI trong commit log.
- **Quy trình 4 Giai đoạn: Plan → Review Code → Commit → Push (BẮT BUỘC TUÂN THỦ NGHIÊM NGẶT)**:
  - **Giai đoạn 1 — Chỉ lập Plan & Giấu code nháp (Clean Working Tree)**:
    - Khi tiếp nhận task mới hoặc khi user yêu cầu lập plan, Agent **CHỈ ĐƯỢC PHÉP tạo Plan** (file md ở `example_plans/` hoặc Implementation Plan).
    - Nếu đã có code nháp/code viết trước đó, Agent **BẮT BUỘC phải giấu/cất toàn bộ vào kho an toàn (`git stash`)**, đưa working tree của cả `LEBY_BE` và `LEBY_FE` về trạng thái sạch sẽ hoàn toàn (`working tree clean`).
    - **DỪNG LẠI và CHỜ USER DUYỆT PLAN**: Tuyệt đối KHÔNG được tự ý suy diễn hoặc tự coi là user đã approve plan khi user chưa đưa ra lệnh phê duyệt rõ ràng.
  - **Giai đoạn 2 — Lấy code ra để User đọc & Review (CẤM TUYỆT ĐỐI TỰ Ý COMMIT)**:
    - Khi User đã đọc plan và chấp nhận (ví dụ: "plan ok", "lấy code ra"), Agent mới được lấy code từ kho ẩn (`git stash pop`) ra working tree.
    - **CẤM TUYỆT ĐỐI TỰ Ý COMMIT Ở BƯỚC NÀY**: Mã nguồn phải nằm ở working tree để User trực tiếp đọc, review, chỉnh sửa hoặc yêu cầu Agent bổ sung/sửa đổi cho đến khi hoàn chỉnh 100%.
  - **Giai đoạn 3 — Commit tại Local (CHỈ KHI USER RA LỆNH TƯỜNG MINH SAU KHI ĐÃ HOÀN CHỈNH CODE)**:
    - Chỉ sau khi User đã đọc code xong, kiểm tra và xác nhận code hoàn chỉnh và đưa ra chỉ thị tường minh (ví dụ: "commit đi", "code xong rồi hãy commit"), Agent mới được viết Dev Notes và chạy `git commit` tại local.
  - **Giai đoạn 4 — Push lên Remote (CHỈ KHI CÓ CHỈ THỊ RÕ RÀNG)**:
    - **CẤM TUYỆT ĐỐI tự ý chạy `git push` lên remote**: Sau khi commit tại local, Agent dừng lại báo cáo. Chỉ khi người dùng ra chỉ thị tường minh (ví dụ: "hãy push lên remote", "push code đi"), Agent mới được phép chạy `git push`.
  - **BẮT BUỘC ghi chép Sổ tay Kỹ thuật & Nhật ký Trao đổi (Dev Notes - Chuẩn 5 Phần Toàn Diện)**: Sau khi hoàn thành mỗi chức năng, Agent BẮT BUỘC tạo/cập nhật 1 file markdown tại `dev-notes-project/` theo đúng cấu trúc 5 phần chuẩn mực (đã định nghĩa tại `dev-notes-project/README.md`), bao gồm:
    1. *Phần 1: Toàn cảnh chức năng - Tôi đã làm những gì?* (Nghiệp vụ tổng thể, sơ đồ luồng Mermaid, danh sách API/giao diện, file đã tạo/sửa).
    2. *Phần 2: Quá trình Review & Những thắc mắc tôi đã đặt ra* (Ghi lại đầy đủ các câu hỏi thực tế khi trao đổi, rủi ro kỹ thuật, lỗ hổng bảo mật, lỗi bộ nhớ/hiệu năng phát hiện được).
    3. *Phần 3: Bảng so sánh "Nên vs Không nên"* (Bảng đối chiếu 4 cột giữa cách ngây thơ ban đầu vs cách nâng cấp tối ưu và lý do kỹ thuật).
    4. *Phần 4: Chi tiết Code nâng cấp & Đoạn code then chốt* (Trích đoạn code trọng tâm kèm clickable link tương đối và số dòng `#L...`).
    5. *Phần 5: Bài học kinh nghiệm đắt giá* (3-5 bài học cốt lõi để đọc lại là nhớ ngay bản chất, không cần tìm lại chat cũ).
    - **QUY CHUẨN ĐIỀU HƯỚNG TỨC THÌ (CLICKABLE LINKS BẮT BUỘC TRONG DEV NOTES)**: 100% mọi tên file (Entity, DTO, Repo, Mapper, Service, Controller, Component...) và mọi tên hàm/method khi nhắc đến trong Dev Notes BẮT BUỘC phải gắn clickable link dạng đường dẫn tương đối (Relative Path) như `[TênFile.ext](../LEBY_BE/path/to/File.ext)` kèm số dòng `#L...` (ví dụ `[myMethod()](../LEBY_BE/path/to/File.java#L123)`) để click chuột là nhảy thẳng đến đúng dòng code trong IDE cả ở chế độ Editor (`Ctrl + Click`) lẫn Markdown Preview (Click trực tiếp). Tuyệt đối không dùng tiền tố `file:///` vì sẽ bị bảo mật Sandbox (CSP) của VS Code Markdown Preview chặn không click được. CẤM để tên file hoặc hàm ở dạng plain text đơn độc.
  - **QUY ĐỊNH VỀ THƯ MỤC `example_plans/` (CHỈ TẠO KHI ĐƯỢC YÊU CẦU)**: Thư mục `example_plans/` là cẩm nang kiến trúc mẫu (Hành trình & Blueprint). Agent **CẤM TUYỆT ĐỐI tự ý tạo file** vào thư mục này khi làm task thông thường; CHỈ ĐƯỢC TẠO khi người dùng ra chỉ thị tường minh. Khi lập Blueprint cho các task được mô tả chung chung, BẮT BUỘC phải bóc tách 4 trụ cột kỹ thuật (Database, Backend, Frontend, Security) và giải trình rõ lý do tại sao cần các trang/thành phần nội dung UI theo chuẩn [example_plans/README.md](example_plans/README.md).
- **Rà soát & Kiểm tra toàn diện Code cũ & UI (Legacy Code & UI Audit - BẮT BUỘC)**:
  - **Không mặc định tin tưởng code cũ**: Nếu task được giao đã có code cũ (từ các tuần trước hoặc giai đoạn đầu), Agent **BẮT BUỘC phải đọc lại toàn bộ code cũ đó** (cả Backend lẫn Frontend), đối chiếu chặt chẽ với:
    1. Nghiệp vụ hiện tại (đã thay đổi/bổ sung gì?).
    2. Entity & Database schema hiện tại (tên cột, kiểu dữ liệu, quan hệ, enum mới nhất).
    3. Hợp đồng dữ liệu Input / Output mới nhất giữa BE và FE (tuyệt đối kiểm tra kỹ xem BE trả gì và nhận gì).
    4. Logic nghiệp vụ mới nhất (đảm bảo không dùng lại logic lỗi thời, sai ngưỡng, hoặc sai cấu trúc).
  - **Kiểm tra toàn bộ UI thuộc quyền sở hữu của mình (Chống xung đột với đồng đội)**:
    - Chỉ kiểm tra và sửa đổi các màn hình/feature thuộc phạm vi của mình (**Agent Khoa**: `diagnostic`, `target`, `module-test`, `auth`, `admin/question`, `admin/diagnostic-test`, `admin/user`, `admin/target`) — **TUYỆT ĐỐI tránh xung đột** sang các thư mục thuộc phạm vi của Agent Văn (như `roadmap`, `lesson`, `dashboard`, `profile`, `admin/part`, `admin/module`, `admin/threshold` trong quy chuẩn `leby-anticonflict`). Riêng `src/routes/index.tsx` được thêm/sửa đúng route của mình để tự test.
    - Đối chiếu toàn diện UI cũ với các quy chuẩn giao diện trong Agent (`frontend-development-rules.md` 16 quy chuẩn, `design-taste-frontend`, xử lý đủ 4 trạng thái Loading/Success/Error/Empty, Type Safety không `any`, API Separation không `/api/v1/`, tách Custom Hook, Responsive, đồng nhất Design Tokens). Nếu phát hiện UI/code cũ chưa chuẩn hoặc sai dữ liệu, **BẮT BUỘC sửa lại cho chuẩn** thay vì bê nguyên code cũ chưa được kiểm chứng.
- **Code Cleanliness Checklist trước khi hoàn thành**:
  1. Đã xóa code thừa, console.log, biến không dùng?
  2. Đã xử lý toàn bộ Nullable / Optional an toàn?
  3. Đã có comment giải thích lý do cho logic phức tạp (Why, not What)?
  4. Đã chạy thử build và test pass hoàn toàn?

---

## 7. QUY CHUẨN CHÚ THÍCH MÃ NGUỒN (ENTERPRISE CODE COMMENTING - TIẾNG VIỆT)

### 7.1. Nguyên tắc vàng: "Giải thích TẠI SAO (Why), không chỉ LÀM GÌ (What)"
- **CẤM comment hiển nhiên, vô nghĩa** (lặp lại đúng những gì code đã thể hiện):
  - ❌ `// Tăng count lên 1: count++`
  - ❌ `// Lấy user theo id: userRepository.findById(id)`
- **BẮT BUỘC comment giải thích lý do kỹ thuật, ngữ cảnh hoặc quy tắc nghiệp vụ**:
  - `// Cần fetch kèm orderItems và user để triệt tiêu lỗi N+1 Query khi duyệt danh sách`
  - `// QUY TẮC NGHIỆP VỤ: Đơn hàng quá 24h chưa thanh toán sẽ tự động chuyển sang CANCELLED`
  - `// Fallback: Nếu Redis cache bị lỗi, gọi trực tiếp Database để đảm bảo hệ thống không bị gián đoạn`

### 7.2. Chú thích đầu hàm/phương thức (Docstring Tiếng Việt chuẩn hóa)
- Áp dụng JavaDoc (cho Spring Boot) và TSDoc (cho React/TypeScript) bằng **Tiếng Việt có dấu, rõ ràng**:
  - Mô tả: Chức năng nghiệp vụ của hàm làm gì.
  - `@param`: Ý nghĩa của từng tham số truyền vào.
  - `@return`: Ý nghĩa của kết quả trả về.
  - `@throws`: Các ngoại lệ nghiệp vụ có thể ném ra và trong tình huống nào.
- **Ví dụ JavaDoc (Backend)**:
  ```java
  /**
   * Xử lý xác nhận thanh toán đơn hàng và tự động trừ tồn kho sản phẩm.
   *
   * @param orderId ID định danh của đơn hàng cần xác nhận
   * @param paymentTxnId Mã giao dịch thành công từ cổng thanh toán (VNPAY/MoMo)
   * @return OrderResponse Thông tin đơn hàng sau khi cập nhật trạng thái PAID
   * @throws ResourceNotFoundException Khi không tìm thấy đơn hàng với orderId tương ứng
   * @throws BadRequestException Khi số lượng tồn kho không đủ để hoàn tất đơn
   */
  ```
- **Ví dụ TSDoc (Frontend)**:
  ```typescript
  /**
   * Hook xử lý nộp bài thi chẩn đoán và điều hướng sang trang kết quả.
   * 
   * @param examId ID của đề thi chẩn đoán
   * @returns { submitExam, isSubmitting, error } Hàm nộp bài và các trạng thái loading
   */
  ```

### 7.3. Chú thích từng bước luồng nghiệp vụ phức tạp (Step-by-step numbering)
- Đối với các method Service hoặc xử lý logic nhiều bước (> 15 dòng code), BẮT BUỘC chia và đánh số thứ tự các bước:
  ```java
  // Bước 1: Kiểm tra quyền sở hữu đơn hàng của người dùng hiện tại (chống IDOR)
  ...
  // Bước 2: Kiểm tra trạng thái đơn hàng (chỉ cho phép hủy khi đang PENDING)
  ...
  // Bước 3: Hoàn lại số lượng tồn kho cho từng sản phẩm trong đơn
  ...
  // Bước 4: Lưu lịch sử thay đổi trạng thái vào bảng Audit Log và gửi thông báo
  ...
  ```

### 7.4. Chú thích Frontend (React / Vite)
- Chú thích lý do tối ưu hóa Hooks:
  ```typescript
  // Tối ưu: Dùng useMemo để tránh lọc lại danh sách 500+ câu hỏi mỗi khi component re-render
  const filteredQuestions = useMemo(() => ..., [questions, activeFilter]);
  ```
- Chú thích Data Contract / Chuyển đổi dữ liệu đặc thù:
  ```typescript
  // LƯU Ý: Backend trả về điểm theo thang 100, FE cần nhân hệ số để quy đổi sang thang TOEIC 990 vẽ biểu đồ
  ```

### 7.5. Nhãn chú thích chuẩn hóa (Enterprise Tags)
- `// TODO: [Mô tả việc cần mở rộng/cải tiến trong tương lai]`
- `// FIXME: [Mô tả điểm cần sửa hoặc trường hợp tạm thời cần refactor]`
- `// NOTE: [Ghi chú kỹ thuật quan trọng về kiến trúc hoặc thư viện bên thứ 3]`
- `// SECURITY: [Ghi chú kiểm tra bảo mật, phân quyền hoặc chống tấn công]`
- **CẤM TUYỆT ĐỐI**: Không để lại code chết (commented-out code). Nếu đoạn code không còn sử dụng, hãy xóa hoàn toàn (Git đã lưu lịch sử).

### 7.6. Quy chuẩn giải thích chi tiết từng khối & dòng key bên trong code (Tự trình bày linh hoạt theo độ phức tạp)
- Mục tiêu: Khi đọc lại mã nguồn sau vài tuần hoặc lúc bảo vệ đồ án, người phát triển phải **đọc lướt là hiểu ngay luồng chạy và ý đồ xử lý** mà không phải dừng lại tra cứu hay hỏi lại.
- **Phân biệt rõ mức độ chi tiết giữa Backend và Frontend**:
  1. **Backend (`LEBY_BE` — Java / Spring Boot)**: Linh hoạt theo độ phức tạp:
     - *Đoạn code quan trọng, phức tạp hoặc viết ngắn gọn/gộp chuỗi* (Java Stream `.stream().filter().map().collect()`, Lambda, thuật toán nghiệp vụ, Query JPA/SQL, điều kiện `if` gộp nhiều vế, xử lý biên/Edge Cases): **BẮT BUỘC comment kỹ từng câu lệnh cốt lõi bên trong khối** (dòng này lọc/biến đổi gì, gán trạng thái gì, tại sao xử lý vậy).
     - *Đoạn code đơn giản, dễ tự đọc hiểu* (gán biến cơ bản, `log.info`, `return` đơn giản): chỉ cần comment vào **các dòng key chính** quyết định luồng hoặc nghiệp vụ.
  2. **Riêng Frontend (`LEBY_FE` — React / TypeScript)**: **BẮT BUỘC comment giải thích chi tiết từng dòng code** (kể cả các thao tác cơ bản như khai báo `useState`/`useEffect`/`useMemo`, nhận `props`, destructuring, bắt sự kiện `onClick`/`onChange`, render điều kiện JSX, gọi API/hook...) theo phong cách dễ hiểu cho người mới vào FE — chỉ bỏ qua các dòng `import` và dấu đóng mở ngoặc `{ }`.
  3. **Bỏ qua hoàn toàn**: `import`, getter/setter sinh sẵn, dấu đóng mở ngoặc `{ }`.
- **Phong cách viết**: Tiếng Việt mạch lạc, tự nhiên như người viết đang tự giải thích cho chính mình sau này đọc lại.

