# M2A Bàn giao thẻ kiểm thử Smart Library Applet

**Applet đã PASS luồng phát hành trên JCIDE qua Java PC/SC.** Backend có thể dùng thẻ ACTIVE hiện có để xác minh `VERIFY_PIN → GET_INFO` sau khi nhận lease reader và PIN fixture qua kênh riêng. REST ISSUE cần một thẻ BLANK độc lập. Chưa có thẻ BLANK mới được cấp hoặc kiểm chứng trong lượt này. [Log final smoke M1](M1_APPLET_JCIDE_ISSUE_RESULT.md).

## Trạng thái thẻ và reader

| Hạng mục | Bằng chứng |
|---|---|
| Reader contact, kiểm tra M2A | `JAVACOS Virtual Contact Reader 0`, `present=true` lúc **16:53:57 ICT, 2026-12-03**. JCIDE PID 58444, JCVM PID 194048 vẫn là phiên được quan sát trước đó. |
| Cách kiểm tra | Java PC/SC chỉ liệt kê terminal và gọi `isCardPresent()`. Không mở card handle, không gửi APDU. Presence xác nhận Windows thấy thẻ. Quyền sở hữu reader cần kiểm tra riêng khi bàn giao. |
| Trạng thái thẻ gần nhất | Lần cuối của M1 trả `010305F1020304050607089000`. State **ACTIVE**, CardID fixture `F102030405060708`, 3 lượt PIN và 5 lượt PUK tại thời điểm đó. Chưa đọc lại state trong M2A. |
| Transport và applet đã xác nhận ở M1 | T=1, ATR `3BD01100C0FFB1209F1F07E8`, AID `F04C49420001`. |
| Build | Baseline local `06a9376`, JAVACOS Java Card API 2.2.2/FTSAFE ft222. CAP Debug SHA-256 `098DB322E6B34F65CA07A00B3DB42ED5C97B32CE4D10417BBF97ABF19DCB98ED`, đo lại và khớp M1. |

## APDU vectors

Các SW dưới đây là kỳ vọng theo Contract v1.0. Cột bằng chứng chỉ ghi những gì đã quan sát hoặc phân biệt ca dự kiến. Các vùng trong ngoặc vuông là placeholder, không phải byte để truyền. C-APDU có PIN/PUK ghi log tối đa header và Lc. Dữ liệu fixture được cấp tại runtime, qua trường nhập được che hoặc kênh bí mật đã thống nhất. Không ghi raw APDU, request REST, mã PIN/PUK hay giá trị khóa vào log.

| Ca | C-APDU hoặc dữ liệu | Expected R-APDU / SW | Bằng chứng |
|---|---|---|---|
| SELECT LibraryApplet | `00A4040006F04C49420001` | `9000` | M1 JCIDE PASS |
| GET_STATUS trước REST ISSUE | `800400000B` | `00030500000000000000009000` | M1 JCIDE PASS trên instance lúc còn BLANK. Bắt buộc chạy lại trên instance BLANK mới. |
| ISSUE_CARD trên thẻ mới | `8001000083 [DATA131 đã che]` | `9000`, response data rỗng | M1 Java PC/SC PASS với 131 byte. REST ISSUE chờ chạy. |
| GET_STATUS sau ISSUE | `800400000B` | `010305[CardID mới, 8 byte]9000` | M1 JCIDE trả `010305F1020304050607089000`. |
| VERIFY_PIN đúng | `80200000 [Lc=04–06 hex] [PIN ASCII đã che]` | `9000`, response data rỗng | M1 JCIDE PASS với Lc `04`. |
| GET_INFO sau VERIFY | `8030000064` | `[Profile 100 byte]9000` | M1 JCIDE PASS, so khớp từng byte. |
| GET_INFO khi chưa xác thực hoặc sau deselect/reset | `8030000064` | `6982` trên thẻ ACTIVE | M1 JCIDE PASS. |
| VERIFY_PIN sai và còn lượt hoặc hết lượt | `80200000 [Lc] [đã che]` | `63Cx` khi còn x lượt, `6983` khi hết lượt | Oracle đã kiểm. Dùng thẻ fixture riêng cho ca làm giảm lượt, giữ thẻ ACTIVE hiện tại cho luồng hợp lệ. |
| ISSUE trên thẻ ACTIVE | `8001000083 [DATA131 đã che]` | `6985` | Oracle đã kiểm. Không gửi vào fixture ACTIVE hiện tại. |

### Dựng DATA131 và profile

Offset tính từ byte đầu Data sau Lc. ISSUE_CARD dùng short APDU case 3 với Lc `83` hex và không có Le cuối.

| Offset | Byte | Quy ước |
|---:|---:|---|
| 0 | 8 | CardID raw. Fixture REST mới dùng ID riêng được Backend dành trước. |
| 8 | 1 | Số byte PIN, 4–6. |
| 9 | 6 | PIN ASCII chữ số, phần chưa dùng đệm `00`. |
| 15 | 8 | PUK ASCII đúng 8 chữ số. |
| 23 | 8 | Policy mặc định `050E07D00000C350`. |
| 31 | 100 | Profile giả. Offset nội bộ 0 MSSV ASCII 12B, 12 tên UTF-8 48B, 60 ngày sinh BCD 4B, 64 lớp/khoa UTF-8 32B, 96 hạn thẻ BCD 4B. Đệm văn bản bằng `00`, tính độ dài UTF-8 theo byte. |

Profile giả của fixture ACTIVE `F102030405060708`, đúng 100 byte, để Backend so sánh GET_INFO:

```text
504353432D544553542D303153696E68207669C3AA6E207468E1BBAD000000000000000000000000000000000000000000000000000000000000000020041203504353432051410000000000000000000000000000000000000000000000000020301231
```

Suite REST phải so GET_INFO với chính các 100 byte đã gửi trong ISSUE trên thẻ mới. Sau khi tách SW, GET_STATUS phải có 11 byte và GET_INFO phải có 100 byte. Tập trung log reader/session ID, CardID, INS, Lc/Le, SW, thời gian, độ dài và kết quả so sánh dữ liệu.

## Handoff VERIFY_PIN → GET_INFO trên thẻ ACTIVE

1. Backend nhận lease cho đúng host/reader, bảo đảm Android và probe khác đã trả phiên. Mở một Card/handle, dùng basic channel. SELECT applet rồi GET_STATUS. Yêu cầu state ACTIVE, CardID `F102030405060708`. Dừng nếu khác và bàn giao lại reader.
2. Lấy PIN thử của fixture này qua kênh riêng từ người quản lý fixture. Dùng đúng giá trị đã phát hành cho fixture, giữ kiểu chuỗi để bảo toàn số 0 đầu. Nếu chưa được cấp, hoãn VERIFY. Với `63Cx` hoặc `6983`, báo trạng thái và dừng retry tự động.
3. Trên **cùng handle và basic channel**, gửi VERIFY, yêu cầu `9000`, rồi GET_INFO với Le `64` hex. So từng byte với profile trên. Giữ lease logic qua hai request nếu có, tuần tự hóa APDU và tránh applet khác được SELECT xen giữa.
4. Kết thúc Card Session và trả reader. Host xóa trạng thái xác thực khi đóng phiên, timeout, đổi handle hoặc có lỗi PC/SC reset. Lần kiểm tiếp theo dùng SELECT, xác nhận CardID và VERIFY mới. M1 đã đóng bằng `disconnect(false)`. Trạng thái PIN của applet sau đúng thao tác đóng này chưa được đo.

### PIN session trên JCIDE

- **Idle:** cùng handle và basic channel, GET_INFO vẫn trả `9000` sau **10.001 ms** mà không VERIFY lại. Trong lúc chờ, probe đã thả transaction PC/SC. Đây là kết quả với thời lượng đã đo, không suy ra TTL chung cho mọi môi trường.
- **Deselect:** SELECT sang card manager rồi SELECT lại applet làm mất phiên PIN. GET_INFO trả `6982` cho tới khi VERIFY lại.
- **Reset:** sau reset, reconnect và SELECT, GET_INFO trả `6982` cho tới khi VERIFY lại. CardID và profile đã phát hành vẫn tồn tại. Đây là bằng chứng lịch sử, không thực hiện reset trong M2A.
- **Scope lock:** tách lease logic theo reader khỏi transaction `beginExclusive()/endExclusive()`. Chỉ giữ transaction PC/SC trong đoạn APDU ngắn và thả trong `finally` trước lúc chờ HTTP/người dùng. M1 từng tái hiện `SCARD_W_RESET_CARD` khi giữ exclusive qua 30 giây idle. Khi gặp reset/wrong handle, mở lại phiên và VERIFY mới. [Bằng chứng M1](M1_APPLET_JCIDE_ISSUE_RESULT.md).

## Thẻ BLANK độc lập cho REST ISSUE

**Phương án đề xuất trình Project Lead:** cấp một môi trường Windows khác cùng JCIDE/JAVACOS, ví dụ máy thử thứ hai hoặc Windows VM được phê duyệt, với PC/SC và lưu trữ simulator riêng. Giữ nguyên JCIDE/JCVM hiện tại cho fixture ACTIVE. Cùng reader name trên hai môi trường cần được phân biệt bằng host và instance. Không giả định JCIDE hiện tại hỗ trợ hai thẻ contact độc lập cùng lúc.

Sau khi Lead duyệt, vận hành theo thứ tự:

1. Cấp host/VM và reader riêng cho Backend test. Chạy Backend integration profile hoặc CardGateway trên môi trường có PC/SC của thẻ BLANK. Đặt cấu hình tách khỏi reader đang giữ fixture ACTIVE.
2. Trên môi trường mới, mở solution `TheThuVien`, kiểm ChipPack JAVACOS, CAP cùng hash đã duyệt, bật PC/SC Interface và chạy một instance mới cài applet AID `F04C49420001`. Việc cài/đổi instance này chờ Lead duyệt.
3. Trên reader mới, SELECT, đọc GET_STATUS và xác minh `00030500000000000000009000` trước khi bàn giao. Ghi host, reader, ATR/protocol, CAP hash, AID, thời điểm đo và chủ sở hữu. Không suy ra thẻ BLANK chỉ từ tên reader, ATR hay CAP.
4. Nếu chưa có môi trường thứ hai, giữ fixture ACTIVE và chạy luồng VERIFY/GET_INFO đã bàn giao. REST ISSUE chờ quyết định về hạ tầng. Reset nguồn, Terminate, reinstall hoặc đổi instance trên JCIDE hiện tại đều nằm ngoài lượt này và cần phê duyệt riêng.

## Điều kiện Backend trước REST ISSUE

- Project Lead cấp thẻ BLANK riêng và quyền ghi. Backend xác nhận exclusivity ở tầng CardSessionManager, Android đã Eject và probe/job khác đã đóng handle. Kiểm đúng host, reader, AID và CAP.
- Guard ngay trước lệnh ISSUE là SELECT `9000` và GET_STATUS BLANK trả đúng 11 byte trên handle đang giữ. Dừng nếu ACTIVE, lỗi SW/transport hoặc mismatch.
- Reserve CardID duy nhất cho fixture, kiểm serializer byte-for-byte cho DATA131, hợp đồng encoding và redaction. Đối chiếu ACTIVE/CardID ngay sau `9000`, VERIFY rồi GET_INFO đủ 100 byte khớp payload ban đầu.
- Nếu mất phản hồi sau ISSUE, ghi UNKNOWN và đọc lại GET_STATUS trên đúng instance để đối chiếu CardID trước khi cân nhắc retry. Ghi kết quả CardGateway và REST riêng với kết quả Java PC/SC M1.

## Git và phạm vi thay đổi

HEAD tại lúc kiểm tra là `06a9376` trên local. Working tree đã có các thay đổi `.classpath`, class files do JCIDE sinh và tài liệu M1. Lượt này chỉ thêm `docs/handoffs/M2_APPLET_TEST_CARD_HANDOFF.md`, file mới chưa commit. Không có APDU ghi, thay đổi instance, reset, reinstall, Terminate, sửa source hoặc sửa Contract.
