# Kết quả Milestone M0 và M1 Smart Library Applet

**M0 PASS. M1 NOT READY trên JCIDE/PCSC.** Baseline local, build và Oracle suite đã hoàn tất. Lượt ghi JCIDE có trạng thái **NOT_RUN** vì chưa xác nhận Backend đã trả reader, thẻ BLANK đã dành riêng và Project Lead cho phép phát hành. Applet có 9 handler và giữ nguyên phạm vi Contract v1.0.

## M0 Source và CAP baseline

| Hạng mục | Kết quả |
|---|---|
| Local commit | `06a93768e1afdcbb842f6e0f92cb342d9d7ab5ce` — Preserve Smart Library applet Phase A baseline |
| Nội dung commit | Source Phase A, CAP/JCA Debug, tài liệu và probe PC/SC |
| Working tree ngoài baseline | Giữ nguyên `.classpath` theo máy, class files sinh bởi JCIDE và các bản cập nhật kết quả M1. Baseline chỉ ở local. |
| Build | JAVACOS Java Card API **2.2.2**, javac 11.0.9 với source/target 1.7, FTSAFE ft222 converter v1.3. Biên dịch thành công với một cảnh báo bootstrap class path. Converter 0 lỗi, 0 cảnh báo. |
| CAP Debug trong baseline | SHA-256 `098DB322E6B34F65CA07A00B3DB42ED5C97B32CE4D10417BBF97ABF19DCB98ED` |
| CAP rebuild trong thư mục tạm | SHA-256 `1822B2DE5276CD0B5B56ABE3D7BE7E0E767D00153D59A1A295AD946F15739175`. So byte component CAP qua SHA-256 từng entry đạt 11/11 với CAP Debug. |
| Oracle Simulator v26.0 | Build mới được nạp vào instance riêng qua socket T=1. **101 APDU + 1 reset PASS, 0 FAIL.** |

Không phát hiện lỗi source mới trong lượt build và Oracle. AID, Contract và 8 INS còn thiếu giữ nguyên.

## M1 Đối chiếu phát hành

- `ISSUE_CARD` là short APDU case 3 `80 01 00 00 83 [131 byte]`. CardID ở offset 0, dài 8 byte. PIN length tại offset 8, giá trị 4–6. PIN slot ở 9–14, đệm còn lại bằng `00`. PUK đúng 8 chữ số ASCII ở 15–22. Policy 8 byte ở 23–30, mặc định `050E07D00000C350`. Profile 100 byte tại 31–130.
- Profile có offset nội bộ 0/12/60/64/96 cho MSSV ASCII 12 byte, họ tên UTF-8 48 byte, ngày sinh BCD 4 byte, lớp/khoa UTF-8 32 byte và ngày hết hạn BCD 4 byte. Đệm văn bản bằng `00`, giới hạn UTF-8 theo byte.
- `GET_STATUS` dùng `80 04 00 00 0B`, trả state, lượt PIN, lượt PUK và CardID 8 byte, tổng 11 byte trước SW. ISSUE thành công trả `9000` và GET_STATUS cần trả state `01` cùng CardID đã gửi. `VERIFY_PIN` trả `9000` khi đúng, dùng cùng handle/kênh để `GET_INFO` với `Le=64` hex trả đúng 100 byte trước SW.
- Source nhận qua `setIncomingAndReceive` và `receiveBytes`, kiểm Lc thực/offset, rồi mới parse và cập nhật persistent trong transaction. Oracle chứng minh payload 131 byte đã đi qua và profile khớp toàn bộ. Nhánh phân đoạn cưỡng bức và commit capacity trên JCIDE chưa có bằng chứng.

## Ma trận kết quả thực thi

| Ca | APDU hoặc thao tác đã che | Oracle trong lượt này | JCIDE/PCSC M1 |
|---|---|---|---|
| SELECT | `00A4040006F04C49420001` | `9000` PASS | NOT_RUN lượt này. Có PASS trước đó. |
| GET_STATUS BLANK | `800400000B` | `00030500000000000000009000` PASS | NOT_RUN lượt này. Có PASS trước đó. |
| ISSUE hợp lệ | `8001000083 [payload đã che]` | `9000` PASS | **NOT_RUN** |
| GET_STATUS ACTIVE | `800400000B` | `01030501020304050607089000` PASS, CardID Oracle `0102030405060708` | NOT_RUN |
| VERIFY hợp lệ | `80200000 [Lc] [đã che]` | `9000` PASS | NOT_RUN |
| GET_INFO | `8030000064` | 100 byte khớp fixture, SW `9000` PASS | NOT_RUN |
| Deselect/reset | SELECT lại rồi GET_INFO trước và sau VERIFY | `6982` trước VERIFY, sau VERIFY lại trả profile khớp và `9000` PASS | NOT_RUN |
| Ca lỗi | Lc sai, padding sai, phát hành trùng, PIN lỗi | `6700`, `6A80`, `6985`, `63Cx`/ `6983` theo ca PASS | NOT_RUN |

Thời gian từng ca trên JCIDE chưa có vì các ca ở trên chưa chạy trong M1. Probe đã được biên dịch trong thư mục tạm. Khi chạy, probe ghi thời gian từng APDU, phản hồi thực và che dữ liệu chứa PIN/PUK.

## JCIDE và tương thích Backend

- Kết quả lịch sử của Java host xác nhận reader `JAVACOS Virtual Contact Reader 0`, ATR `3BD01100C0FFB1209F1F07E8`, T=1, SELECT `9000` và GET_STATUS BLANK `00030500000000000000009000`. Backend báo **8 Simulator opt-in tests của REST Card Session đã PASS thật**. Chưa có log chi tiết trong workspace Applet để quy kết các REST test đó cho ISSUE, VERIFY hoặc GET_INFO.
- Kiểm tra tiến trình thấy JCIDE và JCVM của phiên đã thử trước đó còn chạy. CAP Debug trên đĩa khớp bản rebuild ở cấp component. Trước phát hành vẫn phải xác nhận đúng solution/CAP/AID đang nạp và đọc BLANK ngay trên exclusive handle. Không suy ra trạng thái hiện tại từ kết quả lịch sử.
- Backend bàn giao đúng reader/slot, đóng mọi card handle và ngừng job đang truy cập reader. Cần chỉ định thẻ riêng và xác nhận quyền ghi/reset phiên trên thẻ đó. Sau bàn giao, probe lấy quyền truy cập độc quyền qua PC/SC trước SELECT, kiểm BLANK, thực hiện chuỗi và ghi trạng thái cuối. Deselect/reset phục vụ kiểm thử phiên, giữ dữ liệu phát hành đã commit.
- Backend giữ cùng handle/basic channel cho VERIFY → GET_INFO. Sau reset/deselect phải VERIFY lại. Khi timeout sau ISSUE, hỏi GET_STATUS và so CardID trước khi gửi lại. Đo 131 byte trên JCIDE/T=1, xác nhận Le/SW và khả năng phân đoạn khi transport cung cấp nhiều chunk. Oracle dùng socket loopback, chưa chứng minh các đặc tính tương ứng qua PC/SC.

## Điều kiện để chuyển READY

1. Lead xác nhận dedicated BLANK, quyền ghi, quyền reset phiên và cửa sổ exclusive, Backend xác nhận đã đóng handle.
2. Đối chiếu solution `TheThuVien`, Debug CAP và instance AID `F04C49420001`. Trên exclusive handle, SELECT và GET_STATUS phải thành công, state phải BLANK.
3. Nhận `9000` từ ISSUE 131 byte, xác nhận state ACTIVE/CardID, VERIFY `9000` và GET_INFO khớp 100 byte. Kiểm reset/deselect, kết quả lỗi và ghi log đã che bí mật. CardGateway chạy lại chuỗi theo quyền sở hữu do Backend quản lý.

Các quyết định còn mở gồm cách cấp CardID/PIN/PUK, phân bổ thẻ ảo độc lập và quy trình xử lý timeout/mất phản hồi. Bằng chứng phân đoạn cưỡng bức và commit capacity cần kế hoạch đo trên runtime đích. Không cần đổi APDU Contract để chạy smoke test M1.

[Tình trạng triển khai](../APPLET_IMPLEMENTATION_STATUS.md) · [Báo cáo ISSUE_CARD](../APPLET_ISSUE_CARD_TEST_REPORT.md) · [Kết quả PC/SC](../APPLET_PCSC_CONNECTION.md)
