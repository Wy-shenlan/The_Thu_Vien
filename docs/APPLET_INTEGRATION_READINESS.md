# Sẵn sàng tích hợp Smart Library CardGateway

**Kết quả trên Oracle Java Card Simulator v26.0 (Java Card 3.2), T=1.** 101 APDU và 1 thao tác reset đạt kỳ vọng. Chuỗi SELECT → GET_STATUS → ISSUE_CARD → VERIFY_PIN → GET_INFO đạt ở các bước 4–8, gồm so sánh đủ 100 byte hồ sơ. Môi trường build dùng bộ JAVACOS/Java Card 2.2.2. Xác nhận runtime JCIDE/JAVACOS và Spring Boot CardGateway vẫn còn mở.

## Kết nối và quy ước cho Backend

- Cài CAP mới lên một thẻ ảo sạch. Package AID `F04C494200`, instance AID `F04C49420001`. Đợt thử dùng Oracle socket provider nối `127.0.0.1:19025` và kênh cơ bản T=1. Đây là endpoint riêng của phiên thử, đã dừng sau kiểm thử. Với JCIDE, chọn đúng virtual reader và instance đã cài. Tên reader/slot và giao thức của runtime nghiệm thu cần xác nhận tại máy chạy. Đừng dùng địa chỉ Oracle làm mặc định cho JCIDE.
- CardGateway giữ cùng reader, card handle, instance và kênh cơ bản từ SELECT đến hết chuỗi. CLA nghiệp vụ `80`. P1/P2 bằng `0000` ngoài các lệnh ảnh, dùng P1P2 làm index BE từ 0 đến 12. Case 2 chỉ gửi Le sau header, với GET_STATUS `0B`, GET_INFO `64`, GET_PHOTO `F0`.
- GET_STATUS trả `state1 | pinLeft1 | pukLeft1 | CardID8` ngay cả khi state `03`. Với destroyed, code báo lượt thử thực của OwnerPIN, vì vậy PIN còn lượt vẫn có thể đi cùng PUK bằng 0. Dựa vào state để xác định trạng thái.
- Tách SW khỏi dữ liệu khi parse. `9000` là thành công, `63Cx` là sai PIN/PUK còn x lượt, `6982` cần VERIFY lại, `6983` là khóa hoặc destroyed, `6985` là thao tác sai trạng thái, `6700` là sai chiều dài và `6A86` là P1/P2 sai. Các SW xác thực và thao tác ghi cần xử lý theo ngữ cảnh, tránh tự gửi lại.
- VERIFY mở phiên. Reset, deselect và UNBLOCK thành công kết thúc phiên. CHANGE_PIN thành công giữ phiên. Với ảnh, dữ liệu logic là `imgLen2 BE | bytes`, các khối liên tiếp tối đa 240 byte. Khi upload bị ngắt, bắt đầu lại ở khối 0, rồi đọc đủ số khối từ prefix.
- Chiều dài, offsets và PIN/PUK ASCII lấy theo Contract. Tắt log payload có PIN/PUK. Xác minh quyền sở hữu thẻ và điều phối truy cập đồng thời ở Backend.

## Bằng chứng build và kiểm tra tĩnh

- Đã biên dịch cả năm lớp với javac 11.0.9 của JCIDE, `-source 1.7 -target 1.7 -encoding windows-1252` và API jar JAVACOS 2.2.2. Compiler có một cảnh báo bootstrap class path. Converter FTSAFE ft222 (Java Card 2.2.2 v1.3) thành công, 0 lỗi và 0 cảnh báo, tạo CAP/EXP/JCA. CAP SHA-256 `E47B202B7DA5DE6F59F09FBDB74866E56AE4CD5D66551FF91573844FD887F468`.
- Static review đối chiếu C-02, C-03, C-06, C-13 của Contract. `LibraryApplet` xử lý header và cho GET_STATUS chạy khi destroyed. `PinManager` kiểm chiều dài thật và tập hợp các đợt nhận vào buffer transient. ISSUE_CARD kiểm phần đệm PIN. `ProfileStore` đọc dữ liệu đã xác thực và dùng APDU buffer khi gửi 100 byte. `PhotoStore` đọc khối đã xác thực và gửi bằng `sendBytesLong`; buffer nguồn được xóa ở APDU kế tiếp hoặc deselect để JCRE truyền đủ dữ liệu.
- Lượt chạy đầu phát hiện byte dữ liệu bằng 0 khi buffer nguồn bị xóa trước khi Oracle chuyển response; sửa vòng đời buffer rồi chạy lại. Một ca CLA ban đầu dùng `81`, bị SmartcardIO ánh xạ về kênh 0. Vector cuối dùng `A0` và quan sát `6E00`.

Để tái tạo CAP trong một thư mục output riêng, chạy từ gốc repository với PowerShell.

```powershell
$sdk = 'C:/JavaCardKit/SDK/Tools'
$kit = "$sdk/ChipPack/JAVACOS/lib/java_card_kit/2_2_2"
$out = Join-Path (Get-Location) 'validation-output'
New-Item -ItemType Directory -Force "$out/classes" | Out-Null
$src = (Get-ChildItem TheThuVien/TheThuVien/src/library/*.java).FullName
& "$sdk/jdk/bin/javac.exe" -source 1.7 -target 1.7 -encoding windows-1252 -g -classpath "$kit/lib/api.jar" -d "$out/classes" $src
if ($LASTEXITCODE -ne 0) { throw 'Applet compilation failed' }
& "$sdk/jdk/bin/java.exe" -jar "$sdk/JCIDE/builder/converter/ft222/ft222.jar" -i -debug -classdir "$out/classes" -exportpath "$kit/export_files/api_export_files" -d $out -out CAP EXP JCA -applet 0xF0:0x4C:0x49:0x42:0x00:0x01 library.LibraryApplet library 0xF0:0x4C:0x49:0x42:0x00 1.0
if ($LASTEXITCODE -ne 0) { throw 'CAP conversion failed' }
```

## Vector, response dự kiến và response thực tế

Chạy theo thứ tự trên instance thử mới cài. PIN/PUK, hồ sơ và ảnh đều là fixture giả. Payload ảnh kiểm framing và đối chiếu byte. `XX×n` nghĩa là lặp byte hex `XX` đúng n lần. `P0` và `P1` là ký hiệu fixture hồ sơ, độc lập với trường header P1. Các cột response bao gồm SW cuối. PASS so sánh toàn bộ response từng byte, trừ SELECT security domain chỉ kiểm SW và reset được kiểm tiếp qua các lệnh sau reset.

| Ký hiệu | Byte hex theo thứ tự |
|---|---|
| P0 | `53 30 30 31 00×8 41 4C 49 43 45 00×43 20 05 01 02 43 53 31 00×29 20 27 12 31` |
| P1 | `53 30 30 31 00×8 42 4F 42 00×45 20 06 03 04 43 53 32 00×29 20 27 12 31` |
| ISSUE | `80 01 00 00 83 01 02 03 04 05 06 07 08 04 31 32 33 34 00 00 38 37 36 35 34 33 32 31 05 0E 07 D0 00 00 C3 50 P0` |
| ISSUE-BAD-PAD | `80 01 00 00 83 01 02 03 04 05 06 07 08 04 31 32 33 34 01 00 38 37 36 35 34 33 32 31 05 0E 07 D0 00 00 C3 50 P0` |
| SET-INFO | `80 31 00 00 54 42 4F 42 00×45 20 06 03 04 43 53 32 00×29` |

| # | Ca | APDU hoặc thao tác | Expected | Actual | Kết quả |
|---|---|---|---|---|---|
| 1 | SELECT applet | `00 A4 04 00 06 F0 4C 49 42 00 01` | `90 00` | `90 00` | PASS |
| 2 | ISSUE_CARD short | `80 01 00 00 01 00` | `67 00` | `67 00` | PASS |
| 3 | ISSUE_CARD invalid PIN padding | `ISSUE-BAD-PAD` | `6A 80` | `6A 80` | PASS |
| 4 | SELECT applet | `00 A4 04 00 06 F0 4C 49 42 00 01` | `90 00` | `90 00` | PASS |
| 5 | GET_STATUS blank | `80 04 00 00 0B` | `00 03 05 00×8 90 00` | `00 03 05 00×8 90 00` | PASS |
| 6 | ISSUE_CARD | `ISSUE` | `90 00` | `90 00` | PASS |
| 7 | VERIFY_PIN correct | `80 20 00 00 04 31 32 33 34` | `90 00` | `90 00` | PASS |
| 8 | GET_INFO original | `80 30 00 00 64` | `P0 90 00` | `P0 90 00` | PASS |
| 9 | GET_STATUS active | `80 04 00 00 0B` | `01 03 05 01 02 03 04 05 06 07 08 90 00` | `01 03 05 01 02 03 04 05 06 07 08 90 00` | PASS |
| 10 | ISSUE_CARD duplicate | `ISSUE` | `69 85` | `69 85` | PASS |
| 11 | GET_STATUS wrong P1 | `80 04 01 00 0B` | `6A 86` | `6A 86` | PASS |
| 12 | GET_INFO wrong P2 | `80 30 00 01 64` | `6A 86` | `6A 86` | PASS |
| 13 | Wrong CLA | `A0 04 00 00 0B` | `6E 00` | `6E 00` | PASS |
| 14 | Unsupported INS | `80 7F 00 00` | `6D 00` | `6D 00` | PASS |
| 15 | GET_PHOTO missing | `80 32 00 00 F0` | `6A 88` | `6A 88` | PASS |
| 16 | GET_PHOTO invalid index | `80 32 00 0D F0` | `6A 86` | `6A 86` | PASS |
| 17 | VERIFY malformed length | `80 20 00 00 03 31 32 33` | `67 00` | `67 00` | PASS |
| 18 | VERIFY malformed ASCII | `80 20 00 00 04 41 32 33 34` | `6A 80` | `6A 80` | PASS |
| 19 | CHANGE_PIN short | `80 24 00 00 01 04` | `67 00` | `67 00` | PASS |
| 20 | CHANGE_PIN malformed inner length | `80 24 00 00 0A FF 00×9` | `67 00` | `67 00` | PASS |
| 21 | CHANGE_PIN | `80 24 00 00 0A 04 31 32 33 34 04 35 36 37 38` | `90 00` | `90 00` | PASS |
| 22 | GET_INFO after CHANGE_PIN | `80 30 00 00 64` | `P0 90 00` | `P0 90 00` | PASS |
| 23 | SET_INFO short | `80 31 00 00 01 00` | `67 00` | `67 00` | PASS |
| 24 | SET_INFO | `SET-INFO` | `90 00` | `90 00` | PASS |
| 25 | GET_INFO updated | `80 30 00 00 64` | `P1 90 00` | `P1 90 00` | PASS |
| 26 | SET_PHOTO invalid length field | `80 33 00 00 02 00 00` | `6A 80` | `6A 80` | PASS |
| 27 | SET_PHOTO out of sequence | `80 33 00 01 01 A5` | `69 85` | `69 85` | PASS |
| 28 | SET_PHOTO single byte photo | `80 33 00 00 03 00 01 A5` | `90 00` | `90 00` | PASS |
| 29 | GET_PHOTO single byte photo | `80 32 00 00 F0` | `00 01 A5 90 00` | `00 01 A5 90 00` | PASS |
| 30 | GET_PHOTO past end | `80 32 00 01 F0` | `6A 86` | `6A 86` | PASS |
| 31 | SET_PHOTO 238B block 0 | `80 33 00 00 F0 00 EE C7×238` | `90 00` | `90 00` | PASS |
| 32 | GET_PHOTO 238B block 0 | `80 32 00 00 F0` | `00 EE C7×238 90 00` | `00 EE C7×238 90 00` | PASS |
| 33 | SET_PHOTO 239B block 0 | `80 33 00 00 F0 00 EF C7×238` | `90 00` | `90 00` | PASS |
| 34 | SET_PHOTO 239B block 1 | `80 33 00 01 01 C7` | `90 00` | `90 00` | PASS |
| 35 | GET_PHOTO 239B block 0 | `80 32 00 00 F0` | `00 EF C7×238 90 00` | `00 EF C7×238 90 00` | PASS |
| 36 | GET_PHOTO 239B block 1 | `80 32 00 01 F0` | `C7 90 00` | `C7 90 00` | PASS |
| 37 | SET_PHOTO 240B block 0 | `80 33 00 00 F0 00 F0 C7×238` | `90 00` | `90 00` | PASS |
| 38 | SET_PHOTO 240B block 1 | `80 33 00 01 02 C7 C7` | `90 00` | `90 00` | PASS |
| 39 | GET_PHOTO 240B block 0 | `80 32 00 00 F0` | `00 F0 C7×238 90 00` | `00 F0 C7×238 90 00` | PASS |
| 40 | GET_PHOTO 240B block 1 | `80 32 00 01 F0` | `C7 C7 90 00` | `C7 C7 90 00` | PASS |
| 41 | SET_PHOTO 241B block 0 | `80 33 00 00 F0 00 F1 C7×238` | `90 00` | `90 00` | PASS |
| 42 | SET_PHOTO 241B block 1 | `80 33 00 01 03 C7 C7 C7` | `90 00` | `90 00` | PASS |
| 43 | GET_PHOTO 241B block 0 | `80 32 00 00 F0` | `00 F1 C7×238 90 00` | `00 F1 C7×238 90 00` | PASS |
| 44 | GET_PHOTO 241B block 1 | `80 32 00 01 F0` | `C7 C7 C7 90 00` | `C7 C7 C7 90 00` | PASS |
| 45 | SET_PHOTO max block 0 | `80 33 00 00 F0 0C 00 A5×238` | `90 00` | `90 00` | PASS |
| 46 | SET_PHOTO max block 1 | `80 33 00 01 F0 A5×240` | `90 00` | `90 00` | PASS |
| 47 | SET_PHOTO max block 2 | `80 33 00 02 F0 A5×240` | `90 00` | `90 00` | PASS |
| 48 | SET_PHOTO max block 3 | `80 33 00 03 F0 A5×240` | `90 00` | `90 00` | PASS |
| 49 | SET_PHOTO max block 4 | `80 33 00 04 F0 A5×240` | `90 00` | `90 00` | PASS |
| 50 | SET_PHOTO max block 5 | `80 33 00 05 F0 A5×240` | `90 00` | `90 00` | PASS |
| 51 | SET_PHOTO max block 6 | `80 33 00 06 F0 A5×240` | `90 00` | `90 00` | PASS |
| 52 | SET_PHOTO max block 7 | `80 33 00 07 F0 A5×240` | `90 00` | `90 00` | PASS |
| 53 | SET_PHOTO max block 8 | `80 33 00 08 F0 A5×240` | `90 00` | `90 00` | PASS |
| 54 | SET_PHOTO max block 9 | `80 33 00 09 F0 A5×240` | `90 00` | `90 00` | PASS |
| 55 | SET_PHOTO max block 10 | `80 33 00 0A F0 A5×240` | `90 00` | `90 00` | PASS |
| 56 | SET_PHOTO max block 11 | `80 33 00 0B F0 A5×240` | `90 00` | `90 00` | PASS |
| 57 | SET_PHOTO max block 12 | `80 33 00 0C C2 A5×194` | `90 00` | `90 00` | PASS |
| 58 | GET_PHOTO max block 0 | `80 32 00 00 F0` | `0C 00 A5×238 90 00` | `0C 00 A5×238 90 00` | PASS |
| 59 | GET_PHOTO max block 1 | `80 32 00 01 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 60 | GET_PHOTO max block 2 | `80 32 00 02 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 61 | GET_PHOTO max block 3 | `80 32 00 03 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 62 | GET_PHOTO max block 4 | `80 32 00 04 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 63 | GET_PHOTO max block 5 | `80 32 00 05 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 64 | GET_PHOTO max block 6 | `80 32 00 06 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 65 | GET_PHOTO max block 7 | `80 32 00 07 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 66 | GET_PHOTO max block 8 | `80 32 00 08 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 67 | GET_PHOTO max block 9 | `80 32 00 09 F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 68 | GET_PHOTO max block 10 | `80 32 00 0A F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 69 | GET_PHOTO max block 11 | `80 32 00 0B F0` | `A5×240 90 00` | `A5×240 90 00` | PASS |
| 70 | GET_PHOTO max block 12 | `80 32 00 0C F0` | `A5×194 90 00` | `A5×194 90 00` | PASS |
| 71 | Deselect via SELECT ISD | `00 A4 04 00 08 A0 00 00 01 51 00 00 00` | `FCI tùy runtime + 90 00` | `6F 61 84 08 A0 00 00 01 51 00 00 00 A5 55 73 4B 06 07 2A 86 48 86 FC 6B 01 60 0B 06 09 2A 86 48 86 FC 6B 02 02 02 63 09 06 07 2A 86 48 86 FC 6B 03 64 0B 06 09 2A 86 48 86 FC 6B 04 03 70 65 0D 06 0B 2A 86 48 86 FC 6B 05 07 02 01 00 66 0C 06 0A 2B 06 01 04 01 2A 02 6E 01 03 9F 6E 01 01 9F 65 01 FE 90 00` | PASS |
| 72 | Reselect after deselect | `00 A4 04 00 06 F0 4C 49 42 00 01` | `90 00` | `90 00` | PASS |
| 73 | GET_INFO after deselect | `80 30 00 00 64` | `69 82` | `69 82` | PASS |
| 74 | GET_PHOTO after deselect | `80 32 00 00 F0` | `69 82` | `69 82` | PASS |
| 75 | VERIFY new PIN after deselect | `80 20 00 00 04 35 36 37 38` | `90 00` | `90 00` | PASS |
| 76 | GET_PHOTO persists after deselect | `80 32 00 00 F0` | `0C 00 A5×238 90 00` | `0C 00 A5×238 90 00` | PASS |
| 77 | Begin photo replacement | `80 33 00 00 F0 00 EF BB×238` | `90 00` | `90 00` | PASS |
| 78 | GET_PHOTO during replacement | `80 32 00 00 F0` | `6A 88` | `6A 88` | PASS |
| 79 | Card reset | `Reset qua disconnect(true), connect` | `Kết nối lại` | `Kết nối lại được` | PASS |
| 80 | SELECT after reset | `00 A4 04 00 06 F0 4C 49 42 00 01` | `90 00` | `90 00` | PASS |
| 81 | GET_INFO after reset | `80 30 00 00 64` | `69 82` | `69 82` | PASS |
| 82 | VERIFY after reset | `80 20 00 00 04 35 36 37 38` | `90 00` | `90 00` | PASS |
| 83 | GET_INFO persists after reset | `80 30 00 00 64` | `P1 90 00` | `P1 90 00` | PASS |
| 84 | GET_PHOTO invalidated after reset | `80 32 00 00 F0` | `6A 88` | `6A 88` | PASS |
| 85 | SET_PHOTO continuation after reset | `80 33 00 01 01 BB` | `69 85` | `69 85` | PASS |
| 86 | Incorrect PIN 1 | `80 20 00 00 04 30×4` | `63 C2` | `63 C2` | PASS |
| 87 | Incorrect PIN 2 | `80 20 00 00 04 30×4` | `63 C1` | `63 C1` | PASS |
| 88 | Incorrect PIN 3 | `80 20 00 00 04 30×4` | `69 83` | `69 83` | PASS |
| 89 | GET_STATUS PIN locked | `80 04 00 00 0B` | `02 00 05 01 02 03 04 05 06 07 08 90 00` | `02 00 05 01 02 03 04 05 06 07 08 90 00` | PASS |
| 90 | UNBLOCK malformed | `80 2C 00 00 08 38 37 36 35 34 33 32 31` | `67 00` | `67 00` | PASS |
| 91 | UNBLOCK correct | `80 2C 00 00 0D 38 37 36 35 34 33 32 31 04 31 32 33 34` | `90 00` | `90 00` | PASS |
| 92 | GET_INFO after UNBLOCK | `80 30 00 00 64` | `69 82` | `69 82` | PASS |
| 93 | VERIFY restored PIN | `80 20 00 00 04 31 32 33 34` | `90 00` | `90 00` | PASS |
| 94 | GET_INFO after UNBLOCK and VERIFY | `80 30 00 00 64` | `P1 90 00` | `P1 90 00` | PASS |
| 95 | Incorrect PUK 1 | `80 2C 00 00 0D 30×8 04 35 36 37 38` | `63 C4` | `63 C4` | PASS |
| 96 | Incorrect PUK 2 | `80 2C 00 00 0D 30×8 04 35 36 37 38` | `63 C3` | `63 C3` | PASS |
| 97 | Incorrect PUK 3 | `80 2C 00 00 0D 30×8 04 35 36 37 38` | `63 C2` | `63 C2` | PASS |
| 98 | Incorrect PUK 4 | `80 2C 00 00 0D 30×8 04 35 36 37 38` | `63 C1` | `63 C1` | PASS |
| 99 | Incorrect PUK 5 | `80 2C 00 00 0D 30×8 04 35 36 37 38` | `69 83` | `69 83` | PASS |
| 100 | GET_STATUS destroyed | `80 04 00 00 0B` | `03 03 00 01 02 03 04 05 06 07 08 90 00` | `03 03 00 01 02 03 04 05 06 07 08 90 00` | PASS |
| 101 | GET_INFO destroyed | `80 30 00 00 64` | `69 83` | `69 83` | PASS |
| 102 | VERIFY destroyed | `80 20 00 00 04 31 32 33 34` | `69 83` | `69 83` | PASS |

## Còn phải xác nhận trên môi trường đích

- Chạy lại bộ vector trên JCIDE/JAVACOS với reader/slot thực dùng cho Backend, rồi chạy chuỗi 4–8 qua Spring Boot. Kiểm soát đồng thời và cách ly nhiều thẻ ảo chưa nằm trong lần chạy Oracle.
- APDU Lc 131 và 240 đã chạy. Chưa cưỡng bức hoặc đo số lần JCRE giao chunk, nên nhánh nhiều lần `receiveBytes` hiện có bằng chứng kiểm tra tĩnh. T=0, APDU case sai trên lệnh đọc, Le ngắn và SW do JCRE trả cần kiểm riêng.
- Reset được thử giữa hai lệnh upload. Mất điện giữa một transaction, commit capacity trên target và dọn đối tượng khóa ngoài phiên vẫn cần kiểm chứng. Tám INS còn lại giữ trạng thái Planned.
