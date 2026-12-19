# PETTIE Backend

Backend sử dụng Express và PostgreSQL. Ứng dụng Android gọi API qua `/v1` và tải ảnh, hồ sơ thú cưng qua `/uploads`.

## Cài đặt từ bản clone

Cài Node.js 22 trở lên, npm và PostgreSQL 13 trở lên. Khởi động PostgreSQL và đảm bảo PowerShell gọi được hai công cụ `createdb` và `psql`. Từ thư mục gốc của repository, chạy các lệnh sau cho lần cài đặt đầu tiên.

```powershell
cd backend
npm ci
Copy-Item .env.example .env
```

Chạy các lệnh tiếp theo từ thư mục `backend/`.

## Configure the environment

Đọc [phần Others](#others) để biết cách điền các biến trong `backend/.env`. Để chạy API và thử đăng nhập bằng email, hãy cấu hình kết nối PostgreSQL và khóa ký token.

**Đăng nhập Google và Facebook chỉ dùng được trong file APK do nhóm cung cấp.** Khi clone mã nguồn và tự build ứng dụng để chạy local, bạn sẽ không thể đăng nhập bằng Google hoặc Facebook vì bản clone thiếu các key cần thiết. Khi thử ứng dụng local, hãy đăng ký và đăng nhập bằng email và mật khẩu.

## Khởi tạo cơ sở dữ liệu

Dùng tài khoản PostgreSQL có quyền tạo database. Ví dụ dưới đây tạo database mới tên `pettie_db`, nạp cấu trúc bảng cùng dữ liệu mẫu rồi kiểm tra số loài thú cưng. Nếu đã đổi host, cổng, tên database hoặc tài khoản trong `.env`, hãy thay các giá trị tương ứng trong lệnh.

```powershell
createdb -h localhost -p 5432 -U postgres pettie_db
psql -X -v ON_ERROR_STOP=1 -h localhost -p 5432 -U postgres -d pettie_db -f ../database/pettie_db.sql
psql -h localhost -p 5432 -U postgres -d pettie_db -c "SELECT count(*) AS species FROM pet_species"
```

## Khởi động và kiểm tra

Chạy `npm run dev` để server tự khởi động lại khi sửa mã, hoặc `npm start` để chạy trực tiếp. Mở PowerShell thứ hai và kiểm tra server ở cổng mặc định.

```powershell
Invoke-RestMethod http://localhost:3000/health | ConvertTo-Json -Compress
```

Phản hồi mong đợi là `{"success":true,"data":{"status":"ok"}}`. Endpoint này kiểm tra HTTP. Truy vấn `pet_species` ở bước trước kiểm tra kết nối PostgreSQL và dữ liệu mẫu.

## Kết nối ứng dụng Android với backend local

Trong [network.json](./network.json), đặt `BACKEND_ORIGIN` và `PROFILE_IMAGE_ORIGIN` theo thiết bị để API và ảnh đại diện cùng trỏ về máy chạy backend. Dùng địa chỉ gốc, bỏ phần đường dẫn `/v1`.

| Thiết bị | Địa chỉ gốc | Cách kiểm tra |
| --- | --- | --- |
| Android Studio Emulator | `http://10.0.2.2:3000` | Mở `http://10.0.2.2:3000/health` trong trình duyệt của máy ảo. |
| Điện thoại thật | `http://<IP-LAN-của-máy-tính>:3000` | Kết nối cùng mạng LAN, giữ `LISTEN_HOST=0.0.0.0`, cho phép kết nối đến cổng backend qua tường lửa rồi mở `/health` trên điện thoại. |

Build và cài lại ứng dụng sau khi sửa địa chỉ vì Gradle đưa các giá trị này vào `BuildConfig` khi build. Nếu đổi cổng bằng biến `PORT`, hãy dùng cổng đó trong địa chỉ trên.

## Cây thư mục

```text
├── backend/
│   ├── .env.example             Mẫu để tạo .env trên máy cá nhân
│   ├── .gitignore
│   ├── README.md
│   ├── docs/
│   │   └── DEPENDENCIES.md      Danh sách thư viện trực tiếp
│   ├── firebase_service.json
│   ├── network.json             Địa chỉ kết nối và cổng lắng nghe
│   ├── package.json             Script npm và khai báo thư viện
│   ├── package-lock.json        Phiên bản thư viện dùng bởi npm ci
│   ├── server.js                Điểm khởi chạy Express
│   ├── scripts/
│   │   ├── diagnostics/         Kiểm tra và bảo trì dữ liệu
│   │   ├── seed/                Tạo dữ liệu và tệp mẫu
│   │   └── tests/               Kiểm thử và kiểm tra nhanh API
│   ├── src/
│   │   ├── config/
│   │   │   ├── chat/            Cấu hình Pawly Assistant
│   │   │   └── db.js            Kết nối PostgreSQL
│   │   ├── controllers/         Xử lý yêu cầu HTTP
│   │   ├── middlewares/         Xác thực, kiểm tra đầu vào, upload và xử lý lỗi
│   │   ├── routes/              Khai báo endpoint
│   │   ├── services/            Logic nghiệp vụ
│   │   │   ├── Authentication/  Xử lý đăng nhập
│   │   │   └── Mail/            Gửi email và xử lý OTP
│   │   ├── utils/               Tiện ích dùng chung
│   │   └── validators/          Schema kiểm tra dữ liệu với Zod
│   └── uploads/                 Tệp được phục vụ qua /uploads
│       ├── avatars/
│       ├── clinics/
│       ├── health/
│       ├── medical/
│       └── pets/
└── database/
    └── pettie_db.sql            Cấu trúc PostgreSQL và dữ liệu mẫu
```

## Others

Mở `backend/.env` đã tạo ở bước cài đặt. Điền mật khẩu của tài khoản PostgreSQL trên máy và thay hai giá trị khóa bên dưới bằng hai chuỗi ngẫu nhiên riêng biệt.

```dotenv
DB_HOST=localhost
DB_PORT=5432
DB_NAME=pettie_db
DB_USER=postgres
DB_PASSWORD=<mat-khau-postgresql>
JWT_SECRET=<khoa-ky-token>
OTP_SECRET=<khoa-bam-ma-dat-lai-mat-khau>
```

Chạy lệnh sau hai lần để tạo lần lượt giá trị cho `JWT_SECRET` và `OTP_SECRET`.

```powershell
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

Các tính năng sau cần cấu hình riêng khi sử dụng.

| Tính năng | Biến môi trường |
| --- | --- |
| Gửi email đặt lại mật khẩu | Điền `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER` và `SMTP_PASS` của dịch vụ gửi mail. |
| Pawly Assistant | Điền `GEMINI_API_KEY` của bạn để dùng Gemini. |
| Thanh toán Stripe | Điền `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` và đặt `STRIPE_CURRENCY` theo đơn vị giá của phòng khám. |

Khởi động lại backend sau khi sửa `.env`.
