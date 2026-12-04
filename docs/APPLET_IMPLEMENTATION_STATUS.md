# Trạng thái triển khai applet

**Built** ghi CAP từ source bằng JAVACOS/FTSAFE 2.2.2. **Tested** ghi riêng kết quả Oracle Simulator và Java PC/SC trên JCIDE. **Integrated** ghi bằng chứng qua Spring Boot.

| INS | Command | Implemented | Built | Tested | Integrated | Notes |
|---|---|---|---|---|---|---|
| 01 | ISSUE_CARD | Có | CAP 2.2.2 | Oracle T=1 PASS. JCIDE PC/SC 131B PASS | Chưa chạy API phát hành | JCIDE chuyển BLANK → ACTIVE một lần. Oracle có thêm ca lỗi padding và issue trùng. |
| 04 | GET_STATUS | Có | CAP 2.2.2 | Oracle T=1 PASS. JCIDE PC/SC BLANK và ACTIVE PASS | Backend POC BLANK PASS, REST nhiều lần PASS theo Backend | JCIDE ACTIVE trả đúng CardID và giữ persistent state sau reset. |
| 20 | VERIFY_PIN | Có | CAP 2.2.2 | Oracle T=1 PASS. JCIDE PC/SC PIN hợp lệ PASS | Chưa chạy luồng phát hành | JCIDE duy trì phiên qua 10 giây idle, VERIFY lại thành công sau reset/deselect. |
| 24 | CHANGE_PIN | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Đổi PIN giữ phiên và giữ nguyên hồ sơ. Payload ngắn và trường chiều dài sai bị từ chối. |
| 2C | UNBLOCK | Có | CAP 2.2.2 | Oracle T=1 PASS | Chưa chạy | Mở khóa, xác thực lại bằng PIN mới, PUK sai đến destroyed. |
| 30 | GET_INFO | Có | CAP 2.2.2 | Oracle T=1 PASS. JCIDE PC/SC 100B PASS | Chưa chạy luồng phát hành | JCIDE so trùng 100 byte và trả 6982 trước VERIFY lại sau reset/deselect. |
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

SELECT và AID instance đã xác nhận trên Oracle và JCIDE/PC/SC T=1. T=0, phân đoạn cưỡng bức và API phát hành qua Spring Boot còn chờ kiểm chứng. Xem [báo cáo sẵn sàng tích hợp](APPLET_INTEGRATION_READINESS.md).

**JCIDE qua PC/SC.** Probe Java và `PcscSimulatorPocTest` phía Backend đều xác nhận SELECT `F04C49420001` và GET_STATUS BLANK qua `JAVACOS Virtual Contact Reader 0`. Xem [báo cáo kết nối](APPLET_PCSC_CONNECTION.md).

**Milestone M0/M1.** Baseline local `06a9376` lưu source Phase A và CAP Debug. Build JAVACOS 2.2.2 khớp 11/11 component của CAP Debug và Oracle chạy lại 102 kiểm tra đạt. Backend báo 8 Simulator opt-in tests của REST Card Session đã PASS. Xem [baseline M1](handoffs/M1_APPLET_RESULT.md).

**Final smoke JCIDE.** ISSUE_CARD, GET_STATUS ACTIVE, VERIFY_PIN và GET_INFO 100B đã PASS trực tiếp qua Java PC/SC. Applet READY cho tích hợp phát hành M2. Reader đã giải phóng, thẻ fixture cuối ACTIVE. API phát hành Backend REST cần lượt thử riêng trên thẻ BLANK khác được cấp. Xem [báo cáo JCIDE](handoffs/M1_APPLET_JCIDE_ISSUE_RESULT.md).
