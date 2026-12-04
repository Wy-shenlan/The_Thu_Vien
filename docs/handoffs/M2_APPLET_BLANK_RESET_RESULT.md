# M2 Kết quả khởi tạo thẻ BLANK trên JCIDE

**PASS · ACTIVE → BLANK đã được xác nhận qua Java PC/SC.** Project Lead phê duyệt bỏ trạng thái fixture ACTIVE `F102030405060708`. Đã chạy đúng một lượt **Terminate → Run** trên **TheThuVien / Debug / JAVACOS**. Reader đã được giải phóng. Backend có thể nhận bàn giao thẻ BLANK cho lượt REST ISSUE được cấp quyền.

## Bàn giao và kiểm tra trước thao tác

- Kết quả bàn giao trước đó ghi Backend và Android đã đóng Card Session. Ngay trước Terminate, WinSCard mở được `JAVACOS Virtual Contact Reader 0` ở chế độ EXCLUSIVE, protocol mask 2 (T=1), rồi đóng bằng `LEAVE_CARD`. Không có handle PC/SC xung đột tại phép đo.
- Cửa sổ JCIDE hiển thị project **TheThuVien**, Chip Pack **JAVACOS**, Build Config **Debug**. JCIDE 7.3.0.0 PID 58444, JCVM Standard 3.0.5 PID cũ 194048. Package `F04C494200`, instance AID `F04C49420001`. Java Card API build 2.2.2.
- CAP Debug trước Run có SHA-256 `098DB322E6B34F65CA07A00B3DB42ED5C97B32CE4D10417BBF97ABF19DCB98ED`, khớp baseline `06a9376`.

## Một lần Terminate và một lần Run

Ngày 2026-12-03, giờ ICT UTC+7.

| Sự kiện | Giờ | Bằng chứng |
|---|---:|---|
| Gửi lệnh Terminate một lần | 21:02:03.407 | Lệnh menu Debug → Terminate của JCIDE |
| JCVM cũ dừng | 21:02:03.556 | PID 194048 đã thoát, cửa sổ JCIDE giữ nguyên |
| Gửi lệnh Run một lần | 21:02:03.633 | Lệnh menu Debug → Run cho TheThuVien |
| JCVM mới chạy | 21:02:10.107 | PID 219884 |

**Cài tự động đã xác nhận bằng kết quả thực tế.** DebugShell phiên mới có mục tải CAP, Output ghi converter Java Card 2.2.2 hoàn tất với 0 lỗi và 0 cảnh báo, và SELECT thành công trên VM mới ngay sau Run. Không có lượt cài thủ công. CAP archive sau Run có SHA-256 `BDD6801F724A3A8730DBD088AE1605C4D5873451386B5BC7B8C1F0E17A77F72C`. Cả **11 component CAP** đều khớp từng byte với build baseline đã xác nhận. Hash archive thay đổi sau build tự động.

## R-APDU thực tế trước và sau

Hai lượt probe cùng thấy reader `JAVACOS Virtual Contact Reader 0`, ATR `3BD01100C0FFB1209F1F07E8`, protocol `T=1`. GET_STATUS được parse thành 11 byte data và 2 byte SW.

| Ca | C-APDU | R-APDU trước | R-APDU sau | SW |
|---|---|---|---|---|
| SELECT | `00A4040006F04C49420001` | `9000` | `9000` | `9000` cả hai |
| GET_STATUS | `800400000B` | `010305F1020304050607089000` | `00030500000000000000009000` | `9000` cả hai |

Trước Terminate, state `01` ACTIVE, CardID `F102030405060708`. Sau Run, state `00` **BLANK**, PIN còn **3** lượt, PUK còn **5** lượt và CardID `0000000000000000`. Kết quả này xác nhận một lần chuyển ACTIVE → BLANK trên đúng cấu hình demo. Probe đóng handle sau khi đọc trạng thái bằng `disconnect(false)`, exit code 0, giữ phiên JCIDE mới chạy.

## Handoff Backend

- Reader đã trả. Nhận lease, SELECT AID `F04C49420001` và xác nhận lại đúng R-APDU BLANK `00030500000000000000009000` trên handle sẽ dùng cho REST ISSUE.
- Kiểm đúng DB demo/baseline, chuẩn bị CardID fixture mới và quyền phát hành. Đối chiếu ACTIVE/CardID sau ISSUE. Nếu mất response, đối soát bằng GET_STATUS trước khi cân nhắc gửi lại.
- Lượt này không gửi ISSUE_CARD, không reinstall, không xóa package bằng tay, không reset thêm và không sửa MySQL. JCIDE tự build trong bước Run. Không sửa source Java Card hay APDU Contract.

[Kế hoạch demo một thẻ](M2_APPLET_SINGLE_CARD_BLANK_PLAN.md) · [Vector Backend](M2_APPLET_TEST_CARD_HANDOFF.md).
