# Levyra 4.1.0

## Highlights

Open New features under Settings to search tools by name, location or version. Tap a result to open the tool or its parent screen.

Play an indexed device track and select Recognize music in the player menu. Check the title, artist, album, year, genre and artwork before saving a match.

## Device library

Library Doctor can scan tracks with incomplete tags or the whole device library. Review each suggestion separately. The app remembers recent matches and checks the file version before applying a repair. Version labels use the title and artist to help distinguish remixes, covers, live recordings and karaoke.

## Privacy and tag editing

The app reads up to 12 seconds of local audio without the microphone. The standard lookup sends an acoustic fingerprint. Sending a clip to an optional provider requires a separate action for a single song. Local-only mode disables online lookups.

Save in app keeps the original file intact. For supported formats, embedding the text tags requires separate confirmation. Undo can restore the previous tags while the file still matches the saved entry. Cover art uses the app cache.

## Validation

Android tests cover clip length, metadata previews, file changes, version conflicts and restoration of the original fields.

## Versioning

- Version name: `4.1.0`
- Version code: `4010000`

## Upgrade notes

Install the Android ARM64 APK over 4.0.0 from this fork without uninstalling or clearing data.

## Final note

Identification and artwork availability depend on the online catalog.

<!-- levyra-highlights
{
  "en": [
    "Settings › New features",
    "Recognize music · Repair metadata",
    "Scan incomplete tags",
    "Save in app · Undo",
    "Live · Remix · Cover · Karaoke"
  ],
  "es": [
    "Ajustes › Nuevas funciones",
    "Reconocer música · Reparar metadatos",
    "Buscar canciones con etiquetas incompletas",
    "Guardar en la app · Deshacer",
    "En vivo · Remix · Versión de otro intérprete · Karaoke"
  ],
  "it": [
    "Impostazioni › Nuove funzioni",
    "Riconosci musica · Correggi metadati",
    "Cerca tag incompleti",
    "Salva nell’app · Annulla",
    "Dal vivo · Remix · Cover · Karaoke"
  ],
  "fr": [
    "Paramètres › Nouvelles fonctionnalités",
    "Reconnaître la musique · Corriger les métadonnées",
    "Rechercher les balises incomplètes",
    "Enregistrer dans l’application · Annuler",
    "En concert · Remix · Reprise · Karaoké"
  ],
  "de": [
    "Einstellungen › Neue Funktionen",
    "Musik erkennen · Metadaten korrigieren",
    "Unvollständige Tags suchen",
    "In der App speichern · Rückgängig",
    "Live · Remix · Coverversion · Karaoke"
  ],
  "pt": [
    "Definições › Novas funcionalidades",
    "Reconhecer música · Corrigir metadados",
    "Procurar etiquetas incompletas",
    "Guardar na aplicação · Anular",
    "Ao vivo · Remistura · Versão de outro intérprete · Karaoke"
  ],
  "pt-BR": [
    "Configurações › Novas funções",
    "Reconhecer música · Corrigir metadados",
    "Buscar tags incompletas",
    "Salvar no app · Desfazer",
    "Ao vivo · Remix · Cover · Karaokê"
  ],
  "nl": [
    "Instellingen › Nieuwe functies",
    "Muziek herkennen · Metadata herstellen",
    "Zoek onvolledige tags",
    "Opslaan in de app · Ongedaan maken",
    "Live · Remix · Cover · Karaoke"
  ],
  "pl": [
    "Ustawienia › Nowe funkcje",
    "Rozpoznaj muzykę · Popraw metadane",
    "Znajdź niepełne tagi",
    "Zapisz w aplikacji · Cofnij",
    "Na żywo · Remiks · Cover · Karaoke"
  ],
  "ro": [
    "Setări › Funcții noi",
    "Recunoaște muzica · Corectează metadatele",
    "Caută etichete incomplete",
    "Salvează în aplicație · Anulează",
    "Live · Remix · Cover · Karaoke"
  ],
  "el": [
    "Ρυθμίσεις › Νέες λειτουργίες",
    "Αναγνώριση μουσικής · Διόρθωση μεταδεδομένων",
    "Σάρωση για ελλιπείς ετικέτες",
    "Αποθήκευση στην εφαρμογή · Αναίρεση",
    "Ζωντανά · Remix · Διασκευή · Καραόκε"
  ],
  "sv": [
    "Inställningar › Nya funktioner",
    "Känn igen musik · Rätta metadata",
    "Sök efter ofullständiga taggar",
    "Spara i appen · Ångra",
    "Live · Remix · Cover · Karaoke"
  ],
  "da": [
    "Indstillinger › Nye funktioner",
    "Genkend musik · Ret metadata",
    "Find ufuldstændige tags",
    "Gem i appen · Fortryd",
    "Live · Remix · Coverversion · Karaoke"
  ],
  "cs": [
    "Nastavení › Nové funkce",
    "Rozpoznat hudbu · Opravit metadata",
    "Vyhledat neúplné značky",
    "Uložit v aplikaci · Zpět",
    "Živě · Remix · Coververze · Karaoke"
  ],
  "sk": [
    "Nastavenia › Nové funkcie",
    "Recognize music · Opraviť metadáta",
    "Vyhľadať neúplné značky",
    "Uložiť v aplikácii · Undo",
    "Naživo · Remix · Coververzia · Karaoke"
  ],
  "hr": [
    "Postavke › Nove značajke",
    "Recognize music · Ispravi metapodatke",
    "Pronađi nepotpune oznake",
    "Spremi u aplikaciji · Undo",
    "Uživo · Remiks · Obrada · Karaoke"
  ],
  "sr": [
    "Подешавања › Нове функције",
    "Recognize music · Исправи метаподатке",
    "Пронађи непотпуне ознаке",
    "Сачувај у апликацији · Undo",
    "Уживо · Ремикс · Обрада · Караоке"
  ],
  "sq": [
    "Cilësimet › Funksione të reja",
    "Recognize music · Korrigjo të dhënat",
    "Kërko etiketa të paplota",
    "Ruaj në aplikacion · Undo",
    "Drejtpërdrejt · Remiks · Ripërpunim · Karaoke"
  ],
  "bg": [
    "Настройки › Нови функции",
    "Recognize music · Поправка на метаданни",
    "Сканиране за непълни тагове",
    "Запазване в приложението · Undo",
    "На живо · Ремикс · Кавър · Караоке"
  ],
  "hu": [
    "Beállítások › Új funkciók",
    "Recognize music · Metaadatok javítása",
    "Hiányos címkék keresése",
    "Mentés az alkalmazásban · Undo",
    "Élő · Remix · Feldolgozás · Karaoke"
  ],
  "fi": [
    "Asetukset › Uudet ominaisuudet",
    "Tunnista musiikki · Korjaa metatiedot",
    "Etsi puutteelliset tunnisteet",
    "Tallenna sovellukseen · Kumoa",
    "Live · Remix · Cover · Karaoke"
  ],
  "et": [
    "Seaded › Uued funktsioonid",
    "Tuvasta muusika · Paranda metaandmed",
    "Otsi puudulikke silte",
    "Salvesta rakendusse · Võta tagasi",
    "Kontsert · Remiks · Kaver · Karaoke"
  ],
  "nb": [
    "Innstillinger › Nye funksjoner",
    "Recognize music · Rett metadata",
    "Finn ufullstendige tagger",
    "Lagre i appen · Undo",
    "Live · Remiks · Coverversjon · Karaoke"
  ],
  "ca": [
    "Configuració › Funcions noves",
    "Recognize music · Repara les metadades",
    "Cerca etiquetes incompletes",
    "Desa a l’aplicació · Undo",
    "En directe · Remescla · Versió · Karaoke"
  ],
  "uk": [
    "Налаштування › Нові функції",
    "Розпізнати музику · Виправити метадані",
    "Знайти неповні теги",
    "Зберегти в застосунку · Скасувати",
    "Наживо · Ремікс · Кавер · Караоке"
  ],
  "ru": [
    "Настройки › Новые функции",
    "Распознать музыку · Исправить метаданные",
    "Найти неполные теги",
    "Сохранить в приложении · Отменить",
    "Концертная запись · Ремикс · Кавер · Караоке"
  ],
  "kk": [
    "Баптаулар › Жаңа мүмкіндіктер",
    "Recognize music · Метадеректерді түзету",
    "Толық емес тегтерді іздеу",
    "Қолданбада сақтау · Undo",
    "Жанды орындау · Ремикс · Кавер · Караоке"
  ],
  "tr": [
    "Ayarlar › Yeni özellikler",
    "Müziği tanı · Üst verileri düzelt",
    "Eksik etiketleri tara",
    "Uygulamaya kaydet · Geri al",
    "Canlı · Remiks · Yeniden yorum · Karaoke"
  ],
  "ar": [
    "الإعدادات › الميزات الجديدة",
    "التعرف على الموسيقى · إصلاح البيانات الوصفية",
    "فحص الوسوم الناقصة",
    "حفظ في التطبيق · تراجع",
    "مباشر · ريمكس · إعادة أداء · كاريوكي"
  ],
  "fa": [
    "تنظیمات › قابلیت‌های جدید",
    "Recognize music · اصلاح فراداده",
    "جستجوی برچسب‌های ناقص",
    "ذخیره در برنامه · Undo",
    "اجرای زنده · ریمیکس · بازخوانی · کارائوکه"
  ],
  "zh": [
    "设置 › 新功能",
    "识别音乐 · 修复元数据",
    "扫描标签不完整的歌曲",
    "保存在应用内 · 撤销",
    "现场版 · 混音版 · 翻唱版 · 卡拉 OK"
  ],
  "zh-Hant": [
    "設定 › 新功能",
    "Recognize music · 修復中繼資料",
    "掃描標籤不完整的歌曲",
    "儲存在應用程式內 · Undo",
    "現場版 · 混音版 · 翻唱版 · 卡拉 OK"
  ],
  "ja": [
    "設定 › 新機能",
    "音楽を認識 · メタデータを修正",
    "タグが不完全な曲を検索",
    "アプリ内に保存 · 元に戻す",
    "ライブ · リミックス · カバー · カラオケ"
  ],
  "ko": [
    "설정 › 새 기능",
    "음악 인식 · 메타데이터 수정",
    "태그가 불완전한 곡 찾기",
    "앱에 저장 · 실행 취소",
    "라이브 · 리믹스 · 커버 · 노래방"
  ],
  "hi": [
    "सेटिंग्स › नई सुविधाएँ",
    "संगीत पहचानें · मेटाडेटा सुधारें",
    "अधूरे टैग खोजें",
    "ऐप में सहेजें · पूर्ववत करें",
    "लाइव · रीमिक्स · कवर · कराओके"
  ],
  "bn": [
    "সেটিংস › নতুন ফিচার",
    "Recognize music · মেটাডেটা ঠিক করুন",
    "অসম্পূর্ণ ট্যাগ স্ক্যান করুন",
    "অ্যাপে সংরক্ষণ করুন · Undo",
    "লাইভ · রিমিক্স · কভার · কারাওকে"
  ],
  "ur": [
    "ترتیبات › نئی خصوصیات",
    "موسیقی کو پہچانیں۔ · میٹا ڈیٹا درست کریں",
    "نامکمل ٹیگ تلاش کریں",
    "ایپ میں محفوظ کریں · کالعدم",
    "لائیو · ریمکس · کور · کراوکے"
  ],
  "ta": [
    "அமைப்புகள் › புதிய அம்சங்கள்",
    "இசையை அங்கீகரிக்கவும் · மெட்டாடேட்டாவைத் திருத்து",
    "முழுமையற்ற குறிச்சொற்களைத் தேடு",
    "செயலியில் சேமி · செயல்தவிர்",
    "நேரலை · ரீமிக்ஸ் · மறுபாடல் · கரோக்கி"
  ],
  "te": [
    "సెట్టింగ్‌లు › కొత్త ఫీచర్లు",
    "సంగీతాన్ని గుర్తించండి · మెటాడేటాను సరిచేయండి",
    "అసంపూర్ణ ట్యాగ్‌లను వెతకండి",
    "యాప్‌లో సేవ్ చేయండి · అన్డు",
    "ప్రత్యక్షం · రీమిక్స్ · కవర్ · కరాఓకే"
  ],
  "mr": [
    "सेटिंग्ज › नवीन वैशिष्ट्ये",
    "संगीत ओळखा · मेटाडेटा दुरुस्त करा",
    "अपूर्ण टॅग शोधा",
    "अ‍ॅपमध्ये सेव्ह करा · पूर्ववत करा",
    "थेट सादरीकरण · रिमिक्स · कव्हर · कराओके"
  ],
  "gu": [
    "સેટિંગ્સ › નવી સુવિધાઓ",
    "સંગીતને ઓળખો · મેટાડેટા સુધારો",
    "અધૂરા ટૅગ શોધો",
    "ઍપમાં સાચવો · પૂર્વવત્ કરો",
    "લાઇવ · રીમિક્સ · કવર · કેરાઓકે"
  ],
  "id": [
    "Setelan › Fitur baru",
    "Kenali musik · Perbaiki metadata",
    "Pindai tag yang belum lengkap",
    "Simpan di aplikasi · Urungkan",
    "Langsung · Remiks · Kover · Karaoke"
  ],
  "ms": [
    "Tetapan › Ciri baharu",
    "Recognize music · Baiki metadata",
    "Imbas tag yang tidak lengkap",
    "Simpan dalam aplikasi · Undo",
    "Langsung · Adunan semula · Nyanyian semula · Karaoke"
  ],
  "vi": [
    "Cài đặt › Tính năng mới",
    "Nhận diện nhạc · Sửa siêu dữ liệu",
    "Tìm thẻ chưa đầy đủ",
    "Lưu trong ứng dụng · Hoàn tác",
    "Trực tiếp · Bản phối lại · Hát lại · Karaoke"
  ],
  "th": [
    "การตั้งค่า › ฟีเจอร์ใหม่",
    "จดจำเพลง · แก้ไขข้อมูลเมตา",
    "ค้นหาแท็กที่ไม่สมบูรณ์",
    "บันทึกในแอป · เลิกทำ",
    "แสดงสด · รีมิกซ์ · คัฟเวอร์ · คาราโอเกะ"
  ],
  "fil": [
    "Mga Setting › Mga bagong feature",
    "Kilalanin ang musika · Ayusin ang metadata",
    "I-scan ang mga kulang na tag",
    "I-save sa app · I-undo",
    "Live · Remix · Cover · Karaoke"
  ],
  "he": [
    "הגדרות › תכונות חדשות",
    "זיהוי מוזיקה · תיקון מטא־נתונים",
    "סריקת תגיות חסרות",
    "שמירה באפליקציה · ביטול",
    "הופעה חיה · רמיקס · גרסת כיסוי · קריוקי"
  ]
}
-->
