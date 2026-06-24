# Báo cáo Audit Thuật toán và Kiến trúc — G-track

**Dự án:** G-track  
**Ngày cập nhật:** 08/06/2026  
**Đối tượng:** Gửi cấp quản lý / sếp  
**Căn cứ đánh giá:** Mã nguồn hiện tại trong `src/main/java/com/example/gps/`, cấu hình `src/main/resources/application.properties`, và tài liệu trong repo.

---

## 1. Tóm tắt điều hành

G-track hiện là một hệ thống phân tích hành trình từ dữ liệu định vị, tập trung vào 3 đầu ra nghiệp vụ chính:

1. **Địa điểm thường đến** của từng thiết bị
2. **Tuyến đường thường xuyên** giữa các địa điểm đó
3. **Khả năng ingest gần thời gian thực** để phục vụ phân tích online / near-realtime

Ở trạng thái hiện tại, hệ thống đã vượt phạm vi một demo batch đơn giản. Codebase đã có:

- Luồng **batch offline** hoàn chỉnh
- Luồng **streaming ingest** theo device
- Hỗ trợ **multi-device**
- Tùy chọn **persistence** xuống PostgreSQL / PostGIS
- Tùy chọn **reverse geocoding**
- Nền tảng stage-based để thay thế thuật toán mà không phải viết lại toàn bộ pipeline

Đánh giá ngắn gọn:

- **Mức sẵn sàng:** tốt cho demo nâng cao, PoC, pilot single-node
- **Điểm mạnh:** pipeline rõ ràng, mô-đun hóa tốt, tách theo device, có cả batch và streaming
- **Điểm cần lưu ý:** một số khối vẫn là placeholder hoặc chưa harden production, đặc biệt là **map matching** và **Redis session store**

---

## 2. Kiến trúc hệ thống hiện tại

### 2.1 Các lớp chức năng chính

| Nhóm | Vai trò | Thành phần chính |
|------|---------|------------------|
| API | Nhận dữ liệu và trả kết quả | `api/FrequentPlacesController`, `api/StreamingController` |
| Service | Điều phối nghiệp vụ | `service/FrequentPlacesPipeline`, `service/TrackAnalysisService`, `service/StreamingIngestService`, `service/TrackMaterializationService` |
| Pipeline | Tách stage thuật toán | `pipeline/DefaultPipelineStages`, các `*Stage` interfaces |
| Algorithm | Thuật toán lõi | `algo/*` |
| Domain / Model | Mô hình track, stay point, location, route | `domain/*`, `model/*` |
| Streaming | Session theo device, online stay detection | `streaming/*` |
| Persistence | Lưu trữ kết quả | `infra/persistence/*` |
| Config | Bật/tắt capability | `config/*`, `application.properties` |

### 2.2 Hai luồng xử lý nghiệp vụ

Hệ thống đang có **2 luồng chính**:

1. **Batch analysis**
   - Input: danh sách `GpsPoint`
   - API: `POST /api/frequent-places`
   - Mục đích: phân tích toàn bộ lịch sử điểm GPS theo lô

2. **Streaming ingest**
   - Input: từng điểm GPS hoặc micro-batch theo `deviceId`
   - API: `POST /api/stream/devices/{deviceId}/ingest`
   - Mục đích: giữ session trong bộ nhớ, phát hiện stay point online, và khi cần thì `recompute` toàn bộ pipeline trên buffer

### 2.3 Sơ đồ kiến trúc tổng thể

```text
                         +----------------------+
                         |   REST API Layer     |
                         |  /api , /api/stream  |
                         +----------+-----------+
                                    |
                 +------------------+------------------+
                 |                                     |
                 v                                     v
      +--------------------------+         +---------------------------+
      |   Batch Analysis Flow    |         |   Streaming Ingest Flow   |
      | FrequentPlacesController |         |   StreamingController     |
      +------------+-------------+         +-------------+-------------+
                   |                                       |
                   v                                       v
      +--------------------------+         +---------------------------+
      | TrackAnalysisService     |         | StreamingIngestService    |
      | - partition by device    |         | - ingest / state / clear  |
      | - run pipeline/device    |         | - recompute on buffer     |
      +------------+-------------+         +-------------+-------------+
                   |                                       |
                   v                                       v
      +--------------------------+         +---------------------------+
      | FrequentPlacesPipeline   |         | TrackSessionStore         |
      | stage-based batch flow   |         | in-memory per device      |
      +------------+-------------+         +-------------+-------------+
                   |                                       |
                   +------------------+--------------------+
                                      |
                                      v
                     +-----------------------------------+
                     | Optional persistence / geocoding  |
                     +-----------------------------------+
```

---

## 3. Sơ đồ thuật toán đang áp dụng

### 3.1 Luồng batch thực tế trong code

Đây là **sơ đồ đúng với implementation hiện tại**, không còn là pipeline cũ trong README.

```text
Input GPS thô
   |
   v
[0] Partition theo MaDoiTuong
   |
   v
[1] HDOP / Accuracy Filter
   |
   v
[2] Speed + Acceleration + Heading Filter
   |
   v
[3] Stationary Drift Filter
   |
   v
[4] Kalman Smoother (CV model)
   |
   v
[5] Stay Point Detection
   |      \
   |       +--> thu thập WiFi fingerprint + dominant cell
   v
[6] DBSCAN Clustering
   |
   +--> hậu xử lý merge theo WiFi / Cell
   v
[7] Reverse Geocoding (tùy chọn)
   |
   v
[8] Frequent Route Extraction
   |
   v
Output: Frequent Locations + Frequent Routes + số liệu pipeline
```

### 3.2 Luồng streaming thực tế

```text
GPS point / batch
   |
   v
[A] Normalize device key + idempotency check
   |
   v
[B] Ghi vào session buffer theo device
   |
   v
[C] Online stay-point detector phát hiện điểm dừng incremental
   |
   +--> API trả snapshot / state ngay
   |
   v
[D] Khi gọi recompute:
     chạy lại full batch pipeline trên toàn bộ buffer của device
   |
   v
Output: Device pipeline result, có thể persist nếu bật
```

---

## 4. Audit chi tiết từng thuật toán

### 4.1 Bước 0 — Phân tách theo thiết bị

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Group theo `MaDoiTuong`, fallback `unknown` |
| Lớp triển khai | `domain/TrackPartitioner` |
| Giá trị | Tránh trộn dữ liệu nhiều thiết bị trong cùng một pipeline run |
| Nhận xét | Đây là cải tiến quan trọng so với mô hình chỉ xử lý 1 track duy nhất |

### 4.2 Bước 1 — Accuracy Filter theo HDOP

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Threshold filter |
| Lớp triển khai | `algo/AccuracyFilter` |
| Logic | HDOP > ngưỡng thì loại |
| Mặc định | `maxHdop = 5.0` |
| Nhận xét | Bước tiền xử lý hợp lý, đơn giản, ổn định |

### 4.3 Bước 2 — Speed / Acceleration / Heading Filter

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Kinematic filter anchor-based |
| Lớp triển khai | `algo/SpeedOutlierFilter` |
| Logic chính | Loại điểm nếu vượt ngưỡng tốc độ, gia tốc, hoặc đổi hướng bất thường |
| Mặc định tuning | `maxAccelerationMps2 = 12`, `maxHeadingChangeDegPerSec = 120` |
| Điểm mạnh | Tốt hơn phiên bản speed-only trong README cũ |
| Hạn chế | Vẫn là heuristic, chưa phải motion model đầy đủ |

### 4.4 Bước 3 — Stationary Drift Filter

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Median / Hampel-style local window |
| Lớp triển khai | `algo/StationaryDriftFilter` |
| Logic chính | Nếu cụm lân cận rất chặt nhưng điểm hiện tại lệch xa median thì coi là drift và loại |
| Mặc định | bật, cửa sổ `5`, ngưỡng lệch `25m` |
| Giá trị | Vá đúng điểm yếu của speed filter: drift chậm khi đứng yên |
| Nhận xét | Đây là bổ sung rất đáng giá, nhưng README chưa phản ánh |

### 4.5 Bước 4 — Kalman Smoother

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Kalman CV 2 trục Đông / Bắc |
| Lớp triển khai | `algo/KalmanFilterCV`, `algo/GpsKalmanSmoother` |
| Logic chính | Chuyển lat/lon sang hệ local metric, chạy 2 bộ lọc 1D độc lập, rồi chuyển ngược |
| Cải tiến | Adaptive Q khi đứng yên, dynamic R theo HDOP |
| Mặc định | `q = 0.01`, `measurementStd = 8m` |
| Nhận xét | Đủ tốt cho analytics; chưa phải state-of-the-art cho xe chạy tốc độ cao hoặc turning dynamics phức tạp |

### 4.6 Bước 5 — Stay Point Detection

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Li et al.-style anchor-expand-time threshold |
| Lớp triển khai | `algo/StayPointDetector`, `streaming/OnlineStayPointDetector` |
| Logic chính | Gom chuỗi điểm liên tiếp nằm trong bán kính R đủ lâu hơn T |
| Cải tiến | `sliding centroid` có thể bật, giảm bias từ điểm đầu bị lệch |
| Thu thập thêm | WiFi fingerprint, dominant cell, confidence, dispersion |
| Mặc định | `80m`, `900s` |
| Nhận xét | Đây là trung tâm nghiệp vụ của toàn hệ thống |

### 4.7 Bước 6 — DBSCAN + merge theo WiFi / Cell

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | DBSCAN trên stay points |
| Lớp triển khai | `algo/StayPointClusterer` |
| Logic chính | Gom các stay point lặp lại thành frequent location |
| Tối ưu | Grid index giảm chi phí region query |
| Hậu xử lý | Merge cluster theo WiFi fingerprint similarity hoặc cùng cell gần nhau |
| Mặc định | `eps = 100m`, `minPts = 2`, `wifiMergeThreshold = 0.85` |
| Nhận xét | Đây là bước tạo giá trị business rõ nhất vì biến các lần dừng rời rạc thành "địa điểm thường đến" |

### 4.8 Bước 7 — Reverse Geocoding

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Không phải thuật toán ML; là enrichment qua API |
| Lớp triển khai | `service/GoogleMapsGeocodingService`, `service/NoopGeocodingService` |
| Logic chính | Gắn nhãn địa chỉ cho frequent location |
| Điều kiện bật | `geocoding.enabled=true` và có `GOOGLE_MAPS_KEY` |
| Nhận xét | Có giá trị trình bày, không bắt buộc với lõi phân tích |

### 4.9 Bước 8 — Frequent Route Extraction

| Nội dung | Đánh giá |
|----------|----------|
| Thuật toán | Origin-Destination trip grouping |
| Lớp triển khai | `algo/FrequentRouteFinder` |
| Logic chính | Từ cặp stay point liên tiếp A→B, cắt đoạn GPS tương ứng, gom theo cặp cluster, chọn median path làm đại diện |
| Tối ưu | Binary search khi trích segment, chuẩn hóa số waypoint |
| Nhận xét | Đã tạo được route business-facing, nhưng chất lượng hình học còn phụ thuộc dữ liệu GPS thô |

---

## 5. Các capability đã có ngoài pipeline lõi

### 5.1 Batch API

- `POST /api/frequent-places`
- `GET /api/demo`
- Có thể `persist=true` nếu bật persistence
- Kết quả trả theo từng device qua `AnalyzeResponse`

### 5.2 Streaming API

- Ingest từng điểm hoặc batch
- Xem `state`
- `recompute` full pipeline trên session buffer
- `clear` session theo thiết bị

### 5.3 Persistence tùy chọn

Khi `persistence.enabled=true`, hệ thống có thể lưu:

- raw GPS points
- stay points
- frequent locations
- frequent routes

### 5.4 Metrics và observability

- Actuator metrics
- Metrics theo stage pipeline
- Có MDC `pipelineRunId`, `deviceId` để trace log

---

## 6. Những gì đã có trong code nhưng chưa hoàn thiện 100%

Đây là phần quan trọng khi gửi cho sếp, vì cần tách rõ **đã chạy thật** và **đang là khung mở rộng**.

| Thành phần | Trạng thái thực tế | Ghi chú |
|-----------|--------------------|---------|
| `MapMatchingRouteMatcher` | **Placeholder** | Chưa gọi dịch vụ GraphHopper / Valhalla thật |
| `RedisTrackSessionStore` | **Placeholder wrapper** | Hiện delegate sang in-memory, chưa serialize state ra Redis |
| Semantic place labeling | **Chưa có** | Mới có reverse geocoding, chưa suy luận "Nhà", "Cơ quan", ... |
| Sensor fusion GPS + WiFi + Cell ở mức tracker | **Chưa có** | WiFi/Cell đang dùng chủ yếu cho clustering / merge |
| Distributed streaming | **Chưa có** | Mô hình hiện tại vẫn là single-node |

---

## 7. Đánh giá tổng hợp

### 7.1 Điểm mạnh

1. **Pipeline đầy đủ end-to-end** từ GPS thô đến location và route
2. **Thiết kế stage-based** giúp thay thế thuật toán dễ
3. **Multi-device đúng nghĩa**, tránh gộp nhầm dữ liệu
4. **Streaming và batch cùng tồn tại**, phù hợp nhiều bài toán
5. **WiFi / Cell đã được tích hợp vào logic địa điểm**, không chỉ phụ thuộc GPS
6. **Có khả năng mở rộng kiến trúc**, dù chưa harden hoàn toàn

### 7.2 Rủi ro / hạn chế

1. **Route chưa map-matched**, nên khi vẽ lên bản đồ có thể zig-zag
2. **Streaming state hiện phụ thuộc bộ nhớ**, restart là mất session
3. **Một số ngưỡng heuristic chưa được chứng minh trên dữ liệu production**
4. **Persistence đang mang tính materialization**, chưa thấy chiến lược incremental / versioning rõ ràng
5. **README không còn phản ánh đúng hệ thống hiện tại**, dễ gây hiểu lầm khi giới thiệu dự án

### 7.3 Kết luận mức độ trưởng thành

| Hạng mục | Mức đánh giá |
|----------|--------------|
| Thuật toán batch | **Tốt** |
| Streaming single-node | **Khá** |
| Khả năng demo / pilot | **Tốt** |
| Mức production quy mô lớn | **Chưa hoàn chỉnh** |
| Khả năng mở rộng tiếp | **Tốt** |

---

## 8. Đề xuất thông điệp gửi sếp

Có thể tóm tắt hệ thống bằng 3 câu ngắn:

1. **G-track đã có pipeline phân tích vị trí hoàn chỉnh**: làm sạch GPS, phát hiện điểm dừng, gom thành địa điểm thường đến, và suy ra tuyến đường lặp lại.
2. **Hệ thống đã hỗ trợ cả batch lẫn near-realtime**, xử lý theo từng thiết bị và có thể lưu kết quả xuống database khi cần.
3. **Sẵn sàng cho pilot single-node**, nhưng để lên production mạnh hơn cần hoàn thiện map matching, Redis session thật, và tuning trên dữ liệu thực tế.

---

## 9. Hướng nâng cấp ưu tiên

### Ưu tiên ngắn hạn

- Tích hợp map matching thật cho route
- Chuẩn hóa lại tài liệu và demo theo đúng pipeline hiện tại
- Tune ngưỡng WiFi / drift / speed trên dữ liệu thật

### Ưu tiên trung hạn

- Hoàn thiện Redis-backed session store
- Bổ sung semantic labeling cho địa điểm
- Nâng cấp persistence theo hướng incremental / audit-friendly

### Ưu tiên dài hạn

- Sensor fusion sâu hơn giữa GPS / WiFi / Cell
- Hỗ trợ streaming phân tán
- Phân loại mode di chuyển

---

## 10. Kết luận cuối

Từ góc độ audit mã nguồn hiện tại, G-track **không còn là một demo GPS đơn lẻ** mà đã trở thành một nền tảng phân tích hành trình có cấu trúc khá rõ: có pipeline batch, có ingest streaming, có chia theo thiết bị, có route extraction, có persistence tùy chọn và có khả năng mở rộng tiếp.

Điểm quan trọng nhất khi báo cáo lên quản lý là:

- **Lõi thuật toán đã có thật và chạy được**
- **Một số capability nâng cao đã có khung nhưng chưa production-ready**
- **Hệ thống phù hợp để đưa vào pilot / thử nghiệm thực địa**, đồng thời còn dư địa rõ ràng để nâng cấp lên production grade

---

*Tài liệu này được viết lại theo implementation hiện tại của mã nguồn, thay cho mô tả cũ chỉ phản ánh pipeline demo ban đầu.*
