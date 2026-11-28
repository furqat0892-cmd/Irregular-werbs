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

## Talaffuz (v1.1)
- Har bir fe'l yonida IPA va o'zbekcha o'qilishi: `/ɡəʊ/ (gou)`. Ma'lumotlar: `Pron.kt` (o'zbekcha) va `Ipa.kt` (IPA).
- Yangi fe'l qo'shsangiz, uning barcha shakllarini `Pron.kt` va `Ipa.kt` ga ham qo'shing.
- 🔊 tugmasi telefonning matndan nutq (TTS) dvigatelidan foydalanadi.

## So'zlar testi (Word List, v1.2)
- Round Up 2 oxiridagi Word List (158–159-betlar), 426 ta so'z, A–Z harflar bo'yicha.
- Har bir harf alohida test; savol turlari: Aralash, EN→UZ, UZ→EN, Yozish. Inglizcha so'zlar qizil rangda.
- Ma'lumotlar: `app/src/main/assets/words.txt`, format: `Harf|Inglizcha|O'zbekcha|IPA|O'zbekcha o'qilishi`.
  Tarjima yoki talaffuzni shu faylda o'zgartirish yoki yangi qator qo'shish mumkin (kod o'zgarmaydi).
- Dastur logikasi: `Words.kt`, ekranlar: `MainActivity.kt` (showWordMenu / showWordQuestion / showWordResult).
