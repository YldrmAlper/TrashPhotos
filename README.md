# TrashPhotos

Galerideki gereksiz fotoğrafları (yazılı görseller, yüzsüz paylaşımlar, yemek, bulanık, benzer kareler…) tamamen cihaz üzerinde yakalayıp Tinder tarzı kaydırarak toplu silmeye yarayan kişisel Android uygulaması.

## Build
Lokal Android Studio gerekmez. `main`e her push'ta GitHub Actions imzalı APK derler ve Releases'a `v1.0.<run>` olarak yükler.

Gerekli repo secret'ları (Settings → Secrets and variables → Actions):
- `KEYSTORE_BASE64`: `keystore/release.p12` dosyasının base64'ü
- `KEYSTORE_PASSWORD`: keystore şifresi

## Güncelleme
[Obtainium](https://github.com/ImranR98/Obtainium) ile bu repo'nun Releases'ı takip edilir.

