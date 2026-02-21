-- Tạo bảng part nếu chưa có (phòng trường hợp 01-solomon.sql lỗi giữa chừng)
USE nro;
CREATE TABLE IF NOT EXISTS `part` (
  `id` int(11) NOT NULL,
  `TYPE` int(11) NOT NULL,
  `DATA` text NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
INSERT IGNORE INTO `part` (`id`, `TYPE`, `DATA`) VALUES (0, 0, '[[17,0,0],[18,0,0],[20,0,0]]');
