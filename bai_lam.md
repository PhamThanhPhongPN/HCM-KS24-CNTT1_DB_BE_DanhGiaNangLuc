# Bài làm CinemaBox – Database + Backend

Họ tên: Phạm Thanh Phong
Mã sinh viên: N24DTCN120
Lớp: HCM-KS24-CNTT1

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/movies/{id}/showtimes
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Em dùng khoá bi quan (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) ở `ShowtimeRepository.findByIdForUpdate` kết hợp với `@Transactional` trong `BookingService.create`. Khi nhiều người cùng bấm đặt một suất chiếu, DB sẽ khoá dòng suất chiếu đó để từng request đọc và trừ `available_seats` lần lượt, tránh bị trùng dữ liệu và không ảnh hưởng các suất chiếu khác. Ngoài ra em có thêm ràng buộc `CHECK (available_seats >= 0)` trong `schema.sql` để DB tự chặn nếu bị trừ âm. Em đã kiểm tra bằng 2 test chạy nhiều luồng cùng lúc trong `BookingApiTest` (`datVeDongThoiNhieuLuongVaoMotSuat_khongBanVuot` và `datVeDongThoiLanThanhToanLoi_duLieuVaMaTraVeDung`), chạy `.\gradlew.bat test` đều xanh.

### Cách bạn hoàn tác khi thanh toán lỗi

Trong `BookingService.create`, em gom chung việc trừ ghế, gọi `PaymentGateway.charge` và lưu `Booking` vào cùng một `@Transactional`. Nếu giao dịch vượt hạn mức 1.000.000đ, `FakePaymentGateway` sẽ ném `PaymentFailedException` (là `RuntimeException`) nên Spring tự rollback lại toàn bộ, số ghế không bị trừ và không tạo vé mới. Bên `GlobalExceptionHandler` bắt lỗi này và trả về `402 PAYMENT_FAILED`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

`BookingApiTest` (`src/test/java/vn/rikkei/cinemabox/BookingApiTest.java`):

- `datVeHopLe_tinhGiamGiaGoldVaTruGhe`: đặt vé bình thường trả 201, khách GOLD được giảm 5%, ghế trong DB giảm đúng.
- `datVeLoiValidationVaKhongTimThay`: test nhập sai `quantity` (trả 400) và nhập id khách/suất không có (trả 404).
- `datVeKhongDuGhe_tra409VaGiuNguyenDuLieu`: đặt quá số ghế còn lại trả 409 `NOT_ENOUGH_SEATS` và không đổi DB; đặt vừa đủ số ghế còn lại thì thành công.
- `thanhToanBiTuChoi_tra402VaHoanTacDuLieu`: đặt đơn > 1.000.000đ bị từ chối trả 402, kiểm tra lại ghế và số vé trong DB giữ nguyên.
- `huyVeConfirmed_traLaiGheVaChanHuyLai`: huỷ vé CONFIRMED trả 200 và cộng lại ghế, huỷ lại lần 2 trả 409 `INVALID_STATE`, id không có trả 404.
- `rangBuocDbChanSoGheAm`: thử update trực tiếp `available_seats = -1` trong DB để chắc chắn ràng buộc `CHECK` chặn được.
- `datVeDongThoiNhieuLuongVaoMotSuat_khongBanVuot`: 12 luồng cùng đặt 2 vé vào suất 8 ghế -> chỉ 4 luồng thành công, 8 luồng trả 409, ghế còn 0.
- `datVeDongThoiLanThanhToanLoi_duLieuVaMaTraVeDung`: 8 luồng đặt đồng thời có lẫn đơn bị lỗi thanh toán -> 3 đơn hợp lệ thành công, còn lại trả 402/409, số ghế vẫn khớp.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Hỏi cách làm API `POST /api/bookings` chống bán quá số ghế khi nhiều người đặt cùng lúc và tự hoàn tác khi thanh toán lỗi | Gợi ý dùng `@Lock(PESSIMISTIC_WRITE)` trên `Showtime` trong cùng `@Transactional` với `PaymentGateway.charge`, kèm tạo exception `NotEnoughSeatsException` | Giữ cách dùng `PESSIMISTIC_WRITE` vì gọn và không bị từ chối nhầm 409 khi có request lỗi thanh toán xen vào. Em đã xoá các comment thừa trong code và chạy test đồng thời để kiểm chứng. |
| 2 | Hỏi cách làm thêm API huỷ vé `POST /api/bookings/{id}/cancel` và ràng buộc `available_seats >= 0` | Gợi ý khoá cả dòng `Booking` và `Showtime` khi huỷ để tránh huỷ trùng, và thêm `CHECK (available_seats >= 0)` vào `schema.sql` | Giữ theo gợi ý vì tránh được lỗi cộng ghế 2 lần nếu bấm huỷ cùng lúc; sửa gọn lại không để comment. |
| 3 | Nhờ gợi ý viết test tự động bằng JUnit 5 cho phần đặt vé đồng thời và thanh toán lỗi | Sinh lớp `BookingApiTest` dùng `ExecutorService` và `CountDownLatch` để chạy nhiều luồng gọi `MockMvc` cùng lúc | Giữ cấu trúc test đồng thời, bỏ hết comment trong file test rồi chạy `.\gradlew.bat test bootJar` xác nhận toàn bộ test đều pass. |
