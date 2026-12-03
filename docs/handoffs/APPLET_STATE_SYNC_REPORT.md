# Báo cáo đồng bộ trạng thái Smart Library Applet

**Mốc rà soát 2026-12-03 · Phạm vi Java Card, JCIDE và bằng chứng tích hợp**

## 1. Tóm tắt điều hành

**9/17 INS có handler, 9/17 đã có CAP và kiểm thử thành công trên Oracle, 1/17 có bằng chứng PASS trên JCIDE qua PC/SC bên ngoài, và 1/17 có bằng chứng CardGateway PASS qua Backend POC.** SELECT cũng PASS ở các đường truyền đã nêu và nằm ngoài 17 INS. Chưa có bằng chứng REST end-to-end với JCIDE. **ISSUE_CARD là NOT READY cho tích hợp thực**, do chưa chạy lệnh phát hành 131 byte trên một instance JCIDE BLANK dành riêng đã được bàn giao. Applet chưa có tám INS nghiệp vụ sách, ví, lịch sử và gia hạn.

## 2. Phiên bản source và CAP

- Git ở nhánh `main`, HEAD `76772d7` (Thêm class xử lý ảnh). Working tree đã có thay đổi ở bốn class applet, .classpath, class files và CAP/JCA Debug. AGENTS, tài liệu và probe host đang là file chưa theo dõi. Báo cáo dùng **source ở working tree**, gồm các thay đổi ổn định Phase A.
- [JCIDE project](../../TheThuVien/TheThuVien/TheThuVien.jcproj) dùng package library v1.0, kit Java Card Classic 2.2.2, source/target Java 1.7, hỗ trợ int, converter FTSAFE ft222. Solution chọn JAVACOS, cấu hình Debug, package `F04C494200`, applet `F04C49420001`. Trường instance AID trong Debug XML rỗng, AID được xác nhận bằng SELECT ở phiên thử trước.
- [CAP Debug hiện tại](../../TheThuVien/TheThuVien/bin/Debug/library/javacard/library.cap) dài 16.541 byte, SHA-256 `098DB322E6B34F65CA07A00B3DB42ED5C97B32CE4D10417BBF97ABF19DCB98ED`. Đọc lại archive và so khớp **11/11 component CAP** với bản build trước có SHA-256 archive `B5D240D375A77BDBE787E931ED0EA2CF73F687915E42AE61237F83CA5A19BC47`. Bản đó dùng javac 11.0.9, có 1 cảnh báo bootstrap class path, converter 2.2.2 v1.3 hoàn tất 0 lỗi và 0 cảnh báo. Đây là đối chiếu CAP trên đĩa. Phiên đồng bộ không build hoặc xác thực lại binary đang nạp trong VM.
- Nguồn đã rà gồm AGENTS, [ngữ cảnh](../APPLET_PROJECT_CONTEXT.md), [trạng thái](../APPLET_IMPLEMENTATION_STATUS.md), [audit](../APPLET_INITIAL_AUDIT.md), [readiness](../APPLET_INTEGRATION_READINESS.md), [báo cáo ISSUE](../APPLET_ISSUE_CARD_TEST_REPORT.md), [báo cáo PC/SC](../APPLET_PCSC_CONNECTION.md) và toàn bộ Contract tại `C:\Users\Acer\Downloads\APDU_CONTRACT_SmartLibrary_v1.0.md`.

## 3. Kiến trúc hiện tại

Android gọi REST. Spring Boot sở hữu REST, vòng đời phiên, quyền và registry thẻ. CardGateway mã hóa/giải mã APDU qua PC/SC tới JCIDE. JCRE chọn applet bằng AID, `LibraryApplet` kiểm header và điều phối manager.

| Class | Trách nhiệm, method và phụ thuộc | Persistent / transient | Transaction và rủi ro |
|---|---|---|---|
| [LibraryApplet](../../TheThuVien/TheThuVien/src/library/LibraryApplet.java) | `install`, `process`, `dispatch`, `issueCard`, `deselect`. Tạo bốn collaborator, route chín INS, thực thi CLA, P1/P2 và guard destroyed. | Tham chiếu bốn manager/store. `commandData` transient 240 byte, dùng cho incoming và response ảnh. Clear on deselect, trước APDU mới và sau dispatch trừ GET_PHOTO. | Sở hữu transaction phát hành. Cần kiểm lỗi transport sau commit và thời điểm dọn buffer response trên runtime đích. |
| [PinManager](../../TheThuVien/TheThuVien/src/library/PinManager.java) | `readData`, `setupFromIssue`, `verifyPin`, `changePin`, `unblock`, `getStatus`, `endSession` và guard. Dùng `KeyManager` và JCRE `OwnerPIN`. | CardID 8 byte, state và hai đối tượng OwnerPIN. PIN blocked suy ra từ lượt PIN. Không có mảng transient riêng. Cờ xác thực do JCRE quản lý. | Sở hữu transaction đổi PIN/mở khóa. ISSUE ghi dưới transaction của applet. Lượt thử và latch destroyed cần kiểm consistency khi mất điện. |
| [KeyManager](../../TheThuVien/TheThuVien/src/library/KeyManager.java) | `onIssue`, `onVerified`, `onPinChanged`, `onUnblock`, `clearSession`, `dek`. Dùng secure random, SHA-256 và AES. | 68 byte mảng persistent cho hai salt, hai DEK đã bọc và giá trị kiểm tra. 96 byte mảng transient và AESKey transient. | Tham gia transaction caller khi bọc/ghi. KDF lặp 100 vòng và PIN ngắn là giới hạn bảo mật. `clearSession` dọn mảng, cần đánh giá dọn cả đối tượng AESKey tại ranh giới phiên. |
| [ProfileStore](../../TheThuVien/TheThuVien/src/library/ProfileStore.java) | `saveIssueData`, `getInfo`, `setInfo`. Dùng DEK của KeyManager và AES-CBC. | 128 byte hồ sơ mã hóa có IV, policy 8 byte, counter 4 byte. 240 byte mảng transient và AESKey transient. | ISSUE dùng transaction của applet. SET_INFO commit riêng. Counter mới được khởi tạo, policy chưa dùng cho nghiệp vụ và nội dung BCD/UTF-8 được lưu theo byte do host cung cấp. |
| [PhotoStore](../../TheThuVien/TheThuVien/src/library/PhotoStore.java) | `setPhoto`, `getPhoto`, `blockIndex`, `readImageLength`. Dùng DEK, AES-CBC và chỉ số khối. | 3.104 byte persistent cho IV/ciphertext và cờ hiệu lực. 496 byte mảng + 2 short transient cho tiến độ. | Commit theo khối. Khối đầu vô hiệu hóa ảnh cũ, khối cuối mới làm ảnh mới hợp lệ. Reset giữa upload yêu cầu bắt đầu từ khối 0. |

Package vẫn có đúng năm class. [PcscProbe.java](../../tools/PcscProbe.java) là chương trình Java ngoài thẻ.

## 4. Ma trận đầy đủ 17 APDU

**PASS** dưới đây chỉ các vector đã có bằng chứng. **Chờ** là chưa có bằng chứng thực thi tại môi trường đó. JCIDE Tested xác nhận runtime JAVACOS, PCSC Tested xác nhận Java host truy cập runtime đó qua PC/SC. Cùng một lượt thử GET_STATUS chứng minh cả hai cột. Built chỉ CAP đã chuyển đổi thành công. Backend Integrated ghi mức CardGateway, và **REST E2E chưa có bằng chứng cho cả 17 hàng**.

| INS | Command | Implemented | Built | Oracle Tested | JCIDE Tested | PCSC Tested | Backend Integrated | Missing |
|---|---|---|---|---|---|---|---|---|
| 01 | ISSUE_CARD | Có | Có | PASS | Chờ | Chờ | Chờ | Run 131B, lỗi và recovery trên thẻ riêng |
| 04 | GET_STATUS | Có | Có | PASS | BLANK PASS | BLANK PASS | POC BLANK PASS | ACTIVE đúng CardID, locked/destroyed và REST |
| 20 | VERIFY_PIN | Có | Có | PASS | Chờ | Chờ | Chờ | PIN đúng/sai, retry, vòng đời phiên đích |
| 24 | CHANGE_PIN | Có | Có | PASS | Chờ | Chờ | Chờ | Hành vi giữ phiên và rollback trên đích |
| 2C | UNBLOCK | Có | Có | PASS | Chờ | Chờ | Chờ | PUK đúng/sai, reset, destroyed trên đích |
| 30 | GET_INFO | Có | Có | PASS | Chờ | Chờ | Chờ | 100 byte, Le và reset/deselect trên đích |
| 31 | SET_INFO | Có | Có | PASS | Chờ | Chờ | Chờ | 84 byte, giữ phiên và rollback trên đích |
| 32 | GET_PHOTO | Có | Có | PASS | Chờ | Chờ | Chờ | Response 240 byte và lắp ghép trên đích |
| 33 | SET_PHOTO | Có | Có | PASS | Chờ | Chờ | Chờ | Nhận nhiều đợt, reset và rollback trên đích |
| 34 | RENEW_CARD | Thiếu | — | — | — | — | — | Handler, timestamp, history và receipt |
| 40 | BORROW | Thiếu | — | — | — | — | — | Handler, loan state và rules |
| 42 | RETURN | Thiếu | — | — | — | — | — | Handler, loan removal, phạt, ví/nợ |
| 44 | GET_BORROWED | Thiếu | — | — | — | — | — | Loan storage và serialization |
| 46 | GET_HISTORY | Thiếu | — | — | — | — | — | Ring buffer và phân trang |
| 50 | TOPUP | Thiếu | — | — | — | — | — | Wallet, giới hạn nạp và receipt |
| 52 | PAY_FINE | Thiếu | — | — | — | — | — | Wallet/debt, thanh toán và receipt |
| 54 | GET_BALANCE | Thiếu | — | — | — | — | — | Wallet/debt và serialization |

## 5. ISSUE_CARD readiness

Lệnh case 3 `80 01 00 00 83 [131 byte]`, response thành công chỉ có `9000`. Offset tính trong Data. Applet kiểm CLA/header, BLANK, tổng Lc, PIN/PUK theo ASCII và PINslot padding. CardID, policy và profile được lưu từ payload, nên Backend chịu trách nhiệm sinh ID, kiểm quy tắc policy và mã hóa profile hợp lệ trước gửi.

| Offset | Byte | Nội dung |
|---:|---:|---|
| 0 | 8 | CardID raw |
| 8 | 1 | PIN length 4–6 |
| 9 | 6 | PIN slot, đệm `00` |
| 15 | 8 | PUK ASCII đúng 8 chữ số |
| 23 | 8 | Policy `maxBooks1 / loanDays1 / finePerDay2 / debtThreshold4`, số nhiều byte BE. Mặc định 5 sách, 14 ngày, 2.000 VND/ngày, ngưỡng nợ 50.000 VND. |
| 31 | 100 | Profile, offset nội bộ 0 MSSV ASCII 12B, 12 tên UTF-8 48B, 60 ngày sinh BCD 4B, 64 lớp/khoa UTF-8 32B, 96 hạn thẻ BCD 4B. Trường văn bản đệm `00`. |

`issueCard` bắt đầu transaction sau validation. `setupFromIssue` lưu CardID, PIN/PUK, vật liệu chứa khóa đã bọc và state ACTIVE. `saveIssueData` lưu policy, khởi tạo counter 0 và hồ sơ có mã hóa. Một lần commit bao trùm các cập nhật persistent, rồi `endSession` dọn phiên. Reset/deselect sau phát hành phải giữ dữ liệu đã commit và yêu cầu xác thực lại. Reset giữa transaction còn cần fault test.

| Câu hỏi | Kết luận kiểm kê |
|---|---|
| 1–2. Đã chạy ISSUE qua JCIDE PC/SC chưa và vì sao? | Chưa. Báo cáo lượt trước ghi reader dùng chung chưa được Backend bàn giao và chưa có xác nhận dành riêng thẻ BLANK. Lượt đồng bộ chỉ đọc tài liệu và artifact. |
| 3. Oracle PASS gì? | ISSUE hợp lệ, Lc sai `6700`, padding sai `6A80`, trùng `6985`, GET_STATUS ACTIVE đúng CardID, VERIFY và GET_INFO khớp 100 byte. Các ca đóng phiên và lỗi ở mục 6, 11. |
| 4. Đã nhận 131 byte trên JCIDE chưa? | Chưa có bằng chứng. Source nhận qua `setIncomingAndReceive`, kiểm `getIncomingLength/getOffsetCdata`, loop `receiveBytes` vào buffer 240 byte. Oracle đã nhận đủ 131 byte, số đợt chưa được đo hoặc ép trên cả hai runtime. |
| 5. Thẻ đang BLANK hay ACTIVE? | BLANK là quan sát gần nhất có log, `00030500000000000000009000`. Tiến trình JCIDE và JCVM còn tồn tại tại lúc kiểm kê. Trạng thái hiện tại của thẻ chưa được đọc lại trong lượt này. |
| 6. Có thể dùng thẻ đó để test ghi? | Chưa được phép suy ra. Cần thẻ thử dành riêng, Backend xác nhận hết phiên, exclusive handle và GET_STATUS BLANK ngay trước khi ghi. |
| 7. Backend chuẩn bị gì? | CardID fixture đã đăng ký, quy trình sinh PIN/PUK, serializer 131B, golden vector đã che bí mật, lock reader, kế hoạch đối soát trạng thái sau timeout và test REST. |
| 8. Bất tương thích có thể gặp? | T=0/T=1, nhận phân đoạn, cách mã hóa short APDU, độ dài UTF-8 tính theo byte, BCD, policy và CardID toàn 0. JCRE có thể có hành vi khác với Le ngắn hoặc commit capacity nhỏ. |
| 9. READY? | **NOT READY cho ISSUE_CARD qua JCIDE PC/SC.** Build và Oracle đủ để chuẩn bị Backend codec và test song song. |

## 6. VERIFY_PIN và GET_INFO

- VERIFY `80 20 00 00 [Lc 04–06] [redacted]` cần thẻ đã phát hành và PIN còn lượt. Đúng trả `9000`, OwnerPIN mở xác thực rồi KeyManager giải bọc DEK và xác minh giá trị kiểm tra. Sai chiều dài trả `6700`, sai ký tự `6A80`, cả hai được kiểm trước khi tiêu lượt. Sai PIN hợp lệ trả `63C2`, `63C1`, rồi `6983` khi hết lượt. Sai PIN làm mất phiên.
- GET_INFO `80 30 00 00 64` cần thẻ đã phát hành và phiên xác thực, trả đúng 100 byte profile + `9000` và giữ phiên. BLANK trả `6985`. Trên ACTIVE chưa xác thực trả `6982`. PIN blocked đi qua trạng thái persistent ACTIVE và có thể nhận `6982` từ guard xác thực, trong khi VERIFY trả `6983`. Destroyed trả `6983` cho các lệnh nghiệp vụ ngoài GET_STATUS.
- CardSessionManager cần nối SELECT → VERIFY → GET_INFO bằng cùng thẻ, basic channel và lease reader. Reset, deselect, ngắt kết nối có reset, chuyển applet hoặc kết thúc phiên phải làm mất giả định xác thực ở host. CHANGE_PIN thành công giữ phiên, UNBLOCK thành công clear phiên. Lượt Oracle chứng minh `6982` sau deselect/reset và đọc lại khớp sau VERIFY lại. Chưa có vector PC/SC trực tiếp cho VERIFY/GET_INFO. [Kết quả kiểm thử phát hành](../APPLET_ISSUE_CARD_TEST_REPORT.md).

## 7. Tám INS còn lại

Các tên class dưới đây là đề xuất phân công, ưu tiên tái sử dụng store/manager hiện tại khi giữ được trách nhiệm và tính nguyên tử.

| INS | Business Rules | Classes Needed | Data Storage | Dependencies | Contract Gaps | Priority |
|---|---|---|---|---|---|---|
| 34 RENEW_CARD | Dùng PUK, đổi hạn, dọn khóa tạm | PinManager, ProfileStore, bộ ghi giao dịch | Expiry, history, counter theo quyết định | Kiểm ngày, PUK, timestamp, receipt | Request thiếu timestamp, tham chiếu §7.9 không có, phiên PIN sẵn có và quy tắc gia hạn | Sau khi duyệt |
| 40 BORROW | Chưa hết hạn, không quá hạn, nợ trong ngưỡng, chưa đủ 5, chưa trùng. Tính dueAt theo policy. | Loan store, điều phối giao dịch | 5 × 16B loan, history, counter | Policy, expiry, ví, timestamp, receipt | Thứ tự SW, cutoff ngày, overflow và sentinel ID | P1 |
| 42 RETURN | Bản sao phải đang mượn, làm tròn ngày trễ lên, khấu trừ balance trước rồi tăng debt | Loan store, ví, điều phối giao dịch | Loan, balance/debt, history, counter | BORROW storage, tính phạt, timestamp | Tràn tiền 24/32-bit, amount receipt và kiểm timestamp | P1 |
| 44 GET_BORROWED | Danh sách active, tối đa 5, không count | Loan store | Dùng chung loan records | PIN, record 16B | Thứ tự output và ID toàn 0 | P1 cùng loan store |
| 46 GET_HISTORY | Mới nhất trước, 15/15, page 0/1, không count | History store | 30 × 16B, head/count | Writes, page validation, Le | Snapshot khi đọc hai trang, đối soát sau ring wrap | P1 cùng nền giao dịch |
| 50 TOPUP | amount > 0, balance tối đa 5.000.000 VND, giữ debt | Wallet store, điều phối giao dịch | Balance/debt, history, counter | Timestamp, unsigned, receipt | SW/ưu tiên với nhiều lỗi, overflow | P1, ghi thử đầu tiên |
| 52 PAY_FINE | 0 < amount ≤ balance và ≤ debt | Wallet store, điều phối giao dịch | Balance/debt, history, counter | Wallet, mẫu debt qua RETURN | SW cho vượt số dư/nợ, quy tắc amount | P1 sau ví |
| 54 GET_BALANCE | Trả balance và debt mỗi trường 4B | Wallet store | 8B ví | PIN và unsigned BE | Xác nhận số dư/nợ khởi tạo và migration | P1 cùng ví |

Loan record 16B có offset 0 ID8, 8 borrowedAt4, 12 dueAt4. History record 16B có offset 0 type1, 1 ID8, 9 timestamp4, 13 amount3. Ring cần 480 byte, loan cần 80 byte, ví cần 8 byte, cộng head/count và timestamp. Counter hiện có 4 byte. Chuẩn bị toàn bộ kiểm tra/giá trị mới trước khi mở transaction, commit nghiệp vụ + history + counter cùng lúc, rồi trả receipt và clear phiên ghi thành công. Backend có thể làm codec, SW mapper và test vector đồng thời với việc chốt quyết định và làm nền store trên Oracle.

## 8. Bộ nhớ và bảo mật

- Mảng persistent hiện có ít nhất 3.320 byte, chưa tính object, OwnerPIN, cờ, crypto state và overhead JCRE. Transient có 1.076 byte mảng, tính 2 short upload là 4 byte. Các con số là kiểm kê khai báo, chưa đo free memory hay commit capacity. Phần gia tăng tối thiểu 568 byte cho loan/history/wallet còn chưa gồm metadata, vùng đệm receipt 37B và journal.
- Kit 2.2.2 dùng Java Card API, short APDU, int bật trong converter. Các phép toán unsigned 24/32-bit, epoch và tiền cần biểu diễn/range check phù hợp với kit, kèm vector biên. Tránh tăng bộ nhớ persistent và transaction footprint chưa đo.
- AES-CBC bảo mật nội dung hồ sơ/ảnh với IV ngẫu nhiên, nhưng layout hiện thiếu xác thực toàn vẹn. KDF 100 vòng SHA-256 và DEK wrap hiện là thiết kế nguyên mẫu. Kiểm dọn buffer, các AESKey transient riêng và CV khi lỗi, không đưa vật liệu khóa hoặc PIN/PUK vào log. Secure messaging và MAC receipt ngoài baseline v1.0.
- Atomicity trong thẻ không mở rộng sang MySQL. Khi mất response, backend ghi trạng thái UNKNOWN và đối soát. Với ISSUE dùng GET_STATUS + CardID. Với nghiệp vụ tương lai, cần chứng cứ từ history/counter và chính sách xử lý khi ring đã ghi đè.

## 9. Đối chiếu APDU Contract v1.0

AID, CLA và chín mã INS khớp static review. P1/P2 mặc định được kiểm ở dispatcher, ảnh kiểm index 16-bit `0000..000C`. GET_HISTORY tương lai dùng P1 page 0/1, P2 0. Bảng ghi Lc theo byte thập phân trừ nơi có hex, Le ghi hex. Case 2 chỉ gồm Le sau header. Độ dài payload quyết định bởi Lc thực cho các lệnh ghi, còn các đường đọc hiện gửi đúng kích thước cấu trúc, hành vi Le sai phụ thuộc applet/JCRE cần chốt bằng test.

| INS | Dữ liệu request / Lc | Response data / Le | Nhận xét đối chiếu |
|---|---|---|---|
| 01 | Layout mục 5 / 131 | Rỗng | BLANK mới phát hành. Padding có kiểm trong source hiện tại. |
| 04 | Rỗng | state1, pinLeft1, pukLeft1, cardId8 / 0B | GET_STATUS qua guard destroyed và trả state 03 trên Oracle. |
| 20 | PIN ASCII / 4–6 | Rỗng | Mở phiên, lỗi PIN xử lý theo lượt. |
| 24 | oldLen1, oldPIN, newLen1, newPIN / 10–14 | Rỗng | Cần VERIFY trước, giữ phiên. |
| 2C | PUK8, newLen1, newPIN / 13–15 | Rỗng | PUK, clear phiên khi thành công. |
| 30 | Rỗng | Profile100 / 64 | Cần VERIFY, giữ phiên. |
| 31 | name48, dob4, class32 / 84 | Rỗng | Cần VERIFY, thay bytes 12–95 của profile. |
| 32 | Rỗng, P1/P2 là index | Tối đa 240 / F0 | GET_PHOTO trả prefix imgLen ở khối 0. |
| 33 | imgLen2 ở khối 0, tiếp theo JPEG, mỗi khối tối đa 240 | Rỗng | Kiểm thứ tự và chiều dài khối, ảnh hoàn chỉnh mới đọc được. |
| 34 | PUK8, expiryBCD4 / 12 | Receipt37 / 25 | Mục tiêu Contract, chưa có handler. |
| 40 / 42 | CopyID8, timestamp4 / 12 | Receipt37 / 25 | Mục tiêu, clear phiên khi thành công. |
| 44 | Rỗng | Tối đa 5 × record16 / 50 | Mục tiêu, không có byte count. |
| 46 | Rỗng, page P1 | Tối đa 15 × record16 / F0 | Mục tiêu, không có byte count. |
| 50 / 52 | amount4, timestamp4 / 8 | Receipt37 / 25 | Mục tiêu, clear phiên khi thành công. |
| 54 | Rỗng | balance4, debt4 / 08 | Mục tiêu, unsigned BE. |

Receipt tương lai 37B có offsets **0/8/9/17/21/25/29/33** cho CardID8, type1, CopyID8, timestamp4, amount4, balanceAfter4, debtAfter4, counterAfter4. Thuộc tính amount theo loại và timestamp phải được chốt bằng golden vectors. Hiện chưa sinh receipt, chưa tăng counter và chưa có lifecycle clear phiên của các giao dịch mới.

SW hiện có gồm `9000`, `63Cx`, `6982`, `6983`, `6985`, `6700`, `6A80`, `6A84` (ảnh quá lớn), `6A86` (header/index), `6A88` (ảnh), `6D00`, `6E00`, `6F00` (ví dụ lỗi giá trị kiểm tra khóa), và `6A82` do SELECT runtime. `6901`–`6906`, chronology, không có sách, tràn tiền history và receipt hiện thuộc nghiệp vụ tương lai. Một số ghi chú Contract mô tả snapshot trước Phase A. C-02, C-03, C-13 và kiểm padding đã thay đổi trong source. C-04 page đã viết trong Contract, còn thiếu handler. C-06/C-07 có Oracle suite, còn thiếu JCIDE suite. C-01 đã có SELECT JCIDE. C-05, C-08–C-12 còn theo dõi theo roadmap và các quyết định ở mục 15.

## 10. JCIDE và PC/SC

- **JCIDE 7.3.0.0**, ChipPack JAVACOS, simulator `jcvm_Default.exe` (catalog Standard 3.0.5). Java Card API build target là 2.2.2. Reader `JAVACOS Virtual Contact Reader 0`. Probe lần trước thương lượng **T=1**, ATR `3BD01100C0FFB1209F1F07E8`.
- Thực tế trước đây: SELECT `00A4040006F04C49420001` → `9000`. GET_STATUS `800400000B` → `00030500000000000000009000`, SW `9000`. Backend Agent báo `PcscSimulatorPocTest` cho kết quả SELECT/GET_STATUS cùng reader và AID. Độ trễ xuất hiện thẻ từng quan sát sau khi khởi động phiên. Nguyên nhân chưa xác định.
- Khi cần khởi động **phiên thử đã được cấp riêng**, mở `TheThuVien.jcsln`, **Tool → IDE Options → Run/Debug → Configuration → Enable PCSC Interface**, xác nhận **Debug/JAVACOS**, bấm **Run** và xem DebugShell báo cài applet cùng kết nối Virtual Contact Reader. Với phiên đang chạy, xác nhận chủ sở hữu trước mọi thao tác Terminate, reset hay reinstall. Khởi động lại có thể làm mất state của thẻ ảo.
- Bàn giao reader gồm xác nhận đóng mọi handle, khóa ở tầng CardSessionManager, nhận bàn giao đúng reader/slot và instance, dùng exclusive access khi chạy test, kiểm BLANK rồi mới ghi, trả lease và ghi lại CardID/state sau test. Thử trực tiếp PC/SC cho ISSUE/VERIFY/GET_INFO, reset/deselect, T=1 và giới hạn buffer. T=0 chỉ ghi kết quả sau khi thực sự kết nối và chạy được.
- Việc dùng nhiều thẻ ảo độc lập chưa được kiểm chứng. Backend cần ánh xạ reader/slot/session → instance cụ thể, rồi thử đồng thời và kiểm cách ly CardID, PIN state, DEK và persistent data. [Hướng dẫn kết nối và log](../APPLET_PCSC_CONNECTION.md).

## 11. Bằng chứng kiểm thử

| Bằng chứng | Phạm vi chứng minh | Kết quả |
|---|---|---|
| Kiểm kê lần này | Working tree, cấu hình, 9 case dispatch, hash 11 CAP component, đọc lại log Oracle | 9 handler. CAP Debug khớp component của CAP được build trước. |
| Oracle socket T=1, CAP được build lại ở lượt trước | 101 APDU và 1 reset, so sánh đủ response data | 102 PASS, 0 FAIL. Log còn đọc được. Một số ca liên quan gồm ISSUE Lc sai/padding sai/trùng, ACTIVE đúng CardID, PIN sai/đúng, 100-byte profile, reset/deselect, upload ảnh gián đoạn, destroyed. |
| JCIDE/JAVACOS qua Java ngoài | SELECT và GET_STATUS BLANK trên reader contact | Cả hai SW `9000`. |
| Backend POC do Backend Agent báo | CardGateway qua PC/SC, SELECT và GET_STATUS BLANK | Cả hai SW `9000`. Chờ log build/test Backend làm artifact bàn giao. |
| REST với JCIDE, ISSUE thật và fault injection | CardSession/REST E2E, 131 byte phân đoạn, commit capacity, mất điện | Chưa có bằng chứng runtime. |

Vector và R-APDU xem [báo cáo Issue](../APPLET_ISSUE_CARD_TEST_REPORT.md) và [bộ vector Oracle](../APPLET_INTEGRATION_READINESS.md). Trong tài liệu bàn giao này, mọi phần chứa PIN/PUK hoặc khóa được lược bỏ.

## 12. Lỗi và rủi ro kỹ thuật

| Mức | Hạng mục | Hiện trạng và cách xác minh |
|---|---|---|
| P0 | Handoff thẻ và phát hành trên target | Chưa có dedicated BLANK và lịch exclusive. Đặt lịch với Backend, xác nhận state ngay trước ghi, đo 131B và byte round-trip. |
| P0 | Nhận nhiều đợt và buffer bounds | Source có giới hạn Lc, offset và kích thước chunk. Cần ép nhiều đợt thật trên JCIDE, kiểm input rỗng/ngắn/quá lớn, trường hợp API trả 0 hoặc lỗi transport. Kiểm T=1 cho ISSUE, ảnh 240B và gửi response dài. |
| P0 | Vòng đời phiên tại CardGateway | Oracle đã qua reset/deselect, API host chưa có bằng chứng. Kiểm handle/kênh cố định, sai PIN, trạng thái sau đóng phiên và reconnect. |
| P1 | Header P1/P2, Le và SW priority | Invalid P1/P2 và khối ảnh đã chạy Oracle. Đo precedence khi CLA/INS/state/header đồng thời sai, case và Le biên trên JCIDE. |
| P1 | GET_STATUS destroyed, OwnerPIN/PUK tries | Source đã cho phép trạng thái 03 và báo lượt thực. Kiểm lượt cuối PUK, latch destroyed nếu mất điện sau khi giảm lượt và SW guard trên trạng thái khóa PIN. |
| P1 | Atomicity, commit capacity, memory và recovery | ISSUE/CHANGE/UNBLOCK/SET_INFO có transaction, ảnh commit từng khối. Đo commit capacity và RAM/EEPROM trên target, fault injection trên thẻ riêng, kiểm rollback và timeout sau commit. |
| P1 | Upload ảnh | Đọc/ghi 1–3072B đã qua Oracle. Target cần test 240B, thứ tự khối, reset và sau mất response. Upload lại ảnh bắt đầu từ khối 0. |
| P1 | Tám INS nghiệp vụ | Thiếu loan/wallet/history/receipt, thứ tự trong roadmap. Chốt Contract trước wire behavior mới. |
| P2 | Dọn session, DEK/KEK và CBC/KDF | Rà soát clear AESKey object và mọi đường exception, quản lý thời hạn giữ buffer response và khóa dẫn xuất. Đánh giá xác thực dữ liệu lưu và KDF phù hợp khi vượt phạm vi demo. |

## 13. Phụ thuộc Backend

- Cung cấp danh sách route trong 13 API đã báo triển khai, request/response và test artifact. Đánh dấu các bài dùng mock, POC CardGateway thật và REST end-to-end thật. Gửi log đã che bí mật của `PcscSimulatorPocTest`.
- Cung cấp lifecycle CardSessionManager, ownership của reader, card handle/kênh, TTL, locking giữa request và cleanup khi logout, timeout hoặc mất thẻ.
- Cung cấp vector serializer cho ISSUE 131B, VERIFY có redaction, GET_STATUS 11B, GET_INFO 100B, chuẩn mã UTF-8/BCD và mapping SW. Chuẩn bị đường kiểm ACTIVE/đúng CardID sau issue, thử lặp khi timeout bằng đối soát.
- Chỉ định slot/instance BLANK dành riêng và lịch handoff, cùng ca test JCIDE trực tiếp cho cấp thẻ, reset/deselect, lỗi quyền và nhận nhiều đợt. Với các INS tiếp theo, chuẩn bị DTO/codec receipt và cách lưu UNKNOWN song song sau khi thống nhất layout.

## 14. Phụ thuộc Android

- Cung cấp danh sách màn hình và luồng đã nối được REST cho chọn phiên thẻ, kiểm tra trạng thái, phát hành, xác thực và xem hồ sơ. Xác nhận hành vi khi session/reader bận hoặc mất kết nối.
- Thống nhất nhập PIN/PUK dạng chuỗi chữ số để giữ số 0 đầu, giới hạn 4–6/8 ký tự, trường nhập được che. Hiển thị trạng thái BLANK/ACTIVE/PIN blocked/destroyed và lượt còn lại theo dữ liệu Backend.
- Chốt ai được xem PIN/PUK lúc phát hành, thời điểm hiển thị một lần, cách xác thực lại và luồng mở khóa. Không lưu hay đưa giá trị vào log. Điều phối giới hạn byte UTF-8/ảnh qua REST.

## 15. Quyết định cần Project Lead chốt

Các mục dưới đây là Open Decision. Mọi thay đổi wire contract cần duyệt và cập nhật golden vectors ở cả hai phía.

| Chủ đề | Đề xuất | Tác động Backend |
|---|---|---|
| CardID và BookCopyID | Backend sinh 8 byte raw duy nhất, lưu 16 ký tự hex, chốt loại trừ toàn `00` để dùng sentinel. Giữ ID ổn định lúc đối soát phát hành. | Ràng buộc DB, serializer, retry và xử lý conflict. |
| Cấp PIN/PUK và profile/policy | Chốt bên sinh/cấp lại, kênh chuyển giao, log redaction, validation encoding/BCD và policy sai hoặc không mặc định. | Validation API, trao secret một lần, SW có thể phải đồng bộ. |
| RENEW_CARD | Chốt timestamp đáng tin cậy, expiry cutoff, history/counter, giữ hay clear phiên PIN và quyền xác thực PUK. Request 12B hiện thiếu timestamp dù receipt/history cần, §7.9 được dẫn nhưng không tồn tại. | Có thể cần quyết định phiên bản giao thức trước khi viết serializer. |
| SW, Le và ưu tiên lỗi | Chốt PIN blocked khi đọc bảo vệ, kết quả thử cuối, P1/P2 và trạng thái khi cùng sai, Le nhỏ/sai, case 4 trả receipt và hành vi thiếu Le. | SW mapper, retry policy và test trên T=1/T=0 trước freeze. |
| Tiền, counter, time, history | Chốt timezone/cutoff và phép toán unsigned, giới hạn 24-bit của history, tràn counter, timestamp bằng nhau, amount RETURN và trạng thái page khi có write xen giữa. | Field validation, codec receipt và đối soát khi ring wrap. |
| Multi-card và recovery | Chốt mapping slot/instance, cấp thẻ thử, chính sách reset/reinstall và xử lý UNKNOWN sau timeout. Chứng minh hai thẻ độc lập trước demo có nhiều thẻ. | CardSessionManager, locking, khả năng triển khai và quy trình hỗ trợ. |

## 16. Roadmap đề xuất

| Priority | Task | Dependencies | Changes | Tests Required | Acceptance Criteria |
|---|---|---|---|---|---|
| P0 | Bàn giao dedicated BLANK và xác nhận phát hành | Backend trả reader, Lead cho phép test ghi trên instance riêng | Test runner/log, giữ format v1.0 | **JCIDE/PCSC** exclusive, BLANK guard, 131B, ACTIVE/CardID, VERIFY/GET_INFO 100B; reset/deselect và invalid APDU | Response thật khớp SW/data, có log redacted và trạng thái sau test |
| P0 | CardGateway và REST smoke test | Dữ liệu fixture, lease reader, POC đã pass, kết quả lượt applet | Backend quản lý phiên, serializer và đối soát | **Backend CardGateway + JCIDE**, nhiều request trên cùng phiên và lỗi phiên | Có bằng chứng CardGateway và REST riêng, không retry ISSUE mù |
| P0/P1 | Đo transport và rollback | Quyền dùng reader/fixture riêng; target capacity | Sửa source theo lỗi đo được và phạm vi duyệt | **Oracle** ca nhanh; **JCIDE/PCSC** ép phân đoạn, Le, power-loss, reset, ảnh dài | Kết quả xác định ở boundary, không mất consistency sau lỗi |
| P1 | Nền state nghiệp vụ, ví và history | Chốt OD về storage, unsigned, counter/receipt và SW | Wallet/loan/history storage, helper serializer, transaction scope | **Oracle** giới hạn 24/32-bit, ring wraps, rollback; **JCIDE** commit capacity | Golden vectors chung, một commit cập nhật nghiệp vụ/history/counter |
| P1 | TOPUP/GET_BALANCE/GET_HISTORY, rồi BORROW/GET_BORROWED/RETURN/PAY_FINE | Nền state, timestamp từ Backend, fixtures đủ nhánh | Thêm INS theo thứ tự phụ thuộc, giữ phiên theo Contract | Oracle chức năng, JCIDE/PCSC case 4, Backend CardGateway | Response/receipt chuẩn, clear phiên đúng, không lệch DB khi mất response |
| P1 sau duyệt | RENEW_CARD và freeze Contract | Quyết định timestamp, counter/history, PUK và expiry; phê duyệt mọi khác biệt wire | Handler và cập nhật hợp đồng theo quyết định đã duyệt | Oracle, JCIDE/PCSC, Backend và REST | Receipt/rules được hai bên duyệt, đủ bằng chứng cho cả 17 INS |

## 17. Hướng dẫn bàn giao

1. Điểm xuất phát là working tree hiện tại và CAP Debug có hash ở mục 2. So sánh lại artifact trước khi đổi phiên Simulator.
2. Trên phiên hiện hữu, giữ trạng thái và chờ bàn giao từ Backend. Với phiên kiểm thử ghi, phải có xác nhận dedicated BLANK, khóa exclusive ở tầng ứng dụng và PC/SC, rồi đối chiếu state thật trước ISSUE. Dừng khi sai reader, AID hoặc state.
3. Lưu reader/ATR/protocol, build ID, APDU header hoặc payload đã che, actual SW, expected SW, data length và kết quả byte comparison. Ghi riêng Oracle, JCIDE runtime, PC/SC, CardGateway và REST. Sau test, bàn giao lại lease cùng CardID và state cuối.
4. Nếu có mâu thuẫn wire, ghi Open Decision cho Project Lead. Lượt đồng bộ này chỉ tạo báo cáo Markdown và không chạy APDU, reset, reinstall hay sửa source.

### HANDOFF FOR SYSTEM ARCHITECT

- **Applet thực sự hoàn thành bao nhiêu INS?** 9/17 có handler, CAP và vector Oracle PASS. Còn 8 INS chưa triển khai.
- **Bao nhiêu INS được test trên JCIDE?** 1/17 có bằng chứng runtime PASS, GET_STATUS BLANK. SELECT cũng PASS và nằm ngoài 17 INS.
- **Bao nhiêu INS được Backend gọi thành công?** 1/17 qua CardGateway POC, GET_STATUS BLANK. SELECT cũng PASS. REST end-to-end trên JCIDE chưa có bằng chứng.
- **ISSUE_CARD READY?** NOT READY cho tích hợp ghi thật trên JCIDE/PCSC. Build và Oracle PASS, payload 131B trên target đang chờ test.
- **Blocker?** Reader chưa có xác nhận bàn giao và thiếu thẻ BLANK dành riêng cho lượt phát hành. Còn thiếu log target về receive theo đợt, reset/deselect và commit.
- **Backend cần cung cấp gì?** Danh sách API, artifact POC, CardSession lifecycle/ownership, lịch cấp reader, golden vectors redacted và quy trình phát hành/đối soát.
- **Quyết định nào phải chốt?** Sinh CardID, cấp PIN/PUK, multi-card, timestamp/counter của RENEW, Le/SW, giới hạn tiền/counter và phục hồi UNKNOWN.
- **Ba ưu tiên tiếp theo.** (1) Bàn giao thẻ thử và chạy ISSUE → ACTIVE → VERIFY → GET_INFO trên JCIDE/PCSC. (2) Chạy cùng chuỗi qua CardGateway/REST và kiểm mất phiên, mất phản hồi. (3) Chốt các quyết định Contract để triển khai ví/lịch sử và giao dịch sách.
