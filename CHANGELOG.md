# Changelog — VPN THAI (OpenVPNLite)

## 2.1.1 (2026-12-14)

### แก้โปรไฟล์แสดงซ้ำ
- สาเหตุ: หลังติดตั้งชุด ZIP แอปส่งไฟล์ `.ovpn` เดิมเข้า flow นำเข้าอีกครั้ง ทำให้ service สร้างสำเนาตามชื่อที่แปลงแล้ว
- เปลี่ยนเป็นสั่ง service โหลดดัชนีจากไฟล์ที่ติดตั้งแล้ว โดยไม่ import และเขียนสำเนาซ้ำ
- อัปเดตชุดโปรไฟล์แบบแทนที่ทั้งชุด หลังดาวน์โหลด/แตกไฟล์และตรวจสอบสำเร็จ; สำรองชุดเดิมและ rollback หากติดตั้งไม่ครบ
- ปุ่มซ่อมแซมไม่ลบไฟล์เดิมก่อนดาวน์โหลดเสร็จ
- เพิ่ม regression test: ติดตั้ง ZIP ที่มี 3 โปรไฟล์ซ้ำสองครั้งและมีข้อมูลเก่าปน ต้องเหลือ 3 โปรไฟล์

## 2.0.0 (2026-12-14)

### Build / toolchain
- AGP 8.2.2 → 8.13.2, Gradle 8.13, compileSdk/targetSdk 34 → 36, minSdk 21 → 23
- Java 17, ปิด dataBinding ที่ไม่ได้ใช้, เพิ่ม signing config (keystore/release.jks)
- อัปเดต AndroidX: appcompat 1.7.1, material 1.12.0, constraintlayout 2.2.1, core 1.15.0
- ลบ ABI `armeabi` (ARMv5) ที่ Android รุ่นใหม่ไม่รองรับ

### แก้ปัญหาแอปเปิดไม่ได้ / ค้าง
- ลบ WebView ใน UpdateManager (สาเหตุ crash ตอนเปิดแอปเมื่อ WebView ระบบมีปัญหา)
- กล่องอัปเดตยกเลิกได้ + มีปุ่ม "ไว้ก่อน" (เดิม cancel ไม่ได้)
- ตรวจอัปเดตมี timeout และล้มเหลวแบบไม่บล็อก UI
- Crash handler กัน `getExternalFilesDir()` เป็น null, จำกัดขนาด log, ไม่ฆ่า process เอง
- แสดงกล่องรายงาน crash ครั้งก่อน + ปุ่มซ่อมแซม/คัดลอก log
- กัน exception ตอน bind/start service (Android 12+ เข้มงวดขึ้น)

### แก้ปัญหาอัปเดตแล้วโปรไฟล์หาย
- ดาวน์โหลด→แตกไฟล์ใน cache→ตรวจ→สำรอง→ติดตั้งทีละไฟล์ (เดิมลบก่อนแตกไฟล์)
- เก็บ URL ชุดโปรไฟล์ล่าสุดไว้ใน Version.txt ไว้กู้คืน
- ชวนดาวน์โหลดใหม่เมื่อไม่พบโปรไฟล์ตอนเปิดแอป

### Android 13–16
- POST_NOTIFICATIONS + NotificationChannel ล่วงหน้า
- ServiceCompat.startForeground + foregroundServiceType=specialUse
- RECEIVER_NOT_EXPORTED, exported ครบทุก component
- Edge-to-edge insets ทุกหน้าจอ (Android 15/16)
- SAF แทน FileDialog (Scoped Storage)
- Pinned Shortcut แทน INSTALL_SHORTCUT broadcast
- <queries> สำหรับเบราว์เซอร์/ตัวเลือกไฟล์
- network security config (บังคับ HTTPS), ปิด predictive back
- autostart หลังรีบูต และการขอรหัสพร็อกซี่ เปลี่ยนเป็นแจ้งเตือน (background activity launch ถูกบล็อก)
- แจ้งเตือนสถานะ VPN มีปุ่มตัดการเชื่อมต่อ
- หน้าตั้งค่าเพิ่มหมวด "บำรุงรักษา / แก้ปัญหา"
- ลบ activity `Info` ที่ไม่มีคลาส, ลบกล่องให้คะแนนแอป (ลิงก์ Play Store ของแอปอื่น)

### ความทนทานเพิ่มเติม
- ถ้าโหลด `libovpncli.so` ไม่สำเร็จ (ABI ไม่ตรง / เครื่อง 16 KB page) แอปจะไม่ crash ตอนเปิด
  แต่ขึ้นกล่องข้อความอธิบายแทน — เดิมจะปิดตัวเองทันทีจนดูเหมือน "เปิดแอปไม่ได้"
- ตรวจแล้วว่า `libovpncli.so` ทั้ง arm64-v8a และ armeabi-v7a มี `p_align = 0x10000` (รองรับ 16 KB page)
  และ `app_expire()` คืนค่า 0 (ไม่มีวันหมดอายุแบบ beta)

## 2.1.0 (2026-12-14)

### เปลี่ยนแพ็กเกจ
- applicationId / namespace: `com.thvpn.client` → **`com.vpnthai.app`**
- ย้ายโค้ดทั้งหมดไป `app/src/main/java/com/vpnthai/app/`
- เหลือเฉพาะคลาสที่ผูก JNI (`ClientAPI_*`, `ovpncliJNI`, `JellyBeanHack*`, `CPUUsage`, `SWIGTYPE_*`)
  ไว้ที่ `net/openvpn/openvpn/` เพราะชื่อคลาสถูกฝังใน `libovpncli.so` — ถ้าย้ายจะโหลด native ไม่ได้
- อัปเดต AndroidManifest, shortcuts.xml, proguard, workflow ให้ชี้แพ็กเกจใหม่

### UI ใหม่
- หน้าจอหลักออกแบบใหม่ทั้งหมด: พื้นหลังไล่เฉดกรม + แสงเรือง, การ์ดเชื่อมต่อเรืองแสง,
  ปุ่มวงกลมไล่เฉดฟ้า–น้ำเงิน (สถานะเชื่อมต่อเป็นชมพู–แดง), การ์ดโปรไฟล์,
  การ์ดสถิติแบบชิป, การ์ด "การตั้งค่าขั้นสูง", แถบล่าง + FAB ไอคอนชุดใหม่
- เพิ่มไอคอนเวกเตอร์: ic_app_logo, ic_log, ic_edit, ic_settings, ic_more, ic_refresh, ic_chevron

### ไอคอนแอปใหม่
- โล่ + เครื่องหมายถูก พื้นหลังไล่เฉดฟ้า–น้ำเงิน
- Adaptive Icon (`mipmap-anydpi-v26`) + Themed/Monochrome icon (Android 13+)
- PNG สำรองครบ mdpi–xxxhdpi ทั้งแบบสี่เหลี่ยมมนและวงกลม

### แก้บั๊กเพิ่ม (พบระหว่างทดสอบ layout)
- ธีมแอปเดิมเป็น `Theme.AppCompat.NoActionBar` แต่เลย์เอาต์ใช้ `MaterialCardView`
  ซึ่งบังคับให้ธีมเป็น Material → เกิด `IllegalArgumentException` ตอนขยายเลย์เอาต์
  = **แอป crash ทันทีที่เปิดหน้าจอหลัก** เปลี่ยนเป็น `Theme.MaterialComponents.NoActionBar`
  พร้อมกำหนดสี Material ครบ (colorPrimary/Secondary/Surface/OnSurface)
- เพิ่ม unit test `LayoutSmokeTest` (Robolectric) ตรวจว่าเลย์เอาต์ขยายได้และ view สำคัญครบ
