# Irregular Verbs — noto'g'ri fe'llar testi (Android)

Ingliz tilidagi noto'g'ri fe'llar (V1 · V2 · V3) bo'yicha test ilovasi. Internet va qo'shimcha kutubxona kerak emas.

## Test turlari
1. Past Simple yozing (V1 → V2)
2. Past Participle yozing (V1 → V3)
3. Uch shakl (V2 va V3 ni birga yozish)
4. Variantli: V2
5. Variantli: V3
6. Ma'no testi (inglizcha ↔ o'zbekcha)
7. Gap ichida (Past Simple / Present Perfect)
8. Aralash test
9. Xatolar ustida ishlash (oldin xato qilingan fe'llar)

Qo'shimcha: fe'llar ro'yxati + qidiruv, savollar soni (10/20/30), eng yaxshi natija saqlanadi.

## O'zgartirish
- Yangi fe'l qo'shish: `app/src/main/java/uz/irregular/verbs/Verbs.kt` ga qator qo'shing:
  `Verb("spell", "spelt/spelled", "spelt/spelled", "harflab aytmoq"),`
  (bir nechta to'g'ri shakl bo'lsa `/` bilan ajrating)
- Yangi test turi / gap shablonlari: `Quiz.kt`
- Dizayn, ranglar, ekranlar: `MainActivity.kt`

## APK olish
GitHub'ga yuklang (push) → **Actions → Build APK** → tugagach pastdagi **Artifacts → IrregularVerbs-APK** ni yuklab oling.

## Talaffuz
- Har bir fe'l yonida o'zbekcha o'qilishi: `go (gou)`. Ma'lumotlar: `Pron.kt`.
- Yangi fe'l qo'shsangiz, uning barcha shakllarini `Pron.kt` ga ham qo'shing.
- 🔊 tugmasi telefonning matndan nutq (TTS) dvigatelidan foydalanadi.

## So'zlar testi (Word List, v1.2)
- Round Up 2 oxiridagi Word List (158–159-betlar), 426 ta so'z, A–Z harflar bo'yicha.
- Har bir harf alohida test; savol turlari: Aralash, EN→UZ, UZ→EN, Yozish. Inglizcha so'zlar qizil rangda.
- Ma'lumotlar: `app/src/main/assets/words.txt`, format: `Harf|Inglizcha|O'zbekcha|O'zbekcha o'qilishi`.
  Tarjima yoki talaffuzni shu faylda o'zgartirish yoki yangi qator qo'shish mumkin (kod o'zgarmaydi).
- Dastur logikasi: `Words.kt`, ekranlar: `MainActivity.kt` (showWordMenu / showWordQuestion / showWordResult).

## Round Up 2 (v1.6)
Asosiy menyudagi **Round Up 2** kartasi to'rt bo'limga olib boradi (eski "Grammatika testlari" va "Talaffuz qo'llanmasi" shu yerga birlashtirildi):
- **Darslik** – 22 mavzu: qisqa tushuntirish, formulalar, misollar (bosilsa ovoz chiqadi) va ko'p uchraydigan xatolar. Fayl: `assets/lessons.txt` (qisqa qoida matni `grammar.txt` dagi `R|` qatorlarida).
- **Testlar** – 6 xil savol turi: variantli (MC/TR), yozish (TY), so'z tartiblash (ORD), xatoni topish (ER), to'g'ri/xato (TF). Mavzu bo'yicha test, 40 savolli imtihon, takrorlash va xato savollar. Fayl: `assets/grammar.txt`.
- **Speaking** – har mavzuga 3 ta savol-javob va 4 qatorli dialog. 🔊 eshitish, 🎤 javob berish (telefonning ovoz aniqlashi, namuna bilan solishtiradi). Fayl: `assets/speaking.txt`.
- **Harflar o'qilishi** – 11 bo'lim, 88 ta qoida (unlilar, birikmalar, jim harflar, qo'shimchalar, urg'u) va "qanday o'qiladi?" mashqi. Fayl: `assets/phonics.txt`.
- Mantiq: `Lessons.kt`, ekranlar: `MainActivity.kt` (showRoundUp, showLesson, showSpeak, showPhonicsMenu ...).

### Fayl formatlari
- grammar.txt: `mavzu|tur|savol|to'g'ri javob|noto'g'ri variantlar (;)|tushuntirish`, tur: MC, TR, TY, ORD, ER, TF; qoida: `R|mavzu|matn`
- lessons.txt: `F|mavzu|nomi|formula`, `X|mavzu|inglizcha|o'zbekcha`, `W|mavzu|xato|to'g'ri|izoh`
- speaking.txt: `Q|mavzu|savol|namuna javob|o'zbekcha`, `D|mavzu|rol|gap|o'zbekcha`
- phonics.txt: `H|bo'lim|kirish`, `P|harf|o'qilishi|so'z=o'qilishi;...|izoh`

## Dars yo'li (v1.8)
Har dars 5 ta fe'l, 14 xil mashq: kartochka, juftlash, tanlash, so'z yig'ish, tinglash, gap tuzish, speaking,
harflardan yozish, josusni topish, xotira o'yini, sharlar, chaqmoq raund, ajdaho jangi. XP va ovoz effektlari.
Kod: `AnglifyActivity.kt`, ovoz va animatsiya: `Fx.kt`.
