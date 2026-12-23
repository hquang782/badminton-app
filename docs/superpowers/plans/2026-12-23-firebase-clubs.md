# CLB trên Firebase Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans. Theo quy định của chủ dự án, Claude quản lý và review, còn code do opencode viết: **mỗi Step viết code là một lần gọi** `opencode run -m freeai/auto/coding:free "<prompt>"` ở thư mục project. Steps dùng checkbox (`- [ ]`).

**Goal:** Đưa dữ liệu CLB lên Firestore, đăng nhập Google, tạo hoặc xin vào CLB bằng mã, chủ CLB duyệt thì tự thành thành viên.

**Architecture:** App ghi thẳng Firestore, luật phân quyền chặn truy cập sai. `AccountRepository` lo đăng nhập, hồ sơ và danh sách CLB; `CloudClubRepository` lo dữ liệu của CLB đang mở và vẫn trả `StateFlow<ClubData>` cho các màn hiện có. Logic quyết định nằm trong hàm thuần để unit test được.

**Tech Stack:** Kotlin 2.0.21, Compose, Firebase BoM 33.7.0 (Auth, Firestore), Credential Manager 1.3.0, googleid 1.1.1, google-services 4.4.2, coroutines-play-services 1.8.1. Test luật: Node 20, firebase-tools 13.29.1, @firebase/rules-unit-testing 4.0.1, firebase 11.

**Spec:** `docs/superpowers/specs/2026-12-23-firebase-clubs-design.md`

## Global Constraints

- compileSdk 34, minSdk 26, JDK 17; không nâng Kotlin hay AGP. Không thêm thư viện ngoài danh sách trên.
- Chữ trên giao diện bằng tiếng Việt; code và comment bằng tiếng Anh. Dùng lại `ui/components` và `ui/theme`.
- Không dùng reflection để map Firestore (release bật R8).
- Tên, biệt danh, lối đánh, vợt, tên CLB: bỏ khoảng trắng hai đầu, tối đa 60 ký tự; tên người và tên CLB không được trống.
- Chỉ kết luận "không có" từ snapshot có `isFromCache == false`; listener dùng `MetadataChanges.INCLUDE`.
- Lưu trận và số cầu không được chờ `commit()` trên giao diện.
- Làm việc trong worktree `../badminton-firebase`, nơi không có `.env`.
- Không xóa `club.json`. Không đọc, không đưa `.env` vào prompt hay commit.
- Trước mỗi lần gọi opencode, mọi thay đổi trước đó đã được review và stage. Sau mỗi lần: đọc `git diff`, chạy lệnh kiểm tra; sai thì gửi lại kèm nhận xét cụ thể.
- Mỗi task một commit trên nhánh `feature/firebase-clubs`, tiền tố `[UPDATE]`. Không push, không merge.

Lệnh dùng chung: **UT** = `./gradlew :app:testDebugUnitTest`, **BUILD** = `./gradlew :app:assembleDebug`, **RULES** = `npm test --prefix firebase`.

## Review Focus

1. Bấm nhanh hai lần "Tạo CLB" hoặc "Duyệt": chỉ tạo một CLB, nút khóa trong lúc chạy (Task 7, 9, 10).
2. Mã mời gõ chữ thường, có khoảng trắng hoặc gạch nối: vẫn nhận (Task 5).
3. Tên quá dài hoặc toàn khoảng trắng: chặn ngay ở form, không để server từ chối âm thầm (Task 5, 9).
4. Người khác đăng nhập trên cùng máy: không thấy CLB, trận đang đấu hay trận chờ gửi của người trước (Task 6, 8).
5. Được duyệt vào CLB B khi đang mở CLB A: chỉ báo, không tự nhảy sang B (Task 5).

## Cấu trúc file

Gốc `app/src/main/java/com/devminton/club/`:

| File | Trách nhiệm |
|---|---|
| `data/cloud/Mapping.kt` | Đổi qua lại giữa model và `Map<String, Any?>` |
| `data/cloud/ClubCode.kt`, `data/cloud/RootState.kt` | Hàm thuần: mã mời, chuẩn hóa chữ, chọn màn gốc |
| `data/cloud/UnsentMatches.kt` | File nhỏ giữ các trận chưa được server xác nhận |
| `data/cloud/AccountRepository.kt` | Đăng nhập, hồ sơ, CLB của tôi, tạo, xin vào, hủy |
| `data/cloud/CloudClubRepository.kt` | Dữ liệu CLB đang mở, lưu trận, số cầu, duyệt, xóa, rời |
| `DevmintonApp.kt` | Application giữ hai repository |
| `AccountViewModel.kt` | Trạng thái gốc và thao tác tài khoản |
| `ui/onboarding/*.kt` | Màn đăng nhập, hồ sơ lần đầu, chọn CLB |
| `ui/account/AccountScreen.kt` | Màn hồ sơ cá nhân |
| `ui/members/Requests.kt` | Thẻ mã mời và danh sách yêu cầu |

Ngoài app: `firebase.json`, `firebase/firestore.rules`, `firebase/rules.test.mjs`, `firebase/package.json`.

---

### Task 1: Thư viện và build

**Files:** Modify `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`; Create `app/google-services.json` (giả)

**Produces:** `R.string.default_web_client_id`; `BuildConfig.FIREBASE_EMULATOR: Boolean`

- [ ] Step 1: Tạo nhánh `feature/firebase-clubs` từ `develop`; commit spec và plan.
- [ ] Step 2: Khai báo các thư viện ở Tech Stack trong version catalog, thêm plugin google-services.
- [ ] Step 3: Tạo `google-services.json` giả: project `demo-devminton`, package `com.devminton.club`, có `oauth_client` loại 3 để sinh `default_web_client_id`.
- [ ] Step 4: Thêm `FIREBASE_EMULATOR`: bằng true chỉ khi là debug và có `-PfirebaseEmulator=true`; release luôn false.
- [ ] Step 5: Chạy BUILD và UT. Kỳ vọng: BUILD SUCCESSFUL, test cũ đạt.
- [ ] Step 6: Commit.

### Task 2: Luật phân quyền

**Files:** Create `firebase.json`, `firebase/firestore.rules`, `firebase/package.json`, `firebase/rules.test.mjs`; Modify `.gitignore` (`node_modules/`)

**Produces:** hình dạng các lần ghi mà Task 7 và 8 phải theo đúng.

- [ ] Step 1: Dựng emulator: Firestore cổng 8080, Auth cổng 9099. `npm test` chạy `firebase emulators:exec --project demo-devminton --only firestore "node --test rules.test.mjs"`.
- [ ] Step 2: Viết test, mỗi dòng một test, dữ liệu mẫu gồm chủ `own`, thành viên `mem`, người ngoài `out`:
  - `users`: đọc ghi của mình được; của người khác bị chặn.
  - Tạo CLB (club + member + code trong một transaction) được. Thiếu một trong ba, `ownerId` là người khác, hoặc Elo khác 1500: bị chặn.
  - `clubCodes`: `out` đọc một mã được; liệt kê, sửa, ghi đè mã có sẵn bị chặn.
  - `out` đọc `clubs`, `members`, `matches`, `shuttles`: bị chặn. `mem`: được. Truy vấn `memberIds array-contains` chính mình: được.
  - `requests`: `out` tạo, đọc, xóa của mình được; tạo hộ người khác, `mem` tạo thêm, `mem` đọc của `out`: bị chặn.
  - Duyệt: `own` được. `out` tự duyệt, `mem` duyệt hộ, duyệt không có yêu cầu, chỉ ghi một trong hai nơi `members` và `memberIds`: bị chặn.
  - Rời: `mem` tự rút được. `mem` xóa `own`, `own` tự rời: bị chặn. `own` xóa `mem` được.
  - Sửa hồ sơ của mình được; của người khác bị chặn. `mem` đổi Elo người khác 37 được, 38 bị chặn; `out` bị chặn; đổi `joinedAt` bị chặn.
  - Lưu trận (match + `increment`) được; `recordedBy` người khác, sửa, xóa: bị chặn.
  - `shuttles`: 0 được, -1 bị chặn, trường lạ bị chặn.
- [ ] Step 3: Chạy RULES với luật chặn hết. Kỳ vọng: các test "được" FAIL.
- [ ] Step 4: Viết `firestore.rules`:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{db}/documents {
    function signedIn() { return request.auth != null; }
    function me() { return request.auth.uid; }
    function clubPath(c) { return /databases/$(db)/documents/clubs/$(c); }
    function club(c) { return get(clubPath(c)).data; }
    function clubAfter(c) { return getAfter(clubPath(c)).data; }
    function isMember(c) { return signedIn() && me() in club(c).memberIds; }
    function isOwner(c) { return signedIn() && me() == club(c).ownerId; }
    function creatingClub(c) {
      return signedIn() && !exists(clubPath(c)) && clubAfter(c).ownerId == me();
    }
    function text(v, min) { return v is string && v.size() >= min && v.size() <= 60; }
    function profileOk(d) {
      return text(d.name, 1) && text(d.nickname, 0) && text(d.style, 0) && text(d.racket, 0);
    }
    function changed() {
      return request.resource.data.diff(resource.data).affectedKeys();
    }
    function eloStep(f) {
      return request.resource.data[f] is int
        && math.abs(request.resource.data[f] - resource.data[f]) <= 37;
    }

    match /users/{id} {
      allow read, write: if signedIn() && me() == id;
    }

    match /clubCodes/{code} {
      allow get: if signedIn();
      allow create: if creatingClub(request.resource.data.clubId)
        && clubAfter(request.resource.data.clubId).code == code
        && clubAfter(request.resource.data.clubId).name == request.resource.data.name;
    }

    match /clubs/{c} {
      function before() { return resource.data.memberIds; }
      function after() { return request.resource.data.memberIds; }
      function newest() { return after()[after().size() - 1]; }
      function sub(kind, id) { return /databases/$(db)/documents/clubs/$(c)/$(kind)/$(id); }
      function added() { return after().toSet().difference(before().toSet()); }
      function removed() { return before().toSet().difference(after().toSet()); }
      function approves() {
        return me() == resource.data.ownerId
          && removed().size() == 0 && after().size() == before().size() + 1
          && added() == [newest()].toSet()
          && exists(sub('requests', newest())) && !existsAfter(sub('requests', newest()))
          && existsAfter(sub('members', newest()));
      }
      function removes() {
        return added().size() == 0 && removed().size() == 1
          && after().size() == before().size() - 1
          && resource.data.ownerId in after()
          && (me() == resource.data.ownerId
            || (removed() == [me()].toSet() && !existsAfter(sub('members', me()))));
      }
      allow read: if signedIn() && me() in resource.data.memberIds;
      allow create: if signedIn() && request.resource.data.ownerId == me()
        && request.resource.data.memberIds == [me()] && text(request.resource.data.name, 1)
        && existsAfter(sub('members', me()))
        && getAfter(/databases/$(db)/documents/clubCodes/$(request.resource.data.code)).data.clubId == c;
      allow update: if signedIn() && changed().hasOnly(['memberIds']) && (approves() || removes());

      match /requests/{id} {
        allow read: if signedIn() && (me() == id || isOwner(c));
        allow create: if signedIn() && me() == id && profileOk(request.resource.data)
          && request.resource.data.createdAt == request.time && !(id in club(c).memberIds);
        allow delete: if signedIn() && (me() == id || isOwner(c));
      }

      match /members/{id} {
        allow read: if isMember(c);
        allow create: if profileOk(request.resource.data)
          && request.resource.data.elo == 1500 && request.resource.data.eloSingles == 1500
          && request.resource.data.eloDoubles == 1500
          && id in clubAfter(c).memberIds
          && ((creatingClub(c) && id == me()) || (isOwner(c) && exists(sub('requests', id))));
        allow update: if isMember(c) && (
          (id == me() && profileOk(request.resource.data)
            && changed().hasOnly(['name', 'nickname', 'style', 'racket']))
          || (changed().hasOnly(['elo', 'eloSingles', 'eloDoubles'])
            && eloStep('elo') && eloStep('eloSingles') && eloStep('eloDoubles')));
        allow delete: if isMember(c) && id != club(c).ownerId
          && (id == me() || isOwner(c)) && !(id in clubAfter(c).memberIds);
      }

      match /matches/{m} {
        allow read: if isMember(c);
        allow create: if isMember(c) && request.resource.data.recordedBy == me()
          && request.resource.data.savedAt == request.time;
      }

      match /shuttles/{day} {
        allow read: if isMember(c);
        allow create, update: if isMember(c) && request.resource.data.keys().hasOnly(['count'])
          && request.resource.data.count is int && request.resource.data.count >= 0;
      }
    }
  }
}
```

  Ngoại lệ chấp nhận: khi chủ CLB bớt một `memberIds`, luật không ép xóa `members` tương ứng, vì luật không lấy được uid ra khỏi tập hợp. Chỉ chủ CLB dùng app đã sửa mới gây lệch được, và người bị bớt vẫn mất quyền đọc.
- [ ] Step 5: Chạy RULES. Kỳ vọng: tất cả đạt. Commit.

### Task 3: Chuyển đổi dữ liệu

**Files:** Create `data/cloud/Mapping.kt`; Test `data/cloud/MappingTest.kt`

**Produces:**
- `data class UserProfile(name, nickname, style, racket: String, pending: Map<String, String> = emptyMap())`
- `data class ClubInfo(id, name, ownerId, code: String, memberIds: List<String>)`
- `data class JoinRequest(uid: String, profile: UserProfile)`
- `Player.toCloud()`, `MatchRecord.toCloud()`, `UserProfile.toCloud()`: `Map<String, Any?>` (không chứa `id`; `savedAt`, `recordedBy`, `createdAt` do repository thêm)
- `playerFrom(id, map)`, `matchFrom(id, map)`, `clubFrom(id, map)`, `profileFrom(map)`: trả null khi thiếu trường bắt buộc

- [ ] Step 1: Viết test: `Player` và `MatchRecord` (đấu đôi, 3 ván, có `eloDelta`) đổi đi đổi lại bằng nhau khi số nguyên trả về là `Long`; `games` lưu dạng danh sách map `{a, b}`; enum lưu bằng `name`; map thiếu `name` hoặc enum lạ trả null, không ném lỗi.
- [ ] Step 2: Chạy UT, thấy FAIL. Step 3: Cài đặt. Step 4: UT đạt. Step 5: Commit.

### Task 4: Tách phần tính Elo

**Files:** Modify `data/Elo.kt`; Test `data/RateTest.kt`

**Produces:**
- `data class EloChange(overall: Int, singles: Int, doubles: Int)`
- `data class RatedMatch(record: MatchRecord, changes: Map<String, EloChange>)`
- `fun ClubData.rate(match: MatchRecord): RatedMatch`; trận giao hữu trả `changes` rỗng
- `fun ClubData.withRoster(roster: List<Player>): ClubData`: thêm người có trong `roster` mà `players` không còn, không ghi đè người đang có

- [ ] Step 1: Test: cộng `changes` vào người chơi cho kết quả bằng `withMatch` với đơn, đôi, giao hữu; trận thắng trắng giữa hai người 1500 có `overall` = 18; `rate` không lỗi khi một người đã bị xóa nhưng có trong `withRoster`; với mọi cặp Elo 800–2400, trị tuyệt đối không quá 37.
- [ ] Step 2: UT FAIL. Step 3: Cài đặt `rate`, cho `withMatch` dùng lại nó. Step 4: UT đạt, gồm cả `ScorerTest`. Step 5: Commit.

### Task 5: Mã mời, chuẩn hóa chữ, màn gốc

**Files:** Create `data/cloud/ClubCode.kt`, `data/cloud/RootState.kt`; Test `data/cloud/ClubCodeTest.kt`, `data/cloud/RootStateTest.kt`

**Produces:**
- `fun newClubCode(random: java.util.Random = SecureRandom()): String`: 6 ký tự từ `ABCDEFGHJKMNPQRSTUVWXYZ23456789`
- `fun normalizeCode(input: String): String?`; `fun cleanText(input: String): String` (trim, cắt 60)
- `data class Loaded<T>(value: T, fromServer: Boolean)`
- `sealed interface RootState { Loading; SignedOut; NeedsProfile; NoClub; InClub(clubId: String) }`
- `fun rootState(authReady: Boolean, uid: String?, profile: Loaded<UserProfile?>?, clubs: Loaded<List<ClubInfo>>?, selected: String?): RootState`

- [ ] Step 1: Test mã: `" ab2-c d3 "` thành `"AB2CD3"`; sai độ dài hoặc có `0 O 1 I L` trả null. `cleanText` với chuỗi trắng và chuỗi 80 ký tự.
- [ ] Step 2: Test màn gốc:

| Tình huống | Kết quả |
|---|---|
| `authReady` false | Loading |
| uid null | SignedOut |
| profile null từ cache / từ server | Loading / NeedsProfile |
| danh sách CLB trống từ cache / từ server | Loading / NoClub |
| `selected` có trong danh sách, kể cả từ cache | InClub(selected) |
| `selected` không có, từ cache / từ server | Loading / InClub(CLB đầu tiên theo tên) |
| `selected` null, danh sách có CLB | InClub(CLB đầu tiên theo tên) |
| danh sách thêm CLB B khi `selected` = A | InClub(A) |

- [ ] Step 3: UT FAIL. Step 4: Cài đặt. Step 5: UT đạt. Commit.

### Task 6: Trận chưa được xác nhận

**Files:** Create `data/cloud/UnsentMatches.kt`; Test `data/cloud/UnsentMatchesTest.kt`

**Produces:**
- `@Serializable data class UnsentMatch(uid, clubId: String, record: MatchRecord, changes: Map<String, EloChange>)` (đánh dấu `EloChange` là `@Serializable`)
- `class UnsentMatches(file: File) { fun add(m); fun remove(matchId: String); fun forUser(uid: String): List<UnsentMatch> }`, ghi qua file tạm rồi đổi tên, có khóa

- [ ] Step 1: Test: thêm rồi mở lại từ file vẫn còn; xóa đúng trận; `forUser` không trả trận của uid khác; file hỏng thì đổi tên để riêng và bắt đầu rỗng.
- [ ] Step 2: UT FAIL. Step 3: Cài đặt. Step 4: UT đạt. Step 5: Commit.

### Task 7: AccountRepository

**Files:** Create `data/cloud/AccountRepository.kt`, `DevmintonApp.kt`; Modify `AndroidManifest.xml`; Create `app/src/debug/AndroidManifest.xml` (cho phép HTTP tới emulator)

**Produces:** `class AccountRepository(auth, db, scope)`
- `val authReady: StateFlow<Boolean>`, `val uid: StateFlow<String?>`, `val profile: StateFlow<Loaded<UserProfile?>?>`, `val clubs: StateFlow<Loaded<List<ClubInfo>>?>`, `val notices: SharedFlow<String>`
- `suspend fun signIn(idToken: String)`, `suspend fun hasUnsyncedWrites(): Boolean` (`waitForPendingWrites` quá 3 giây là còn), `fun signOut()`
- `fun saveProfile(p: UserProfile)`, `suspend fun createClub(name: String): String`
- `suspend fun findClub(code: String): Pair<String, String>?`, `suspend fun requestJoin(clubId, clubName)`, `suspend fun cancelRequest(clubId)`

- [ ] Step 1: `DevmintonApp` tạo repository; khi `FIREBASE_EMULATOR` bật thì trỏ tới 127.0.0.1 (dùng `adb reverse`). Đặt cache Firestore không giới hạn dung lượng.
- [ ] Step 2: Đăng nhập, đăng xuất, listener hồ sơ và CLB. Đổi uid thì gỡ listener cũ và đưa giá trị về null **trước** khi gắn listener mới.
- [ ] Step 3: `saveProfile`: ghi 4 trường vào `users` dạng merge để không mất `pending`, rồi ghi riêng từng `members/{uid}`. Không chờ.
- [ ] Step 4: `createClub`: transaction đúng hình dạng Task 2; trùng mã thì sinh lại, tối đa 5 lần. Đang chạy thì lần gọi thứ hai bị bỏ qua.
- [ ] Step 5: `findClub`, `requestJoin`, `cancelRequest` bằng transaction.
- [ ] Step 6: Theo dõi yêu cầu đang chờ theo mục 5 của spec: biến mất trên server mà `pending` vẫn còn → đọc CLB từ server → báo "Bạn đã được duyệt vào CLB …" hoặc "Yêu cầu vào CLB … bị từ chối", rồi xóa khỏi `pending`. Lỗi mạng thì giữ nguyên.
- [ ] Step 7: BUILD đạt. Đối chiếu từng lần ghi với test ở Task 2. Commit.

### Task 8: CloudClubRepository

**Files:** Create `data/cloud/CloudClubRepository.kt`; Modify `DevmintonApp.kt`

**Consumes:** `rate`, `withRoster`, `UnsentMatches`, các hàm map.

**Produces:** `class CloudClubRepository(db, unsent: UnsentMatches, scope)`
- `val data: StateFlow<ClubData>`, `val requests: StateFlow<List<JoinRequest>>`, `val notices: SharedFlow<String>`
- `fun open(club: ClubInfo?, uid: String?)`: gọi lại với cùng CLB và uid thì không làm gì; đổi CLB thì xóa dữ liệu cũ ngay
- `fun recordMatch(match: MatchRecord, roster: List<Player>)`, `fun addShuttles(day: String, delta: Int)`
- `suspend fun approve(r: JoinRequest)`, `suspend fun reject(uid: String)`, `suspend fun removeMember(id: String)` (dùng cho cả tự rời)
- `suspend fun resendUnsent(uid: String)`

- [ ] Step 1: Listener `members`, `matches` (xếp theo `endedAt`), `shuttles` ghép thành `ClubData`; chủ CLB nghe thêm `requests`. Bỏ ngày có `count` = 0.
- [ ] Step 2: Khi mở CLB, nếu hồ sơ `members/{uid}` khác `users/{uid}` thì ghi lại cho khớp.
- [ ] Step 3: `recordMatch`: `data.withRoster(roster).rate(match)` → ghi `UnsentMatches` → batch gồm trận và `increment` cho người còn trong `members` → server xác nhận thì xóa khỏi file, bị từ chối thì gọi `resendUnsent`.
- [ ] Step 4: `resendUnsent`: chạy khi mở app và khi có mạng lại, mỗi lúc một lượt. Chờ `waitForPendingWrites`, đọc trận từ server: có rồi thì xóa khỏi file; chưa có thì gửi lại với người còn trong CLB; `PERMISSION_DENIED` thì báo "Không lưu được trận" và bỏ; lỗi khác thì giữ.
- [ ] Step 5: `addShuttles` bằng `increment`, không cho xuống dưới 0 theo số đang thấy; bị từ chối thì báo "Số cầu vừa được máy khác sửa, đã cập nhật lại".
- [ ] Step 6: `approve`, `reject`, `removeMember` bằng transaction đúng hình dạng Task 2. Mã cũ không có trong `memberIds` thì chỉ xóa `members`. Yêu cầu không còn thì báo "Yêu cầu đã được xử lý hoặc đã hủy".
- [ ] Step 7: BUILD và UT đạt. Commit.

### Task 9: Đăng nhập, hồ sơ, chọn CLB và nối app

**Files:** Create `AccountViewModel.kt`, `ui/onboarding/LoginScreen.kt`, `ui/onboarding/ProfileSetupScreen.kt`, `ui/onboarding/ClubGateScreen.kt`; Modify `MainActivity.kt`, `MainViewModel.kt`, `ui/members/MembersScreen.kt`, `ui/members/Backup.kt`, `ui/live/LiveMatchScreen.kt`, `ui/setup/MatchSetupScreen.kt`

**Produces:**
- `AccountViewModel`: `root: StateFlow<RootState>`, `busy: StateFlow<Boolean>`, `message: SharedFlow<String>`, `selectClub(id)`, và hàm gọi từng thao tác tài khoản. CLB đã chọn lưu theo uid trong SharedPreferences.
- `LiveUi.roster: List<Player>` chụp lúc `startMatch`
- `ProfileFields(...)` tách từ `MemberDialog` để dùng ở ba nơi; nút Lưu khóa khi tên trống, ô nhập giới hạn 60 ký tự

- [ ] Step 1: `AccountViewModel`; mọi thao tác mạng đi qua `busy` để chặn bấm hai lần. Lỗi mạng báo "Cần có mạng để thực hiện".
- [ ] Step 2: `LoginScreen`: nút Google qua Credential Manager. Khi bật emulator có thêm hai nút "Đăng nhập thử A" và "B".
- [ ] Step 3: `ProfileSetupScreen`: tên điền sẵn từ Google.
- [ ] Step 4: `ClubGateScreen`: Tạo CLB, Tham gia CLB (nhập mã → hiện tên CLB → gửi), danh sách đang chờ có nút Hủy. Dùng lại được từ màn hồ sơ cá nhân.
- [ ] Step 5: `MainViewModel` dùng `CloudClubRepository`; bỏ `addPlayer`, `importBackup`, `resetSample`, `clearAll`. Mất hoặc đổi CLB, đổi uid thì hủy trận đang chấm.
- [ ] Step 6: `LiveMatchScreen` nhận `data.withRoster(live.roster)`. `MatchSetupScreen` lọc người không còn trong `data` ngay khi tính `teamA`, `teamB`, `ready`.
- [ ] Step 7: Tab Thành viên: bỏ nút thêm, nhập file, dữ liệu mẫu, xóa toàn bộ. Giữ xuất file.
- [ ] Step 8: `MainActivity` chọn màn theo `RootState`; Loading quá 8 giây hiện "Cần có mạng để tải dữ liệu". Thông báo hiện bằng Toast như hiện nay.
- [ ] Step 9: UT và BUILD đạt. Commit.

### Task 10: Duyệt thành viên

**Files:** Create `ui/members/Requests.kt`; Modify `ui/members/MembersScreen.kt`, `ui/profile/ProfileScreen.kt`, `MainActivity.kt`

- [ ] Step 1: Thẻ mã mời cho mọi thành viên, nút chia sẻ gửi "Tham gia CLB {tên} trên Devminton bằng mã {mã}".
- [ ] Step 2: Danh sách yêu cầu chỉ chủ CLB thấy: tên, biệt danh, nút Duyệt và Từ chối; khóa trong lúc chạy. Số yêu cầu hiện trên tab Thành viên.
- [ ] Step 3: Màn cầu thủ: nút sửa chỉ hiện với chính mình; nút xóa chỉ chủ CLB thấy và không hiện với chính chủ. Hộp xác nhận: "Trận cũ vẫn được giữ, nhưng nếu vào lại thì Elo bắt đầu từ 1500."
- [ ] Step 4: BUILD đạt. Commit.

### Task 11: Màn hồ sơ cá nhân

**Files:** Create `ui/account/AccountScreen.kt`; Modify `ui/home/HomeScreen.kt` (`ClubHeader`), `MainActivity.kt`, `ui/members/MembersScreen.kt`

- [ ] Step 1: `ClubHeader` hiện tên CLB thật và avatar mở route `account`.
- [ ] Step 2: `AccountScreen`: hồ sơ và nút sửa; danh sách CLB (đánh dấu CLB đang mở, nhãn "Chủ CLB"); tạo hoặc tham gia thêm; yêu cầu đang chờ; màu chủ đạo (chuyển từ tab Thành viên); đăng xuất.
- [ ] Step 3: Chuyển CLB khi có trận đang chấm thì chặn: "Hãy kết thúc hoặc hủy trận đang đấu trước". Rời CLB dùng cùng lời cảnh báo ở Task 10; chủ CLB không thấy nút rời.
- [ ] Step 4: Đăng xuất khi còn dữ liệu chưa đồng bộ thì hỏi lại trước.
- [ ] Step 5: Nút "Xuất dữ liệu cũ" chỉ hiện khi còn `club.json`, chép nguyên file ra nơi người dùng chọn.
- [ ] Step 6: BUILD đạt. Commit.

### Task 12: Dọn dẹp và kiểm tra cuối

**Files:** Delete `data/ClubRepository.kt`; Move `data/SampleData.kt` sang `app/src/test/...`; Create `docs/firebase-setup.md`

- [ ] Step 1: Xóa repository cũ và code không còn dùng; sửa các comment nói "there is no server".
- [ ] Step 2: `docs/firebase-setup.md`: các bước ở mục 8 của spec, lệnh đẩy luật, cách chạy với emulator.
- [ ] Step 3: UT, RULES, BUILD và `./gradlew :app:assembleRelease` đều đạt.
- [ ] Step 4: Dọn code (`ai-slop-cleaner`), `code-review` mức medium, review toàn nhánh theo spec, `security-review` (có đăng nhập và phân quyền). Sửa lỗi quan trọng kèm test.
- [ ] Step 5: Thử trên điện thoại với emulator và hai tài khoản thử:
  - F1–F7 của spec; xóa một người đang trong trận.
  - Tắt mạng, lưu trận, tắt app, mở lại, bật mạng: trận và Elo lên đủ, không bị cộng hai lần.
  - Hai máy lưu trận gần như cùng lúc: đủ hai trận. Cần máy thứ hai; không có thì ghi rõ là chưa thử.
- [ ] Step 6: Có project Firebase thật thì thay `google-services.json`, đẩy luật, thử đăng nhập Google bằng bản release. Commit.

## Cần từ chủ dự án

- **Trước Task 12 Step 5:** một điện thoại Android cắm USB, bật gỡ lỗi. Máy này chưa có emulator Android.
- **Task 12 Step 6:** Claude tự làm mục 8 của spec qua Chrome đã đăng nhập của chủ dự án (đã cho phép 2026-12-23). Không bật gói trả phí; bước nào đòi thanh toán thì dừng và hỏi.
- **Trước khi cập nhật app trên máy đang dùng:** xuất JSON dữ liệu cũ.
