# Neon Helix

Neon Helix la game Android native Java lay cam hung tu co che Helix Jump. Nguoi choi keo trai/phai de xoay thap, dua bong roi qua khe trong cua cac vong, tranh vung mau do va ghi diem cang cao cang tot.

## San pham nop

- Ma nguon game: toan bo project nay.
- APK da build: `app\build\outputs\apk\debug\app-debug.apk`.
- Prompt voi AI: `PROMPTS.md`.
- Code gameplay chinh: `app\src\main\java\com\safehorizons\pulsecourier\PulseCourierView.java`.

## Build APK

Yeu cau:

- JDK 17 hoac moi hon.
- Android SDK co platform 36.

Lenh build:

```powershell
.\gradlew.bat :app:assembleDebug
```

File APK sau khi build:

```text
app\build\outputs\apk\debug\app-debug.apk
```

## Chay preview tren Windows

Neu chua co dien thoai Android hoac emulator, co the chay ban preview bang Java Swing:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-preview.ps1
```

## Cai dat APK vao dien thoai

Neu co ADB:

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

Neu cai thu cong:

1. Copy `app-debug.apk` vao dien thoai.
2. Cho phep cai dat ung dung tu nguon khong xac dinh.
3. Mo file APK va bam cai dat.

## Cach choi

- Tap de bat dau.
- Keo trai/phai de xoay thap.
- De bong roi qua khe trong tren vong.
- Cham phan vong thuong thi bong nay len.
- Cham vung do thi thua.
- Sau khi thua, tap de choi lai.

## Phat trien them

Co the chinh gameplay trong `PulseCourierView.java`:

- `createRing`: mau vong, kich thuoc khe, vi tri vung do.
- `update`: trong luc, toc do bong, logic va cham.
- `drawRing`: hinh dang va goc nhin cua vong.
- `drawBall`: mau va kich thuoc bong.
- `drawHud`: diem so va man hinh game over.

Preview Windows nam trong:

```text
desktop-preview\PulseCourierPreview.java
```
