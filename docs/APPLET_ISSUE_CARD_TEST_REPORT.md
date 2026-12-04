# Kiểm thử phát hành thẻ Smart Library

**Trạng thái: NOT READY để xác nhận luồng phát hành trên JCIDE qua PC/SC.** Build và Oracle Simulator đã đạt, gồm 102 ca PASS trong lần chạy lại M1. Backend báo SELECT/GET_STATUS BLANK qua PC/SC và 8 Simulator opt-in tests REST Card Session đã PASS thật. Lượt phát hành trên JCIDE vẫn NOT_RUN và chờ xác nhận Backend đã trả reader, thẻ BLANK dành riêng và quyền ghi. Xem [baseline commit, hash và kết quả M1](handoffs/M1_APPLET_RESULT.md).

## Build và môi trường

| Môi trường | Kết quả |
|---|---|
| Build từ source hiện tại | javac 11.0.9 của JCIDE với API JAVACOS 2.2.2, source/target 1.7. Biên dịch thành công với một cảnh báo bootstrap class path. |
| FTSAFE ft222 | Converter v1.3 tạo CAP/EXP/JCA với 0 lỗi và 0 cảnh báo. SHA-256 CAP mới `B5D240D375A77BDBE787E931ED0EA2CF73F687915E42AE61237F83CA5A19BC47`. |
| CAP Debug hiện có | So khớp SHA-256 từng component `.cap` trong archive với bản build mới. Kết quả khớp. Đây là so sánh file trên đĩa. |
| Oracle Java Card Simulator v26.0 | Nạp CAP mới vào simulator độc lập, kết nối socket loopback T=1. 101 APDU và một reset đạt, 0 lỗi. |
| JCIDE/JAVACOS qua PC/SC | Backend cung cấp kết quả `PcscSimulatorPocTest` trên `JAVACOS Virtual Contact Reader 0`, AID `F04C49420001`: SELECT `9000`, GET_STATUS `00030500000000000000009000`. ISSUE_CARD, VERIFY_PIN và GET_INFO trong lượt thử trên JCIDE đang chờ bàn giao. |

## Layout 131 byte đã đối chiếu

`80 01 00 00 83 [Data]` dùng short APDU case 3. Offset dưới đây tính từ byte đầu của Data.

| Offset | Số byte | Trường |
|---:|---:|---|
| 0 | 8 | CardID raw |
| 8 | 1 | Chiều dài PIN `04`–`06` |
| 9 | 6 | PIN ASCII, byte đệm còn lại bằng `00` |
| 15 | 8 | PUK ASCII đúng 8 chữ số |
| 23 | 8 | Policy mặc định `050E07D00000C350` |
| 31 | 100 | Profile |

Trong profile, offset `0/12/60/64/96` lần lượt là studentId 12 byte, fullName 48 byte, birthday BCD 4 byte, classDepartment 32 byte, expiry BCD 4 byte. Tổng đúng 100 byte. Source `LibraryApplet.issueCard` nhận đúng 131 byte trước khi parse. `PinManager.readData` kiểm chiều dài, offset và tập hợp các đợt nhận. Oracle xác nhận payload đầy đủ đi qua và hồ sơ trả về khớp từng byte. Chưa đo số lần JCRE giao đợt dữ liệu trên JCIDE hoặc Oracle.

## Kết quả APDU trên Oracle Simulator

Fixture dùng CardID `0102030405060708`. `PROFILE_A` là hồ sơ 100 byte do runner đối chiếu đầy đủ, gồm `S001`, `ALICE`, ngày sinh BCD `20050102`, lớp `CS1`, hạn BCD `20271231` và byte đệm `00` tại các trường văn bản. Ký hiệu `[redacted]` che toàn bộ vùng chứa PIN/PUK. Số dòng khớp [bộ vector Phase A](APPLET_INTEGRATION_READINESS.md).

| Ca | Request đã che | Response quan sát | Kết quả |
|---|---|---|---|
| 2 — ISSUE sai Lc | `80 01 00 00 01 00` | `6700` | PASS |
| 3 — ISSUE sai padding PIN | `80 01 00 00 83 [redacted]` | `6A80` | PASS |
| 5 — Status trước issue | `80 04 00 00 0B` | `00030500000000000000009000` | PASS |
| 6 — ISSUE hợp lệ | `80 01 00 00 83 [redacted]` | `9000` | PASS |
| 7 — VERIFY đúng | `80 20 00 00 04 [redacted]` | `9000` | PASS |
| 8 — GET_INFO | `80 30 00 00 64` | `PROFILE_A || 9000` | PASS |
| 9 — Status sau issue | `80 04 00 00 0B` | `01030501020304050607089000` | PASS |
| 10 — ISSUE trùng | `80 01 00 00 83 [redacted]` | `6985` | PASS |
| 17–18 — VERIFY sai chiều dài / ký tự | `80 20 00 00 03/04 [redacted]` | `6700`, `6A80` | PASS |
| 73, 81 — GET_INFO sau deselect / reset, trước VERIFY lại | `80 30 00 00 64` | `6982` ở cả hai ca | PASS |
| 82–83 — VERIFY và GET_INFO sau reset | `80 20 00 00 04 [redacted]` → `80 30 00 00 64` | `9000`, hồ sơ 100 byte khớp fixture đã cập nhật + `9000` | PASS |
| 86–89 — PIN sai đến khóa, đọc status | `80 20 00 00 04 [redacted]` × 3 → `80 04 00 00 0B` | `63C2`, `63C1`, `6983`, `02000501020304050607089000` | PASS |

## Kế hoạch đo trên JCIDE qua PC/SC

1. Nhận bàn giao exclusive từ Backend và xác nhận instance BLANK dành riêng. Mở PC/SC, lấy exclusive transaction, SELECT và yêu cầu đúng GET_STATUS BLANK trước mọi lệnh ghi. Nếu guard thất bại, dừng.
2. Kiểm ISSUE sai Lc, PUK sai định dạng và P1 sai. Đọc lại BLANK, sau đó ISSUE hợp lệ. Đối chiếu ACTIVE và CardID, thử ISSUE trùng và GET_INFO trước xác thực.
3. Kiểm VERIFY sai độ dài, sai định dạng và sai PIN một lần. Đối chiếu lượt thử, xác thực đúng, đọc và so sánh đủ 100 byte.
4. SELECT sang card manager rồi SELECT lại applet để kiểm deselect. Thử reset qua PC/SC và kết nối lại, kiểm phiên xác thực và dữ liệu persistent.

## Điểm cần lưu ý cho Backend

- Giữ cùng card handle và kênh cơ bản từ SELECT qua VERIFY_PIN và GET_INFO. Dùng `Le=0B` cho GET_STATUS, `Le=64` cho GET_INFO. Tách SW khỏi dữ liệu. Khi ISSUE trả `9000`, GET_STATUS cần trả state `01` và đúng 8 byte CardID.
- Nếu mất phản hồi ISSUE, đọc GET_STATUS trên đúng instance để đối soát trước khi quyết định có gửi lại. Sau reset/deselect, gửi VERIFY lại.
- Quản lý quyền sử dụng riêng đầu đọc trong lúc test và che PIN/PUK trong log. Tám INS ngoài phạm vi vẫn ở trạng thái Planned.

## Lỗi và thay đổi source

Lượt build và Oracle không phát hiện lỗi mới. Source applet và APDU Contract được giữ nguyên. Các lỗi nhận APDU theo đợt, chiều dài/offset, header và vòng đời response đã được xử lý ở Phase A.
