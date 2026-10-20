# Luật tính điểm – Devminton Club

Tài liệu này mô tả đúng cách app đang tính điểm. Có hai phần:

1. **Điểm trong trận**: cách ghi điểm khi đang đánh (theo luật BWF).
2. **Điểm Elo**: điểm xếp hạng được cộng hoặc trừ sau khi lưu trận.

Mã nguồn tương ứng: [`Scorer.kt`](../app/src/main/java/com/devminton/club/data/Scorer.kt) và [`Elo.kt`](../app/src/main/java/com/devminton/club/data/Elo.kt).

---

## 1. Điểm trong trận

### Thể thức

| Thiết lập   | Lựa chọn                  | Mặc định |
|-------------|---------------------------|----------|
| Số set      | 1 set, Bo3, Bo5           | 1 set    |
| Điểm mỗi set | 11, 15, 21               | 21       |

Đội thắng trước quá nửa số set thì thắng trận: Bo3 cần 2 set, Bo5 cần 3 set.

### Ghi điểm

- Tính điểm **rally**: mỗi pha cầu đều có một đội được +1, dù đội đó đang giao hay đang nhận.
- Đội thắng pha cầu sẽ được giao quả tiếp theo.
- Nút **-1** hoàn tác pha cầu vừa ghi, kể cả vị trí giao cầu.

### Thắng một set

Một set kết thúc khi xảy ra **một trong hai** điều kiện:

- Một đội đạt số điểm của set **và** hơn đối thủ ít nhất 2 điểm.
- Một đội chạm **điểm trần**. Chạm điểm trần là thắng ngay, không cần cách 2 điểm.

| Điểm mỗi set | Điểm trần | Ví dụ tỉ số thắng           |
|--------------|-----------|-----------------------------|
| 11           | 15        | 11-7, 13-11, 15-14          |
| 15           | 21        | 15-9, 17-15, 21-20          |
| 21           | 30        | 21-15, 24-22, 30-29         |

### Nghỉ giữa set

- Khi một đội **đầu tiên** chạm mốc nửa set thì được nghỉ 60 giây. Mốc này là 6 điểm (set 11), 8 điểm (set 15) hoặc 11 điểm (set 21).
- Ở **set quyết định** (set cuối của Bo3/Bo5), đến mốc này hai đội **đổi sân**.

### Vị trí giao cầu

- Điểm của đội giao **chẵn** thì giao từ ô **phải**, điểm **lẻ** thì giao từ ô **trái**.
- **Đánh đơn**: người giao đứng theo quy tắc chẵn/lẻ ở trên.
- **Đánh đôi**:
  - Đội đang giao thắng pha cầu: cùng người đó giao tiếp, hai người trong đội **đổi ô** cho nhau.
  - Đội nhận thắng pha cầu: đội này giành quyền giao và **không đổi ô**. Người đang đứng ở ô đúng theo điểm chẵn/lẻ sẽ giao.
- Nếu đứng sai vị trí, **giữ nửa sân** của đội đó để đổi vị trí hai đồng đội. Nút **Đổi giao** chuyển quyền giao sang đội kia.

---

## 2. Điểm Elo

### Trận nào được tính Elo

| Loại trận  | Tính Elo |
|------------|----------|
| Xếp hạng   | Có       |
| Thách đấu  | Có       |
| Giao hữu   | Không    |

Thành viên mới bắt đầu với **1500 Elo**.

### Ba bảng Elo

Mỗi người có ba điểm Elo riêng:

- **Elo chung**: thay đổi sau mọi trận có tính Elo.
- **Elo đơn**: chỉ thay đổi sau trận đơn.
- **Elo đôi**: chỉ thay đổi sau trận đôi.

Elo chung và Elo theo thể thức được tính riêng, mỗi bảng dùng điểm hiện có trong bảng đó. Vì vậy mức cộng/trừ của hai bảng có thể khác nhau.

### Công thức

1. **Điểm của đội** = trung bình Elo các thành viên. Đánh đơn thì là Elo của người đó.
2. **Xác suất thắng dự kiến** của đội A:

   ```
   E = 1 / (1 + 10^((Elo_B − Elo_A) / 400))
   ```

3. **Mức thay đổi** của đội A:

   ```
   Δ = làm tròn( 32 × hệ số × (kết quả − E) )
   ```

   - `kết quả` = 1 nếu A thắng, 0 nếu A thua.
   - `hệ số` = **1,15** nếu thắng trắng (2-0, 3-0), còn lại là **1,0**.
4. Mọi thành viên đội A nhận **+Δ**, mọi thành viên đội B nhận **−Δ**. Tổng điểm của hai đội không đổi.

Nói ngắn gọn:

- Thắng đội mạnh hơn được cộng nhiều. Thắng đội yếu hơn được cộng ít.
- Thua đội yếu hơn bị trừ nhiều.
- Thắng trắng được thêm 15%.
- Mỗi trận cộng hoặc trừ tối đa khoảng 32 điểm, tối đa khoảng 37 điểm khi thắng trắng.

### Ví dụ

| Trận                       | Kết quả           | Đội thắng | Đội thua |
|----------------------------|-------------------|-----------|----------|
| 1500 vs 1500               | Thắng 2-1         | +16       | −16      |
| 1500 vs 1500               | Thắng trắng 2-0   | +18       | −18      |
| 1600 vs 1500               | Đội 1600 thắng 2-1 | +12      | −12      |
| 1600 vs 1500               | Đội 1500 thắng 2-1 | +20      | −20      |
| 1600 vs 1500               | Đội 1500 thắng 2-0 | +24      | −24      |

Ví dụ đánh đôi: đội (1700 + 1500) có điểm đội là 1600. Đội (1550 + 1550) có điểm đội là 1550. Hai đội được tính như trận 1600 vs 1550, và cả hai người trong cùng đội nhận cùng một mức cộng/trừ.

### Hạng (theo Elo chung)

| Hạng       | Elo         |
|------------|-------------|
| Kim Cương  | từ 1800     |
| Bạch Kim   | 1700 – 1799 |
| Vàng       | 1600 – 1699 |
| Bạc        | 1500 – 1599 |
| Đồng       | dưới 1500   |
