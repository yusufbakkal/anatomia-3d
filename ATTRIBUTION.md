# Atıf ve Lisans Bildirimleri / Attribution

Bu uygulamadaki 3B anatomi modelleri tarafımızca üretilmemiştir; aşağıdaki açık kaynak bilimsel projelerden türetilmiştir. **CC BY-SA** koşulları gereği atıf ve ShareAlike yükümlülükleri zorunludur.

---

## 1. 3B Model Kaynakları

### BodyParts3D
- **Kaynak:** BodyParts3D, © The Database Center for Life Science (DBCLS)
- **Lisans:** CC BY-SA 2.1 Japan — https://creativecommons.org/licenses/by-sa/2.1/jp/
- **Bağlantı:** https://lifesciencedb.jp/bp3d/
- **Katkı:** İnsan anatomisinin temel 3B mesh rekonstrüksiyonları (Z-Anatomy üzerinden).

### Z-Anatomy
- **Kaynak:** Z-Anatomy — The libre 3D atlas of anatomy
- **Lisans:** CC BY-SA 4.0 — https://creativecommons.org/licenses/by-sa/4.0/
- **Bağlantı:** https://www.z-anatomy.com/ • https://github.com/Z-Anatomy/Models-of-human-anatomy
- **Katkı:** Terminologia Anatomica (TA2) ile düzenlenmiş ve adlandırılmış erkek anatomi sistemleri (`systems/*.glb` -> `app/src/main/assets/models/male/*.glb`).

### Human Reference Atlas — Female Body (HuBMAP)
- **Kaynak:** Kristen Browne & Heidi Schlehlein, *3D Reference Organ Set for Female* (v1.10 / v1.5)
- **Lisans:** CC BY 4.0 — https://creativecommons.org/licenses/by/4.0/
- **Bağlantı:** https://humanatlas.io/3d-reference-library
- **Katkı:** Kadın iç organları, deri ve pelvik yapılar (`systems-female/*.glb` -> `app/src/main/assets/models/female/*.glb`). Eksik kafatası/kaburga/ekstremite kemikleri erkek Z-Anatomy/BodyParts3D kaynağından aktarıldığı için (`[male-derived]`), kadın GLB paketleri bir bütün olarak **CC BY-SA 4.0** ile dağıtılır.

---

## 2. Paketlenen Gerçek GLB Envanteri ve Yol Eşlemesi

| Android Asset Yolu | Eski Kaynak Yolu | Kaynak | Node / Mesh | Üçgen | Boyut | Sıkıştırma |
| :--- | :--- | :--- | ---: | ---: | ---: | :--- |
| `models/male/iskelet.glb` | `systems/iskelet.glb` | BodyParts3D / Z-Anatomy | 277 / 233 | 320.179 | 1,30 MB | Meshopt + Quantization |
| `models/male/eklem.glb` | `systems/eklem.glb` | BodyParts3D / Z-Anatomy | 413 / 412 | 172.439 | 0,93 MB | Meshopt + Quantization |
| `models/male/kas.glb` | `systems/kas.glb` | BodyParts3D / Z-Anatomy | 683 / 625 | 442.555 | 1,90 MB | Meshopt + Quantization |
| `models/male/dolasim.glb` | `systems/dolasim.glb` | BodyParts3D / Z-Anatomy | 676 / 676 | 448.731 | 2,18 MB | Meshopt + Quantization |
| `models/male/lenf.glb` | `systems/lenf.glb` | BodyParts3D / Z-Anatomy | 163 / 111 | 95.762 | 0,41 MB | Meshopt + Quantization |
| `models/male/sinir.glb` | `systems/sinir.glb` | BodyParts3D / Z-Anatomy | 582 / 549 | 436.608 | 1,95 MB | Meshopt + Quantization |
| `models/male/ic-organlar.glb` | `systems/ic-organlar.glb` | BodyParts3D / Z-Anatomy | 120 / 117 | 261.853 | 1,42 MB | Meshopt + Quantization |
| `models/female/deri.glb` | `systems-female/deri.glb` | HuBMAP (CC BY 4.0) | 20 / 20 | 259.825 | 0,90 MB | Meshopt + Quantization |
| `models/female/iskelet.glb` | `systems-female/iskelet.glb` | HuBMAP + Z-Anatomy | 269 / 269 | 381.373 | 1,52 MB | Meshopt + Quantization |
| `models/female/eklem.glb` | `systems-female/eklem.glb` | HuBMAP + Z-Anatomy | 72 / 72 | 110.434 | 0,48 MB | Meshopt + Quantization |
| `models/female/kas.glb` | `systems-female/kas.glb` | HuBMAP | 16 / 16 | 69.986 | 0,25 MB | Meshopt + Quantization |
| `models/female/dolasim.glb` | `systems-female/dolasim.glb` | HuBMAP | 124 / 124 | 299.940 | 1,17 MB | Meshopt + Quantization |
| `models/female/lenf.glb` | `systems-female/lenf.glb` | HuBMAP | 16 / 16 | 48.789 | 0,19 MB | Meshopt + Quantization |
| `models/female/sinir.glb` | `systems-female/sinir.glb` | HuBMAP | 362 / 362 | 439.077 | 2,00 MB | Meshopt + Quantization |
| `models/female/ic-organlar.glb` | `systems-female/ic-organlar.glb` | HuBMAP | 285 / 285 | 490.932 | 2,03 MB | Meshopt + Quantization |

**Uygulanan İşlemler:** Decimate ile poligon sadeleştirme, çakışan vertex birleştirme, isim temizleme (ör. `Jejenum` -> `Jejunum`), 16-bit pozisyon / 8-bit normal quantization ve `EXT_meshopt_compression` sıkıştırması.

---

## 3. Açık Kaynak Yazılım Bağımlılıkları

- **SceneView (`io.github.sceneview:sceneview:2.3.0`)** — Apache License 2.0 — https://github.com/SceneView/sceneview-android
- **Google Filament (`1.56.0`: `filament-android`, `gltfio-android`, `filament-utils-android`)** — Apache License 2.0 — https://github.com/google/filament
- **Jetpack Compose / AndroidX / Room / Navigation / DataStore** — Apache License 2.0
- **Dagger Hilt (`2.52`)** — Apache License 2.0
- **Kotlinx Coroutines / Serialization / Collections Immutable** — Apache License 2.0
- **Google Play Asset Delivery (`asset-delivery-ktx:2.2.2`)** — Android Software Development Kit License

*(Eski WebView/Three.js, `three-mesh-bvh`, Inter/JetBrains Mono fontları uygulamadan kaldırılmıştır.)*

---

## 4. Türetilmiş Çalışma Bildirimi (ShareAlike)

`app/src/main/assets/models/` altındaki tüm `.glb` dosyaları yukarıdaki **CC BY-SA** kaynaklarından türetilmiştir ve aynı lisans (**CC BY-SA 4.0**) ile dağıtılır. Uygulamanın Kotlin/Compose kaynak kodu ayrı lisanslanabilir; ancak yeniden dağıtılan türev 3B modeller CC BY-SA 4.0 şartlarına tabidir.
