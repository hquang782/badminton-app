# Cài đặt Firebase

## Project thật

1. Vào https://console.firebase.google.com, tạo project (gói Spark miễn phí là đủ).
2. Thêm app Android với package `com.devminton.club`.
3. Thêm SHA-1 của khóa ký vào app đó. SHA-1 theo khóa, không theo điện thoại, nên mỗi khóa chỉ thêm một lần.

   - **Bản release** ký bằng khóa chung của dự án. Chép file khóa `.jks` và `keystore.properties` (không có trong git) từ người giữ khóa, đặt `keystore.properties` ở thư mục gốc và sửa `storeFile` cho đúng đường dẫn. Thiếu file này thì bản release không được ký.
   - **Bản debug** ký bằng khóa riêng của từng máy tính. Muốn đăng nhập Google trên bản debug thì thêm SHA-1 của máy đó:

   ```
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android | grep SHA1
   ```
4. Authentication → Sign-in method → bật Google.
5. Firestore Database → tạo database, vùng `asia-southeast1` (Singapore), chế độ production.
6. Tải `google-services.json` về, thay file trong `app/`. Tải **sau** bước 3 và 4, vì file chứa mã client của đăng nhập Google.
7. Đẩy luật phân quyền:

   ```
   npm install --prefix firebase
   npx --prefix firebase firebase login
   npx --prefix firebase firebase deploy --only firestore:rules --project <mã project>
   ```

Sửa `firebase/firestore.rules` thì chạy test rồi đẩy lại bước 7. Test cần Java và cổng 8080 trống:

```
npm test --prefix firebase
```

## Chạy thử với Firebase giả lập

Không cần project thật, dữ liệu mất khi tắt.

```
npx --prefix firebase firebase emulators:start --project demo-devminton
adb reverse tcp:8080 tcp:8080 && adb reverse tcp:9099 tcp:9099
./gradlew :app:installDebug -PfirebaseEmulator=true
```

Bản này có thêm hai nút "Đăng nhập thử A" và "Đăng nhập thử B".
