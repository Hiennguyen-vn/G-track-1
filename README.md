# GPS Frequent Places (Demo)

Demo thuật toán **"Tìm địa điểm thường đến"** từ dữ liệu GPS, viết bằng Java + Maven.

> ⚠️ **Phạm vi sử dụng:** Dự án này chỉ chạy trên **dữ liệu GPS mô phỏng / ẩn danh**, phục vụ mục đích **học tập và kiểm thử thuật toán**. Không dùng cho việc theo dõi vị trí của cá nhân khi chưa có sự đồng thuận.

## Pipeline

```
Sinh dữ liệu  ->  JSON  ->  Lọc HDOP + Lọc tốc độ (Tầng 1)  ->  Lọc nhiễu (Kalman)  ->  Phát hiện điểm dừng  ->  Gom cụm (DBSCAN)  ->  Địa điểm thường đến
 (SimulatedData)        (AccuracyFilter, SpeedOutlierFilter)   (GpsKalmanSmoother)     (StayPointDetector)      (StayPointClusterer)
```

1. **Sinh dữ liệu mô phỏng** — tạo quỹ đạo 1 thiết bị trong nhiều ngày (nhà / cơ quan / quán ăn / quán cà phê + các đoạn di chuyển), lấy mẫu mỗi 10 giây, có nhiễu GPS, một ít "nhiễu thô" và HDOP (đôi khi xấu) để demo các bộ lọc. Ghi ra JSON đúng format đầu vào.
2. **Lọc theo độ chính xác — HDOP (Tầng 1)** — loại các bản ghi có HDOP vượt ngưỡng (`MAX_HDOP`), tức định vị kém (`AccuracyFilter`). Chạy **đầu tiên**.
3. **Lọc theo tốc độ (Tầng 1)** — loại các điểm "nhảy" phi lý: nếu vận tốc giữa 2 điểm liên tiếp vượt `MAX_SPEED_MPS` thì coi là GPS glitch và bỏ (`SpeedOutlierFilter`).
4. **Lọc nhiễu (Kalman Filter)** — làm trơn quỹ đạo bằng bộ lọc Kalman mô hình **vận tốc không đổi** (`GpsKalmanSmoother` + `KalmanFilterCV`), chạy 2 bộ lọc 1 chiều độc lập cho trục Đông/Bắc.
5. **Phát hiện điểm dừng (stay-point detection)** — theo ý tưởng Li et al. (2008): gom các điểm liên tiếp nằm trong bán kính `distThreshold` và kéo dài tối thiểu `timeThreshold` thành một "điểm dừng".
6. **Gom cụm (DBSCAN)** — gom các điểm dừng ở gần nhau (theo khoảng cách Haversine) thành các "địa điểm thường đến", kèm số lần ghé và tổng thời gian lưu trú.
7. **Xuất kết quả** — in bảng ra màn hình và sinh file `INSERT` cho bảng `frequent_locations`.

> **Về trường HDOP:** model `GpsPoint` có thêm trường `Hdop` (nullable). Dữ liệu mẫu của bạn dùng trường `Acc` (thường là trạng thái nguồn/ignition, *không* phải độ chính xác) nên `AccuracyFilter` đọc từ `Hdop`. Khi dùng dữ liệu thật, chỉ cần điền HDOP từ thiết bị vào trường này; nếu null, bộ lọc mặc định giữ lại điểm.

## Cấu trúc

```
src/main/java/com/example/gps/
├── Main.java                      # Chạy toàn bộ pipeline demo
├── model/
│   ├── GpsPoint.java              # Bản ghi GPS (khớp JSON đầu vào)
│   ├── StayPoint.java             # Điểm dừng
│   └── FrequentLocation.java      # Địa điểm thường đến (1 cụm)
├── algo/
│   ├── AccuracyFilter.java        # Lọc theo độ chính xác HDOP (Tầng 1)
│   ├── SpeedOutlierFilter.java    # Lọc outlier theo tốc độ (Tầng 1)
│   ├── KalmanFilterCV.java        # Bộ lọc Kalman 1D (vận tốc không đổi)
│   ├── GpsKalmanSmoother.java     # Làm trơn nhiễu GPS (2 trục Đông/Bắc)
│   ├── StayPointDetector.java     # Phát hiện điểm dừng
│   └── StayPointClusterer.java    # DBSCAN gom cụm
├── service/
│   └── FrequentPlacesPipeline.java # Pipeline dùng chung (CLI + API)
├── api/                           # REST API (Spring Boot)
│   ├── ApiApplication.java        # Điểm khởi động Spring Boot
│   ├── FrequentPlacesController.java
│   └── dto/                       # FrequentLocationDto, PipelineResponse
├── sim/
│   └── SimulatedDataGenerator.java # Bộ sinh dữ liệu mô phỏng
└── util/
    ├── GeoUtils.java              # Haversine
    └── JsonIO.java                # Đọc/ghi JSON (Jackson)

src/main/resources/schema.sql      # Schema PostgreSQL (gps_raw, stay_points, frequent_locations)
```

## Chạy thử

Yêu cầu: **JDK 17+** và **Maven**.

```bash
mvn -q clean compile exec:java
```

Kết quả mẫu (seed cố định, 7 ngày):

```
[2.3] Loc do chinh xac (HDOP>5): loai 1826 diem, con 58,654 diem
[2.4] Loc toc do (>30 m/s): loai 61 diem outlier, con 58,593 diem
[2.5] Loc Kalman (q=0.010, do_do=8m): nhieu trung binh 13.37m (tho) -> 10.90m (sau loc Tang 1) -> 7.68m (sau Kalman)
[3] Phat hien 34 diem dung (ban kinh 80m, toi thieu 3 phut)
[4] Gom cum DBSCAN (eps 100m, minPts 2) -> 5 dia diem thuong den

#    ViDo         KinhDo       SoLanGhe  TongTG(phut)   GanVoiDiaDiemThat
--------------------------------------------------------------------------------
1    21.021180    105.790680   12        ...            Nha
2    21.030499    105.782500   10        ...            Co quan
3    21.029801    105.783996   5         ...            Quan an trua
4    21.019501    105.792995   4         ...            Quan an toi
5    21.024998    105.788003   2         ...            Quan ca phe
```

File sinh ra nằm trong thư mục `data/` (đã được `.gitignore`):
- `gps_simulated.json` — dữ liệu GPS mô phỏng (có nhiễu + một ít nhiễu thô).
- `gps_smoothed.json` — dữ liệu sau khi lọc tốc độ + Kalman.
- `frequent_locations.sql` — lệnh `INSERT` để nạp vào PostgreSQL.

## Tham số chính (trong `Main.java`)

| Tham số | Ý nghĩa | Mặc định |
|---------|---------|----------|
| `OUTLIER_PROBABILITY` | Xác suất inject nhiễu thô vào dữ liệu mô phỏng (để demo lọc tốc độ) | 0.001 |
| `MAX_HDOP` | Ngưỡng HDOP tối đa; vượt → loại bản ghi định vị kém | 5.0 |
| `MAX_SPEED_MPS` | Ngưỡng tốc độ tối đa hợp lý; vượt → coi là outlier và loại | 30 (~108 km/h) |
| `KF_PROCESS_NOISE` | Nhiễu quá trình `q` của Kalman (m²/s³) — nhỏ → mượt hơn, lớn → bám sát điểm đo | 0.01 |
| `KF_MEASUREMENT_STD` | Sai số đo vị trí kỳ vọng (m) | 8 |
| `SP_DIST_M` | Bán kính coi là "đứng yên một chỗ" (m) | 80 |
| `SP_TIME_S` | Thời gian tối thiểu để tính là điểm dừng (giây) | 180 (3 phút) |
| `DBSCAN_EPS_M` | Bán kính lân cận khi gom cụm (m) | 100 |
| `DBSCAN_MIN_PTS` | Số điểm dừng tối thiểu để thành cụm địa điểm | 1 |

> Cấu hình hiện tại ưu tiên **phát hiện nhiều điểm hơn** để người dùng rà soát:
> `SP_TIME_S=180`, `DBSCAN_EPS_M=100`, `DBSCAN_MIN_PTS=1`. Nếu cần danh sách "địa điểm thường đến" nghiêm ngặt hơn, tăng `DBSCAN_MIN_PTS` về 2 và/hoặc tăng `SP_TIME_S`.

> **Lưu ý chỉnh `q` (Kalman):** với `dt=10s`, `q` quá lớn (vd 1.0) khiến nhiễu quá trình ≈ 2500 m² lấn át sai số đo → gần như không làm trơn. Đối tượng phần lớn đứng yên nên `q` nhỏ (0.001–0.05) cho kết quả mượt tốt.

> **Lưu ý đánh đổi của lọc tốc độ ở tần suất thưa:** ở `dt=10s`, một cú "nhảy" 300m chỉ tạo tốc độ 30 m/s. Nếu hạ ngưỡng quá thấp sẽ loại nhầm điểm di chuyển hợp lệ (vd ô tô 50 km/h ≈ 14 m/s); nếu để cao thì bỏ sót glitch nhỏ. Vì vậy lọc tốc độ chỉ bắt **outlier thô**; phần nhiễu nhỏ còn lại để Kalman xử lý.

## REST API (Spring Boot)

Chạy API:

```bash
mvn spring-boot:run
# hoac: mvn -DskipTests package && java -jar target/gps-frequent-places.jar
```

Endpoints:

| Method | Đường dẫn | Mô tả |
|--------|-----------|-------|
| `GET`  | `/api/demo?days=7&seed=42` | Chạy pipeline trên dữ liệu **mô phỏng** sinh tại chỗ |
| `POST` | `/api/frequent-places` | Nhận mảng `GpsPoint` (JSON) trong body, trả về địa điểm thường đến |

Ví dụ:

```bash
curl "http://localhost:8080/api/demo?days=3"

curl -X POST http://localhost:8080/api/frequent-places \
     -H "Content-Type: application/json" \
     -d @data/gps_simulated.json
```

Phản hồi (rút gọn):

```json
{
  "rawCount": 25920,
  "accuracyRemoved": 781,
  "speedRemoved": 25,
  "stayPointCount": 14,
  "frequentLocationCount": 5,
  "frequentLocations": [
    { "clusterId": 1, "lat": 21.021180, "lon": 105.790680, "visitCount": 5, "totalDwellMinutes": 2790, "label": null }
  ]
}
```

> Pipeline được tách thành `service/FrequentPlacesPipeline` (thuần Java, không phụ thuộc framework) và **dùng chung** cho cả CLI (`Main`) lẫn REST API.

## CI (GitHub Actions)

`.github/workflows/ci.yml` tự động chạy `mvn test` (và `package`) trên **mỗi push** và **mỗi pull request**, dùng JDK 17 (Temurin) + cache Maven.

## Benchmark (JMH)

Micro-benchmark cho các thuật toán lõi (Haversine, speed filter, stay point, DBSCAN):

```bash
# Chay benchmark qua main() cua lop JMH
mvn -q test-compile exec:java \
  -Dexec.mainClass="com.example.gps.bench.GpsAlgoBenchmark" \
  -Dexec.classpathScope=test
```

Kết quả in ra console (thời gian trung bình μs/op). Không chạy tự động trong `mvn test`.

## Observability

- **Actuator:** `GET /actuator/health`, `GET /actuator/metrics`
- **Pipeline metrics:** `gps.pipeline.stage.duration`, `gps.pipeline.stage.removed`, `gps.pipeline.stay_points`, ...
- **Structured logging:** MDC `pipelineRunId`, `deviceId` khi chạy pipeline

Cấu hình thuật toán qua `pipeline.algorithm.*` trong `application.properties`.

## Integration test (Testcontainers)

PostgreSQL persistence test — chỉ chạy khi bật Docker:

```bash
RUN_TESTCONTAINERS=true mvn -Dtest=JdbcTrackPersistenceIntegrationTest test
```

## Kiểm thử (unit test)

Dự án dùng **JUnit 5**. Chạy toàn bộ test:

```bash
mvn test
```

Bao phủ (80+ test), gồm regression GPS edge cases:
- `GeoUtilsTest` — Haversine (điểm trùng, 1° kinh tuyến, đối xứng) + chuyển đổi tọa độ cục bộ (round-trip).
- `KalmanFilterCVTest` — hội tụ về phép đo hằng số; làm trơn nhiễu xen kẽ.
- `GpsKalmanSmootherTest` — giảm nhiễu tại vị trí cố định.
- `AccuracyFilterTest` — loại HDOP cao; xử lý điểm null; biên ngưỡng.
- `SpeedOutlierFilterTest` — loại điểm "teleport"; giữ điểm trong giới hạn.
- `StayPointDetectorTest` — phát hiện 1 điểm dừng; không có điểm dừng khi luôn di chuyển.
- `StayPointClustererTest` — gom cụm + loại nhiễu; tách 2 cụm riêng biệt.
- `FrequentPlacesPipelineTest` — chạy end-to-end (1 địa điểm ghé 2 lần); input rỗng.
- `FrequentPlacesControllerTest` — smoke test REST API (`GET /api/demo`).

## Hướng mở rộng

- Gán nhãn địa điểm (nhà/cơ quan/quán ăn) bằng **reverse geocoding** (điền vào cột `label`).
- Bọc pipeline thành **REST API** (Spring Boot) trả về danh sách địa điểm thường đến theo `ma_doi_tuong`.
- Hiển thị các điểm/cụm trên **bản đồ** (Leaflet/Mapbox) ở dashboard.
