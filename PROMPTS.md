# Noi dung prompt voi AI

Tai lieu nay tom tat qua trinh sinh vien trao doi voi AI de tao game Android cho de tai thuc tap ung dung AI trong san xuat phan mem.

## Yeu cau de tai

Cong ty TNHH MTV DVPH Safehorizons yeu cau sinh vien tu nghien cuu va su dung AI de lam mot game tren dien thoai di dong. San pham can co ma nguon, ban dich chay duoc, prompt voi AI, video huong dan build, video huong dan phat trien them, tai lieu cai dat va video choi thu.

## Prompt va yeu cau da trao doi

### 1. Lam lai game theo mau Helix Jump

Nguoi dung gui hinh anh mau game helix va yeu cau:

```text
toi can lam lai toan bo de co ban nhu the nay, no phai kieu don gian roi de choi chi can choi duoc la duoc xu li cho toi co the viet lai toan file
```

AI da phan tich project Android, phat hien file `PulseCourierView.java` dang bi dat sai noi dung Swing preview, sau do viet lai thanh Android custom View that su. Game co bong roi, tru giua, vong xoan, khe trong, vung nguy hiem, diem so va man hinh choi lai.

### 2. Chay preview de test

Nguoi dung yeu cau:

```text
chay preview cho toi test
```

AI kiem tra script `scripts/run-preview.ps1`, phat hien preview dang dung file desktop cu. AI chay preview truoc, sau do dong bo lai `desktop-preview/PulseCourierPreview.java` de preview tren Windows giong gameplay Android moi.

### 3. Sua gameplay roi qua lo va cham mau nguy hiem

Nguoi dung bao loi:

```text
no khong roi xuong mat du nhin no rong
```

Sau do nguoi dung yeu cau:

```text
roi lo hong khong roi roi vao mau khac khong chet roi no lai con khong dep thua
```

AI sua cong thuc tinh goc va cham de khe dang nhin thay o mat truoc vong la khe that trong gameplay. Khi bong roi vao khe thi qua tang, khi cham vung do thi game over, khi cham mat vong thuong thi bong nay len.

### 4. Thiet ke lai vong cho dep hon

Nguoi dung nhan xet vong tron xau va yeu cau:

```text
toi van muon vong cu va design lai thoi chu khong phai vong moi the nay rat kho nhin k nhu vong cu
```

AI tra lai kieu vong cu dang mam phang/helix plate, tang so segment de min hon, giam soc va highlight cho sach hon, giu khe trong de de choi.

### 5. Doi goc nhin

Nguoi dung yeu cau:

```text
qua dep roi nhin nhu vay hoi ngang mat co the cho goc nhin nghieng 1 ti y toi la nhin tu tren xuong cai vong ay khong phai thang doi dien doi goc nhin cua toi tu tren cheo xuong ti la dep
```

AI chinh camera gia lap bang cach mo elip cua vong, them lech phoi canh nhe theo chieu sau va giam do day canh duoi. Ket qua la goc nhin tu tren cheo xuong nhe, de nhin hon nhung van giu gameplay cu.

### 6. Build Android

Nguoi dung yeu cau:

```text
hay roi build adr cho toi
```

AI chay lenh:

```powershell
.\gradlew.bat :app:assembleDebug
```

Ket qua build thanh cong. File APK debug:

```text
app\build\outputs\apk\debug\app-debug.apk
```

## Ket qua AI da tao

- Game Android native Java.
- Man hinh fullscreen bang `MainActivity`.
- Gameplay trong `PulseCourierView.java`.
- Preview Windows bang Java Swing trong `desktop-preview/PulseCourierPreview.java`.
- Game loop, va cham, diem so, diem cao nhat, choi lai.
- Vong xoan co khe trong va vung do nguy hiem.
- Build APK bang Gradle thanh cong.

## Cac file quan trong

```text
app\src\main\java\com\safehorizons\pulsecourier\PulseCourierView.java
app\src\main\java\com\safehorizons\pulsecourier\MainActivity.java
desktop-preview\PulseCourierPreview.java
scripts\run-preview.ps1
app\build\outputs\apk\debug\app-debug.apk
```
