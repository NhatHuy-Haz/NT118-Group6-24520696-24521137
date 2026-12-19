# Pettie – Ứng dụng chăm sóc thú cưng

Pettie giúp chủ nuôi quản lý hồ sơ thú cưng, theo dõi sức khỏe và đặt lịch khám trên Android. Nhân viên phòng khám dùng trang quản trị web để xem lịch hẹn và cập nhật hồ sơ khám. Cả hai giao diện đều gọi API của cùng một backend Express. Backend đọc và ghi dữ liệu trong PostgreSQL.

## Mã nguồn nằm ở đâu?

```text
.
├── app/                              Frontend Android (Java và XML)
│   ├── build.gradle.kts              Cấu hình build ứng dụng
│   └── src/main/
│       ├── java/com/example/nt118_group6_24520696_24521137/
│       │   ├── MainActivity.java     Activity chính
│       │   ├── feature/              Chức năng như tìm phòng khám, đặt lịch
│       │   ├── ui/                   Màn hình và Fragment
│       │   ├── adapter/              Hiển thị dữ liệu lên danh sách
│       │   ├── model/                Mô hình dữ liệu
│       │   └── data/                 Gọi API, lưu dữ liệu và repository
│       └── res/
│           ├── layout/               Bố cục màn hình XML
│           └── values/               Chuỗi hiển thị, màu và giao diện
├── web_admin/                        Frontend web cho phòng khám
│   ├── login.html                    Trang đăng nhập
│   ├── appointments.html             Trang quản lý lịch hẹn
│   ├── medical-records.html          Trang hồ sơ khám
│   ├── js/                           JavaScript dùng chung
│   └── css/                          Kiểu hiển thị của web
├── backend/                          Backend Node.js và Express
│   ├── server.js                     Khởi động API và phục vụ web quản trị
│   ├── network.json                  Địa chỉ backend và cổng kết nối
│   ├── src/
│   │   ├── routes/                   Khai báo các đường dẫn API
│   │   ├── controllers/              Nhận yêu cầu HTTP và trả kết quả
│   │   ├── services/                 Xử lý nghiệp vụ
│   │   ├── config/db.js              Kết nối PostgreSQL
│   │   ├── middlewares/              Xác thực, xử lý tệp và lỗi
│   │   └── validators/               Kiểm tra dữ liệu đầu vào
│   └── uploads/                      Ảnh và tệp được cung cấp qua /uploads
├── database/pettie_db.sql            Cấu trúc bảng và dữ liệu mẫu
└── settings.gradle.kts               Nhận diện thư mục gốc khi mở Android Studio
```

Ví dụ, để sửa giao diện lịch hẹn của phòng khám, bắt đầu từ [appointments.html](web_admin/appointments.html). Để thay đổi cách máy chủ xử lý yêu cầu, tìm đường dẫn tương ứng trong [routes](backend/src/routes), rồi theo hàm được gọi sang controller và service.

## Chạy trên máy cá nhân

Các lệnh dưới đây dùng PowerShell trên Windows. Bắt đầu ở thư mục gốc chứa README này. Cài **Node.js 22 trở lên**, **npm** và **PostgreSQL 13 trở lên**. Khởi động PostgreSQL và bảo đảm PowerShell gọi được `createdb` và `psql`. Nếu chạy ứng dụng di động, cài thêm Android Studio và Android SDK Platform 37.

### 1. Tạo cơ sở dữ liệu

Chạy một lần cho lần cài đặt mới. Thay `postgres` bằng tên tài khoản PostgreSQL của bạn nếu cần. Khi được hỏi mật khẩu, nhập mật khẩu của tài khoản đó.

```powershell
createdb -h localhost -p 5432 -U postgres pettie_db
psql -X -v ON_ERROR_STOP=1 -h localhost -p 5432 -U postgres -d pettie_db -f .\database\pettie_db.sql
```

Lệnh cuối trả về số loài thú cưng. Giá trị lớn hơn 0 cho biết bảng đã có dữ liệu mẫu.

### 2. Cấu hình và chạy backend

```powershell
cd backend
npm ci
```

Mở tệp `.env` trong thư mục `backend`. Nếu cài mới và có `.env.example`, sao chép tệp mẫu thành `.env`. Bạn cũng có thể tạo `.env` với nội dung dưới đây. Điền thông tin PostgreSQL đã dùng ở bước 1 và thay các giá trị trong dấu `< >`.

```dotenv
DB_HOST=localhost
DB_PORT=5432
DB_NAME=pettie_db
DB_USER=postgres
DB_PASSWORD=<mat-khau-PostgreSQL>
JWT_SECRET=<khoa-ky-token>
OTP_SECRET=<khoa-OTP>
```

Để tạo hai khóa riêng cho `JWT_SECRET` và `OTP_SECRET`, chạy lệnh sau hai lần và dùng mỗi kết quả cho một khóa.

```powershell
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

Từ thư mục `backend`, chạy lệnh sau và giữ cửa sổ PowerShell mở.

```powershell
npm run dev
```

Nếu cần dùng email đặt lại mật khẩu, Pawly Assistant hoặc thanh toán Stripe, xem phần cấu hình dịch vụ trong [README của backend](backend/README.md).

### 3. Mở web quản trị phòng khám

Trên máy đang chạy backend, mở [trang đăng nhập quản trị](http://localhost:3000/admin/login.html). Nếu chưa có tài khoản phòng khám, vào [trang đăng ký](http://localhost:3000/admin/register.html). Express phục vụ trực tiếp các tệp trong `web_admin/`, nên web dùng ngay được sau khi backend khởi động.

### 4. Chạy frontend Android

1. Mở [backend/network.json](backend/network.json). Đặt cả `BACKEND_ORIGIN` và `PROFILE_IMAGE_ORIGIN` thành địa chỉ tương ứng trong bảng bên dưới. Chỉ nhập địa chỉ gốc, bỏ phần `/v1`.
2. Trên trình duyệt của thiết bị Android, mở địa chỉ vừa chọn kèm `/health`. Khi thấy trạng thái `ok`, thiết bị đã kết nối được tới backend.
3. Trong Android Studio, chọn **File → Open** và mở thư mục gốc chứa `settings.gradle.kts`. Chờ Gradle đồng bộ. Dự án cấu hình Gradle Daemon dùng JDK 25.
4. Chọn cấu hình **app**, chọn máy ảo hoặc điện thoại chạy Android 9 (API 28) trở lên, rồi nhấn **Run ▶**. Dùng email và mật khẩu để đăng ký hoặc đăng nhập khi thử bản build local.

| Thiết bị | Giá trị cho cả hai trường địa chỉ |
| --- | --- |
| Máy ảo Android Studio | `http://10.0.2.2:3000` |
| Điện thoại thật | `http://<IPv4-của-máy-tính>:3000`, ví dụ `http://192.168.1.20:3000` |

Với điện thoại thật, kết nối cùng mạng Wi-Fi với máy tính, dùng `ipconfig` để tìm IPv4 của máy tính và cho phép kết nối tới cổng 3000 qua tường lửa mạng riêng. Sau mỗi lần sửa địa chỉ trong `network.json`, nhấn **Run** để build và cài lại ứng dụng vì Gradle đưa địa chỉ vào APK lúc build.
