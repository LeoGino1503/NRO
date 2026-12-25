---
name: nro-server
description: "Sửa và chẩn đoán server Java của NRO khi tác vụ liên quan đến gói tin, NPC, bản đồ, boss, vật phẩm, người chơi, dữ liệu MySQL hoặc khởi động server."
---

# Bảo trì server NRO

Đọc `AGENTS.md` ở gốc repo. Các đường dẫn Java dưới đây tính từ `src/com/girlkun/`.

## Lần theo điểm vào

- Gói tin hoặc đăng nhập: bắt đầu từ `server/Controller.java` và `server/io/MySession.java`. Tìm mã lệnh và service thực sự được gọi. Khi sửa phần gửi, tìm các chỗ tạo và ghi `Message` của luồng đó để đối chiếu kiểu, thứ tự và số lượng trường.
- NPC, bản đồ và boss: bắt đầu từ `models/npc/NpcFactory.java`, `services/NpcService.java`, `services/MapService.java`, `services/func/ChangeMapService.java` hoặc `models/boss/BossManager.java` tùy hành vi. Tra ID trong `consts/` và đối chiếu với dữ liệu được nạp trước khi thêm hoặc đổi ID.
- Vật phẩm, giao dịch và phần thưởng: lần theo caller tới các service hiện có, chẳng hạn `InventoryServiceNew`, `ItemService`, `RewardService` và `services/func/Trade.java`. Với luồng có trừ và cấp tài nguyên, kiểm tra túi đầy, thiếu nguyên liệu và thao tác lặp khi chúng có thể xảy ra. Đối chiếu cập nhật trạng thái, thông báo cho client và lưu DB.
- Tải dữ liệu và lưu người chơi: lần theo `server/Manager.java` và `jdbc/daos/`, đặc biệt `PlayerDAO.java`. Kiểm tra cả đường nạp và lưu đối với trường bị sửa. Cấu hình JDBC local nằm ở `data/config/girlkundb.properties`.

## Kiểm tra thay đổi

- Với lỗi khởi động, lần theo `server/ServerManager.java` để phân biệt lỗi nạp dữ liệu, lỗi JDBC và lỗi mở cổng. Chạy từ gốc repo để các đường dẫn tương đối tới `data/` hoạt động. Có thể dùng `run.bat` trên Windows sau khi build.
- Với lỗi schema, đối chiếu các mount trong Compose. Thứ tự hiện tại là `docker/init/00-prepare.sql`, `solomon.sql` và `docker/init/02-ensure-part.sql`. Container chạy các script init khi khởi tạo thư mục dữ liệu. Với DB đã khởi tạo, kiểm tra schema thực tế và xác định bước cập nhật cần thiết.
- Với lỗi gameplay, tái hiện qua điểm vào người chơi thực sự sử dụng, chẳng hạn thao tác client hoặc chọn menu NPC. Nếu sửa đường lưu, kiểm tra trạng thái sau khi đăng nhập lại. Nếu chỉ kiểm tra mã hoặc build được, ghi rõ giới hạn đó.
