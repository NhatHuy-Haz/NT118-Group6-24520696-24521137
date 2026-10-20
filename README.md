# 🐾 Pettie - Guidelines & Rules


## 1. Quy Tắc Đặt Tên

### 1.1. Thư mục và Tệp tin (Files & Folders)
* **Quy tắc:** Dùng `kebab-case` với chữ thường và dấu gạch ngang.
* **Ví dụ:**
  * `controllers/user-profile.controller.js`
  * `views/clinic-detail-screen.tsx`

### 1.2. Biến và Hằng số (Variables & Constants)
* **Biến thông thường:** Dùng `camelCase` và đặt tên rõ nghĩa.
  * **Ví dụ:** `isUserLoggedIn`, `petList`.
* **Hằng số:** Dùng `UPPER_SNAKE_CASE`.
  * **Ví dụ:** `MAX_OTP_RETRY_COUNT`, `DEFAULT_PAGE_LIMIT`.

### 1.3. Hàm và Phương thức (Functions & Methods)
* **Quy tắc:** Dùng `camelCase` và bắt đầu bằng một động từ.
* **Các động từ thường dùng:**
  * `get` hoặc `fetch`: Lấy dữ liệu (Ví dụ: `getUserProfile`, `fetchClinicList`).
  * `create` hoặc `add`: Tạo mới (Ví dụ: `createNewPet`, `addTask`).
  * `update` hoặc `edit`: Cập nhật (Ví dụ: `updateAppointmentStatus`).
  * `delete` hoặc `remove`: Xóa (Ví dụ: `deletePetProfile`).
  * `is`, `has`, `can`: Trả về kiểu đúng sai Boolean (Ví dụ: `isPasswordValid`, `hasActiveBooking`).

### 1.4. Class, Component và Interface
* **Quy tắc:** Dùng `PascalCase`.
* **Ví dụ:** `AuthService`, `AppointmentCard`, `PetInterface`.

---

## 2. Các Quy Tắc Khác

### 2.1. Chú Thích Code (Commenting Rules)
* Cần ghi chú thích cho các logic phức tạp.

### 2.2. Phân Nhánh Git (Branching Model)
* **`main`:** Lưu code chạy thực tế đã test xong.
* **`develop`:** Branch chung để tích hợp code của cả 2 người.
* **`feature/ten-nguoi/ten-chuc-nang`:** Branch riêng của từng người.
  * **Ví dụ cho Người A:** `feature/a/auth-login`, `feature/a/schedule-daily`.
  * **Ví dụ cho Người B:** `feature/b/pet-profile`, `feature/b/clinic-mapbox`.

### 2.3. Quy Trình Đồng Bộ Code Hàng Ngày (Git Workflow)
* Trước khi code chức năng mới hoặc tạo Pull Request, thực hiện các bước:
  * **Bước 1:** Chuyển về branch `develop` và kéo code mới nhất về bằng lệnh:
    ```bash
    git checkout develop
    git pull origin develop
    ```
  * **Bước 2:** Chuyển lại branch cá nhân và gộp code từ `develop` vào bằng lệnh:
    ```bash
    git checkout feature/a/auth-login
    git merge develop
    ```
