# 🚀 NRO Game Server

Server game **NRO** viết bằng Java 8, kết nối MySQL khởi chạy bằng Docker.
Client chạy trên Windows hoặc Linux (qua Wine).

Project dùng **Apache Ant** (NetBeans style) và **MySQL 5.7** làm database.

---

## 📦 Overview

* **Server:** Java 8
* **Database:** MySQL 5.7
* **Build tool:** Apache Ant
* **Client:** Windows executable (Linux chạy qua Wine)
* **Deployment:** Local development hoặc Docker

---

## ⚙️ Requirements

| Software                         | Purpose                     | Notes                                  |
| -------------------------------- | --------------------------- | -------------------------------------- |
| **Java JDK 8**                   | Build & run server          | Project dùng `javac.source/target=1.8` |
| **Apache Ant**                   | Build project               | Tạo `dist/Arriety.jar`                 |
| **Docker + Docker Compose**      | MySQL cho dev (khuyến nghị) | Có thể dùng MySQL local                |
| **MySQL 5.7**                    | Database                    | Nếu không dùng Docker                  |
| **Wine 64-bit** (Linux optional) | Chạy client Windows         | Chỉ cần khi chạy client trên Linux     |
| **lib/**                         | Runtime dependencies        | Phải chứa đầy đủ JAR                   |

### Thư viện runtime (`lib/`)

```
GirlkunNetwork.jar
girlkundb-1.0.0.jar
apache-commons-lang.jar
json_simple-1.1.jar
lombok.jar
okhttp-3.0.0.jar
okio-1.6.0.jar
```

---

## 🔧 Install Dependencies

### 🐧 Linux (Ubuntu / Debian)

```bash
sudo apt install openjdk-8-jdk
sudo apt install ant
sudo apt install wine64   # Linux
```

### Docker

Cài Docker Engine + Docker Compose hoặc Docker Desktop.

### 🪟 Windows

* Cài JDK 8 (Eclipse Temurin hoặc Oracle JDK)
* Set `JAVA_HOME` và `PATH`
* Cài Apache Ant và thêm vào `PATH`
* Cài Docker Desktop

---

## 🗄️ Database Setup

### ⭐ Khuyến nghị: Docker

#### 1. Khởi chạy MySQL (Docker)

```bash
docker compose up -d
```

#### 2. Đợi database sẵn sàng (quan trọng)

Lần đầu container sẽ import `solomon.sql` (~2–5 phút).

Kiểm tra log:

```bash
docker compose logs -f mysql
```

Đợi dòng `ready for connections`. Hoặc test kết nối:

```bash
docker exec nro-mysql mysql -uroot -pnro123 -e "SELECT 1"
```

#### 3. Cấu hình database

File `data/config/girlkundb.properties` (mặc định khi dùng Docker):

- `girlkun.database.name=nro`
- `girlkun.database.user=root`
- `girlkun.database.pass=nro123`

---

### MySQL cài sẵn (không dùng Docker)

1. Cài MySQL 5.7.
2. Tạo database `nro`, import `solomon.sql` và các script trong `docker/init/`.
3. Sửa `data/config/girlkundb.properties` (host, port, user, pass) cho khớp MySQL của bạn.

---

## 🏗️ Build Project

Tại thư mục gốc dự án:

```bash
ant jar
```

Kết quả: `dist/Arriety.jar`. Khi chạy server cần cả:

```
dist/Arriety.jar + lib/*
```

---

## ▶️ Run Server


### 🐧 Linux

```bash
./run.sh
```

Hoặc:

```bash
java -Djava.awt.headless=true -cp "dist/Arriety.jar:lib/*" com.girlkun.server.ServerManager
```

---

### 🪟 Windows

```cmd
run.bat
```

Hoặc:

```cmd
java -cp "dist/Arriety.jar;lib/*" com.girlkun.server.ServerManager
```

⚠️ Windows dùng `;` trong classpath, Linux dùng `:`.

---

## 🎮 Chạy client (Linux)

Client là file Windows `NROLOCAL.exe`. Trên Linux cần Wine 64-bit.

### 1. Cài Wine

```bash
sudo apt install wine64
```

### 2. Chạy client

```bash
./run-client.sh
```

Script đã cấu hình:

```
WINEARCH=win64
```

Nếu gặp nhấp nháy → bật VSync hoặc virtual desktop (xem comment trong script).

---

## 📁 Cấu trúc thư mục

```
.
├── dist/                # build output
├── lib/                 # runtime dependencies
├── data/config/         # database config
├── docker/              # database init scripts
├── nbproject/           # NetBeans build config
├── run.sh
├── run.bat
└── docker-compose.yml
```

---

## 🧠 Ghi chú cho dev

### Hệ thống build

- Project theo kiểu **NetBeans + Ant**.
- Thư viện trong `lib/` không được gói vào JAR.
- Runtime classpath:

```
dist/Arriety.jar + lib/*
```

---

### Cấu hình database

File `data/config/girlkundb.properties`: chỉnh `host`, `port`, `database` (`girlkun.database.name`), `user`, `password` (`girlkun.database.pass`) cho đúng môi trường.

---

## 📜 Lời cuối

Source server NRO / Girlkun, phát triển trên nền Java + MySQL. Dự án có thể chứa code từ nhiều nguồn và cộng đồng; phần đóng góp cụ thể xem trong header từng file (copyright, author). Repository: [GitLab — nrogod](https://gitlab.com/LaTinh12722/nrogod). Thay mặc những dev tò mò **LeoGino** xin cảm ơn và đóng góp một tí để mang lại source có thể triển khai online. 

---
