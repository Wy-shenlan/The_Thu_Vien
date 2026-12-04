# M3-PIN-A1 · CHANGE_PIN readiness audit

**READY để chạy bài E2E có kiểm soát trên thẻ thử dành riêng.** Handler hiện tại khớp Contract v1.0 cho luồng đổi PIN và chưa có bằng chứng cần sửa Applet trước bài thử. Source review, hai lượt Oracle trên CAP không chèn lỗi và kiểm rollback Oracle đều đạt. **CHANGE_PIN qua JCIDE/PCSC và Android → Backend → PC/SC → JCIDE chưa chạy trong lượt audit.** Thẻ demo và phiên JCIDE hiện tại được giữ nguyên.

## Contract và handler

AID `F04C49420001`, short APDU case 3, `CLA=80`, `INS=24`, `P1=P2=00`, không có Le.

```text
80 24 00 00 [Lc] [oldLen:1] [oldPIN:4–6] [newLen:1] [newPIN:4–6]
Lc = 2 + oldLen + newLen = 10–14 byte (0A–0E hex)
```

PIN là chuỗi chữ số ASCII, gồm cả số 0 đầu nếu có. Offset tính từ đầu Data. `oldLen` ở 0, `oldPIN` ở 1, `newLen` ở `1 + oldLen`, `newPIN` ở `2 + oldLen`. Thành công trả response data rỗng và SW `9000`. Đây là format Contract v1.0 tại `C:\Users\Acer\Downloads\APDU_CONTRACT_SmartLibrary_v1.0.md`.

- Dispatcher kiểm CLA, destroyed và P1/P2 trước khi gọi handler. `changePin` gọi `requireActive()` và `requireVerified()` trước khi đọc payload. Cần **VERIFY_PIN thành công trước trên cùng phiên applet**. `readData()` kiểm Lc thật, offset và từng đoạn nhận. Handler kiểm độ dài trường trước khi dùng, sau đó kiểm cả hai chuỗi PIN và từ chối trùng. [LibraryApplet.java](../../TheThuVien/TheThuVien/src/library/LibraryApplet.java) · [PinManager.java](../../TheThuVien/TheThuVien/src/library/PinManager.java).
- Handler kiểm lại PIN cũ bằng `OwnerPIN.check`. Sai PIN cũ hợp lệ về định dạng làm giảm lượt và kết thúc phiên. Đúng thì bắt đầu transaction, bọc lại **cùng DEK** với salt và KEK theo PIN mới, cập nhật OwnerPIN rồi commit. Các ghi persistent của bọc khóa dùng `Util.arrayCopy`. Profile ciphertext không bị viết lại trong lệnh này. [KeyManager.java](../../TheThuVien/TheThuVien/src/library/KeyManager.java).
- `OwnerPIN.update` thay PIN và bỏ cờ xác thực. Sau commit, handler tự `pin.check` với PIN vừa lưu để khôi phục cờ. DEK transient vẫn có sẵn, nên **GET_INFO ngay sau CHANGE_PIN trên cùng phiên trả hồ sơ, không cần VERIFY lại**. Sau deselect/reset, cần VERIFY bằng PIN mới.

## Status Word hiện tại

| Ca | SW | Bằng chứng |
|---|---|---|
| Đổi thành công | `9000`, không có data | Oracle, các cặp độ dài 4→6, 6→6, 6→4 |
| Chưa VERIFY, thẻ ACTIVE | `6982` | Oracle |
| PIN cũ đúng định dạng nhưng sai | `63Cx`, x là lượt còn lại, đồng thời mất xác thực | Oracle thấy `63C2`, sau đó GET_INFO `6982`. Source `failPin()` trả `6983` nếu lượt đã về 0. |
| PIN mới chứa ký tự sai hoặc độ dài khai báo ngoài 4–6 với cấu trúc/Lc vẫn hợp lệ | `6A80` | Oracle, cả hai trường hợp |
| PIN mới trùng PIN cũ | `6A80` | Oracle, lượt thử và hồ sơ giữ nguyên |
| Lc sai hoặc chiều dài bên trong không khớp | `6700` | Oracle |
| P1/P2 sai | `6A86` | Oracle cho P1 khác 0 |
| Thẻ đã khóa PIN, gọi thẳng CHANGE_PIN với header đúng | `6982` | Oracle. State báo `02`, cờ VERIFY đã mất nên bị chặn trước khi so PIN. VERIFY_PIN với payload hợp lệ trên thẻ khóa trả `6983`. |
| Thẻ destroyed, gọi CHANGE_PIN với CLA đúng | `6983` | Static review của dispatcher, chưa thử riêng với INS 24 |
| Thẻ BLANK | `6985` | Static review của `requireActive()` |

Contract mô tả `6983` cho PIN blocked/destroyed nói chung và yêu cầu VERIFY trước CHANGE_PIN. Nếu Backend cần hiển thị “thẻ khóa”, lấy lỗi từ VERIFY hoặc state `02/03` từ GET_STATUS. Không gộp `6982` của CHANGE_PIN thành PIN sai. Nếu Project Lead muốn CHANGE_PIN trả `6983` trực tiếp khi PIN blocked, cần chốt mapping trước khi thay đổi.

## Bằng chứng Oracle và rollback

Bộ vector M1 đã có CHANGE_PIN thành công, Lc ngắn, chiều dài lồng sai, và GET_INFO sau đổi. Audit bổ sung ca biên và kiểm chứng sau reset/deselect, chỉ với fixture giả trên Oracle riêng. Không ghi giá trị PIN/PUK. [Bộ vector M1](../APPLET_INTEGRATION_READINESS.md).

| Lượt chạy Oracle Java Card Simulator v26.0, socket T=1 | Kết quả |
|---|---|
| CAP Debug hiện tại, cổng 19028 | **36 APDU + 1 reset PASS**. Xác thực trước đổi, từ chối request sai, PIN cũ sai mất phiên, các ca đổi độ dài, đọc đủ 100 byte ngay sau đổi, PIN trước đó bị từ chối, PIN mới dùng được sau reset, locked mapping. |
| CAP rebuild từ source hiện tại, cổng 19030 | **36 APDU + 1 reset PASS**, cùng vector và expected SW/data. |
| CAP thử riêng, cổng 19029, chèn exception trước commit | **15 APDU + 2 reset PASS**. Hai ca tiêm `6F00` lần lượt ngay sau bọc DEK và sau `OwnerPIN.update`. Sau mỗi lỗi, reset, SELECT, PIN định ghi bị từ chối `63C2`, PIN ban đầu VERIFY `9000` và GET_INFO khớp đủ 100 byte. Một lượt CHANGE_PIN bình thường sau hai ca lỗi vẫn thành công. |

CAP chèn lỗi được build từ bản sao tạm, không dùng cho demo. Test xác nhận rollback Oracle khi handler thoát do exception trước commit, gồm PIN và khả năng giải bọc DEK sau reset. **Chưa thử mất điện giữa các bước commit hoặc giới hạn commit capacity trên JCIDE.** Nếu response mất sau commit, PIN mới có thể đã có hiệu lực dù Backend không nhận được `9000`.

Vector có thể dựng lại bằng bốn mã ASCII giả khác nhau dài lần lượt 4, 6, 6 và 4 byte, giữ kín giá trị trong test runner. Chạy SELECT → ISSUE fixture → CHANGE trước VERIFY (`6982`) → VERIFY → CHANGE hợp lệ → GET_INFO cùng phiên → deselect → VERIFY PIN trước đó (`63C2`) → VERIFY PIN mới → GET_INFO. Sau đó reset và đo lại `6982` trước VERIFY, PIN mới đúng và 100 byte giữ nguyên. Dành thẻ Oracle riêng cho chuỗi làm hết lượt.

## Backend và điều kiện chạy JCIDE

1. Serialize old/new PIN từ chuỗi ASCII, kiểm cả chiều dài ngoài và bên trong, giữ số 0 đầu. Tắt log REST/APDU payload chứa bí mật, chỉ ghi header, Lc, SW, thời gian và kết quả đo.
2. Xác nhận reader lease, CardID và đúng applet. Giữ **cùng card handle, basic channel và phiên SELECT** cho VERIFY → CHANGE → GET_INFO. Serialize chuỗi và tránh SELECT khác, Eject, reconnect hoặc đổi handle chen giữa. Nếu VERIFY thất bại, dừng trước CHANGE. Nếu giữ exclusive PC/SC, chỉ giữ trong đợt APDU liền nhau và thả trước idle HTTP/người dùng.
3. Khi mất kết nối sau lúc gửi CHANGE, ghi kết quả chưa xác định và không tự retry bằng PIN cũ. Sau reset/deselect hoặc `SCARD_W_RESET_CARD`, mở phiên mới và xác thực theo trạng thái đã đối soát. Tránh thử tuần tự PIN cũ/mới tự động vì làm giảm lượt.
4. Trước E2E cần thẻ thử dành riêng được phép đổi PIN, xác nhận Backend/Android đã trả reader trước khi bắt đầu, kiểm CAP/AID và phân công thao tác JCIDE. Trên thẻ được cấp, xác minh `VERIFY → CHANGE → GET_INFO`, rồi deselect/reset, VERIFY PIN mới và so hồ sơ. Các ca cố ý sai PIN/khóa chỉ chạy trên fixture được cấp riêng cho ca đó. Ghi tách kết quả Java PC/SC trực tiếp, CardGateway, REST và Android E2E.

## Git và build

- HEAD `6e330a9` trên `main`, đồng bộ với `origin/main` theo tracking local. Không có diff source applet. Working tree đã có thay đổi local ở `.classpath`, file `.class` và CAP/JCA Debug do JCIDE sinh.
- CAP Debug test SHA-256 `47BE52CA6D0049BFEA60981D8909EF0204D8F7BBCA77F6CA35EA3A29B934E057`. CAP rebuild source SHA-256 `285726B94979A716143A3F16354774467C84C0FEA86D54B4A318A616212A439A`. Rebuild khớp component với rebuild M1. CAP Debug hiện có khác component với rebuild, nên đã chạy cùng bộ vector trên cả hai. So sánh JCA thấy các khác biệt sinh mã điều khiển như bố trí vòng lặp và finally. Giữ riêng hash CAP dùng cho bài JCIDE sau.
- Build Java Card API 2.2.2, javac source/target 1.7 có một cảnh báo bootstrap và FTSAFE ft222 v1.3 có 0 lỗi, 0 cảnh báo cho cả hai build tạm. Thay đổi duy nhất trong repo là báo cáo audit này, chưa commit. Không Terminate/Run JCIDE, kết nối Virtual Reader hoặc ghi lên thẻ demo.
