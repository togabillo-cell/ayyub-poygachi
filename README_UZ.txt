AYYUB POYGACHI — Android Studio loyihasi
========================================

Bu Android Studio'da ochiladigan, Kotlin + OpenGL ES 2.0 asosidagi dastlabki 3D prototip.

Hozirgi imkoniyatlar:
- LANDSCAPE Android ilova
- 3D ko'rinishdagi sodda shahar: yo'l, chorraha va past poligonli binolar
- Qora sedan placeholder avtomobil
- Sensorli GAZ, TORMOZ, chap/o'ng boshqaruv tugmalari
- 3 kamera: orqadan, old/kapot tomoni va yuqoridan
- Ekranda AYYUB POYGACHI brendi va tezlik

Muhim cheklov:
Bu hali yakuniy, fotorealistik Malibu 2 modeli yoki katta, batafsil open-world o'yin emas. Avtomobil hozircha o'yin ichidagi oddiy 3D sedan placeholder. Haqiqiy Malibu 2 modeli, salon geometriyasi, teksturalar, tovushlar va kengaytirilgan xarita keyingi bosqichda qo'shiladi.

Android Studio'da ochish:
1. ZIP faylni kompyuterga yuklab, arxivdan chiqaring.
2. Android Studio -> Open -> AYYUB_POYGACHI_AndroidStudio papkasini tanlang.
3. Gradle Sync tugashini kuting. Android SDK Platform 35 o'rnatilishi kerak.
4. Android telefonni USB debugging bilan ulang yoki emulator tanlang.
5. Run (yashil uchburchak) tugmasini bosing.
6. APK olish: Build -> Build Bundle(s) / APK(s) -> Build APK(s).

Talablar:
- Android Studio (Giraffe yoki yangiroq tavsiya etiladi)
- JDK 17 yoki 21
- Android SDK Platform 35
- Gradle plugin 8.7.3 va Kotlin plugin 2.0.21 (Gradle sync internet orqali yuklaydi)

Paket: com.ayyub.poygachi
Min Android: 6.0 (API 23)
Yo'nalish: Landscape
