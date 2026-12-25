# Quy tắc làm việc với NRO

- Dùng Java 8 và UTF-8 cho mã nguồn trong `src/`. Cấu hình build nằm trong `build.xml` và `nbproject/project.properties`. Build từ gốc repo bằng `ant jar`. Artifact là `dist/Arriety.jar`, lớp khởi động là `com.girlkun.server.ServerManager`, và các JAR phụ thuộc nằm trong `lib/`.
- Giữ thay đổi trong phạm vi yêu cầu. Sửa mã nguồn hoặc dữ liệu nguồn tương ứng. Tránh sửa trực tiếp bytecode trong `out/`, artifact trong `dist/`, client Windows đã đóng gói và cấu hình IDE cá nhân khi công việc chỉ liên quan đến server.
- Coi mã lệnh, thứ tự và kiểu trường trong gói tin, ID gameplay và định dạng dữ liệu người chơi đã lưu là hợp đồng tương thích. Đọc cả bên ghi và bên đọc trước khi đổi hợp đồng. Nếu tác vụ yêu cầu đổi định dạng, xác định cách xử lý dữ liệu cũ và khả năng tương thích với client hiện có.
- Khi sửa dữ liệu, dùng MySQL 5.7 làm mốc tương thích. Kiểm tra nguồn schema đang được dùng trong `docker-compose.yml`. Phân biệt cập nhật cho DB đã có dữ liệu với script khởi tạo volume mới. Dùng DB thử nghiệm riêng cho các bước kiểm tra có ghi dữ liệu.
- Chọn kiểm tra theo thay đổi. Với mã Java, chạy `ant jar` khi có JDK và Ant. Khi hành vi phụ thuộc vào client hoặc MySQL, kiểm tra luồng liên quan nếu môi trường sẵn sàng. Báo rõ các bước đã chạy và các bước còn thiếu.
- Khi sửa hoặc chẩn đoán server, dùng skill [nro-server](.agents/skills/nro-server/SKILL.md) để định vị điểm vào và chọn cách kiểm tra.
