# Dockerfile là bản hướng dẫn từng bước để Docker tự đóng gói code Backend thành 1 file Image chạy được trên mọi máy Linux.
# Ở đây mình dùng kỹ thuật Multi-stage build (chia làm 2 giai đoạn):
# - Giai đoạn 1 (build): dùng máy có sẵn bộ công cụ Maven + JDK (khá nặng) chỉ để biên dịch ra file .jar.
# - Giai đoạn 2 (chạy thật): chỉ lấy đúng file .jar vừa biên dịch bỏ vào máy chỉ có JRE Alpine (rất nhẹ, tiết kiệm ổ cứng và RAM trên EC2).

# --- GIAI ĐOẠN 1: BIÊN DỊCH CODE JAVA RA FILE .JAR ---

# Lấy môi trường nền có sẵn Maven 3.9 và Java 17 (Temurin), đặt tên tạm cho giai đoạn này là "build".
FROM maven:3.9-eclipse-temurin-17 AS build

# Tạo và chuyển vào thư mục làm việc /app bên trong container build. Mọi lệnh COPY và RUN bên dưới đều chạy tại đây.
WORKDIR /app

# Copy riêng file pom.xml và bộ Maven Wrapper (.mvn, mvnw) vào trước khi copy thư mục src.
# Lý do tách bước này: Docker có cơ chế cache theo từng dòng. Nếu mình chỉ sửa code trong src/ mà không thêm thư viện mới trong pom.xml,
# Docker sẽ dùng lại thư viện đã tải ở lần build trước, giúp build lại cực nhanh thay vì tải lại hàng trăm MB từ mạng.
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .

# Giải thích lệnh RUN bên dưới:
# 1. sed -i 's/\r$//' mvnw : Xóa ký tự xuống dòng kiểu Windows (CRLF) nếu có, vì Linux sẽ báo lỗi "not found" nếu file script dính \r.
# 2. chmod +x mvnw         : Cấp quyền thực thi cho file mvnw trên Linux.
# 3. ./mvnw dependency:go-offline -B : Tải trước toàn bộ thư viện khai báo trong pom.xml về cache (-B là chạy chế độ batch không hỏi tương tác).
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw dependency:go-offline -B

# Bây giờ mới copy toàn bộ mã nguồn Java và resources (src/) vào trong container.
COPY src src

# Biên dịch toàn bộ code và đóng gói thành file .jar trong thư mục target/.
# Dùng -DskipTests để bỏ qua bước chạy unit test lúc build Docker vì bước CI trên GitHub Actions đã kiểm tra biên dịch trước đó rồi.
RUN ./mvnw package -DskipTests -B

# --- GIAI ĐOẠN 2: TẠO IMAGE NHẸ ĐỂ CHẠY THẬT TRÊN EC2 ---

# Bắt đầu từ môi trường mới tinh chỉ có Java 17 Runtime (JRE) trên nền Alpine Linux (nhỏ gọn hơn nhiều so với bản có Maven/JDK ở trên).
FROM eclipse-temurin:17-jre-alpine

# Đặt thư mục làm việc là /app.
WORKDIR /app

# Chỉ lấy duy nhất file .jar thành phẩm từ giai đoạn "build" ở trên sang đây, đổi tên gọn thành app.jar.
# Toàn bộ mã nguồn thô, Maven và file tạm ở giai đoạn 1 đều bị bỏ lại để Image cuối cùng thật nhẹ.
COPY --from=build /app/target/*.jar app.jar

# Khai báo ghi chú rằng ứng dụng bên trong container này sẽ lắng nghe ở cổng 8080 (để Nginx bên ngoài biết mà chuyển request vào).
EXPOSE 8080

# Lệnh mặc định tự chạy khi container khởi động (dạng mảng JSON để Docker truyền tín hiệu dừng app an toàn khi restart).
# Các tham số tinh chỉnh JVM rất quan trọng cho máy EC2 t3.micro (1GB RAM):
# - -XX:MaxRAMPercentage=70.0 : Cho phép Java dùng tối đa 70% lượng RAM của container, chừa phần còn lại cho hệ điều hành và hệ thống khỏi bị sập OOM.
# - -XX:+UseSerialGC          : Dùng bộ dọn rác bộ nhớ đơn luồng nhẹ nhất của Java, cực hợp với máy ít RAM (1GB) và CPU nhỏ.
# - -Xss256k                  : Giảm dung lượng stack mỗi luồng (thread) từ 1MB xuống 256KB để tiết kiệm RAM khi nhiều request vào cùng lúc.
# - -jar app.jar              : Chạy file Spring Boot đã đóng gói.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70.0", "-XX:+UseSerialGC", "-Xss256k", "-jar", "app.jar"]
