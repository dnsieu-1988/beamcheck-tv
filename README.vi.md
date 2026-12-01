# BeamCheck TV

**Chẩn đoán Wi‑Fi và Bluetooth ngoại tuyến cho Android TV và máy chiếu.**

BeamCheck bắt đầu từ ca Wanbo T2 Max có công tắc Wi‑Fi tự tắt và không xuất được Bug Report. App ghi lại trạng thái Android trả về, hiện kết quả ngay trên màn chiếu và xuất báo cáo dạng văn bản.

[Tải APK thử nghiệm](https://github.com/dnsieu-1988/beamcheck-tv/releases/tag/v0.1.0-preview) · [English](README.md)

## Cách dùng

1. Tải APK và kiểm tra mã SHA‑256 đi kèm. Chép APK vào USB, mở bằng trình quản lý tệp của TV hoặc máy chiếu và cài nếu máy hỗ trợ cài APK ngoài kho.
2. Mở **Quét lỗi**. Muốn kiểm tra Bluetooth, đưa tai nghe hoặc loa vào chế độ ghép đôi. Android có thể yêu cầu quyền Vị trí hoặc Thiết bị ở gần. Bạn có thể tiếp tục với các quyền hiện có.
3. Trên Android 9, nếu Wi‑Fi đang tắt, chọn **Thử bật Wi‑Fi**. App ghi các trạng thái trong 12 giây và giữ Wi‑Fi bật nếu lần thử thành công.
4. Chọn **Lưu báo cáo**. Nếu không thấy trình chọn tệp, dùng **Lưu vào Downloads** trên Android 9 hoặc chụp ảnh màn hình.

Báo cáo gồm diễn biến Wi‑Fi, số điểm truy cập từ lần quét cập nhật, trạng thái kết nối, số thiết bị Bluetooth phát hiện được và thông tin build. Báo cáo không chứa tên Wi‑Fi, tên phụ kiện Bluetooth, MAC, IP hay số serial.

## Phạm vi thử nghiệm

Bản đầu nhắm tới Wanbo T2 Max Original chạy Android 9. App chạy offline, không cần root hoặc ADB. Một lần quét rỗng chưa nói được radio có hỏng hay không. App không ghi firmware, MAC hoặc dữ liệu nhà máy. [Xem hướng dẫn build](README.md#build-from-source) và [gửi kết quả thử](https://github.com/dnsieu-1988/beamcheck-tv/issues/new?template=device-report.yml).

Khởi xướng bởi **Sammi**. Thiết kế và xây dựng với **OpenAI ChatGPT (Codex)**.
