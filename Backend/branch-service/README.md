# Branch service

Quản lý chi nhánh, chạy tại cổng `8092`, database `branch_db`, role PostgreSQL `branch_user`.
Frontend tiếp tục gọi `/api/branches` qua BFF `8080` → API Gateway `8091` → branch-service `8092`.
Tất cả thao tác chi nhánh yêu cầu quyền ADMIN như trước.

## Chạy Docker

Từ thư mục `Backend`, với PostgreSQL đang chạy:

```powershell
./scripts/migrate-branches.ps1
docker compose up -d --build branch-service inventory-service api-gateway
```

Đặt `BRANCH_DB_PASSWORD` trong `Backend/.env`. Nếu để trống, Compose dùng `INVENTORY_DB_PASSWORD` để tương thích cấu hình hiện có. Với database đã tồn tại, đổi mật khẩu trong `.env` không tự đổi mật khẩu PostgreSQL.

Script migration tạo database/role nếu chưa có, sao chép bảng chi nhánh cùng ID, timestamp và sequence từ `inventory_db` nếu bảng đích chưa tồn tại. Bảng nguồn được giữ nguyên. Nếu bảng đích đã có, script không ghi đè dữ liệu. Dừng thao tác ghi chi nhánh trong lúc chuyển dữ liệu và đổi route. Với Compose dev, truyền `-ComposeFile docker-compose.dev.yml`.

Volume PostgreSQL mới được tạo database qua `db-migrations/postgres-setup.sql`; Flyway tạo bảng khi service khởi động. Volume cũ cần chạy script trên trước. Không cần xóa volume. Migration V3 của inventory được giữ nguyên để không phá lịch sử Flyway; inventory không còn controller/entity/repository/service chi nhánh.

## Chạy local

Database Docker mặc định được publish tại `localhost:5433`:

```powershell
$env:DB_PASSWORD = '<mật khẩu branch_user>'
mvn -pl branch-service -am install -DskipTests
mvn -f branch-service/pom.xml spring-boot:run
```

Có thể cấu hình `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SERVER_PORT`, `KEYCLOAK_JWK_SET_URI`. Gateway local dùng `BRANCH_SERVICE_URL` (mặc định `http://localhost:8092`). Health endpoint: `/actuator/health`.

## Kiểm tra

```powershell
mvn -Pisolated-tests -pl branch-service -am "-Dtest=BranchControllerTest,BranchPersistenceTest" -Dsurefire.failIfNoSpecifiedTests=false -Dapi.version=1.44 test
```

Test persistence sử dụng PostgreSQL Testcontainers riêng, không ghi vào database ứng dụng.
