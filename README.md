# VPN THAI (OpenVPNLite) — อัปเดตสำหรับ Android รุ่นใหม่

โปรเจกต์ Android VPN client (OpenVPN 3 core + Java UI) แพ็กเกจ `com.vpnthai.app`
เวอร์ชันนี้ปรับปรุงให้ build และทำงานได้บน Android 16 (API 36) และแก้ปัญหา
"หยุดใช้นานแล้วเปิดแอปไม่ได้" ที่พบในเวอร์ชันเดิม

## เวอร์ชัน / SDK

| รายการ | ค่า |
|---|---|
| applicationId | `com.vpnthai.app` |
| namespace (โฟลเดอร์ Java) | `com.vpnthai.app` (JNI ยังอยู่ที่ `net.openvpn.openvpn`) |
| versionName / versionCode | 2.1.1 / 4 |
| compileSdk / targetSdk | 36 (Android 16) |
| minSdk | 23 (Android 6.0) |
| AGP / Gradle | 8.13.2 / 8.13 |
| Java | 17 |
| ABI | arm64-v8a, armeabi-v7a |

## โครงสร้างแพ็กเกจ (2.1.1)
- `app/src/main/java/com/vpnthai/app/` — โค้ดแอปทั้งหมด (Activity, Service, Preference ฯลฯ)
- `app/src/main/java/net/openvpn/openvpn/` — เฉพาะคลาสที่ผูกกับ JNI ของ `libovpncli.so`
  (`ClientAPI_*`, `ovpncliJNI`, `JellyBeanHack`, `CPUUsage`, `SWIGTYPE_*`)
  **ห้ามย้ายโฟลเดอร์นี้** เพราะชื่อคลาสถูกฝังอยู่ในไฟล์ `.so`
- `app/src/main/java/lib/` — ไฟล์ `libovpncli.so` (arm64-v8a, armeabi-v7a)

## UI / ไอคอนใหม่ (2.1.0; ยังคงใน 2.1.1)
- หน้าจอหลักออกแบบใหม่: พื้นหลังไล่เฉดกรม–ฟ้า, การ์ดเรืองแสง, ปุ่มเชื่อมต่อวงกลม
  ไล่เฉดฟ้า–น้ำเงิน (ตอนเชื่อมต่อเป็นสีแดงชมพู), การ์ดโปรไฟล์, การ์ดสถิติแบบชิป
  และการ์ด "การตั้งค่าขั้นสูง" รวมช่องพร็อกซี่/เซิร์ฟเวอร์/ชื่อผู้ใช้/รหัสผ่าน
- แถบเมนูล่าง + ปุ่ม FAB ใช้ไอคอนเวกเตอร์ชุดใหม่
- ไอคอนแอปใหม่ (โล่ + เครื่องหมายถูก): Adaptive Icon (Android 8+),
  Themed icon แบบ monochrome (Android 13+) และ PNG สำรองครบทุกความละเอียด

## สิ่งที่แก้ไขในเวอร์ชันนี้

### 1) แก้ปัญหา "แอปเปิดไม่ได้" (สาเหตุหลัก)
- **ลบ WebView ที่สร้างตอนเปิดแอป** — โค้ดเดิมสร้าง `WebView` เต็มจอใน `UpdateManager`
  ทันทีที่เปิดแอป ถ้า WebView ระบบถูกปิด/อัปเดตพัง (พบบ่อยหลังใช้งานไปสักพัก)
  แอปจะ crash ทันทีตอนเปิด ตอนนี้ไม่ใช้ WebView แล้ว ใช้ `HttpURLConnection` แทน
- **กล่องแจ้งอัปเดตยกเลิกได้เสมอ** — ของเดิม `setCancelable(false)` ถ้าเซิร์ฟเวอร์ตอบมา
  ว่ามีเวอร์ชันใหม่ แต่โหลดไม่ได้ ผู้ใช้จะติดอยู่ที่กล่องนั้น = ใช้แอปไม่ได้
- **Crash handler ปลอดภัยขึ้น** — เดิมเขียน log ลง `getExternalFilesDir()` ซึ่งคืนค่า
  `null` ได้ แล้ว handler เองก็ crash; ตอนนี้ fallback ไป `filesDir` และบันทึกได้จริง
- **รายงาน crash ครั้งก่อน** — เปิดแอปครั้งถัดไปจะขึ้นกล่อง "ครั้งก่อนแอปถูกปิดผิดปกติ"
  พร้อมปุ่มซ่อมแซม/คัดลอก log
- **ตรวจสอบตอนเปิดแอปไม่บล็อก UI** — งานเครือข่ายอยู่ใน executor + timeout 6 วินาที
  และล้มเหลวแบบเงียบ ๆ (ไม่ทำให้เปิดแอปไม่ได้)

### 2) แก้บั๊ก "อัปเดตแล้วโปรไฟล์หายหมด"
- เดิม `cleanOldFiles()` ลบไฟล์ `.ovpn` ทั้งหมด **ก่อน** แตกไฟล์ zip ใหม่
  ถ้าดาวน์โหลดขาด/ไฟล์เสีย จะเหลือ 0 โปรไฟล์ (เปิดแอปแล้วไม่มีเซิร์ฟเวอร์)
- ใหม่: ดาวน์โหลดลง cache → แตกในโฟลเดอร์ชั่วคราว → ตรวจว่ามี `.ovpn` อย่างน้อย 1 ไฟล์
  → สำรองของเดิมไว้ที่ `profiles_backup/` → ค่อยย้ายเข้า `filesDir`
- ถ้าเปิดแอปแล้วไม่พบโปรไฟล์ จะชวนดาวน์โหลดชุดโปรไฟล์ใหม่ทันที (จำ URL ล่าสุดไว้)

### 2.1) แก้บั๊กโปรไฟล์ 3 ไฟล์แสดงเป็น 6 รายการ
- สาเหตุคือหลังติดตั้ง ZIP แอปนำไฟล์เดิมเข้า service ซ้ำอีกรอบ ซึ่งบันทึกสำเนาชื่อใหม่เพิ่มใน `filesDir`
- รุ่น 2.1.1 รีโหลดรายการจากไฟล์ที่ติดตั้งแล้วโดยตรง ไม่สั่งนำเข้า/เขียนไฟล์ซ้ำ
- อัปเดต ZIP ครั้งถัดไปจะแทนที่ไฟล์ `.ovpn` เดิมทั้งชุด หลังตรวจ ZIP ผ่านแล้ว พร้อมสำรองและ rollback ถ้าการคัดลอกล้มเหลว
- โปรไฟล์ที่ซ้ำจากการอัปเดตรุ่นก่อนจะถูกเก็บสำรองไว้ใน `filesDir/profiles_backup/` และรายการบนหน้าจอหลังอัปเดตควรเหลือเท่ากับไฟล์ใน ZIP

### 3) Android 13–16
- ขอสิทธิ์ `POST_NOTIFICATIONS` (Android 13+) และสร้าง NotificationChannel ล่วงหน้า
- Foreground service ระบุชนิด `specialUse` + ใช้ `ServiceCompat.startForeground`
  (Android 14+ บังคับ) และกัน `ForegroundServiceStartNotAllowedException`
- `registerReceiver` ระบุ `RECEIVER_NOT_EXPORTED` (Android 14 บังคับ)
- Edge-to-edge (Android 15/16 บังคับ): จัดการ window insets ให้ทุกหน้าจอ
- Predictive back ปิดไว้ให้พฤติกรรมปุ่มย้อนกลับเหมือนเดิม
- เปลี่ยนการนำเข้าไฟล์จาก `FileDialog` (อ่าน /sdcard ตรง ๆ ซึ่งใช้ไม่ได้ตั้งแต่
  Android 10 Scoped Storage) เป็นตัวเลือกไฟล์ระบบ (SAF)
- ทางลัด "เชื่อมต่อ" เปลี่ยนจาก broadcast `INSTALL_SHORTCUT` (เลิกใช้ตั้งแต่ Android 8)
  เป็น Pinned Shortcut (`ShortcutManagerCompat`)
- Android 11+ เพิ่ม `<queries>` ให้เปิดเบราว์เซอร์/ตัวเลือกไฟล์ได้
- ลบ activity `Info` ที่ไม่มีคลาสจริงออกจาก manifest

### 4) พฤติกรรมเบื้องหลัง
- `autostart` หลังรีบูต: เดิมยิง `startActivity` จากพื้นหลัง ซึ่ง Android 10+ บล็อก
  ตอนนี้เปลี่ยนเป็นแจ้งเตือน "แตะเพื่อเชื่อมต่อ VPN"
- ต้องกรอกพร็อกซี่ตอนเชื่อมต่อ: เดิมเปิด activity จาก service (ถูกบล็อก)
  ตอนนี้แจ้งเตือนให้แตะเพื่อกรอก
- แจ้งเตือนสถานะ VPN มีปุ่ม "ตัดการเชื่อมต่อ" ในตัว
- ลบกล่อง "ให้คะแนนแอป" ที่พาไปหน้า Play Store ของแอปอื่น

### 5) เมนูใหม่ในหน้าตั้งค่า → "บำรุงรักษา / แก้ปัญหา"
- ซ่อมแซมชุดโปรไฟล์ (ดาวน์โหลดและแทนที่เมื่อชุดใหม่พร้อม โดยคงชุดเดิมไว้หากดาวน์โหลดล้มเหลว)
- ตรวจสอบชุดโปรไฟล์ใหม่
- ขอสิทธิ์การแจ้งเตือน
- ปิดการจำกัดแบตเตอรี่
- เปิดหน้าตั้งค่าแอประบบ (ปิด "หยุดชั่วคราวเมื่อไม่ใช้งาน")

## วิธี build

### Android Studio
เปิดโฟลเดอร์นี้แล้วกด Run/Build ตามปกติ (ต้องมี SDK Platform 36 + Build-Tools 36.0.0)

### Command line
```bash
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleRelease     # ต้องมี gradle wrapper หรือใช้ gradle ที่ติดตั้งไว้
```
ไฟล์ที่ได้: `app/build/outputs/apk/release/app-release.apk`

> หมายเหตุ: โปรเจกต์นี้ไม่มี `gradle-wrapper.jar` ในโฟลเดอร์ `gradle/wrapper`
> ให้ใช้ `gradle` ที่ติดตั้งในเครื่อง (8.13) หรือสั่ง `gradle wrapper` ครั้งแรก

### คีย์เซ็น APK
- ไฟล์: `keystore/release.jks`
- alias: `vpnthai` / รหัส: `vpnthai2026`
- ใช้เซ็นทั้ง debug และ release เพื่อให้ติดตั้งทับกันได้

## การติดตั้งทับเวอร์ชันเดิม
ถ้าเวอร์ชันเดิมถูกเซ็นด้วยคีย์อื่น ระบบจะขึ้น "App not installed"
ให้ถอนเวอร์ชันเดิมก่อนหนึ่งครั้ง (โปรไฟล์จะหาย แต่แอปโหลดชุดใหม่ให้ได้จากเมนูซ่อมแซม)

## หมายเหตุด้านไลบรารี native
`libovpncli.so` (OpenVPN 3 core) เป็นไบนารีเดิมที่แนบมากับโปรเจกต์ — ตรวจแล้วว่า
ELF segment align = 0x10000 (16 KB) จึงใช้งานบนเครื่อง Android 15+ ที่ใช้หน้า memory
16 KB ได้ แต่ไม่มี source ของ core อยู่ในโปรเจกต์นี้ จึงไม่ได้ rebuild ตัว core

## การรัน unit test
```bash
./gradlew testDebugUnitTest      # หรือ gradle testDebugUnitTest
```
`LayoutSmokeTest` (Robolectric) ตรวจว่าเลย์เอาต์หน้าจอหลักขยายได้และ view สำคัญครบ
ครั้งแรกต้องต่อเน็ตเพื่อดาวน์โหลด `android-all` ของ Robolectric (~100–200 MB ต่อ SDK)
ถ้าเครื่องออฟไลน์ ให้เปิด 2 บรรทัดใน `app/build.gradle` → `testOptions` แล้วชี้ไปที่โฟลเดอร์ jar
