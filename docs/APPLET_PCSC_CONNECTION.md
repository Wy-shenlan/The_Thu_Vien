# Kết nối JCIDE Simulator với Backend qua PC/SC

## Trạng thái

**PASS qua PC/SC.** Java bên ngoài JCIDE mở kênh cơ bản trên `JAVACOS Virtual Contact Reader 0`, SELECT applet và đọc đủ 11 byte trạng thái. Windows Smart Card Service đang chạy. Kiểm thử này xác nhận đường truyền PC/SC đến JCIDE.

Ban đầu probe báo `Present: false` và `SCARD_W_REMOVED_CARD`. Sau khi bật **Enable PCSC Interface** và khởi động lại phiên, DebugShell báo đã kết nối Virtual Contact Reader. Các probe đầu của phiên mới vẫn thấy thẻ vắng, kể cả khi ép T=0/T=1. PnP liệt kê thiết bị contact ở trạng thái Started. Thử restart thiết bị nhận `Access is denied`. Probe ngay sau đó thấy thẻ và chạy thành công trong phiên mới. Chưa xác định được nguyên nhân độ trễ.

| Hạng mục | Giá trị hoặc kết quả thực tế |
|---|---|
| Reader PC/SC | `JAVACOS Virtual Contact Reader 0` |
| Card present | `true` |
| Kết nối Java Smart Card I/O | Thành công |
| ATR | `3BD01100C0FFB1209F1F07E8` |
| Giao thức thương lượng | `T=1` |
| SELECT `00A4040006F04C49420001` | R-APDU `9000`, SW `9000` |
| GET_STATUS `800400000B` | R-APDU `00030500000000000000009000`, SW `9000` |

GET_STATUS xác nhận thẻ blank `00`, PIN còn 3 lượt, PUK còn 5 lượt và CardID toàn 0.

## Cấu hình đã đối chiếu

- Máy có JCIDE 7.3.0.0 và đã thấy tiến trình JCIDE, `jcvm_Default.exe` và `DebuggerServerProxy.exe` cùng chạy. Tiến trình Simulator đang chạy chưa đủ để suy ra thẻ đã xuất hiện trên PC/SC.
- Solution `TheThuVien/TheThuVien.jcsln` dùng JAVACOS. Cấu hình Debug trong `TheThuVien/.jcideslndata/TheThuVien/BuildAndDebugConfig.xml` khai báo package `F04C494200` và class applet `F04C49420001`. Trường instance AID để trống. Cần xác nhận AID instance thực tế bằng SELECT qua reader.
- Cửa sổ đang chạy hiển thị đúng project **TheThuVien**, Chip Pack **JAVACOS**, cấu hình **Debug**. DebugShell ghi CAP được tải từ workspace rồi báo `Install applet successfully` sau lệnh INSTALL, với AID applet `F04C49420001` trên dòng lệnh. Log tiếp theo là `Socket server 0.0.0.0 8007 start`. Đây là bằng chứng cài trong Simulator, còn SELECT qua PC/SC cần thực hiện từ Java.

## Thao tác trong JCIDE

1. Mở đúng solution `TheThuVien/TheThuVien.jcsln` và chọn cấu hình **Debug** cho project **TheThuVien**.
2. Trên thanh menu chọn **Tool → IDE Options**, mở **Run/Debug → Configuration**, bật **Enable PCSC Interface**, bấm **OK**. [Hướng dẫn Virtual Card Reader của JAVACOS](https://javacardos.com/javacardforum/viewtopic.php?t=3).
3. Nếu chưa có phiên đang chạy, bấm **Run** trên toolbar. Xem **DebugShell** để xác nhận load/install thành công, instance AID `F04C49420001` và thông báo PC/SC sẵn sàng. Giữ phiên chạy, ở trạng thái **Run/Continue** nếu debugger đang dừng. [Hướng dẫn Run và cài applet của JAVACOS](https://javacardos.com/javacardforum/viewtopic.php?t=551).
4. Nếu đã có phiên chạy nhưng vẫn báo **No card present**, trước hết chụp hoặc sao chép dòng cuối **DebugShell**, nhất là kết quả install và lỗi port. Nếu cổng đang bị một ứng dụng PC/SC khác giữ, ngắt kết nối của ứng dụng đó trước khi thử lại. Chỉ **Terminate → Run** khi xác nhận có thể khởi tạo lại thẻ thử vì việc kết thúc và chạy lại có thể mất trạng thái thẻ. [Vòng đời phiên theo JAVACOS](https://javacardos.com/javacardforum/viewtopic.php?t=551).

## Xác minh từ Java bên ngoài

Tại gốc repository, dùng JDK 17 trở lên. [Probe Java](../tools/PcscProbe.java) chỉ dùng PC/SC và hai APDU đọc trạng thái, rồi giải phóng handle.

```powershell
java tools/PcscProbe.java
```

Lệnh mặc định để PC/SC thương lượng giao thức và in ATR, protocol và toàn bộ R-APDU. Khi thẻ đã hiện, có thể truyền `'T=0'` hoặc `'T=1'` làm đối số để xác nhận từng chế độ riêng.

Điều kiện PASS là `Present: true`, connect có ATR/protocol, SELECT trả `9000`, GET_STATUS trả đúng 11 byte theo sau bởi `9000`. Nếu connect thành công nhưng SELECT trả `6A82`, kiểm tra CAP/instance AID trong **DebugShell**. Khi probe đạt, Backend dùng chính reader name ở trên và giao thức đã thương lượng, rồi chạy lại smoke test CardGateway. Kết quả Oracle qua socket được lưu ở [báo cáo Phase A](APPLET_INTEGRATION_READINESS.md).
