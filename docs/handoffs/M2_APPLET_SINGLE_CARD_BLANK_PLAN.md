# M2B.3 Kế hoạch tạo thẻ BLANK cho demo một thẻ

**NOT_READY để thực hiện hôm nay.** Quy trình đề xuất là **Terminate → Run**, sau đó xác minh BLANK qua PC/SC trước khi giao Backend phát hành. Bằng chứng đủ mạnh để chọn quy trình này sau khi phê duyệt. Tác động ACTIVE → BLANK trên đúng phiên hiện tại chưa được đo và phải coi thao tác là có thể làm mất dữ liệu. Project Lead chưa cho phép bỏ fixture ACTIVE `F102030405060708`.

Phạm vi demo đã chốt là một JCIDE/JAVACOS Simulator, một thẻ ảo tại một thời điểm và một reader được bàn giao tuần tự. Phương án này thay thế đề xuất môi trường thử thứ hai trong [bàn giao M2A](M2_APPLET_TEST_CARD_HANDOFF.md). M2B.1 Backend và M2B.2 Android E2E VERIFY_PIN/GET_INFO đã PASS theo cập nhật của Project Lead. Các bên đã đóng Card Session theo báo cáo và cần xác nhận lại khi đến giờ thao tác.

## 1. Phiên bản và cấu hình đã đọc

| Hạng mục | Kết quả |
|---|---|
| JCIDE | `JCIDE.exe` 7.3.0.0, build 2021-07-07. Tiến trình PID 58444, bắt đầu 13:40:46 ICT ngày 2026-12-02. |
| ChipPack JAVACOS | Manifest `readme.xml` khai báo phiên bản **5**, release mới nhất liệt kê 2020-05-22. |
| Simulator đang chạy | `jcvm_Default.exe`, PID 194048, bắt đầu 19:06:03 ICT ngày 2026-12-02. Catalog ChipPack gọi executable này là **JCVM:Standard 3.0.5**, mặc định `-reset -debug`. Binary không công bố số version riêng qua metadata file. Các tham số là cấu hình catalog, chưa đọc command line thực tế của tiến trình. |
| Project | [TheThuVien.jcsln](../../TheThuVien/TheThuVien.jcsln), profile **Debug/JAVACOS**, Java Card API **2.2.2**, FTSAFE ft222. Phiên bản API build độc lập với tên profile JCVM. |
| Định danh | Package `F04C494200`, AID applet/instance đã kiểm SELECT `F04C49420001`. [Debug InstallConfig](../../TheThuVien/.jcideslndata/TheThuVien/BuildAndDebugConfig.xml) cấu hình applet LibraryApplet và để trống trường override instance AID. |
| CAP | Baseline local `06a9376`, [CAP Debug](../../TheThuVien/TheThuVien/bin/Debug/library/javacard/library.cap), SHA-256 `098DB322E6B34F65CA07A00B3DB42ED5C97B32CE4D10417BBF97ABF19DCB98ED`. |
| Thẻ hiện tại | ACTIVE `F102030405060708` theo báo cáo M2B. Lần đọc cuối M1 có R-APDU `010305F1020304050607089000`. Lượt này không mở reader để đo lại. |

## 2. Persistent state và các thao tác

CardID, trạng thái applet, PIN/PUK do OwnerPIN quản lý, khóa đã bọc, profile, policy và ảnh nằm trong dữ liệu persistent của instance. Phiên PIN, DEK rõ và các buffer tạm theo vòng đời applet/JCRE. Khi applet được cài dưới dạng instance mới, `LibraryApplet.install()` tạo object mới, `PinManager` khởi tạo BLANK và mảng CardID ban đầu toàn 0. `ISSUE_CARD` chỉ chấp nhận BLANK, ghi ACTIVE trong transaction. [LibraryApplet](../../TheThuVien/TheThuVien/src/library/LibraryApplet.java) · [PinManager](../../TheThuVien/TheThuVien/src/library/PinManager.java).

| Thao tác | Ảnh hưởng tới kết nối, PIN và dữ liệu | Mức chắc chắn |
|---|---|---|
| Đóng Card Session | Backend giải phóng lease và handle, xóa trạng thái xác thực ở host. Với `disconnect(false)`, PIN trên applet sau lần đóng chưa được đo riêng. Phiên mới cần SELECT, xác nhận CardID, VERIFY lại khi dùng dữ liệu bảo vệ. | M1 đã đóng handle. M2B báo Eject/DELETE hoàn tất. Không dùng thao tác này để chuẩn bị BLANK. |
| Reset qua PC/SC | Phiên PIN mất, cần reconnect/SELECT/VERIFY. Instance vẫn giữ dữ liệu persistent đã commit. | **Đã đo M1**. GET_INFO trước VERIFY lại trả `6982`; CardID vẫn ACTIVE và profile 100 byte đọc lại khớp. |
| Đóng cửa sổ JCIDE | Có thể kết thúc IDE và VM, làm mất reader/card instance. Chưa kiểm hành vi lưu/khôi phục hoặc hộp thoại xác nhận của bản cài này. | **Chưa kiểm trực tiếp.** Coi là có nguy cơ mất fixture. |
| **Terminate → Run** | Kết thúc VM và khởi động phiên mới. Chế độ Run Debug cài applet cấu hình tự động. Nếu instance được tạo mới, LibraryApplet bắt đầu BLANK. | **Kỳ vọng cao**, dựa trên tài liệu nhà cung cấp, cấu hình và lần chạy trước trên máy này. Chưa có phép thử hủy một thẻ ACTIVE trên bản cài hiện tại để chứng minh chuyển đổi. |
| Nạp CAP hoặc cài lại applet | LOAD CAP đưa package code vào JCRE. INSTALL tạo instance mới khi thành công. Xóa instance rồi cài lại làm mất state cũ; cài trùng AID có thể lỗi tùy trạng thái đăng ký. | Rõ từ cách tạo instance trong source và từ quy trình load/install. Chưa có lý do cài tay nếu Run tự cài và SELECT đạt. |

[Log reset của M1](M1_APPLET_JCIDE_ISSUE_RESULT.md) · [Hướng dẫn load/install của JAVACOS](https://javacardos.com/javacardforum/viewtopic.php?t=38).

## 3. Bằng chứng về Terminate → Run và cài tự động

1. Nhà cung cấp JAVACOS mô tả **Run** tự tải và cài applet, còn trạng thái hiện tại bị xóa khi **Terminate** rồi chạy lại. Bài hướng dẫn có trước build JCIDE 7.3.0.0, nên cần dùng cùng cấu hình và bằng chứng tại máy. [Hướng dẫn Run và lưu trạng thái của JAVACOS](https://javacardos.com/javacardforum/viewtopic.php?t=551).
2. Trên chính máy này, lượt khắc phục PC/SC trước M1 đã thực hiện Stop/Run. JCVM PID mới xuất hiện, DebugShell ghi tải CAP và `Install applet successfully`. Probe sau đó SELECT `9000`, GET_STATUS trả `00030500000000000000009000`. Phiên đó là PID 194048 hiện còn chạy. Lượt đó xác nhận Run đã cài và tạo được BLANK, nhưng không có bằng chứng thẻ ngay trước Terminate là ACTIVE. [Báo cáo PC/SC](../APPLET_PCSC_CONNECTION.md).
3. Cấu hình Standard 3.0.5 mặc định `-reset -debug` và chứa InstallConfig cho đúng applet, phù hợp với kết quả trước. Chưa tìm thấy cấu hình snapshot/import/export được xác minh cho phiên hiện tại. CAP chỉ là bản code có thể cài lại. MySQL chỉ giữ dữ liệu Backend và không thể phục hồi dữ liệu, khóa hay số lượt thử trong instance cũ.

**Kết luận:** kỳ vọng Terminate → Run cho instance BLANK và không cần reinstall thủ công nếu DebugShell báo install thành công, SELECT đạt và GET_STATUS đúng BLANK. Nếu trạng thái vẫn ACTIVE hoặc không SELECT được, dừng để điều tra đúng cấu hình. Tránh chạy thêm reset, delete hoặc reinstall trên cơ sở suy đoán.

## 4. Quy trình sau khi Project Lead phê duyệt

### Chuẩn bị

1. Chốt rằng fixture ACTIVE `F102030405060708` được phép mất. Nếu còn cần fixture đó, hoàn thành mọi demo/đối soát phụ thuộc vào nó trước. Nếu cần khả năng khôi phục, hoãn thao tác cho đến khi có phương án snapshot/restore đã kiểm chứng.
2. Chốt cửa sổ chạy và người giữ reader. Android Eject, Backend DELETE/đóng Card Session, đình chỉ job/probe có thể truy cập reader. Ghi CardID cũ, CAP hash, AID và baseline MySQL demo trước khi bàn giao.
3. Chuẩn bị đúng project **TheThuVien**, cấu hình **Debug/JAVACOS**, chọn **JCVM:Standard 3.0.5**. Kiểm tra tùy chọn **Tool → IDE Options → Run/Debug → Configuration → Enable PCSC Interface**. [Hướng dẫn PC/SC của JAVACOS](https://javacardos.com/javacardforum/viewtopic.php?t=3).

### Khởi động và xác minh nhận thẻ

1. Sau khi Lead duyệt và reader đã rảnh, trong JCIDE bấm **Terminate** (nút vuông đỏ), chờ phiên dừng, rồi bấm **Run** (nút tam giác xanh) cho `TheThuVien`. Giữ cửa sổ và phiên mới chạy.
2. Quan sát **DebugShell** để xác nhận đúng CAP/AID, install thành công và dòng bridge kết nối `JAVACOS Virtual Contact Reader 0`. Chờ reader xuất hiện thẻ trước khi mở handle. Nếu có lỗi hoặc không thấy thẻ, ghi log và dừng trước phát hành.
3. Probe chỉ đọc ở repo root có thể chạy `java tools/PcscProbe.java` sau khi được bàn giao. Probe in SELECT và GET_STATUS rồi đóng handle. Kiểm cụ thể chuỗi BLANK theo bảng dưới. Exit code 0 của probe xác nhận SW và chiều dài, nên vẫn phải so state/lượt/CardID thủ công.
4. Trả reader cho Backend. CardGateway mở phiên của mình và **lặp lại guard SELECT + GET_STATUS** ngay trước REST ISSUE, trên cùng handle và basic channel sẽ gửi lệnh ghi.

### Guard BLANK bắt buộc

| Kiểm tra | Kỳ vọng |
|---|---|
| Reader và build | `JAVACOS Virtual Contact Reader 0`, đúng CAP baseline, AID `F04C49420001`. T=1 là protocol đã kiểm trên host này. Ghi ATR/protocol thực tế. |
| SELECT `00A4040006F04C49420001` | SW `9000`. `6A82` cần kiểm log CAP/instance. |
| GET_STATUS `800400000B` | R-APDU chính xác `00030500000000000000009000`. Data dài 11 byte với state `00`, PIN 3, PUK 5, CardID toàn 0. SW `9000`. |
| Điều kiện dừng | Reader bận/vắng thẻ, lỗi transport, SW sai, sai chiều dài hoặc state/CardID không khớp. Giải phóng handle và báo Lead. |

Sau khi BLANK được xác nhận và quyền phát hành đã có, Backend gửi đúng một ISSUE 131 byte. Thành công cần xác nhận ACTIVE và đúng CardID fixture mới. Demo có thể tiếp tục VERIFY_PIN → GET_INFO để đối chiếu 100 byte. Che dữ liệu chứa bí mật trong log.

## 5. Rủi ro và phối hợp MySQL

- Sau khi thay instance, có thể mất CardID cũ, thông tin sinh viên, policy, ảnh nếu có, bộ đếm và trạng thái PIN/PUK/khóa đã lưu. Theo bằng chứng hiện có, không có cách khôi phục đã xác nhận. Snapshot MySQL không phải bản sao thẻ.
- Đề xuất Backend dùng một schema hoặc instance MySQL **dành riêng cho demo**, với profile chạy riêng và baseline seed trước ISSUE. Seed dữ liệu giả cần cho API, để đối tượng demo ở trạng thái chưa có thẻ được cấp. Giữ nguyên dữ liệu đã dùng cho M2B.1/M2B.2 ở DB hiện hữu hoặc lưu snapshot logic riêng. Kiểm đúng URL/schema được cấu hình trước khi cấp quyền ghi.
- Gắn mã lượt demo với phiên JCIDE và CardID mới, ghi lại CAP hash, kết quả BLANK, kết quả REST và trạng thái cuối. Tránh dùng lại CardID cũ cho instance mới trong cùng dữ liệu nghiệp vụ. Nếu muốn diễn tập lại, Lead duyệt cả vòng **tạo BLANK mới + lập DB demo từ baseline**, rồi kiểm hai phía trước khi ISSUE.
- PC/SC và MySQL commit độc lập. Nếu APDU ghi có thể đã đến thẻ nhưng REST/DB lỗi hoặc mất response, ghi UNKNOWN và GET_STATUS để đối chiếu CardID trên đúng instance trước khi retry hay xóa record. Dừng reset/terminate cho đến khi đã đối soát xong. Không chỉnh trực tiếp DB thực hoặc đưa PIN/PUK vào seed/log.

## 6. Điều kiện phê duyệt và trạng thái

| Mục | Trạng thái |
|---|---|
| Quy trình và CAP/AID đã đối chiếu | **READY về mặt kế hoạch.** |
| Thử tạo BLANK trên phiên hiện tại | **NOT_READY.** Chờ Lead cho phép mất fixture ACTIVE, chọn baseline DB demo, chỉ định người thao tác và xác nhận bàn giao reader. |
| Cài tay nếu Run không tự cài | Ngoài phê duyệt mặc định của quy trình. Thu thập DebugShell rồi xin quyết định riêng trước delete/reinstall. |
| Sau phê duyệt | Chỉ đánh dấu BLANK PASS khi quan sát đúng R-APDU thực và bàn giao reader. |

Lượt này chỉ đọc source, phiên bản, tiến trình, cấu hình và báo cáo. Thay đổi duy nhất là tài liệu này. Reader, simulator, thẻ và MySQL chưa được thao tác.
