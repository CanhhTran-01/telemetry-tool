# EduHub Telemetry Service

Ứng dụng web Spring Boot cung cấp giao diện chat streaming với các model Ollama và trang **AI Usage Monitoring** dành cho quản trị viên. Khi một yêu cầu chat dùng model khác model đang hoạt động, BE đợi các lượt chat hiện tại kết thúc, gỡ model cũ khỏi bộ nhớ rồi mới bắt đầu lượt mới. Dashboard tổng hợp mức sử dụng AI theo thời gian, token, model, tính năng, nguồn và trạng thái; đồng thời hiển thị bảng xếp hạng người dùng/model và các request lỗi. Service cung cấp REST API cho chat, hồ sơ ứng dụng và truy vấn telemetry, lưu dữ liệu bằng H2, đồng thời yêu cầu API key cho các endpoint được bảo vệ.

## API thống kê AI usage

Các API dưới đây nhận bộ lọc tùy chọn `from`, `to` (ISO-8601), `userId`, `feature`, `model`, `source` và `status`.

| Endpoint | Mô tả |
|---|---|
| `GET /api/ai-usage-logs/summary` | Tổng request, token, trạng thái và thời lượng trung bình |
| `GET /api/ai-usage-logs/trends` | Usage theo thời gian; `interval=HOUR`, `DAY` (mặc định) hoặc `MONTH` |
| `GET /api/ai-usage-logs/breakdown` | Phân bổ theo model, feature và source |
| `GET /api/ai-usage-logs/top-users` | Người dùng nhiều request nhất; `limit` mặc định 10, tối đa 100 |
| `GET /api/ai-usage-logs/top-models` | Model được dùng nhiều nhất; `limit` mặc định 10, tối đa 100 |
| `GET /api/ai-usage-logs/errors` | Danh sách phân trang request lỗi/timeout; `page` mặc định 0, `size` mặc định 50 |

## API nhật ký kiểm toán

| Endpoint | Mô tả |
|---|---|
| `GET /api/audit-logs/stats` | Thống kê toàn bộ nhật ký gồm `total`, `success` và `failedOrDenied` (`FAILED` cộng `DENIED`) |
| `GET /api/audit-logs` | Danh sách mới nhất trước, nhận `q`, `outcome`, `actorType`, `page` (mặc định 0) và `size` (mặc định 5, tối đa 200) |
| `GET /api/audit-logs/{eventId}` | Chi tiết trong `data.log` cùng các trường JSON `data.changedFields`, `data.changes` và `data.context` |

`q` tìm chuỗi con theo mã sự kiện, trace ID, người thực hiện, vai trò, đối tượng, hành động, mã lý do hoặc nguồn, bao gồm nhãn nguồn. `outcome` nhận `SUCCESS`, `DENIED`, `FAILED`, `PARTIAL`, `SKIPPED`. `actorType` nhận `USER`, `SYSTEM`, `UNKNOWN`.

Mỗi bản ghi có `source` gốc và `sourceLabel` để hiển thị. Các giá trị `eduhub` và `eduhub-system` có nhãn `Eduhub-system`.

## API nhận telemetry event

`POST /api/telemetry/events` nhận envelope JSON từ service khác; gửi API key trong header `X-API-Key` (giá trị cấu hình `telemetry.api-key` / `TELEMETRY_API_KEY`). API lưu raw event và trả `200` với mã `SUCCESS`; gửi lại cùng `eventId` vẫn nhận `SUCCESS` nhưng không tạo bản ghi trùng. Payload phải là một JSON object hợp lệ, tối đa 1 MiB.

Ứng dụng xử lý các loại `ai.usage`, `ai.tool_call` và `eduhub.audit` ở `schemaVersion: 1`.

Payload `ai.usage` gồm `status` (`SUCCESS`, `ERROR`, `TIMEOUT` hoặc `CANCELLED`) và các trường tùy chọn `userId`, `feature`, `model`, `promptTokens`, `completionTokens`, `totalDurationMs`, `evalDurationMs`, `tokensPerSecond`, `errorMessage`, `extra`. `source` của envelope `ai.usage` cần là `eduhub` hoặc `self`; `eventId` là UUID.

```json
{
  "eventId": "550e8400-e29b-41d4-a716-446655440000",
  "eventType": "ai.usage",
  "source": "eduhub",
  "occurredAt": "2026-12-05T10:00:00Z",
  "schemaVersion": 1,
  "traceId": "trace-123",
  "payload": "{\"userId\":\"user-123\",\"feature\":\"chat\",\"model\":\"qwen3:8b\",\"promptTokens\":42,\"completionTokens\":18,\"status\":\"SUCCESS\"}"
}
```

Ingest lưu raw event để scheduler xử lý và ghi bản ghi nghiệp vụ trong transaction riêng. Payload sai schema được đánh dấu `FAILED`, loại sự kiện hoặc phiên bản chưa có handler được đánh dấu `SKIPPED`.

Yêu cầu: Java 21 và Ollama. Hướng dẫn cài đặt/chạy nhanh: [INSTRUCTIONS.md](INSTRUCTIONS.md).
