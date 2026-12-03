# Hướng dẫn làm việc với Smart Library Applet

- Đọc [ngữ cảnh dự án](docs/APPLET_PROJECT_CONTEXT.md) và [trạng thái triển khai](docs/APPLET_IMPLEMENTATION_STATUS.md) trước khi làm việc.
- Đọc toàn bộ APDU Contract theo đường dẫn trong tài liệu ngữ cảnh trước khi thay đổi giao thức. Nếu đường dẫn không truy cập được, báo rõ và xin bản Contract để đối chiếu.
- Đối chiếu thay đổi với source hiện tại, tuân thủ phạm vi nhiệm vụ và kiến trúc đã duyệt. AID, INS, layout, SW và dữ liệu persistent chỉ thay đổi sau khi người dùng phê duyệt.
- Ghi rõ kết quả build, chạy APDU trên Simulator và tích hợp Backend theo bằng chứng thực tế. Dùng dữ liệu giả cho test và tránh ghi PIN/PUK hoặc khóa vào log.
