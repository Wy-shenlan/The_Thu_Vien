# Trạng thái triển khai applet

Phase A. **Built** chỉ CAP từ source bằng JAVACOS/FTSAFE 2.2.2. **Tested** chỉ các vector đã chạy trên Oracle Java Card Simulator v26.0 qua T=1. **Integrated** theo bằng chứng gọi qua Spring Boot.

| INS | Command | Implemented | Built | Tested | Integrated | Notes |
|---|---|---|---|---|---|---|
| 01 | ISSUE_CARD | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Lc 131, PINslot padding, issue trùng và hồ sơ vòng đọc lại. |
| 04 | GET_STATUS | Có | CAP 2.2.2 | Oracle T=1 PASS. JCIDE PC/SC BLANK PASS | Backend POC BLANK PASS | Oracle kiểm blank, active, PIN locked và destroyed. |
| 20 | VERIFY_PIN | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | PIN đúng, sai định dạng, sai độ dài và khóa sau 3 lần. Kiểm phiên qua reset/deselect. |
| 24 | CHANGE_PIN | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Đổi PIN giữ phiên và giữ nguyên hồ sơ. Payload ngắn và trường chiều dài sai bị từ chối. |
| 2C | UNBLOCK | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Mở khóa, xác thực lại bằng PIN mới, PUK sai đến destroyed. |
| 30 | GET_INFO | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Hồ sơ khớp từng byte trước/sau cập nhật. Yêu cầu VERIFY lại sau reset/deselect. |
| 31 | SET_INFO | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Ghi đúng 84 byte, đọc lại khớp và giữ MSSV/hạn thẻ. |
| 32 | GET_PHOTO | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Đọc khối đến 240 byte, ảnh nhiều khối, ảnh vắng, index sai và gián đoạn. |
| 33 | SET_PHOTO | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Ảnh 1–3072 byte, boundary có prefix 2 byte, sai thứ tự và reset giữa upload. |
| 34 | RENEW_CARD | Planned | — | — | — | P1. Cần chốt nguồn timestamp, chronology, counter, kiểm tra ngày và ảnh hưởng lên phiên PIN sẵn có. |
| 40 | BORROW | Planned | — | — | — | P1. Cần policy, ngày hết hạn/quá hạn, giới hạn sách/nợ, ID trùng và ghi nguyên tử. |
| 42 | RETURN | Planned | — | — | — | P1. Cần tính phạt, cập nhật ví/nợ, lịch sử, counter nguyên tử và SW khi không có sách. |
| 44 | GET_BORROWED | Planned | — | — | — | P1. Chốt từ chối BookCopyID toàn 00 nếu dùng sentinel và kiểm tra danh sách rỗng. |
| 46 | GET_HISTORY | Planned | — | — | — | P1. Cần ring 30 bản ghi, 15 mỗi trang, 6A86 cho trang sai và kiểm thử wrap. |
| 50 | TOPUP | Planned | — | — | — | P1. Cần giới hạn 5.000.000 VND, 6906 khi vượt và giữ nguyên nợ. |
| 52 | PAY_FINE | Planned | — | — | — | P1. Cần kiểm tra số tiền, số dư, nợ và ghi đồng bộ. |
| 54 | GET_BALANCE | Planned | — | — | — | P1. Cần storage ví, định dạng unsigned BE và kiểm thử Le. |

SELECT và AID instance đã xác nhận trên Oracle Simulator. Runtime JCIDE/JAVACOS, T=0, nhánh nhận phân đoạn cưỡng bức và Spring Boot CardGateway đang chờ kiểm chứng. Xem [báo cáo sẵn sàng tích hợp](APPLET_INTEGRATION_READINESS.md).

**JCIDE qua PC/SC.** Probe Java và `PcscSimulatorPocTest` phía Backend đều xác nhận SELECT `F04C49420001` và GET_STATUS BLANK qua `JAVACOS Virtual Contact Reader 0`. Xem [báo cáo kết nối](APPLET_PCSC_CONNECTION.md).

**Luồng phát hành.** CAP JAVACOS 2.2.2 được build lại và các vector Oracle chạy lại với 102 kết quả đạt. Lượt ghi JCIDE đang chờ bàn giao đầu đọc và thẻ BLANK dành riêng. Xem [báo cáo kiểm thử phát hành](APPLET_ISSUE_CARD_TEST_REPORT.md).
