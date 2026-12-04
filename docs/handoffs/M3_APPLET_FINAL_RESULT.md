# M3 Applet Final Result

**READY để tham gia buổi nghiệm thu M3 có kiểm soát.** Bốn handler `UNBLOCK (2C)`, `SET_INFO (31)`, `SET_PHOTO (33)` và `GET_PHOTO (32)` đạt Oracle Simulator. Không phát hiện lỗi chức năng cần sửa Applet trong phạm vi này. **Chưa chạy bốn lệnh qua Android → Spring Boot → PC/SC → JCIDE trong lượt này.** Project Lead sẽ tổ chức lượt nghiệm thu 9/9.

## 1. Phạm vi và những gì đã hoàn thành

- Đối chiếu `PinManager.unblock`, `ProfileStore.setInfo`, `PhotoStore.setPhoto/getPhoto` và guard trong `LibraryApplet` với APDU Contract v1.0. Đã đọc Master Spec v1.0 và bản v1.1 trong repo Backend, REST Contract CURRENT và M2 APPROVED. `REST_API_CONTRACT_M3.md` chưa có trong bản Backend local tại thời điểm kiểm tra.
- Build từ source hiện có với JAVACOS Java Card API **2.2.2**, Java source/target 1.7, converter FTSAFE ft222 v1.3. Converter 0 lỗi/0 cảnh báo, javac có một cảnh báo bootstrap class path. Thực hiện bộ kiểm thử trên cả CAP Debug hiện tại và CAP rebuild, cùng một bộ fault injection trên bản sao tạm.
- Applet vẫn có **9/17 INS handler**. CHANGE_PIN đã được Project Lead báo demo thành công và không thay đổi. Tám INS ngoài phạm vi giữ nguyên. Không thay đổi source Applet, AID, schema, APDU hoặc REST Contract.

## 2. Mapping REST → APDU và Status Word

Endpoint dùng prefix `/api/v1/card-sessions/{id}`. Các HTTP DTO, envelope, mã lỗi và media type do Backend công bố trong REST Contract M3. Bảng dưới mô tả phần Applet đã đối chiếu.

| REST | APDU và layout | SW và vòng đời phiên |
|---|---|---|
| POST `/unblock` | `80 2C 00 00 [Lc] [PUK8][newLen1][newPIN 4–6]`. Lc 13–15 byte, PUK ASCII tại offset 0–7, newLen ở 8, PIN mới từ 9. | `9000` không data và clear phiên PIN. Sai PUK: `63C4` → `63C1`, lần sai cuối `6983`, state `03`. PIN blocked vẫn nhận UNBLOCK. `6700` khi Lc/nested length sai, `6A80` khi định dạng sai, `6985` khi BLANK. |
| PATCH `/profile` | `80 31 00 00 54 [name UTF‑8 48][dob BCD 4][class UTF‑8 32]`. Ghi 84 byte vào profile offsets 12–95. Kiểm lại bằng `80 30 00 00 64`. | `9000` và giữ phiên. `6982` khi chưa VERIFY. `6700` khi sai Lc. `6A86` khi header sai trên phiên hợp lệ. MSSV, expiry và CardID giữ nguyên. |
| PUT `/photo` | `80 33 [index BE2] [Lc] [chunk]`. Ghép toàn bộ `[imgLen BE2][JPEG]` trước khi chia. Mỗi khối 240 byte, trừ khối cuối. Index 0–12, chỉ khối 0 có prefix. | `9000` cho từng khối đã commit, giữ phiên. `6985` nếu thiếu/sai thứ tự; `6700` nếu thiếu prefix hoặc độ dài khối sai; `6A80` nếu ảnh dài 0; `6A84` nếu ảnh >3072; `6A86` nếu index sai; `6982` trước VERIFY. |
| GET `/photo` | `80 32 [index BE2] F0`. Đọc khối 0, parse kích thước, đọc số khối cần thiết và cắt prefix. | `9000` với data tối đa 240 byte mỗi khối, giữ phiên. `6A88` khi chưa có ảnh hoặc upload chưa hoàn tất; `6A86` nếu index ngoài giới hạn hoặc ngoài ảnh; `6982` trước VERIFY. |

Với JPEG 3072 byte, logical payload là 3074 byte, gồm **12 khối 240 byte và khối cuối 194 byte**. Giữ một lease và basic channel cho cả upload/readback. Kiểm từng SW và độ dài, so tổng JPEG với prefix. Applet lưu byte theo Contract và áp giới hạn kích thước. Backend xác thực JPEG và mã hóa UTF‑8 theo byte. So sánh byte round-trip trong test chứng minh dữ liệu truyền đúng; mã hóa CBC hiện tại không có MAC xác thực nội dung.

## 3. Test PASS / FAIL / SKIP

| Lượt kiểm | CAP / môi trường | Kết quả |
|---|---|---|
| Bộ chính, CAP Debug trên đĩa | Oracle Java Card Simulator v26.0, socket T=1, port 19031 | **136 APDU + 2 reset PASS**, 0 FAIL |
| Bộ chính, CAP rebuild từ source | Oracle riêng, port 19032 | **136 APDU + 2 reset PASS**, 0 FAIL |
| Rollback trước commit | CAP có chèn exception chỉ ở bản sao tạm, Oracle riêng, port 19033 | **40 APDU + 4 reset PASS**, 0 FAIL |
| UNBLOCK khi đang có phiên PIN | CAP Debug, Oracle riêng, port 19034 | **14 APDU PASS**, 0 FAIL |
| Fixture ảnh | Java ImageIO decode JPEG giả 1×1 ở 137, 238, 239, 240, 241, 500, 501, 600 và 3072 byte | **9/9 PASS**. Ca 1 byte là test framing, không dùng như JPEG. |
| Bốn INS trên JCIDE/PCSC, REST và Android E2E; cắt nguồn giữa commit; commit capacity target | Chờ cửa sổ do Project Lead cấp | **SKIP / NOT_RUN** |

Các lượt Oracle dùng CAP thực thi APDU, có so SW và byte response. Chúng chạy ngoài JCIDE/PCSC, không dùng Fake CardGateway, REST, MySQL hay Android. Các image fixture và test runner ở thư mục tạm, không đưa mã PIN/PUK vào báo cáo.

### Các hành vi thực tế

| Nhóm ca | Expected và actual trên Oracle |
|---|---|
| UNBLOCK PUK và PIN | PIN sai ba lần sinh `63C2`, `63C1`, `6983`; state `02`. PUK sai giảm lượt; PUK đúng mở khóa về ACTIVE, khôi phục số lượt thử. PIN cũ bị từ chối và PIN mới mở được profile đủ 100 byte. Trên fixture đã VERIFY, UNBLOCK thành công làm GET_INFO và GET_PHOTO trả `6982` cho tới VERIFY mới. Profile và ảnh đọc lại khớp. |
| PUK hết lượt | Năm lần sai trên fixture riêng: `63C4`, `63C3`, `63C2`, `63C1`, `6983`. GET_STATUS trả state `03` và PUK 0; PUK đúng sau đó vẫn được từ chối `6983`. Input sai cấu trúc hoặc sai ký tự không tiêu lượt. |
| SET_INFO | 83/85 byte bị từ chối `6700`, dữ liệu cũ giữ nguyên. Payload 84 byte chứa UTF‑8 nhiều byte trả `9000`. GET_INFO giữ MSSV, expiry và đúng 100 byte sau commit, CardID giữ nguyên, hồ sơ tồn tại sau reset. |
| Photo framing và bất hợp lệ | Đọc/ghi 1 byte framing, JPEG 137 byte, biên 238–241 và JPEG 3072 byte so trùng từng byte. 3073 byte trả `6A84`, ảnh rỗng `6A80`, chunk sai chiều dài `6700`, index sai `6A86`, skip chunk `6985`. Yêu cầu quá cỡ không vô hiệu hóa ảnh đã hoàn chỉnh. |
| Photo gián đoạn và PIN session | Sau khi thay ảnh và đã commit khối 0, GET_PHOTO trả `6A88` tới khi hoàn tất. Reset/deselect xóa xác thực và tiến độ upload. Sau VERIFY lại, nối tiếp khối cũ trả `6985`; bắt đầu lại từ khối 0 hoàn tất. JPEG 3072 đã commit đủ vẫn đọc trùng sau reset. |
| Rollback SET_INFO và UNBLOCK | Chèn `6F00` sau các ghi persistent ngay trước commit. Sau reset, profile cũ trùng đủ 100 byte. Với UNBLOCK, PIN định cập nhật bị từ chối và PIN cũ vẫn mở được DEK, profile và ảnh. |
| Rollback ảnh | Fault trước commit ở khối 0 bảo toàn ảnh cũ. Fault ở khối sau khi khối 0 đã commit khiến ảnh cũ không còn đọc được, ảnh dở trả `6A88`, lần upload mới bắt đầu từ khối 0. Kết quả này kiểm tính nguyên tử từng APDU. Không có rollback toàn bộ upload nhiều APDU. |

## 4. Rủi ro, UNKNOWN và đối soát Backend

- Trước mỗi lệnh ghi, Backend xác thực role, session owner, lease và CardUID chip khớp bản ghi MySQL. Card session logic cần phân biệt với transaction PC/SC. Giữ exclusive trong đợt APDU ngắn, trả trước khi idle. M3 chưa thử kernel reset, commit capacity hay APDU nhận nhiều đợt cưỡng bức trên JCIDE.
- **SET_INFO:** lưu dữ liệu dự kiến và định danh operation đã duyệt; dùng GET_INFO trên đúng CardUID để đối soát cả profile sau khi có cam kết chip hoặc khi timeout. Chỉ xác nhận MySQL đã đồng bộ khi applet và dữ liệu dự kiến khớp. Ghi `UNKNOWN` khi có thể đã gửi APDU mà không nhận SW hoặc không chứng minh được trạng thái. Không tự retry PATCH.
- **SET_PHOTO:** khối 0 commit làm mất hiệu lực ảnh cũ ngay cả khi lỗi xảy ra ở khối sau. Chỉ báo hoàn tất khi tất cả chunk thành công, độ dài/byte readback khớp theo quy trình Backend. Sau lỗi không rõ kết quả, `6A88` chỉ cho biết ảnh vắng hoặc đang dở. Không suy ra ảnh cũ còn hoặc tự retry PUT. Sau đối soát và quyết định phục hồi có chủ đích, upload từ khối 0.
- **UNBLOCK:** `9000` kết thúc phiên PIN. Giữ nguyên mapping `63Cx` với lượt còn lại, dùng GET_STATUS để phân biệt PIN blocked và destroyed trước các quyết định tiếp theo. Nếu timeout sau khi gửi, trạng thái ACTIVE riêng lẻ không chứng minh PIN mới đã áp dụng. Bảo toàn journal, yêu cầu VERIFY có chủ đích theo quy trình đã duyệt, tránh thử PIN/PUK tự động. Đường last‑PUK decrement và ghi latch destroyed chưa có bằng chứng fault vật lý trên JCIDE.
- Rollback Oracle chứng minh hành vi lỗi trước commit trên bản chèn thử. Ghi chip và ghi MySQL vẫn là hai ranh giới commit. Cần kiểm lỗi transport sau commit và xử lý UNKNOWN bằng đối soát, không coi mọi lỗi là rollback chip.

## 5. Điều kiện nghiệm thu thực tế

1. Backend công bố REST Contract M3 gồm DTO, envelope, mapping SW/UNKNOWN và format JPEG. Android xác nhận cùng bản contract. Project Lead xác nhận owner reader, đúng `JAVACOS Virtual Contact Reader 0`, CAP/AID `F04C49420001` và dữ liệu khởi điểm.
2. Kiểm CardUID chip và mapping MySQL trước thao tác. Dùng fixture riêng được cấp quyền cho khóa PIN, sai PUK và destroyed. Thẻ demo `82335DBD1E26390E` / `cards.id=2` / `M2DEMO02` không được dùng cho ca phá trạng thái. Bất kỳ ghi demo hợp lệ cũng cần bàn giao của Lead.
3. Chạy UNBLOCK đúng PUK → GET_INFO chưa VERIFY trả lỗi → VERIFY PIN mới → GET_INFO. Chạy SET_INFO → GET_INFO/đối soát MySQL mà MSSV, expiry và CardUID khớp. Chạy PUT/GET JPEG nhỏ và nhiều chunk gần 3072 byte, kiểm hiển thị và byte readback. Ca lỗi và UNKNOWN chạy trên fixture tách biệt.
4. Ghi kết quả Java PC/SC, Backend REST, Android và MySQL theo từng tầng. Lượt nghiệm thu thực phải có evidence cho đủ 9 APDU; kết quả Oracle ở đây là điều kiện đầu vào.

## 6. Git và phạm vi thay đổi

Nhánh `main`, HEAD `6e330a9`, tracking `origin/main` đồng bộ tại lúc kiểm tra. Working tree đã có các artifact JCIDE local và báo cáo CHANGE_PIN trước đó. Lượt này chỉ thêm báo cáo tổng hợp này, chưa commit/push. CAP Debug kiểm thử SHA-256 `643CC9696A66CFA2D75C957DC747F8D71DECB15CF2564A21B27790CFC8E386A3`; CAP rebuild `B1562780B7D2ABFDC6F97E2B764F88AC902B723B7FB2B24D4578FCB2B0C7BD04`; CAP fault `0E67B3E3D43221F25BFC67F1AB659B4872F27303595F1CC05FC8F97F4D8D27C4`. Không mở reader, Terminate/Run, phát hành hoặc ghi MySQL. Repository Backend/Android chỉ đọc tài liệu được tham chiếu.

[Báo cáo CHANGE_PIN](M3_APPLET_CHANGE_PIN_READINESS.md) · [Handoff JCIDE trước đó](M1_APPLET_JCIDE_ISSUE_RESULT.md).
