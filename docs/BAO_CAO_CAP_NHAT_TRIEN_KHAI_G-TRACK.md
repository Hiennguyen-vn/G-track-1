# Báo cáo cập nhật triển khai hệ thống G-track

**Dự án:** G-track  
**Ngày cập nhật:** 10/06/2026  
**Mục đích:** Báo cáo tiến độ, công nghệ sử dụng, luồng hệ thống và kết quả triển khai để gửi cấp trên

---

## 1. Mục tiêu công việc

Trong giai đoạn vừa qua, nhóm tập trung vào 3 mục tiêu chính:

1. **Rà soát và chuẩn hóa lại toàn bộ pipeline thuật toán hiện tại** để phản ánh đúng hệ thống đang chạy trong mã nguồn.
2. **Nâng cấp thuật toán để khai thác sâu hơn các tín hiệu ngoài GPS**, gồm:
   - `MacWifi`
   - `MaCell`
   - `TAC`
3. **Mở rộng khả năng quan sát vận hành**, bao gồm:
   - hiển thị thêm thông tin tín hiệu trên giao diện demo,
   - bổ sung chỉ số `signal health` theo từng thiết bị,
   - tăng độ tin cậy cho phân tích route/session.

---

## 2. Tóm tắt những gì đã làm được

### 2.1. Đã hoàn thành audit và cập nhật tài liệu kỹ thuật

Đã kiểm tra lại toàn bộ codebase và viết lại tài liệu mô tả hệ thống theo đúng implementation hiện tại.  
Kết quả:

- làm rõ **kiến trúc tổng thể** của hệ thống,
- mô tả chính xác **luồng batch** và **luồng streaming**,
- viết lại **sơ đồ thuật toán** để thống nhất với mã nguồn,
- chỉ ra rõ phần nào **đã chạy thực tế**, phần nào mới ở mức **khung mở rộng / placeholder**.

Tài liệu phục vụ báo cáo quản lý và kỹ thuật hiện có tại:

- `docs/BAO_CAO_THUAT_TOAN_G-TRACK.md`

---

### 2.2. Đã nâng cấp thuật toán để tận dụng mạnh hơn WiFi / MaCell / TAC

Trước đây hệ thống chủ yếu dựa vào GPS để phát hiện điểm dừng, gom cụm địa điểm và suy ra tuyến đường.  
Sau nâng cấp, các tín hiệu `MacWifi`, `MaCell` và `TAC` đã được đưa sâu hơn vào logic phân tích.

Các hạng mục đã hoàn thành:

- bổ sung `dominantTac` và `signalQualityScore` vào mô hình `StayPoint`,
- nâng cấp bộ tính điểm tin cậy để đánh giá stay point dựa trên:
  - độ ổn định WiFi,
  - mức lặp lại của `MaCell`,
  - mức lặp lại của `TAC`,
- cải tiến bộ phát hiện stay point online để:
  - không tách cụm sai khi GPS drift nhẹ,
  - giữ cụm đang mở nếu WiFi / Cell / TAC vẫn ổn định,
- nâng cấp logic merge cluster trong `StayPointClusterer` theo hướng **composite scoring** thay vì chỉ dựa vào GPS,
- thêm `averageStayConfidence` và `signalQualityScore` vào `FrequentLocation`,
- đưa `MaCell/TAC` sâu hơn vào route analytics qua chỉ số `radioContinuityScore`.

Kết quả thực tế:

- hệ thống giảm phụ thuộc tuyệt đối vào GPS,
- tăng khả năng nhận diện đúng địa điểm trong điều kiện GPS nhiễu,
- tăng chất lượng phân tích route và session,
- tạo nền tảng tốt hơn cho pilot thực địa.

---

### 2.3. Đã mở rộng API, DTO và persistence để expose tín hiệu mới

Để phục vụ demo, vận hành và tích hợp về sau, các metadata mới đã được mở ra ở tầng API và persistence.

Đã hoàn thành:

- mở rộng DTO trả về cho:
  - `StayPoint`
  - `FrequentLocation`
  - `PipelineResponse`
  - `DevicePipelineResponse`
  - `IngestResponse`
  - `StoredLocationDto`
- bổ sung lưu trữ các trường mới trong database:
  - `dominant_ma_cell`
  - `dominant_tac`
  - `confidence`
  - `signal_quality_score`
  - `dispersion_meters`
  - `average_stay_confidence`
  - `radio_continuity_score`
- cập nhật JDBC materialization để lưu và đọc lại đúng các trường mới,
- cập nhật migration schema phục vụ nâng cấp database.

Kết quả:

- dữ liệu phân tích không chỉ tồn tại trong bộ nhớ tính toán mà đã có thể
  lưu, truy vấn và hiển thị lại một cách đầy đủ hơn,
- giúp cấp quản lý và vận hành có thể nhìn rõ “vì sao hệ thống kết luận như vậy”.

---

### 2.4. Đã nâng cấp giao diện demo để quan sát trực tiếp trên UI

Giao diện demo trong `static/index.html` đã được cập nhật để phục vụ mục tiêu trình bày và theo dõi nhanh.

Các nội dung đã bổ sung trên UI:

- hiển thị `signal health` theo device,
- hiển thị trực tiếp:
  - `dominantMaCell`
  - `dominantTac`
  - `averageStayConfidence`
  - `signalQualityScore`
- hiển thị thêm chất lượng route:
  - `confidence`
  - `radioContinuityScore`
- cải thiện cách trình bày dashboard để dễ theo dõi hơn trong demo vận hành.

Kết quả:

- có thể quan sát trực tiếp chất lượng tín hiệu và chất lượng suy luận trên giao diện,
- giúp quá trình demo với lãnh đạo hoặc đối tác rõ ràng hơn,
- giảm phụ thuộc vào việc đọc log hoặc inspect JSON trả về.

---

### 2.5. Đã bổ sung khả năng theo dõi `signal health` theo thiết bị

Đây là phần quan trọng cho góc độ vận hành.

Đã triển khai bộ tổng hợp `SignalHealthAnalyzer` để tính toán các chỉ số:

- `wifiCoverageRatio`
- `cellCoverageRatio`
- `tacCoverageRatio`
- `uniqueCellCount`
- `uniqueTacCount`
- `dominantMaCell`
- `dominantTac`
- `averageStayConfidence`
- `averageSignalQualityScore`
- `radioStabilityScore`

Đồng thời đã expose qua:

- `signalHealth` trong response phân tích batch,
- `signalHealth` trong response session streaming,
- endpoint riêng theo device:
  - `GET /api/stream/devices/{deviceId}/signal-health`

Ý nghĩa vận hành:

- theo dõi nhanh thiết bị nào đang có tín hiệu WiFi/Cell/TAC tốt hay kém,
- hỗ trợ đánh giá chất lượng dữ liệu đầu vào,
- giúp xác định nguyên nhân khi kết quả phân tích yếu hoặc không ổn định.

---

## 3. Công nghệ sử dụng

### 3.1. Công nghệ backend

- **Java 21+ / Spring Boot 3**
  - xây dựng REST API,
  - tổ chức service layer,
  - cấu hình hệ thống,
  - bật/tắt capability theo môi trường.

- **Spring Web / REST Controller**
  - cung cấp API batch và streaming.

- **JDBC / JdbcTemplate**
  - lưu trữ và truy vấn kết quả pipeline.

- **PostgreSQL / PostGIS**
  - lưu dữ liệu raw GPS,
  - stay points,
  - frequent locations,
  - frequent routes,
  - phục vụ truy vấn không gian khi cần.

- **Micrometer / Spring Actuator**
  - theo dõi metrics hệ thống,
  - metrics theo từng stage pipeline.

---

### 3.2. Công nghệ và kỹ thuật thuật toán

- **HDOP filtering**
  - loại điểm GPS kém chất lượng.

- **Kinematic filtering**
  - lọc tốc độ, gia tốc, hướng di chuyển bất thường.

- **Stationary drift filtering**
  - loại drift khi thiết bị đứng yên.

- **Kalman Filter (Constant Velocity Model)**
  - làm mượt quỹ đạo GPS.

- **Stay Point Detection**
  - phát hiện điểm dừng theo không gian và thời gian.

- **DBSCAN clustering**
  - gom các lần dừng lặp lại thành địa điểm thường đến.

- **WiFi / MaCell / TAC fusion**
  - tăng độ tin cậy trong phát hiện stay point,
  - tăng chất lượng merge cluster,
  - tăng chất lượng route/session analytics.

- **Route extraction**
  - suy luận tuyến đường thường xuyên giữa các địa điểm.

---

### 3.3. Công nghệ giao diện demo

- **HTML / CSS / JavaScript**
  - giao diện demo trực tiếp trong ứng dụng.

- **Leaflet**
  - hiển thị bản đồ,
  - hiển thị marker, circle, route polyline.

Mục tiêu của UI hiện tại là hỗ trợ:

- demo nghiệp vụ,
- quan sát chất lượng phân tích,
- xác minh nhanh kết quả thuật toán.

---

## 4. Luồng hệ thống hiện tại

### 4.1. Luồng batch analysis

Luồng batch dùng khi phân tích một tập dữ liệu GPS hoàn chỉnh.

**Đầu vào:** danh sách `GpsPoint`  
**API chính:** `POST /api/frequent-places` hoặc `GET /api/demo`

Luồng xử lý:

1. Nhận dữ liệu GPS đầu vào
2. Phân tách theo từng `deviceId`
3. Lọc điểm sai bằng:
   - HDOP filter
   - speed/acceleration/heading filter
   - stationary drift filter
4. Làm mượt quỹ đạo bằng Kalman filter
5. Phát hiện stay point
6. Tính confidence và signal quality từ WiFi / MaCell / TAC
7. Gom cụm stay point thành frequent locations bằng DBSCAN
8. Merge cluster bằng composite score GPS + WiFi + Cell + TAC
9. Suy ra frequent routes giữa các frequent locations
10. Trả kết quả ra API và có thể persist xuống DB nếu bật

**Đầu ra chính:**

- frequent locations
- frequent routes
- stay points
- signal health
- pipeline statistics

---

### 4.2. Luồng streaming ingest

Luồng streaming dùng khi nhận dữ liệu theo thời gian thực hoặc gần thời gian thực.

**API chính:**

- `POST /api/stream/devices/{deviceId}/ingest`
- `POST /api/stream/devices/{deviceId}/ingest/batch`
- `GET /api/stream/devices/{deviceId}/state`
- `GET /api/stream/devices/{deviceId}/signal-health`
- `POST /api/stream/devices/{deviceId}/recompute`

Luồng xử lý:

1. Nhận điểm GPS theo từng thiết bị
2. Chuẩn hóa `deviceId`
3. Kiểm tra idempotency / chống dữ liệu trùng
4. Ghi vào session buffer của thiết bị
5. Chạy online stay-point detector
6. Theo dõi trạng thái session:
   - buffer size
   - active cluster
   - incremental stay points
   - signal health
7. Khi cần, gọi `recompute` để chạy lại full pipeline trên toàn bộ buffer

**Ý nghĩa nghiệp vụ:**

- phục vụ phân tích gần realtime,
- theo dõi trạng thái thiết bị đang hoạt động,
- chuẩn bị nền tảng cho cảnh báo hoặc giám sát vận hành sau này.

---

## 5. Giá trị đạt được sau nâng cấp

### 5.1. Về mặt thuật toán

- tăng độ chính xác trong điều kiện GPS nhiễu,
- giảm sai lệch khi đứng yên nhưng GPS drift,
- tăng khả năng nhận diện đúng địa điểm lặp lại,
- tăng độ tin cậy cho route extraction,
- bắt đầu hình thành lớp đánh giá chất lượng tín hiệu theo thiết bị.

### 5.2. Về mặt hệ thống

- kiến trúc rõ ràng hơn giữa API, service, pipeline, algo, streaming, persistence,
- có cả batch và streaming trong cùng một hệ thống,
- multi-device đã được xử lý đúng hướng,
- có thể materialize kết quả xuống database,
- dễ mở rộng tiếp vì pipeline đang theo hướng stage-based.

### 5.3. Về mặt trình bày và vận hành

- có dashboard demo trực quan hơn,
- có thể giải thích kết quả bằng tín hiệu phụ trợ chứ không chỉ GPS,
- có thêm endpoint để theo dõi `signal health`,
- phù hợp hơn cho các buổi báo cáo, demo và pilot thực địa.

---

## 6. Đánh giá hiện trạng

### 6.1. Điểm mạnh

- hệ thống đã có pipeline end-to-end thực sự chạy được,
- đã xử lý được cả batch và streaming single-node,
- đã khai thác sâu hơn dữ liệu WiFi / MaCell / TAC,
- đã có khả năng quan sát vận hành tốt hơn,
- có nền tảng tốt để tiếp tục nâng cấp production.

### 6.2. Hạn chế còn tồn tại

- route map matching vẫn chưa nối vào dịch vụ bản đồ thật,
- Redis session store chưa hoàn thiện ở mức production thực,
- một số ngưỡng heuristic vẫn cần tune trên dữ liệu thật,
- hệ thống streaming hiện phù hợp single-node hơn là phân tán quy mô lớn.

### 6.3. Kết luận mức độ sẵn sàng

Ở thời điểm hiện tại, hệ thống:

- **đã đủ tốt cho demo nâng cao và pilot thực địa**,  
- **đã có lõi thuật toán thật**,  
- **đã có nền tảng quan sát tín hiệu và chất lượng phân tích**,  
- nhưng **chưa nên coi là production-grade quy mô lớn** nếu chưa hoàn thiện thêm phần hardening.

---

## 7. Đề xuất bước tiếp theo

### Ưu tiên ngắn hạn

1. Hoàn thiện map matching thật cho route.
2. Hoàn thiện Redis-backed session store.
3. Tune tham số trên dữ liệu thật theo từng loại thiết bị / vùng phủ sóng.
4. Mở rộng dashboard monitoring theo device cho bộ phận vận hành.

### Ưu tiên trung hạn

1. Tăng cường phân tích semantic place labeling.
2. Xây dựng chiến lược persistence và audit lịch sử tốt hơn.
3. Mở rộng khả năng giám sát chất lượng dữ liệu đầu vào theo thời gian.

---

## 8. Thông điệp ngắn gọn để gửi cấp trên

Có thể dùng đoạn sau để báo cáo nhanh:

> Trong giai đoạn vừa qua, hệ thống G-track đã được rà soát và nâng cấp đáng kể ở cả thuật toán lẫn khả năng quan sát vận hành. Chúng tôi đã đưa thêm các tín hiệu WiFi, MaCell và TAC vào pipeline để tăng độ chính xác khi phát hiện điểm dừng, địa điểm thường đến và tuyến đường thường xuyên, đồng thời mở rộng API, lưu trữ dữ liệu và giao diện demo để theo dõi trực tiếp chất lượng tín hiệu theo từng thiết bị. Hiện hệ thống đã sẵn sàng ở mức demo nâng cao và pilot single-node, với nền tảng đủ tốt để tiếp tục hardening lên mức production trong giai đoạn tiếp theo.

---

## 9. Kết luận

Khối lượng công việc đã hoàn thành không chỉ là chỉnh sửa giao diện hay bổ sung vài trường dữ liệu, mà là một đợt nâng cấp tương đối toàn diện gồm:

- chuẩn hóa lại mô tả hệ thống,
- nâng cấp lõi thuật toán,
- mở rộng API và persistence,
- bổ sung signal health và khả năng giám sát,
- cải thiện route/session analytics,
- nâng chất lượng trình bày trên UI demo.

Tổng thể, G-track hiện đã tiến từ mức demo GPS cơ bản sang một nền tảng phân tích hành trình có cấu trúc rõ ràng hơn, giàu tín hiệu hơn và phù hợp hơn cho báo cáo quản lý, demo nghiệp vụ và thử nghiệm thực địa.
