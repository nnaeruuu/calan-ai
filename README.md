# CALAN AI — Android project

## Isi
- Aplikasi Android native Kotlin dengan tampilan gelap.
- Chat memakai Gemini API `gemini-3.8-flash`.
- API key dimasukkan pengguna dari menu ⋮ dan disimpan lokal di SharedPreferences.
- Riwayat chat berjalan selama aplikasi terbuka (belum disinkronkan ke cloud).

## Membuat APK
Project ini perlu di-build dengan Android Studio atau AndroidIDE (Android). Buka folder project, tunggu Gradle sync, lalu jalankan:
`gradle :app:assembleDebug`
APK akan muncul di:
`app/build/outputs/apk/debug/app-debug.apk`

Di Android Studio: Build > Build Bundle(s) / APK(s) > Build APK(s).

## Menyiapkan Gemini API
1. Buka https://aistudio.google.com/app/apikey
2. Buat API key pada project yang memiliki akses Gemini API.
3. Instal APK, buka CALAN AI, tekan menu ⋮ > Atur Gemini API Key.
4. Tempel API key lalu Simpan.

## Catatan keamanan dan kuota
- Jangan membagikan APK yang berisi API key milik Anda. Aplikasi ini meminta pengguna memasukkan key sendiri.
- Key disimpan lokal di perangkat; siapa pun yang punya akses ke perangkat yang tidak terkunci dapat berpotensi mengakses data aplikasi.
- Untuk aplikasi publik/komersial, gunakan backend/proxy dan pembatasan penggunaan; jangan menanam API key bersama ke dalam APK.
- Kuota gratis, model yang tersedia, dan batas rate dapat berubah mengikuti kebijakan Google.

## Build tanpa Android Studio (via GitHub)
1. Upload folder ini ke repository GitHub baru.
2. Buka tab Actions > "Build APK" > Run workflow.
3. Setelah selesai, unduh artifact `CALAN-AI-debug-apk` (berisi app-debug.apk), lalu instal di HP.
