# Neon Helix

Neon Helix la game Android native lay cam hung tu co che helix drop: nguoi choi keo ngang de xoay tru, canh cho bong roi qua khe tren cac tang, tranh vung mau do va ghi diem cang sau cang kho.

## Build APK

Yeu cau:

- JDK 17 hoac moi hon
- Android SDK co platform 36 va build-tools 36.1.0

Build truc tiep bang Android SDK tools:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build-apk.ps1
```

File APK sau khi build:

```text
app\build\outputs\apk\debug\pulse-courier-debug.apk
```

Project van co cau hinh Gradle Android. Neu moi truong Gradle tai duoc dependency binh thuong, co the thu:

```powershell
.\gradlew.bat assembleDebug
```

## Chay thu tren Windows

Neu chua co dien thoai Android hoac emulator, chay ban preview bang Java:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-preview.ps1
```

Trong cua so preview:

- Click de bat dau.
- Giu va keo chuot trai/phai de xoay thap.
- Cho bong roi qua khe trong moi tang.
- Tranh vung mau do.
- Bam nut `II` de tam dung.
- Khi thua bam `RETRY` de choi lai.
- Game tu luu diem cao nhat.
- Chon mau bong tren man hinh chinh, tam dung hoac man hinh thua.
- Roi lien tiep qua 4 tang tro len moi kich hoat boc lua.
- Boc lua chi xuyen toi da 5 tang, sau do tat de tranh vong lap vo han.

## Cai dat APK vao dien thoai

Ket noi dien thoai Android, bat USB debugging, sau do chay:

```powershell
adb install -r .\app\build\outputs\apk\debug\pulse-courier-debug.apk
```

## Phat trien them

Code gameplay Android:

```text
app\src\main\java\com\safehorizons\pulsecourier\PulseCourierView.java
```

Code preview Windows:

```text
desktop-preview\PulseCourierPreview.java
```

Co the chinh do kho trong cac phan:

- `createRing`: kich thuoc khe, vung nguy hiem.
- `update`: toc do roi, combo, va cham.
- `drawRing`, `drawBall`, `drawFireTrail`, `drawHud`: giao dien.
