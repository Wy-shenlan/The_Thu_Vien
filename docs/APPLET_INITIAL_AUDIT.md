# Kiểm toán ban đầu applet Smart Library

> **Cập nhật Phase A.** Phần dưới ghi hiện trạng trước khi sửa. Kết quả mới nằm ở mục 13 và [báo cáo sẵn sàng tích hợp](APPLET_INTEGRATION_READINESS.md).

## 1. Tóm tắt điều hành

Đã đọc toàn bộ APDU Contract v1.0, năm lớp Java và cấu hình JCIDE của project. Đối chiếu tĩnh xác nhận 9/17 handler, còn thiếu 8. Ưu tiên trước tích hợp là GET_STATUS trên thẻ destroyed, nhận APDU phân đoạn, validation header/buffer và kiểm chứng SELECT cùng chín handler trên Simulator. Chưa có kết quả build mới, test APDU hoặc tích hợp Backend trong nhiệm vụ này.

## 2. Kiến trúc hiện tại

Kiến trúc mục tiêu đi từ Android qua HTTPS đến Spring Boot, rồi từ CardGateway qua VirtualCardManager và APDU Transport đến Simulator. Backend quản lý phân quyền, thu hồi và MySQL. Applet quản lý trạng thái và dữ liệu thẻ. Workspace hiện chứa phần JCIDE. Xem [ngữ cảnh dự án](APPLET_PROJECT_CONTEXT.md) để biết phân chia nghiệp vụ và thứ tự nguồn tham chiếu.

## 3. Kiểm kê mã nguồn

| Đường dẫn hoặc thành phần | Trách nhiệm và phụ thuộc |
|---|---|
| `TheThuVien/TheThuVien.jcsln` | Solution dùng ChipPack JAVACOS. |
| `TheThuVien/TheThuVien/TheThuVien.jcproj` | Package library v1.0, Java Card 2.2.2, source/target Java 1.7, int enabled, encoding windows-1252, converter FTSAFE ft222, xuất EXP/JCA/CAP. |
| `.jcideslndata/TheThuVien/BuildAndDebugConfig.xml` trong solution | Debug install khai báo package và applet AID đồng nhất với project, trường instanceaid rỗng. |
| `.classpath`, `.project`, `build.properties` trong project | Tham chiếu API kit 2.2.2 qua đường dẫn tuyệt đối C:/JavaCardKit, metadata Eclipse JDT, build.properties rỗng. |
| [LibraryApplet.java](../TheThuVien/TheThuVien/src/library/LibraryApplet.java) | install đăng ký instance theo tham số JCRE. process xử lý SELECT/CLA/INS và gọi PinManager, ProfileStore, PhotoStore. issueCard điều phối transaction phát hành. deselect kết thúc phiên qua PinManager. |
| [PinManager.java](../TheThuVien/TheThuVien/src/library/PinManager.java) | OwnerPIN, cardId, state, readData/isDigits, guard theo trạng thái và xác thực. setupFromIssue, verifyPin, changePin, unblock, endSession và getStatus. Dùng KeyManager. ProfileStore và PhotoStore dùng readData. |
| [KeyManager.java](../TheThuVien/TheThuVien/src/library/KeyManager.java) | onIssue sinh DEK và bọc bằng KEK theo PIN/PUK. onVerified mở bọc và kiểm CV. onPinChanged/onUnblock bọc lại và clearSession dọn mảng khóa. KeyManager phục vụ PinManager, ProfileStore, PhotoStore. |
| [ProfileStore.java](../TheThuVien/TheThuVien/src/library/ProfileStore.java) | saveIssueData lưu policy, counter ban đầu và profile. getInfo/setInfo giải mã hoặc ghi lại hồ sơ qua helper CBC. Dùng KeyManager cho DEK. |
| [PhotoStore.java](../TheThuVien/TheThuVien/src/library/PhotoStore.java) | setPhoto/getPhoto xử lý khối, thứ tự upload và hiệu lực ảnh. blockIndex/readImageLength kiểm index/độ dài. Dùng KeyManager cho DEK. |
| `bin/Debug/library/javacard/` trong project | CAP/JCA/EXP hiện có. Lần kiểm tra Git đầu ghi nhận .classpath, CAP và JCA đã có thay đổi local. |

## 4. Đối chiếu APDU Contract

Nguồn đối chiếu là `C:\Users\Acer\Downloads\APDU_CONTRACT_SmartLibrary_v1.0.md`, đã đọc đủ các mục 1–8 và phụ lục embedded ở cuối. Baseline là short APDU, CLA `80`. Package `F04C494200`, applet `F04C49420001` và SELECT `00 A4 04 00 06 F0 4C 49 42 00 01` khớp cấu hình tĩnh. AID runtime phụ thuộc instance cài đặt. Với nghiệp vụ, source kiểm CLA và trả `6E00`, INS chưa hỗ trợ trả `6D00` trên trạng thái không bị guard destroyed chặn. SELECT được JCRE định tuyến trước bước kiểm CLA.

| INS | Command | Contract | Current Source | Status | Problems |
|---|---|---|---|---|---|
| 01 | ISSUE_CARD | CardID8 + PINlen1 + PINslot6 + PUK8 + policy8 + profile100 → rỗng. Blank, kết thúc phiên. | issueCard → setupFromIssue/saveIssueData. Lc=131, giao dịch lưu thông tin và counter=0. | Implemented · review tĩnh | P0/P1. Nhận một đợt, thiếu kiểm tra padding 00, P1/P2 và validation policy/profile cần thống nhất. |
| 04 | GET_STATUS | Case 2, Le=0B → state1 + pinLeft1 + pukLeft1 + CardID8 ở mọi trạng thái. | getStatus dựng 11 byte. process chặn destroyed trước dispatch. getStatus dùng mặc định 3/5 ngoài active. | Implemented · review tĩnh | P0. Sửa cả dispatch và lượt thử destroyed. Chốt giá trị pinLeft cho destroyed. |
| 20 | VERIFY_PIN | Lc 4–6, PIN ASCII → rỗng. Đúng mở phiên và mở DEK. | verifyPin kiểm tra định dạng, OwnerPIN và CV; sai hợp lệ trả 63Cx hoặc 6983 khi khóa. | Implemented · review tĩnh | P0. Xác nhận SW, reset/deselect, độ dài và thứ tự kiểm tra. Sai định dạng trả 6A80 và không trừ lượt. |
| 24 | CHANGE_PIN | oldLen1 + oldPIN4–6 + newLen1 + newPIN4–6 (10–14 byte) → rỗng. VERIFY trước, giữ phiên. | changePin kiểm lại PIN cũ, từ chối PIN mới trùng, cập nhật bọc DEK và PIN trong transaction rồi xác thực PIN mới. | Implemented · review tĩnh | P0/P1. Kiểm tra Lc tối thiểu trước đọc byte độ dài, kiểm thử rollback/phiên. |
| 2C | UNBLOCK | PUK8 + newLen1 + newPIN4–6 (13–15 byte) → rỗng. PUK, kết thúc phiên sau thành công. | unblock cho cả active/PIN locked, bọc lại DEK và đổi PIN trong transaction. PUK hết lượt ghi destroyed và trả 6983. | Implemented · review tĩnh | P0/P1. Xác minh PUK retry/SW, mất điện, dọn phiên/khóa ở nhánh lỗi và destroyed. |
| 30 | GET_INFO | Case 2, Le=64 → profile100. Cần PIN, giữ phiên. | getInfo giải mã và gửi 100 byte. | Implemented · review tĩnh | P0. Xác minh Le, P1/P2 và SW trước VERIFY. |
| 31 | SET_INFO | Lc=54 hex → rỗng. name48 + dob4 + class32. Cần PIN, giữ phiên. | setInfo ghi offset 12–95 rồi mã hóa trong transaction. | Implemented · review tĩnh | P0/P1. Xác minh nhận nhiều đợt, BCD theo chính sách validation, rollback và giữ phiên. |
| 32 | GET_PHOTO | P1P2=index BE 0000–000C, Le=F0 → tối đa 240 byte. Cần PIN, giữ phiên. | getPhoto kiểm tra index, hiệu lực ảnh, đọc độ dài logic và giải mã khối. | Implemented · review tĩnh | P0/P1. Xác minh Le, dung lượng buffer đầu ra, 6A88 khi ảnh chưa hợp lệ và 6A86 khi vượt khối. |
| 33 | SET_PHOTO | P1P2=index BE 0000–000C. Lc 1–240, khối 0 có imgLen2, khối giữa đủ 240 → rỗng. Cần PIN, giữ phiên. | setPhoto yêu cầu đúng độ dài và thứ tự, commit từng khối, ảnh hợp lệ từ khối cuối. | Implemented · review tĩnh | P0/P1. Xác minh nhận 240 byte nhiều đợt, commit capacity, mất phản hồi giữa các khối và reset. |
| 34 | RENEW_CARD | PUK8 + newExpiryBCD4, Lc=0C → receipt37, Le=25 hex. Dùng PUK, xóa DEK tạm. | Thiếu handler. | Planned | P1. Cần chốt nguồn timestamp, chronology, counter, kiểm tra ngày và ảnh hưởng lên phiên PIN sẵn có. |
| 40 | BORROW | copyId8 + timestamp4, Lc=0C → receipt37, Le=25 hex. PIN, clear sau thành công. | Thiếu handler. | Planned | P1. Cần policy, ngày hết hạn/quá hạn, giới hạn sách/nợ, ID trùng và ghi nguyên tử. |
| 42 | RETURN | copyId8 + timestamp4, Lc=0C → receipt37, Le=25 hex. PIN, clear sau thành công. | Thiếu handler. | Planned | P1. Cần tính phạt, cập nhật ví/nợ, lịch sử, counter nguyên tử và SW khi không có sách. |
| 44 | GET_BORROWED | Case 2, Le=50 hex → 0–80 byte theo record16, không count. PIN, giữ phiên. | Thiếu handler. | Planned | P1. Chốt từ chối BookCopyID toàn 00 nếu dùng sentinel và kiểm tra danh sách rỗng. |
| 46 | GET_HISTORY | P1=00/01, P2=00, Le=F0 → 0–240 byte theo record16, mới nhất trước, không count. PIN, giữ phiên. | Thiếu handler. | Planned | P1. Cần ring 30 bản ghi, 15 mỗi trang, 6A86 cho trang sai và kiểm thử wrap. |
| 50 | TOPUP | amount4 + timestamp4, Lc=08 → receipt37, Le=25 hex. PIN, clear sau thành công. | Thiếu handler. | Planned | P1. Cần giới hạn 5.000.000 VND, 6906 khi vượt và giữ nguyên nợ. |
| 52 | PAY_FINE | amount4 + timestamp4, Lc=08 → receipt37, Le=25 hex. PIN, clear sau thành công. | Thiếu handler. | Planned | P1. Cần kiểm tra số tiền, số dư, nợ và ghi đồng bộ. |
| 54 | GET_BALANCE | Case 2, Le=08 → balance4 + debt4. PIN, giữ phiên. | Thiếu handler. | Planned | P1. Cần storage ví, định dạng unsigned BE và kiểm thử Le. |

- `P1/P2=0000` áp dụng ngoài ảnh và trang history. Source hiện chỉ kiểm index ảnh. Chưa xác nhận việc tuân thủ Le hay hành vi với Le ngắn, case APDU sai hoặc response lớn trên transport thực.
- ISSUE offset 0/8/9/15/23/31. Profile offset 0/12/60/64/96 tương ứng MSSV, tên, ngày sinh, lớp và hạn. Source sao chép profile 100 byte dưới dạng opaque. SET_INFO ghi đúng phạm vi 12–95.
- BorrowedRecord 16B offset 0/8/12 tương ứng ID8, borrowedAt4, dueAt4. HistoryRecord 16B offset 0/1/9/13 tương ứng type1, ID8, timestamp4, amount3. Receipt 37B offset 0/8/9/17/21/25/29/33. Contract dùng transaction types lần lượt 01 BORROW, 02 RETURN, 03 TOPUP, 04 PAY_FINE, 05 RENEW. Receipt dùng ID toàn 00 cho nghiệp vụ ngoài sách. Amount lần lượt là 0, tiền phạt, tiền nạp, tiền trả nợ, 0. Golden vectors cần xác nhận với Backend.
- SW hiện có theo nhánh source gồm `63Cx` khi sai PIN/PUK còn lượt, `6983` khi hết lượt/destroyed, `6982` khi thiếu xác thực, `6985` khi sai trạng thái, `6700` khi sai độ dài, `6A80` khi dữ liệu sai, `6A84` cho ảnh quá lớn, `6A86` cho index ảnh sai, `6A88` cho ảnh vắng và `6F00` cho lỗi CV/độ dài ảnh đã lưu bất thường. `9000` là kết thúc thành công của JCRE. `6A82` cho SELECT phụ thuộc runtime. `6901`–`6906`, chronology và lỗi không tìm thấy sách chờ nghiệp vụ mới.
- ISSUE, CHANGE_PIN, UNBLOCK, SET_INFO và mỗi khối SET_PHOTO có transaction riêng. Counter mới được cấp phát và khởi tạo về 0 khi issue. Chưa có bước tăng counter, history hoặc receipt.

## 5. Lệnh có xử lý

`01`, `04`, `20`, `24`, `2C`, `30`, `31`, `32`, `33`. Có luồng xử lý trong Java. [Bảng trạng thái](APPLET_IMPLEMENTATION_STATUS.md) ghi mức chứng cứ cho từng lệnh.

## 6. Lệnh còn thiếu

`34` RENEW_CARD, `40` BORROW, `42` RETURN, `44` GET_BORROWED, `46` GET_HISTORY, `50` TOPUP, `52` PAY_FINE, `54` GET_BALANCE. Policy hiện mới lưu, chưa được tiêu thụ bởi nghiệp vụ. Chưa có storage sách đang mượn, ví, history hoặc thời gian giao dịch gần nhất.

## 7. Lỗi và rủi ro kỹ thuật

| Mức | Bằng chứng và nguyên nhân | Ảnh hưởng | Hướng xử lý đề xuất |
|---|---|---|---|
| P0 | LibraryApplet.process gọi checkNotDestroyed trước dispatch. PinManager.getStatus chỉ lấy lượt thật khi state active. | Backend không phân biệt PIN locked với destroyed qua GET_STATUS. Chỉ sửa dispatch sẽ cho destroyed trả 3/5 mặc định. | Cho GET_STATUS đi qua, giữ 6983 cho lệnh khác, lấy lượt thực theo quy ước đã chốt. Backend parse 11 byte, Android hiển thị state 03. |
| P0 | PinManager.readData đọc Lc từ header và gọi setIncomingAndReceive một lần. Caller đọc payload trong APDU buffer. | Lệnh hợp lệ, đặc biệt ISSUE và SET_PHOTO, có thể trả 6700 khi nhận phân đoạn. Tích lũy thẳng trong APDU buffer cần kiểm tra dung lượng. | Dùng độ dài/offset incoming theo API kit, nhận nhiều đợt vào vùng đệm có giới hạn và xác nhận đủ dữ liệu trước parse. Kiểm trực tiếp với CardGateway. |
| P0 | LibraryApplet.process không thực thi P1/P2 mặc định. PinManager.changePin đọc oldLen trước guard Lc tối thiểu. | Header sai có thể được chấp nhận, payload lỗi có thể đọc byte ngoài miền dữ liệu hợp lệ và dẫn đến SW thiếu nhất quán. | Kiểm P1/P2 theo INS, kiểm Lc/các trường độ dài trước truy cập. Chốt thứ tự SW khi nhiều điều kiện cùng sai. |
| P0 | ProfileStore.getInfo và PhotoStore.getPhoto chép response vào APDU buffer, đặc biệt ảnh đến 240B. | Lỗi runtime nếu buffer nhỏ hơn response hoặc Le không phù hợp. | Xác minh buffer và case 2 trên transport mục tiêu. Nếu cần, gửi từ vùng đệm riêng bằng API outgoing phù hợp. |
| P0 | AID install dựa trên tham số register; instanceaid Debug rỗng. Cả 9 handler chưa được kiểm chứng runtime. | Backend có thể SELECT nhầm instance hoặc dựa vào hành vi SW/phiên chưa được chứng minh. | Xác minh AID hiệu lực và chạy suite 9 lệnh với một instance thử nghiệm. |
| P1 | LibraryApplet.issueCard kiểm ASCII PIN/PUK nhưng bỏ qua padding PINslot. ProfileStore.saveIssueData/setInfo lưu byte policy/profile theo layout mà chưa kiểm giá trị. | Có thể cấp dữ liệu cấu hình/ngày lỗi hoặc Backend/Applet xử lý khác nhau. | Enforce padding; thống nhất phạm vi policy, BCD/ngày lịch, UTF-8 và SW trước bổ sung validation. |
| P1 | PinManager.unblock chỉ dọn phiên ở đường thành công. Nhánh PUK sai hết lượt ghi destroyed và ném lỗi ngay. KeyManager.checkCv chỉ dọn mảng khóa. | Cần xác minh vòng đời xác thực, khóa tạm và tính nhất quán nếu mất điện giữa cập nhật lượt PUK và state. | Kiểm fault/reset, dọn phiên ở chuyển destroyed và xác định quy tắc dọn phiên khi PUK hoặc thao tác khóa thất bại. |
| P1 | PhotoStore.setPhoto commit từng khối và chỉ lưu tiến độ trong RAM, khối 0 vô hiệu hóa ảnh cũ. | Reset/deselect hoặc gián đoạn làm ảnh chưa hoàn tất không đọc được. Mất phản hồi khối tiếp theo có thể làm retry cùng index trả 6985. | Kiểm tra boundary, gián đoạn và khởi động lại từ khối 0. CardGateway điều phối toàn upload trong một phiên. |
| P1 | Các transaction hiện tại không đo commit capacity. Counter chỉ có chỗ khởi tạo. | Cần chứng minh rollback của phát hành, PIN/PUK, hồ sơ, ảnh và giao dịch tương lai. | Đo commit capacity trên JCIDE/target, fault test tại commit và xác minh dữ liệu trước/sau. |
| P1 | Contract đề xuất case 4 cho receipt và RENEW chưa có nguồn timestamp/counter rõ. | Receipt hoặc thứ tự history có thể khác với cách Backend đối soát. | Chốt mục 12 trước Phase B, thử case 4 trên transport thực và thống nhất golden vectors. |
| P1 | Cơ chế nhiều thẻ ảo và mất phản hồi thuộc Backend, chưa có bằng chứng tích hợp. | Lẫn phiên/DEK giữa người dùng, hoặc cập nhật MySQL hai lần sau retry. | Chứng minh cách ly instance và tuần tự hóa phiên. Đối soát UNKNOWN với history/counter trước retry. |
| P2 | KeyManager dùng KDF 100 vòng SHA-256, AES-ECB một khối để bọc DEK và CV 4 byte. ProfileStore/PhotoStore dùng CBC với IV mà không có MAC. | Bảo mật nguyên mẫu còn hạn chế trước kiểm tra ngoại tuyến và sửa đổi dữ liệu lưu. | Đánh giá cơ chế có xác thực và KDF phù hợp khả năng kit. Xin duyệt trước mọi thay đổi dữ liệu hoặc giao thức. |
| P2 | KeyManager.clearSession dọn mảng nhưng không gọi clearKey. AESKey của ba lớp dùng TRANSIENT_DESELECT nên dọn mảng khi applet vẫn selected chưa trực tiếp xóa vật liệu trong đối tượng khóa. | Khóa có thể còn trong đối tượng lâu hơn vòng đời phiên nghiệp vụ. | Xác định owner dọn AESKey và buffer nhạy cảm ở kết thúc phiên/nhánh lỗi. Xác minh theo runtime. |

## 8. Bộ nhớ và transaction

- Persistent đo từ khai báo các mảng byte là ít nhất **3.320 byte** gồm ảnh 3.104, hồ sơ 128, policy 8, counter 4, cardId 8 và vật liệu bọc khóa/salt/CV 68. Chi phí đối tượng, OwnerPIN, AESKey, Cipher, journal và runtime cần đo riêng.
- Transient khai báo gồm 96 byte mảng KeyManager, 240 byte ProfileStore, 496 byte PhotoStore và 2 short tiến độ upload. APDU buffer và trạng thái crypto nằm ngoài số này. Sách và history mục tiêu cần ít nhất 80 + 480 byte payload, ngoài metadata, ví và phần bảo vệ khi lưu.
- ISSUE gom PIN/PUK, khóa, policy, profile, counter và state. CHANGE_PIN/UNBLOCK ghi khóa bọc cùng PIN. SET_INFO ghi IV và ciphertext. SET_PHOTO ghi mỗi khối với validity theo khối đầu/cuối. Các ghi ciphertext dùng Util.arrayCopy; arrayCopyNonAtomic chủ yếu dùng cho buffer transient. Xác minh commit capacity, rollback và semantics OwnerPIN trên target.
- Giao dịch tương lai cần làm validation và tính kết quả trước khi mở transaction, ghi nghiệp vụ/history/counter cùng lần commit rồi mới phát receipt. Kiểm lỗi overflow unsigned ở dueAt, debt, amount 24-bit và counter. Đối soát khi phản hồi bị mất sau commit.

## 9. Bảo mật

DEK AES-128 ngẫu nhiên bọc riêng theo PIN/PUK với salt riêng. Hồ sơ và ảnh dùng AES-CBC với IV ngẫu nhiên. Xác thực PIN dựa trên OwnerPIN và DEK được mở bọc sau VERIFY thành công. Các giới hạn về KDF, toàn vẹn và dọn đối tượng khóa nằm ở mục 7. Receipt 37 byte v1 không có MAC. Đường Android–Backend dùng TLS, đường Backend–Simulator cần được bảo vệ. Log và test fixtures phải tránh PIN/PUK thật, DEK và KEK.

## 10. Trạng thái build và kiểm thử JCIDE

Đã kiểm tra tĩnh file Java, config, danh sách artifact và tình trạng Git. CAP/JCA/EXP đã tồn tại; chưa xác lập chúng được build từ đúng source hiện tại. Chưa chạy compiler, converter, SELECT, APDU runtime, Backend hoặc đầu cuối. Chưa kiểm chứng AES/SHA-256, hỗ trợ int, buffer và commit capacity trên môi trường thực thi.

Các ca kiểm thử cần chạy ở Phase A gồm SELECT/GET_STATUS mọi trạng thái, issue trùng, sai PIN/PUK tới hết lượt, CHANGE_PIN rồi đọc hồ sơ, UNBLOCK rồi bắt buộc VERIFY, reset/deselect, P1/P2 sai, Lc/Le biên và nhận phân đoạn. Kiểm ảnh 1, 238, 239, 240, 241 và 3072 byte dữ liệu thử, với prefix 2 byte, cùng index sai, thiếu/retry khối và reset. Fixture 1 byte dùng kiểm tra framing, không đại diện cho JPEG hợp lệ.

## 11. Roadmap triển khai đề xuất

1. **A** Xử lý P0 đã xác nhận, xây bộ APDU golden/negative cho 9 handler và kiểm fault/commit.
2. **B** Chốt quyết định giao thức còn mở. Thêm storage và 8 handler, kiểm receipt 37 byte, clear PIN sau commit, history vòng 30 và tính nguyên tử.
3. **C** Tích hợp CardGateway và VirtualCardManager, xác minh cô lập phiên và đối soát UNKNOWN qua counter/history trước retry.
4. **D** Chạy đủ 17 lệnh, kiểm bảo mật và end-to-end Android → Backend → Simulator. Đóng băng Contract khi hai phía xác nhận hành vi thực tế.

## 12. Các câu hỏi cần phê duyệt

1. **RENEW_CARD.** Request 12 byte không có timestamp nhưng receipt/history cần timestamp. Contract trỏ tới mục 7.9 cho counter của RENEW, trong file mục 7 là bảng C-01–C-13 và không có mục 7.9 tương ứng. Cần chốt nguồn timestamp, việc tăng counter/ghi history, chronology, quy tắc ngày mới và việc giữ hay kết thúc phiên PIN có sẵn. Thêm trường request sẽ tác động trực tiếp CardGateway và cần phiên bản được phê duyệt.
2. **Quy ước lỗi và dữ liệu.** Chốt lượt thử trả về cho destroyed, SW khi nhiều điều kiện cùng sai, validation policy/BCD, BookCopyID toàn 00, ngày hiệu lực hết hạn và giới hạn tràn counter. Backend cần mapping ổn định để Android hiển thị chính xác.
3. **Receipt và Le.** Chốt hành vi với case 3 cũ, case 4 `Le=25` hex và Le ngắn dựa trên JCIDE. Chốt golden vectors receipt, bao gồm amount của RETURN khi tiền phạt được chia giữa số dư và nợ.
4. **Môi trường và migration.** Xác nhận kit/Simulator dùng nghiệm thu, cách cấp instance cho nhiều thẻ ảo và chính sách tương thích nếu layout persistent hoặc cơ chế mật mã đổi. Chưa có quyết định xóa hoặc nâng cấp dữ liệu thẻ đang dùng.

## 13. Kết quả Phase A

| Phát hiện ban đầu | Thay đổi và bằng chứng mới |
|---|---|
| C-01 SELECT và AID | Cài CAP vào Oracle Java Card Simulator với instance AID `F04C49420001`. SELECT và chuỗi phát hành/xác thực/đọc hồ sơ vượt kiểm thử. AID runtime của JCIDE/JAVACOS còn chờ chứng minh. |
| C-02 GET_STATUS destroyed | LibraryApplet cho GET_STATUS qua guard. PinManager trả state 03, lượt PIN/PUK hiện tại và CardID. Lượt PUK cuối trả 6983, đọc status sau đó trả 11 byte và 9000. |
| C-03 Length và phân đoạn | PinManager.readData dùng getIncomingLength/getOffsetCdata, nhận thêm bằng receiveBytes, kiểm vùng nguồn và đích, tập hợp vào vùng transient 240 byte. Handler đọc offset trong vùng dữ liệu đã xác thực. Runtime chạy Lc 131/240 và ca Lc sai; nhánh nhiều lần receiveBytes chưa có phép đo hoặc ca cưỡng bức. |
| C-06 Dữ liệu ảnh | PhotoStore gửi phản hồi bằng sendBytesLong. Vùng phản hồi được giữ đến APDU kế tiếp hoặc deselect, vì trên Oracle xóa ngay sau sendBytesLong làm dữ liệu trả về thành số 0. Runtime xác nhận ảnh một khối, nhiều khối, 3.072 byte và reset giữa upload. |
| C-07 và C-13 | LibraryApplet kiểm P1/P2 mặc định, PhotoStore kiểm index. Bản build mới đã chạy đủ chín handler trên Oracle, gồm SW lỗi và lifecycle phiên. Bằng chứng runtime, vector và phiên bản build có trong báo cáo sẵn sàng tích hợp. |

Vẫn cần kiểm thử trên runtime JCIDE/JAVACOS và CardGateway thật, xác minh T=0/Le biên và phân đoạn incoming, dung lượng commit/rollback khi mất điện, cách ly nhiều thẻ. Các vấn đề KDF, tính toàn vẹn và dọn đối tượng khóa thuộc phạm vi đã ghi ở mục 7–9. Tám INS tương lai và các quyết định về receipt/RENEW_CARD tiếp tục theo roadmap.
