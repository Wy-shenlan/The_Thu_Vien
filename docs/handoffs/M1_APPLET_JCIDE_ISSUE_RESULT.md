# M1 Kết quả kiểm thử phiên PC/SC và phát hành trên JCIDE

## Final smoke test trên JCIDE/PCSC

**PASS · READY cho M2 ở phạm vi Applet phát hành thẻ.** Java bên ngoài JCIDE đã thực thi đúng một ISSUE_CARD 131 byte, xác nhận ACTIVE đúng CardID, VERIFY_PIN và GET_INFO khớp đủ 100 byte. Kiểm tra idle cùng handle, deselect và reset đều đạt. Lượt này xác nhận Applet qua Java PC/SC trực tiếp. API phát hành Backend REST vẫn cần chạy riêng.

### Bàn giao và nhận diện

- Project Lead xác nhận Android retest đã Eject/DELETE, Backend đã đóng phiên và thẻ dành riêng được phép chuyển BLANK → ACTIVE. Backend báo REST GET_STATUS nhiều lần đã PASS sau commit `ab5b207`.
- Preflight native `SCardConnect` với chế độ EXCLUSIVE thành công trên `JAVACOS Virtual Contact Reader 0`, cho thấy reader không có handle xung đột tại thời điểm thử. Probe đã đóng handle preflight bằng LEAVE_CARD, rồi lấy exclusive transaction cho chuỗi APDU. Guard đọc đúng BLANK trước khi gửi ISSUE.
- Baseline local `06a9376`, JAVACOS Java Card API 2.2.2, converter FTSAFE ft222. CAP Debug SHA-256 `098DB322E6B34F65CA07A00B3DB42ED5C97B32CE4D10417BBF97ABF19DCB98ED` khớp baseline và 11 component của build đã xác nhận trước. JCVM PID 194048 vẫn là phiên cài CAP Debug đã kiểm tra. SELECT xác nhận AID `F04C49420001`. ATR `3BD01100C0FFB1209F1F07E8`, T=1 trước và sau reset.

### APDU đã chạy

Ngày 2026-12-03, giờ ICT UTC+7. Mỗi dòng được probe kiểm SW và dữ liệu kỳ vọng. Payload ISSUE và VERIFY đã che. **P** là hồ sơ giả 100 byte, runner so sánh byte-for-byte ở cả bốn lần đọc thành công.

`P = 504353432D544553542D303153696E68207669C3AA6E207468E1BBAD000000000000000000000000000000000000000000000000000000000000000020041203504353432051410000000000000000000000000000000000000000000000000020301231`

| ICT | Ca | C-APDU | R-APDU / SW | Thời gian | Kết quả |
|---|---|---|---|---:|---|
| 16:41:37.030 | SELECT | `00A4040006F04C49420001` | `9000` | 40 ms | PASS |
| 16:41:37.092 | BLANK guard | `800400000B` | `00030500000000000000009000` | 38 ms | PASS |
| 16:41:37.132 | ISSUE valid | `8001000083 [đã che]` | `9000` | 49 ms | PASS |
| 16:41:37.186 | ACTIVE CardID / PIN left 3 | `800400000B` | `010305F1020304050607089000` | 40 ms | PASS |
| 16:41:37.228 | GET_INFO before VERIFY | `8030000064` | `6982` | 28 ms | PASS |
| 16:41:37.257 | VERIFY valid | `8020000004 [đã che]` | `9000` | 27 ms | PASS |
| 16:41:37.285 | ACTIVE CardID / PIN left 3 | `800400000B` | `010305F1020304050607089000` | 30 ms | PASS |
| 16:41:37.317 | GET_INFO | `8030000064` | P + `9000` | 34 ms | PASS |
| 16:41:47.354 | GET_INFO after idle without re-VERIFY | `8030000064` | P + `9000` | 44 ms | PASS |
| 16:41:47.400 | Deselect via card manager | `00A4040008A000000003000000` | FCI + `9000` | 29 ms | PASS |
| 16:41:47.430 | Reselect after deselect | `00A4040006F04C49420001` | `9000` | 23 ms | PASS |
| 16:41:47.454 | GET_INFO after deselect | `8030000064` | `6982` | 42 ms | PASS |
| 16:41:47.498 | VERIFY after deselect | `8020000004 [đã che]` | `9000` | 39 ms | PASS |
| 16:41:47.539 | GET_INFO reverified after deselect | `8030000064` | P + `9000` | 40 ms | PASS |
| 16:41:47.693 | SELECT after reset | `00A4040006F04C49420001` | `9000` | 72 ms | PASS |
| 16:41:47.768 | ACTIVE CardID / PIN left 3 | `800400000B` | `010305F1020304050607089000` | 52 ms | PASS |
| 16:41:47.821 | GET_INFO after reset | `8030000064` | `6982` | 41 ms | PASS |
| 16:41:47.863 | VERIFY after reset | `8020000004 [đã che]` | `9000` | 37 ms | PASS |
| 16:41:47.902 | GET_INFO persisted after reset | `8030000064` | P + `9000` | 41 ms | PASS |
| 16:41:47.944 | ACTIVE CardID / PIN left 3 | `800400000B` | `010305F1020304050607089000` | 40 ms | PASS |

- Khoảng nghỉ **10.001 ms** giữ cùng card handle, không giữ transaction PC/SC. GET_INFO sau nghỉ trả 100 byte khớp, SW `9000`, chưa cần VERIFY lại.
- Sau SELECT Applet khác rồi chọn lại LibraryApplet, GET_INFO trả `6982`. Sau VERIFY, đọc hồ sơ khớp. Sau reset qua `disconnect(true)`, reconnect và SELECT, GET_INFO lại trả `6982`, rồi khớp 100 byte sau VERIFY. Reset không làm mất dữ liệu phát hành.
- **Trạng thái cuối ACTIVE**, CardID `F102030405060708`, PIN còn 3 lượt, PUK còn 5 lượt. R-APDU cuối `010305F1020304050607089000`. Probe đóng handle cuối bằng `disconnect(false)` lúc **16:41:47.988 ICT**, exit code 0. Chưa đo trạng thái phiên PIN sau lần đóng cuối này.

### Ghi chú Backend

- Reader đã được trả lại. Thẻ vừa test đã ACTIVE. Lượt ISSUE qua REST cần một thẻ BLANK khác đã được cấp riêng, hoặc phê duyệt thay thế fixture theo quy trình đội. Kiểm BLANK trước ISSUE.
- Giữ cùng handle/basic channel cho VERIFY → GET_INFO. Giải phóng transaction PC/SC trước khoảng chờ giữa thao tác người dùng. Sau reset/deselect, xác thực lại. Nếu mất phản hồi ISSUE, đối soát GET_STATUS và CardID trước khi cân nhắc gửi lại.
- Payload 131 byte đã qua JCIDE/T=1 và profile khớp đủ, nhưng probe không đo số đợt JCRE nhận. Chuỗi đạt trên JCIDE/PCSC và phù hợp với kết quả Oracle trước đó. Không chạy lại bài P0/M1 cũ. Không đổi source, CAP hay Contract.

## Bằng chứng phiên PC/SC trước bản sửa Backend

**Kết quả P0:** Tái hiện `CardException` với nguyên nhân `SCARD_W_RESET_CARD` khi probe Java giữ `beginExclusive()` trong khoảng chờ 30 giây. Lượt đối chứng giữ cùng một card handle và basic channel, không mở transaction PC/SC kéo dài, đạt cả ba lần `GET_STATUS`. **M2 NOT_READY**, do chưa xác minh cấu hình giữ phiên của CardGateway và chưa chạy phát hành trên JCIDE.

## Môi trường và phạm vi

- JCIDE/JAVACOS thực, `jcvm_Default.exe` PID 194048. Reader `JAVACOS Virtual Contact Reader 0`, ATR `3BD01100C0FFB1209F1F07E8`, giao thức `T=1` ở cả hai lượt. AID `F04C49420001` được xác nhận qua SELECT.
- Backend báo đã đóng các Card Session của lượt test Android. Hai probe chạy tuần tự và sử dụng riêng reader trong cửa sổ kiểm thử. Lượt đầu lấy quyền PC/SC độc quyền thành công. Lượt đối chứng thả quyền đó và chỉ giữ card handle, mô phỏng handle sống qua các khoảng idle.
- Đầu vào từ các nhóm gồm Android → HTTP Basic, mở Card Session với JCIDE, SELECT/GET_STATUS BLANK và Android Eject → DELETE session đã PASS. Hai lần lỗi ở GET_STATUS tiếp theo sau 20–37 giây là kết quả nhóm báo. Lượt này chạy trực tiếp Java Smart Card I/O, ngoài Backend/Android.
- Baseline applet `06a9376`. SHA-256 của CAP Debug trên đĩa `098DB322E6B34F65CA07A00B3DB42ED5C97B32CE4D10417BBF97ABF19DCB98ED`. Lượt này dùng VM đang chạy, không reset chủ động, không reinstall, không build lại.

## Kết quả thực tế

Giờ trong bảng là **ICT, UTC+7, ngày 2026-12-03**. Timeout được đo bằng khoảng thời gian chờ có chủ đích 5 giây từ sau GET_STATUS #1 và 30 giây từ sau GET_STATUS #2. Cả hai lượt gọi SELECT `00A4040006F04C49420001` và GET_STATUS `800400000B`. R-APDU ghi đầy đủ, gồm SW cuối.

| Chế độ trong cùng handle | Ca | Bắt đầu (ICT) | Thời gian APDU | R-APDU / lỗi | Kết quả |
|---|---|---:|---:|---|---|
| Exclusive suốt phiên | SELECT | 14:41:02.293 | 51,06 ms | `9000` | PASS |
| Exclusive suốt phiên | GET_STATUS #1 | 14:41:02.363 | 71,86 ms | `00030500000000000000009000` / `9000` | PASS |
| Exclusive suốt phiên | GET_STATUS #2 | 14:41:07.439 | 75,99 ms | `00030500000000000000009000` / `9000` | PASS |
| Exclusive suốt phiên | GET_STATUS #3 | 14:41:37.517 | 3,65 ms | `javax.smartcardio.CardException`, cause `SCARD_W_RESET_CARD` trong `SCardTransmit`. Không có SW. | FAIL |
| Chỉ giữ card handle | SELECT | 14:42:19.503 | 33,15 ms | `9000` | PASS |
| Chỉ giữ card handle | GET_STATUS #1 | 14:42:19.547 | 16,42 ms | `00030500000000000000009000` / `9000` | PASS |
| Chỉ giữ card handle | GET_STATUS #2 | 14:42:24.565 | 34,43 ms | `00030500000000000000009000` / `9000` | PASS |
| Chỉ giữ card handle | GET_STATUS #3 | 14:42:54.602 | 61,21 ms | `00030500000000000000009000` / `9000` | PASS |

Lượt đầu `endExclusive()` báo lỗi sau reset. `disconnect(false)` hoàn tất lúc **14:41:37.542**. Lượt đối chứng cũng `disconnect(false)` thành công lúc **14:42:54.668** và trả exit code 0. Reader đã được trả lại sau hai lượt thử.

## Phân tích lỗi

Lỗi được tái hiện khi Java gọi trực tiếp PC/SC, ở tầng `SCardTransmit`, trước khi nhận SW từ applet. `javap` trên JDK đang dùng xác nhận `Card.beginExclusive()` gọi `SCardBeginTransaction`. Microsoft mô tả Windows có thể reset thẻ khi giữ transaction PC/SC không hoạt động quá ngưỡng 5 giây. Khác biệt quan sát giữa hai lượt phù hợp với cơ chế timeout của transaction Windows. Lượt đối chứng xác nhận JCIDE xử lý được nhiều APDU trên handle sống qua khoảng idle đã đo. Một lần đối chứng chưa chứng minh mọi phiên dài hoặc cấu hình concurrent đều ổn định. [Tài liệu Microsoft về SCardBeginTransaction](https://learn.microsoft.com/en-us/windows/win32/api/winscard/nf-winscard-scardbegintransaction).

Chưa có stack trace gốc và cách giữ exclusive của Backend để kết luận lỗi Android → Backend có cùng nguyên nhân. Chưa quan sát lỗi logic ở `GET_STATUS` trong các APDU đã nhận response.

## Phát hành và trạng thái cuối

| Hạng mục | Kết quả JCIDE/PCSC |
|---|---|
| ISSUE_CARD 131 byte | **NOT_RUN** |
| VERIFY_PIN | **NOT_RUN** |
| GET_INFO 100 byte | **NOT_RUN** |
| Kiểm reset/deselect sau VERIFY | **NOT_RUN** |
| Trạng thái cuối quan sát | **BLANK** `00`, PIN còn 3 lượt, PUK còn 5 lượt, CardID toàn 0, từ GET_STATUS #3 ở lượt đối chứng. |

Điều kiện phát hành yêu cầu Task 1 không có lỗi nghiêm trọng ảnh hưởng phiên và thẻ thử dành riêng được Project Lead cho phép ghi. Thử nghiệm exclusive đã tái hiện reset nên dừng trước lệnh phát hành. Không có payload chứa PIN/PUK hoặc lệnh ghi được gửi trong lượt này.

## Bàn giao Backend Agent

1. Sau khi nhận reader, chạy lại Android REST Card Session hoặc bài test CardGateway với cùng handle, lần lượt GET_STATUS ngay, sau 5 giây, rồi sau 30–37 giây. Ghi thời điểm connect, acquire/release exclusive, transmit, disconnect và chuỗi nguyên nhân của `CardException`, cùng ID phiên đã ẩn thông tin nhạy cảm.
2. Kiểm tra CardSessionManager có giữ `beginExclusive()` qua nhiều HTTP request hay thời gian người dùng chờ không. Nếu có, xem lại phạm vi transaction PC/SC. Giữ lease logic theo reader ở tầng Backend, và giới hạn exclusive vào chuỗi APDU cần chạy liền nhau, giải phóng trong finally. Thử lại cả idle và nhiều request cạnh tranh trước khi chốt sửa.
3. Khi gặp `SCARD_W_RESET_CARD`, coi handle và phiên PIN cũ đã mất hiệu lực. Đóng handle, thiết lập lại kết nối, SELECT và xác thực lại khi cần. Có thể thử lại lệnh đọc an toàn theo chính sách phiên. Nếu lệnh ghi đã gửi mà mất response, đối soát GET_STATUS/CardID trước khi cân nhắc gửi lại ISSUE. [Tài liệu Microsoft về SCardEndTransaction](https://learn.microsoft.com/en-us/windows/win32/api/winscard/nf-winscard-scardendtransaction).
4. Sau khi kiểm chứng CardGateway giữ phiên ổn định, bàn giao lại reader cùng một instance BLANK riêng được phép phát hành và reset/deselect. Chạy ISSUE → ACTIVE đúng CardID → VERIFY → GET_INFO đúng 100 byte, rồi xác minh vòng đời phiên trên JCIDE.

**File source thay đổi:** không có. Chỉ thêm báo cáo này. Contract và tám INS còn thiếu giữ nguyên.
