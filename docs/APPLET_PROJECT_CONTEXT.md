# Ngữ cảnh dự án Smart Library Java Card

Smart Library dùng thẻ ảo để bảo vệ danh tính sinh viên và ghi trạng thái mượn sách, số dư, nợ phạt và lịch sử giao dịch. Workspace này chứa applet Java Card. Android và Spring Boot/MySQL là các thành phần của kiến trúc hệ thống.

## Kiến trúc và trách nhiệm

```text
Android (Java + XML, ADMIN/STUDENT)
  → HTTPS / REST / JSON → Spring Boot (modular monolith)
    → MySQL (thiết kế 10 bảng)
    → CardGateway → VirtualCardManager → APDU Transport → Java Card Simulator → LibraryApplet
```

- Android xử lý tương tác, hiển thị theo role và chọn thẻ ảo qua giao diện mô phỏng đầu đọc. Android chỉ gọi Backend qua REST. Thiết kế hiện tại dùng đầu đọc ảo và đường truyền do Backend quản lý.
- Backend dùng Spring Security HTTP Basic qua HTTPS. Backend quản lý tài khoản, quyền, danh mục và bản sao sách, hồ sơ độc giả, phiếu mượn/trả, thu hồi, nhật ký và đối soát. Backend kiểm tra thu hồi và tình trạng bản sao trước nghiệp vụ. CardGateway mã hóa/giải mã APDU, VirtualCardManager giữ ánh xạ thẻ và phiên. PIN/PUK chỉ được chuyển tiếp khi cần và phải vắng mặt khỏi log và MySQL.
- Applet xử lý APDU, PIN/PUK, trạng thái thẻ, khóa, dữ liệu mã hóa, chính sách mượn, sách đang mượn, ví và lịch sử. Applet áp dụng các điều kiện thuộc thẻ và tạo receipt. HTTP, xác thực tài khoản REST, SQL và thu hồi thuộc Backend.
- Java Card Transaction và MySQL Transaction độc lập. Nếu APDU ghi có thể đã đến thẻ mà mất phản hồi, Backend đánh dấu UNKNOWN và đối soát counter/history trước khi cân nhắc gửi lại. Cần xác nhận cách ánh xạ reader/slot/session sang instance hoặc simulator riêng và tuần tự hóa thao tác trong mỗi phiên.

## Môi trường và tham chiếu

- Java Card Classic 2.2.2, JCIDE/JAVACOS ChipPack, converter FTSAFE ft222, Java compiler source/target 1.7 và cấu hình hỗ trợ int.
- Solution tại `TheThuVien/TheThuVien.jcsln`. Project tại `TheThuVien/TheThuVien/TheThuVien.jcproj`. Java ở `TheThuVien/TheThuVien/src/library/` gồm LibraryApplet, PinManager, KeyManager, ProfileStore và PhotoStore. Debug outputs nằm tại `TheThuVien/TheThuVien/bin/Debug/library/javacard/`.
- Contract v1.0 tại `C:\Users\Acer\Downloads\APDU_CONTRACT_SmartLibrary_v1.0.md`. Đây là baseline đề xuất, đang chờ kiểm chứng. Thứ tự ưu tiên là quyết định mới nhất đã được phê duyệt, Contract đã thống nhất, source để xác định hiện trạng, thiết kế mới, rồi đặc tả cũ.
- Package AID `F0 4C 49 42 00`, applet AID `F0 4C 49 42 00 01`, SELECT `00 A4 04 00 06 F0 4C 49 42 00 01`. AID instance cần xác nhận trong môi trường chạy.
- Short APDU `CLA INS P1 P2 [Lc Data] [Le]`. CLA nghiệp vụ `80`. P1/P2 mặc định `00 00`; ảnh dùng index BE và history dùng P1=page, P2=00. Case 2 gửi Le ngay sau header. Response gồm dữ liệu và SW riêng, thành công `9000`. CardID/BookCopyID là 8 byte raw. Số unsigned nhiều byte dùng big-endian, thời gian Unix seconds UTC, ngày BCD YYYYMMDD và tiền tính bằng VND nguyên.

## Phạm vi APDU

| INS (hex) | Lệnh | Hiện trạng source |
|---|---|---|
| 01 | ISSUE_CARD | Có handler |
| 04 | GET_STATUS | Có handler |
| 20 | VERIFY_PIN | Có handler |
| 24 | CHANGE_PIN | Có handler |
| 2C | UNBLOCK | Có handler |
| 30 | GET_INFO | Có handler |
| 31 | SET_INFO | Có handler |
| 32 | GET_PHOTO | Có handler |
| 33 | SET_PHOTO | Có handler |
| 34 | RENEW_CARD | Planned |
| 40 | BORROW | Planned |
| 42 | RETURN | Planned |
| 44 | GET_BORROWED | Planned |
| 46 | GET_HISTORY | Planned |
| 50 | TOPUP | Planned |
| 52 | PAY_FINE | Planned |
| 54 | GET_BALANCE | Planned |

Xem [kiểm toán và đối chiếu APDU](APPLET_INITIAL_AUDIT.md) cùng [trạng thái triển khai](APPLET_IMPLEMENTATION_STATUS.md).

## Vòng đời thẻ và nghiệp vụ

- Blank `00` nhận phát hành và đọc trạng thái. Active `01` có PIN còn lượt. PIN blocked `02` được suy ra khi hết lượt PIN. Destroyed `03` khi hết lượt PUK. Theo mục tiêu, GET_STATUS trả đủ 11 byte ở mọi trạng thái, các nghiệp vụ khác trên thẻ destroyed trả `6983`.
- PIN ASCII 4–6 chữ số, tối đa 3 lần thử. PUK ASCII đúng 8 chữ số, tối đa 5 lần thử. VERIFY thành công mở phiên và mở bọc DEK. CHANGE_PIN kiểm lại PIN cũ và giữ phiên. UNBLOCK dùng PUK, đặt PIN mới rồi kết thúc phiên. RENEW_CARD dùng PUK và phải dọn DEK tạm. Reset/deselect phải chấm dứt phiên.
- Đọc profile, ảnh, sách đang mượn, lịch sử và ví cần PIN. SET_INFO, SET_PHOTO và các lệnh đọc giữ phiên. BORROW, RETURN, TOPUP và PAY_FINE thành công kết thúc xác thực và xóa DEK phiên. Lệnh lỗi giữ nguyên dữ liệu nghiệp vụ/counter, các lỗi xác thực vẫn áp dụng quy tắc lượt thử.
- BORROW kiểm tra thẻ hoạt động, thời hạn, sách quá hạn, trùng bản sao, số sách và ngưỡng nợ. Policy mặc định `05 0E 07 D0 00 00 C3 50` tương ứng 5 cuốn, 14 ngày, 2.000 VND/ngày, nợ tối đa 50.000 VND để được mượn. dueAt = timestamp + loanDays × 86400.
- RETURN tính số ngày trễ bằng ceil((returnTime − dueAt)/86400), tối thiểu 0. Tiền phạt dùng finePerDay. Trừ số dư khả dụng, chuyển phần thiếu sang nợ và xóa bản ghi mượn.
- TOPUP nhận số dương, số dư sau nạp tối đa 5.000.000 VND, giữ nguyên nợ. PAY_FINE nhận số dương không vượt số dư và nợ. GET_BALANCE trả hai trường 4 byte.
- GET_BORROWED trả tối đa 5 record 16 byte. GET_HISTORY trả tối đa 30 record 16 byte từ ring buffer, mới nhất trước, 15 record mỗi trang. Cả hai trả chuỗi record thuần. Amount history unsigned 24-bit, từ chối tràn bằng `6A80` theo C-09.

## Transaction và biên nhận

- Commit cùng lúc trạng thái nghiệp vụ, history và counter 4 byte. Giao dịch dùng timestamp không lùi, bằng nhau được phép. Kiểm tra phạm vi unsigned, số tiền, ngày và commit capacity trước khi chốt triển khai. Backend cấp timestamp, applet chưa có đồng hồ tin cậy riêng.
- Receipt 37 byte theo offset 0/8/9/17/21/25/29/33, tương ứng CardID8, type1, BookCopyID8, timestamp4, amount4, balanceAfter4, debtAfter4, counterAfter4. V1.0 chưa dùng MAC mở rộng. Biên nhận được trả sau commit. Case 4 với `Le=25` hex cần xác nhận trên JCIDE.
- RENEW_CARD xuất hiện trong danh sách receipt/history của Contract. Nguồn timestamp và quy tắc counter cụ thể còn phải xác nhận vì request hiện chỉ có PUK và ngày mới, và tham chiếu mục 7.9 trong Contract chưa trỏ tới mục có nội dung tương ứng.

## Roadmap

1. **A — Ổn định 9 handler.** Chốt các sai lệch, xác minh SELECT, APDU nhiều đợt, validation, vòng đời PIN, profile/photo và rollback trên JCIDE.
2. **B — Hoàn thành 8 INS.** Chốt RENEW và receipt trước khi code. Tách xử lý mượn, ví, lịch sử và đóng gói receipt theo trách nhiệm thực tế. Giữ LibraryApplet tập trung vào lifecycle và định tuyến.
3. **C — Tích hợp Spring Boot.** Kiểm hợp đồng CardGateway, transport, cách ly thẻ ảo và trạng thái UNKNOWN. Đi từ SELECT/GET_STATUS đến luồng xác thực, hồ sơ/ảnh, sách, ví và đối soát.
4. **D — Kiểm chứng toàn hệ thống.** Chạy đủ 17 INS, SW lỗi, giới hạn và rollback, clear phiên, nhiều thẻ nếu hỗ trợ, bảo mật và end-to-end Android–Backend–Simulator.

Trong các nhiệm vụ lập trình tiếp theo, xác định INS và kiểm lại source, layout, SW, phiên và transaction trước khi sửa. Thực hiện build và test lỗi/biên trong phạm vi cho phép, cập nhật trạng thái và cung cấp APDU test vectors dùng dữ liệu giả. Mọi thay đổi giao thức, AID, kiến trúc hoặc định dạng dữ liệu persistent phải có phê duyệt trước.
