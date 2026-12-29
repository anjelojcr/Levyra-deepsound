# Levyra 3.2.13.3

## Highlights

Levyra saves your place during continuous playback. After a connection loss, automatic playback can use a network callback to resume when the connection returns.

## Device library

Play all and Shuffle follow the search and quality filters in Albums, Artists and Folders. The song list and its alphabetical index use the same results.

If Android recreates the screen during a file permission request, Levyra asks you to confirm the file again before deleting it.

## Playback and memory

The player checks progress less often while paused. Backup restoration releases sections as it reads them, after verifying their checksums. The built-in alarm tone appears as information.

## Validation

The Android regression tests cover continuous playback, filtered queues and the previous song list behavior.

## Versioning

- Version name: `3.2.13.3`
- Version code: `3021303`

## Upgrade notes

Install the signed ARM64 update over 3.2.13.2 from this fork. Keep the existing app installed to retain private downloads and settings.

## Final note

This update keeps the existing storage paths and playback preferences.

<!-- levyra-highlights
{
  "en": [
    "Play all and Shuffle follow your filters in albums, artists and folders on the device.",
    "Levyra saves your position during playback and checks less often while paused."
  ],
  "it": [
    "Riproduci tutto e Riproduzione casuale rispettano i filtri in album, artisti e cartelle del dispositivo.",
    "Levyra salva la posizione durante la riproduzione e riduce i controlli in pausa."
  ],
  "es": [
    "En Dispositivo, Reproducir todo y Mezclar respetan los filtros de álbumes, artistas y carpetas.",
    "Levyra guarda la posición mientras escuchas música y hace menos comprobaciones en pausa."
  ],
  "fr": [
    "Sur l’appareil, Tout lire et Lecture aléatoire respectent les filtres des albums, artistes et dossiers.",
    "Levyra enregistre la position de lecture et espace les vérifications en pause."
  ],
  "de": [
    "Auf dem Gerät berücksichtigen Alle abspielen und Zufallswiedergabe die Filter für Alben, Künstler und Ordner.",
    "Levyra speichert die Wiedergabeposition beim Hören und prüft sie in Pausen seltener."
  ],
  "pt": [
    "No dispositivo, Reproduzir tudo e Aleatório respeitam os filtros de álbuns, artistas e pastas.",
    "A Levyra guarda a posição durante a reprodução e faz menos verificações em pausa."
  ],
  "pt-BR": [
    "No dispositivo, Reproduzir tudo e Aleatório respeitam os filtros de álbuns, artistas e pastas.",
    "O Levyra salva a posição durante a reprodução e faz menos verificações durante a pausa."
  ],
  "nl": [
    "Alles afspelen en Willekeurig volgen de filters voor albums, artiesten en mappen op je apparaat.",
    "Levyra bewaart de afspeelpositie tijdens het luisteren en controleert minder vaak tijdens pauzes."
  ],
  "pl": [
    "Odtwórz wszystko i Odtwarzaj losowo uwzględniają filtry albumów, wykonawców i folderów na urządzeniu.",
    "Levyra zapisuje pozycję odtwarzania podczas słuchania i rzadziej ją sprawdza w czasie pauzy."
  ],
  "ro": [
    "Redarea integrală și cea aleatorie respectă filtrele pentru albume, artiști și dosare de pe dispozitiv.",
    "Levyra salvează poziția în timpul redării și face mai puține verificări în pauză."
  ],
  "el": [
    "Η αναπαραγωγή όλων και η τυχαία σειρά τηρούν τα φίλτρα άλμπουμ, καλλιτεχνών και φακέλων της συσκευής.",
    "Το Levyra αποθηκεύει τη θέση αναπαραγωγής και κάνει λιγότερους ελέγχους στην παύση."
  ],
  "sv": [
    "Spela alla och Blanda följer filtren för album, artister och mappar på enheten.",
    "Levyra sparar positionen under uppspelning och gör färre kontroller vid paus."
  ],
  "da": [
    "Afspil alle og Bland følger filtrene for album, kunstnere og mapper på enheden.",
    "Levyra gemmer positionen under afspilning og tjekker sjældnere under pauser."
  ],
  "cs": [
    "Přehrát vše a Náhodně respektují filtry alb, interpretů a složek v zařízení.",
    "Levyra při přehrávání ukládá pozici a během pauzy ji kontroluje méně často."
  ],
  "sk": [
    "Prehrať všetko a Náhodne rešpektujú filtre albumov, interpretov a priečinkov v zariadení.",
    "Levyra počas prehrávania ukladá pozíciu a počas prestávky ju kontroluje menej často."
  ],
  "hr": [
    "Reproduciraj sve i Nasumično poštuju filtre albuma, izvođača i mapa na uređaju.",
    "Levyra sprema položaj tijekom reprodukcije i rjeđe ga provjerava tijekom stanke."
  ],
  "sr": [
    "Репродукција свих песама и насумична репродукција прате филтере албума, извођача и фасцикли на уређају.",
    "Levyra чува положај током репродукције и ређе га проверава током паузе."
  ],
  "sq": [
    "Luaj të gjitha dhe Përziej ndjekin filtrat e albumeve, artistëve dhe dosjeve në pajisje.",
    "Levyra ruan pozicionin gjatë luajtjes dhe bën më pak kontrolle gjatë pauzës."
  ],
  "bg": [
    "Възпроизвеждането на всички песни и разбъркването спазват филтрите за албуми, изпълнители и папки на устройството.",
    "Levyra запазва позицията по време на възпроизвеждане и прави по-малко проверки при пауза."
  ],
  "hu": [
    "Az összes lejátszása és a keverés követi az eszköz albumainak, előadóinak és mappáinak szűrőit.",
    "A Levyra lejátszás közben menti a pozíciót, szünetben pedig ritkábban ellenőrzi."
  ],
  "fi": [
    "Toista kaikki ja Sekoita käyttävät laitteen albumien, esittäjien ja kansioiden suodattimia.",
    "Levyra tallentaa kohdan toiston aikana ja tekee vähemmän tarkistuksia tauolla."
  ],
  "et": [
    "Esita kõik ja Juhuesitus arvestavad seadme albumite, esitajate ja kaustade filtritega.",
    "Levyra salvestab esituse ajal asukoha ja kontrollib seda pausi ajal harvem."
  ],
  "nb": [
    "Spill av alle og Bland følger filtrene for album, artister og mapper på enheten.",
    "Levyra lagrer posisjonen under avspilling og sjekker sjeldnere i pauser."
  ],
  "ca": [
    "Reprodueix-ho tot i Barreja respecten els filtres d’àlbums, artistes i carpetes del dispositiu.",
    "Levyra desa la posició durant la reproducció i fa menys comprovacions en pausa."
  ],
  "uk": [
    "Відтворення всіх композицій і перемішування враховують фільтри альбомів, виконавців і папок на пристрої.",
    "Levyra зберігає позицію під час відтворення й рідше перевіряє її під час паузи."
  ],
  "ru": [
    "Воспроизведение всех треков и перемешивание учитывают фильтры альбомов, исполнителей и папок на устройстве.",
    "Levyra сохраняет позицию при воспроизведении и реже проверяет её во время паузы."
  ],
  "kk": [
    "Барлығын ойнату және араластыру құрылғыдағы альбом, орындаушы және қалта сүзгілерін ескереді.",
    "Levyra ойнату кезінде орынды сақтайды және үзіліс кезінде сирек тексереді."
  ],
  "tr": [
    "Tümünü çal ve Karıştır, cihazdaki albüm, sanatçı ve klasör filtrelerini dikkate alır.",
    "Levyra çalma sırasında konumu kaydeder ve duraklatıldığında daha az kontrol yapar."
  ],
  "ar": [
    "يراعي تشغيل الكل والتشغيل العشوائي فلاتر الألبومات والفنانين والمجلدات على الجهاز.",
    "يحفظ Levyra موضع التشغيل أثناء الاستماع ويقلل عمليات التحقق عند الإيقاف المؤقت."
  ],
  "fa": [
    "پخش همه و پخش تصادفی فیلترهای آلبوم، هنرمند و پوشه را در دستگاه رعایت می‌کنند.",
    "Levyra هنگام پخش موقعیت را ذخیره می‌کند و در زمان مکث کمتر بررسی می‌کند."
  ],
  "zh": [
    "在设备上，全部播放和随机播放会遵循专辑、艺人和文件夹的筛选条件。",
    "Levyra 会在播放时保存进度，并在暂停时减少检查次数。"
  ],
  "zh-Hant": [
    "在裝置上，全部播放和隨機播放會套用專輯、藝人和資料夾的篩選條件。",
    "Levyra 會在播放時儲存進度，並在暫停時減少檢查次數。"
  ],
  "ja": [
    "端末内のアルバム、アーティスト、フォルダの絞り込み条件が全曲再生とシャッフルに反映されます。",
    "Levyra は再生中に再生位置を保存し、一時停止中の確認回数を減らします。"
  ],
  "ko": [
    "기기의 앨범, 아티스트, 폴더 필터가 전체 재생과 셔플에 적용됩니다.",
    "Levyra는 재생 중에 위치를 저장하고 일시 정지 중에는 확인 횟수를 줄입니다."
  ],
  "hi": [
    "डिवाइस पर सभी गाने चलाने और शफ़ल करने पर एल्बम, कलाकार और फ़ोल्डर के फ़िल्टर लागू होते हैं।",
    "Levyra गाना चलते समय उसकी स्थिति सहेजता है और विराम के दौरान कम बार जाँच करता है।"
  ],
  "bn": [
    "ডিভাইসে সব গান চালানো ও শাফলের সময় অ্যালবাম, শিল্পী ও ফোল্ডারের ফিল্টার প্রযোজ্য হয়।",
    "Levyra গান চলার সময় অবস্থান সংরক্ষণ করে এবং বিরতির সময় কমবার পরীক্ষা করে।"
  ],
  "ur": [
    "ڈیوائس پر سب چلانے اور شفل کرنے میں البم، فنکار اور فولڈر کے فلٹر لاگو ہوتے ہیں۔",
    "Levyra پلے بیک کے دوران مقام محفوظ کرتا ہے اور وقفے میں کم بار جانچتا ہے۔"
  ],
  "ta": [
    "சாதனத்தில் அனைத்தையும் இயக்கும்போதும் கலக்கும்போதும் ஆல்பம், கலைஞர், கோப்புறை வடிகட்டிகள் பொருந்தும்.",
    "Levyra இயக்கத்தின்போது இடத்தைச் சேமித்து இடைநிறுத்தத்தில் குறைவாகச் சரிபார்க்கிறது."
  ],
  "te": [
    "పరికరంలో అన్నీ ప్లే చేసినప్పుడు లేదా షఫుల్ చేసినప్పుడు ఆల్బమ్, కళాకారుడు, ఫోల్డర్ ఫిల్టర్లు వర్తిస్తాయి.",
    "Levyra ప్లే చేస్తున్నప్పుడు స్థానాన్ని సేవ్ చేస్తుంది, పాజ్ చేసినప్పుడు తక్కువసార్లు తనిఖీ చేస్తుంది."
  ],
  "mr": [
    "डिव्हाइसवर सर्व गाणी वाजवताना आणि शफल करताना अल्बम, कलाकार आणि फोल्डरचे फिल्टर लागू होतात.",
    "Levyra गाणे सुरू असताना स्थान जतन करते आणि विरामात कमी वेळा तपासते."
  ],
  "gu": [
    "ઉપકરણ પર બધાં ગીતો વગાડતી વખતે અને શફલ કરતી વખતે આલ્બમ, કલાકાર અને ફોલ્ડરના ફિલ્ટર લાગુ થાય છે.",
    "Levyra પ્લેબેક દરમિયાન સ્થાન સાચવે છે અને વિરામ દરમિયાન ઓછી વાર તપાસે છે."
  ],
  "id": [
    "Putar semua dan Acak mengikuti filter album, artis, dan folder di perangkat.",
    "Levyra menyimpan posisi saat musik diputar dan lebih jarang memeriksanya saat dijeda."
  ],
  "ms": [
    "Main semua dan Kocok mengikut penapis album, artis dan folder pada peranti.",
    "Levyra menyimpan kedudukan semasa main balik dan mengurangkan semakan semasa jeda."
  ],
  "vi": [
    "Phát tất cả và Phát ngẫu nhiên áp dụng bộ lọc cho album, nghệ sĩ và thư mục trên thiết bị.",
    "Levyra lưu vị trí khi phát và giảm số lần kiểm tra khi tạm dừng."
  ],
  "th": [
    "เล่นทั้งหมดและสุ่มเล่นจะใช้ตัวกรองอัลบั้ม ศิลปิน และโฟลเดอร์ในอุปกรณ์",
    "Levyra บันทึกตำแหน่งขณะเล่นและตรวจสอบน้อยลงเมื่อหยุดชั่วคราว"
  ],
  "fil": [
    "Sinusunod ng I-play lahat at Shuffle ang mga filter ng album, artist at folder sa device.",
    "Sine-save ng Levyra ang posisyon habang tumutugtog at mas madalang itong sinusuri kapag naka-pause."
  ],
  "he": [
    "נגינת הכול וערבוב מכבדים את מסנני האלבומים, האמנים והתיקיות במכשיר.",
    "Levyra שומרת את מיקום ההשמעה בזמן הנגינה ומבצעת פחות בדיקות בהשהיה."
  ]
}
-->
