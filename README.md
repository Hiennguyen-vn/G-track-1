# GPS Frequent Places (Demo)

Demo thuật toán **"Tìm địa điểm thường đến"** từ dữ liệu GPS, viết bằng Java + Maven.

> ⚠️ **Phạm vi sử dụng:** Dự án này chỉ chạy trên **dữ liệu GPS mô phỏng / ẩn danh**, phục vụ mục đích **học tập và kiểm thử thuật toán**. Không dùng cho việc theo dõi vị trí của cá nhân khi chưa có sự đồng thuận.

## Pipeline

```
Sinh dữ liệu mô phỏng  ->  JSON  ->  Lọc nhiễu (Kalman)  ->  Phát hiện điểm dừng  ->  Gom cụm (DBSCAN)  ->  Địa điểm thường đến
   (SimulatedData)              (GpsKalmanSmoother)       (StayPointDetector)        (StayPointClusterer)        (+ xuất SQL)
```

1. **Sinh dữ liệu mô phỏng** — tạo quỹ đạo 1 thiết bị trong nhiều ngày (nhà / cơ quan / quán ăn / quán cà phê + các đoạn di chuyển), lấy mẫu mỗi 10 giây, có nhiễu GPS. Ghi ra JSON đúng format đầu vào.
2. **Lọc nhiễu (Kalman Filter)** — làm trơn quỹ đạo bằng bộ lọc Kalman mô hình **vận tốc không đổi** (`GpsKalmanSmoother` + `KalmanFilterCV`), chạy 2 bộ lọc 1 chiều độc lập cho trục Đông/Bắc. Giảm ~30% nhiễu trên dữ liệu mô phỏng.
3. **Phát hiện điểm dừng (stay-point detection)** — theo ý tưởng Li et al. (2008): gom các điểm liên tiếp nằm trong bán kính `distThreshold` và kéo dài tối thiểu `timeThreshold` thành một "điểm dừng".
4. **Gom cụm (DBSCAN)** — gom các điểm dừng ở gần nhau (theo khoảng cách Haversine) thành các "địa điểm thường đến", kèm số lần ghé và tổng thời gian lưu trú.
5. **Xuất kết quả** — in bảng ra màn hình và sinh file `INSERT` cho bảng `frequent_locations`.

## Cấu trúc

```
src/main/java/com/example/gps/
├── Main.java                      # Chạy toàn bộ pipeline demo
├── model/
│   ├── GpsPoint.java              # Bản ghi GPS (khớp JSON đầu vào)
│   ├── StayPoint.java             # Điểm dừng
│   └── FrequentLocation.java      # Địa điểm thường đến (1 cụm)
├── algo/
│   ├── KalmanFilterCV.java        # Bộ lọc Kalman 1D (vận tốc không đổi)
│   ├── GpsKalmanSmoother.java     # Làm trơn nhiễu GPS (2 trục Đông/Bắc)
│   ├── StayPointDetector.java     # Phát hiện điểm dừng
│   └── StayPointClusterer.java    # DBSCAN gom cụm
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
[2.5] Loc Kalman (q=0.010, do_do=8m): nhieu trung binh 10.87m -> 7.58m (giam 30%)
[3] Phat hien 33 diem dung (ban kinh 80m, toi thieu 15 phut)
[4] Gom cum DBSCAN (eps 100m, minPts 2) -> 5 dia diem thuong den

#    ViDo         KinhDo       SoLanGhe  TongTG(phut)   GanVoiDiaDiemThat
--------------------------------------------------------------------------------
1    21.021180    105.790680   12        6517           Nha (~0m)
2    21.030499    105.782500   10        2730           Co quan (~0m)
3    21.029801    105.783996   5         247            Quan an trua (~0m)
4    21.019501    105.792995   4         356            Quan an toi (~1m)
5    21.024998    105.788003   2         176            Quan ca phe (~0m)
```

File sinh ra nằm trong thư mục `data/` (đã được `.gitignore`):
- `gps_simulated.json` — dữ liệu GPS mô phỏng (có nhiễu).
- `gps_smoothed.json` — dữ liệu sau khi lọc Kalman.
- `frequent_locations.sql` — lệnh `INSERT` để nạp vào PostgreSQL.

## Tham số chính (trong `Main.java`)

| Tham số | Ý nghĩa | Mặc định |
|---------|---------|----------|
| `KF_PROCESS_NOISE` | Nhiễu quá trình `q` của Kalman (m²/s³) — nhỏ → mượt hơn, lớn → bám sát điểm đo | 0.01 |
| `KF_MEASUREMENT_STD` | Sai số đo vị trí kỳ vọng (m) | 8 |
| `SP_DIST_M` | Bán kính coi là "đứng yên một chỗ" (m) | 80 |
| `SP_TIME_S` | Thời gian tối thiểu để tính là điểm dừng (giây) | 900 (15 phút) |
| `DBSCAN_EPS_M` | Bán kính lân cận khi gom cụm (m) | 100 |
| `DBSCAN_MIN_PTS` | Số lần ghé tối thiểu để thành "điểm thường đến" | 2 |

> **Lưu ý chỉnh `q` (Kalman):** với `dt=10s`, `q` quá lớn (vd 1.0) khiến nhiễu quá trình ≈ 2500 m² lấn át sai số đo → gần như không làm trơn. Đối tượng phần lớn đứng yên nên `q` nhỏ (0.001–0.05) cho kết quả mượt tốt.

## Hướng mở rộng

- Gán nhãn địa điểm (nhà/cơ quan/quán ăn) bằng **reverse geocoding** (điền vào cột `label`).
- Bọc pipeline thành **REST API** (Spring Boot) trả về danh sách địa điểm thường đến theo `ma_doi_tuong`.
- Hiển thị các điểm/cụm trên **bản đồ** (Leaflet/Mapbox) ở dashboard.
