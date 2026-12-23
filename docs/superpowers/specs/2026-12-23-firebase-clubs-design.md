# Thiết kế: CLB trên Firebase, tham gia bằng mã, chủ CLB duyệt

Ngày: 2026-12-23 · Trạng thái: chờ duyệt · Cỡ: L

Ký hiệu: **[Bạn chốt]** là điều chủ dự án đã chọn. **[Đề xuất]** là quyết định của người thiết kế, có thể đổi.

## 1. Mục đích

Hiện dữ liệu CLB nằm trong một file JSON trên một điện thoại, thành viên do một người nhập tay. Sau thay đổi này, mỗi người dùng điện thoại của mình, thấy cùng một CLB, và tự vào danh sách thành viên khi được chủ CLB duyệt.

## 2. Phạm vi

**Làm**
- R1. Dữ liệu CLB nằm trên Firestore; các máy trong cùng CLB thấy thay đổi của nhau khi có mạng. [Bạn chốt]
- R2. Đăng nhập bằng Google. [Bạn chốt]
- R3. Người chưa có CLB thấy màn Tạo CLB / Tham gia CLB. [Bạn chốt]
- R4. Tham gia bằng mã mời, tạo yêu cầu chờ duyệt. Người tạo CLB là chủ CLB và là người duy nhất duyệt hoặc từ chối. [Bạn chốt; mã mời là đề xuất đã trình bày]
- R5. Được duyệt thì tự thành thành viên với Elo 1500. Bỏ thêm thành viên bằng tay. [Bạn chốt]
- R6. Màn hồ sơ cá nhân: sửa thông tin, xem và chuyển CLB, đăng xuất. [Bạn chốt]
- R7. Một người vào được nhiều CLB; hồ sơ dùng chung, Elo riêng từng CLB. [Bạn chốt]
- R8. Mọi thành viên đã duyệt được ghi trận và sửa số cầu. [Bạn chốt]
- R9. Ghi trận và số cầu được khi mất mạng, tự đồng bộ khi có mạng. [Đề xuất đã trình bày]

**Không làm trong đợt này**
- Import dữ liệu cũ: chủ dự án xuất JSON từ bản app hiện tại và import sau bằng một việc riêng (mục 9). [Bạn chốt]
- Khách vãng lai không có tài khoản. Hệ quả: không ghi được trận có khách.
- Cloud Functions, thông báo đẩy, App Check, ảnh đại diện (vẫn dùng chữ cái đầu tên).
- Đổi tên CLB, đổi mã mời, chuyển quyền chủ, xóa CLB, xóa tài khoản. Nếu đưa lên Google Play thì phải bổ sung xóa tài khoản.
- Xem trực tiếp trận đang đấu từ máy khác. Trận đang chấm vẫn chỉ nằm trên máy người chấm.

**Không được xảy ra**
- Người chưa được duyệt đọc được dữ liệu CLB.
- Hai sân lưu cùng lúc làm mất trận hoặc sai Elo của nhau.
- Mất file `club.json` cũ trước khi được import.
- Trận đã chấm xong biến mất mà không báo.

## 3. Các cách đã cân nhắc

| Cách | Đánh đổi |
|---|---|
| **A. Firestore + luật phân quyền (đã chọn)** | Không cần server, chạy lúc mất mạng. Elo do điện thoại tính nên thành viên can thiệp app có thể gian lận |
| B. Firestore + Cloud Functions | Khó gian lận hơn; cần gói Blaze, thêm server, lưu trận cần mạng |
| C. Realtime Database, mỗi CLB một JSON | Ít code nhất; dễ ghi đè nhau, phân quyền thô |

Lý do chọn A: thành viên đều được duyệt nên rủi ro gian lận thấp, và sân cầu thường sóng yếu.

## 4. Luồng người dùng

- **F1. Mở app lần đầu:** đăng nhập Google → điền hồ sơ (tên lấy sẵn từ Google; biệt danh, lối đánh, vợt không bắt buộc) → màn chọn CLB.
- **F2. Tạo CLB:** nhập tên → vào thẳng CLB, thấy mã mời 6 ký tự kèm nút chia sẻ.
- **F3. Xin tham gia:** nhập mã → thấy tên CLB → gửi yêu cầu → trạng thái "Đang chờ duyệt", có thể hủy. Mã sai, đã là thành viên, hoặc đã gửi yêu cầu: báo rõ.
- **F4. Duyệt:** chủ CLB thấy số yêu cầu ở tab Thành viên → Duyệt hoặc Từ chối. Duyệt xong người đó xuất hiện trong danh sách, máy của họ tự mở được CLB. Bị từ chối thì họ nhận dòng báo và được gửi lại.
- **F5. Chuyển CLB:** hồ sơ cá nhân → chọn CLB. Có trận đang đấu thì phải kết thúc hoặc hủy trước. App nhớ CLB mở gần nhất trên máy.
- **F6. Rời hoặc bị xóa:** thành viên tự rời; chủ CLB xóa được người khác; chủ CLB không rời được CLB của mình. Trận cũ được giữ, tên hiện "Đã xóa" như hiện nay. Vào lại thì Elo bắt đầu từ 1500; hộp xác nhận phải nói rõ điều này. [Đề xuất]
- **F7. Đăng xuất:** còn dữ liệu chưa đồng bộ thì cảnh báo trước.

## 5. Dữ liệu Firestore

| Đường dẫn | Trường |
|---|---|
| `users/{uid}` | `name, nickname, style, racket`, `pending`: map clubId → tên CLB đang chờ duyệt |
| `clubs/{clubId}` | `name, ownerId, code, createdAt`, `memberIds`: danh sách uid |
| `clubCodes/{code}` | `clubId, name`: để người ngoài tra mã mà không đọc được CLB |
| `clubs/{clubId}/requests/{uid}` | `name, nickname, style, racket, createdAt` |
| `clubs/{clubId}/members/{playerId}` | các trường của `Player`; `playerId` = uid |
| `clubs/{clubId}/matches/{matchId}` | các trường của `MatchRecord`, thêm `recordedBy`, `savedAt` (giờ server) |
| `clubs/{clubId}/shuttles/{dayKey}` | `count` |

- CLB của tôi: truy vấn `clubs` có `memberIds` chứa uid. Không cần index tự tạo.
- Mã mời: 6 ký tự, bỏ các ký tự dễ nhầm (0/O, 1/I/L). Trùng mã thì sinh lại.
- `playerId` có thể là mã cũ không ứng với tài khoản nào, để sau này import được người chưa có tài khoản. App không được giả định mọi `playerId` đều là uid.

**Cách ghi**

| Việc | Cách | Mất mạng |
|---|---|---|
| Tạo CLB | transaction: `clubs` + `members/{uid}` + `clubCodes` | báo lỗi, giữ nội dung đã nhập |
| Gửi / hủy yêu cầu | transaction: `requests/{uid}` + `users.pending` | báo lỗi |
| Duyệt | transaction: đọc yêu cầu, tạo `members`, thêm vào `memberIds`, xóa yêu cầu | báo lỗi |
| Từ chối | transaction: xóa yêu cầu | báo lỗi |
| Xóa / rời | transaction: xóa `members`, bớt `memberIds` | báo lỗi |
| Lưu trận | batch: tạo trận + `increment` Elo từng người còn trong CLB; giao diện không chờ server | xếp hàng, tự đồng bộ |
| Số cầu | `increment` | xếp hàng |
| Sửa hồ sơ | ghi `users`, rồi ghi riêng `members/{uid}` ở từng CLB | xếp hàng |

Dùng `increment` thay vì ghi số tuyệt đối để hai máy lưu cùng lúc vẫn cộng đủ. `Elo.kt` vẫn tính mức thay đổi như hiện nay. `eloAfter` tính từ số liệu máy đang có, nên biểu đồ có thể lệch nhẹ nếu máy đang mất mạng; Elo hiện tại vẫn cộng đúng.

Khi mở một CLB, nếu hồ sơ trong `members/{uid}` khác `users/{uid}` thì app ghi lại cho khớp. Nhờ vậy, sửa hồ sơ trong lúc chờ duyệt không để lại thông tin cũ.

**Chỉ tin dữ liệu đã được server xác nhận**
- Chỉ kết luận "chưa có hồ sơ", "chưa có CLB", "mất quyền" hay "yêu cầu đã biến mất" từ kết quả không đến từ bản đệm. Mất mạng thì giữ nguyên màn đang mở; chưa có gì trong bản đệm thì báo cần mạng.
- Mất quyền ở CLB được nhận biết qua truy vấn `memberIds`, không qua lỗi của các listener con.
- Khi yêu cầu của tôi biến mất mà `users.pending` vẫn còn mục đó (tức không phải tự hủy), đọc CLB từ server: đọc được là đã duyệt, `PERMISSION_DENIED` là bị từ chối, lỗi khác thì thử lại sau. Xong thì xóa mục đó.

**Không làm mất trận**
- Lúc bắt đầu trận, app giữ lại thông tin và Elo của người chơi, nên ai đó rời hoặc bị xóa giữa trận không làm app lỗi. Trận vẫn được lưu; chỉ người còn trong CLB được cộng trừ Elo.
- Trận chưa được server xác nhận được ghi thêm vào một file nhỏ trên máy. Khi có mạng, kể cả sau khi mở lại app, trận nào server chưa có thì gửi lại với những người còn trong CLB. Vẫn bị từ chối (ví dụ người chấm đã bị xóa) thì báo "Không lưu được trận" rồi mới bỏ.

## 6. Luật phân quyền

| Dữ liệu | Đọc | Ghi |
|---|---|---|
| `users/{uid}` | chính họ | chính họ |
| `clubCodes` | người đã đăng nhập, từng mã một, không liệt kê | chỉ tạo, cùng lúc với CLB của chính mình |
| `clubs` | người trong `memberIds` | tạo: chủ là chính mình, `memberIds` chỉ có mình. Sửa: chỉ `memberIds`, mỗi lần một người; chủ thêm người có yêu cầu hoặc bớt người khác, luôn còn mình; thành viên chỉ được rút chính mình |
| `requests/{uid}` | chính họ, chủ CLB | tạo: chính họ, khi chưa là thành viên. Xóa: chính họ hoặc chủ CLB |
| `members` | thành viên | tạo: chủ CLB, khi có yêu cầu tương ứng (hoặc chính chủ lúc tạo CLB), Elo phải bằng 1500. Sửa hồ sơ: chính họ. Sửa Elo: mọi thành viên, chỉ 3 trường Elo, mỗi lần tối đa ±37. Xóa: chủ CLB xóa người khác, hoặc thành viên tự rời |
| `matches` | thành viên | chỉ tạo, `recordedBy` là chính mình. Không sửa, không xóa |
| `shuttles` | thành viên | thành viên, `count` ≥ 0 |

- `members` và `memberIds` phải đổi cùng nhau: luật dùng `getAfter`/`existsAfter` để chặn việc chỉ sửa một bên. Mã cũ không có tài khoản thì không nằm trong `memberIds`.
- Lúc tạo CLB, luật của `members` và `clubCodes` phải dùng `getAfter` vì CLB chưa tồn tại; ngoại lệ này chỉ áp dụng khi CLB chưa có trước đó.

37 là mức đổi lớn nhất `Elo.delta` tạo ra được (32 × 1.15, làm tròn).

## 7. Thay đổi trong app

- **Đăng nhập:** Firebase Auth và Credential Manager.
- **Điều hướng gốc:** Đang tải → Chưa đăng nhập → Chưa có hồ sơ → Chưa có CLB → Trong CLB. Chỉ trạng thái cuối hiện 4 tab hiện nay. Mất quyền ở CLB đang mở thì hủy trận đang chấm, chuyển sang CLB khác hoặc về màn chọn CLB, kèm thông báo.
- **`ClubRepository`:** đổi từ file JSON sang lắng nghe Firestore theo CLB đang chọn, vẫn trả ra `StateFlow<ClubData>` để các màn thống kê và xếp hạng gần như giữ nguyên. Các chỗ `data.player(id)!!` ở `LiveMatchScreen`, `MatchSetupScreen`, `Elo.kt` phải chịu được người chơi vừa biến mất. Phần tài khoản, danh sách CLB và yêu cầu nằm ở repository riêng.
- **Chuyển đổi dữ liệu:** hàm map viết tay, không dùng reflection, vì bản release bật R8.
- **Tab Thành viên:** bỏ nút thêm, nhập file, xóa tất cả, dữ liệu mẫu. `SampleData` chuyển sang thư mục test vì test đang dùng. Thêm thẻ mã mời và danh sách yêu cầu (chỉ chủ CLB thấy yêu cầu). Giữ xuất file.
- **Màn cầu thủ hiện có:** chỉ sửa được hồ sơ của mình; chỉ chủ CLB thấy nút xóa người khác.
- **Màn hồ sơ cá nhân (mới):** mở từ avatar thêm vào đầu Trang chủ (hiện chưa có, và tên CLB đang ghi cứng "Devminton Club", sẽ đổi thành tên thật); gồm F5, F6, F7, tạo hoặc tham gia thêm CLB, màu chủ đạo.
- **Số cầu bị server từ chối** (hai máy cùng trừ khi mất mạng): báo ngắn và hiện lại số đúng.
- **File `club.json` cũ:** không xóa. Nếu còn file này, màn hồ sơ cá nhân có nút "Xuất dữ liệu cũ" để lấy ra, phòng khi cập nhật app trước khi kịp xuất.

## 8. Việc chủ dự án cần làm trên Firebase

1. Tạo project, thêm app Android `com.devminton.club`.
2. Bật đăng nhập Google và Firestore (vùng Singapore, chế độ production).
3. Thêm SHA-1 của khóa ký. Bản release đang ký bằng khóa debug, nên build ở máy khác phải thêm SHA-1 của máy đó.
4. Tải `google-services.json` về `app/`.
5. Đăng nhập Firebase CLI để đẩy luật phân quyền.

Có thể viết code và test luật trên emulator trước khi có project thật, dùng một `google-services.json` giả để build. Máy này chưa có Firebase CLI.

## 9. Import dữ liệu cũ (việc riêng, sau này)

Dùng file app hiện tại xuất ra. Thứ tự: chủ tạo CLB → mọi người tham gia → ghép người cũ với tài khoản → import, **trước khi ghi trận mới**. Người chưa có tài khoản giữ mã cũ và chưa sửa được hồ sơ trong app. Việc import dùng Admin SDK vì luật chặn ghi kiểu này từ app, và phải đổi mã người chơi ở cả `teamA`, `teamB`, `eloDelta`, `eloAfter`.

## 10. Kiểm tra

- **Test luật trên emulator:** mỗi ô ở mục 6 có ca được phép và ca bị chặn, nhất là người ngoài đọc CLB, tự duyệt mình, sửa Elo khi không phải thành viên.
- **Unit test:** chuyển đổi dữ liệu hai chiều, mức cộng Elo khớp `withMatch`, chọn trạng thái gốc, sinh mã. Test chấm điểm và số cầu hiện có vẫn đạt.
- **Thử thật với 2 tài khoản:** F1–F7; xóa một người đang trong trận; tắt app khi trận chưa đồng bộ rồi mở lại; lưu trận khi tắt mạng rồi bật lại; hai máy lưu trận gần như cùng lúc.
- **Bản release** (có R8) đăng nhập và đọc ghi được.

## 11. Giới hạn đã biết

- Thành viên can thiệp app vẫn có thể gian lận Elo.
- App tải toàn bộ lịch sử trận khi mở lại sau một thời gian. Gói miễn phí cho 50.000 lượt đọc/ngày: CLB có 1.500 trận với khoảng 33 lượt mở mỗi ngày là chạm mức. Khi tới gần, chỉ tải trận có `savedAt` mới hơn bản đệm; trường này được lưu ngay từ đầu.
- Firestore giữ bản đệm trên máy để chạy lúc mất mạng; dữ liệu chính ở Firebase.

## 12. Để người làm quyết định

Phiên bản thư viện tương thích Kotlin 2.0.21 và compileSdk 34, cách chia file và ViewModel, bố cục chi tiết theo component có sẵn trong `ui/components`.
