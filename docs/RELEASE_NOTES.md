# Levyra 4.3.0

## Highlights

On Android, open the player menu and choose DJ Assistant, then Settings. Local learning, light and motion sensing, and spoken song introductions are separate options. All three start off.

## Personal mixes

When you request a mix, the DJ can train a small ranking model on your phone using favorites and recent plays. The number of examples depends on available memory. A brief light and motion reading can adjust the default energy curve. Drawing a custom curve takes priority.

Spoken introductions use an installed offline voice in the selected language. To use an online provider, choose a model from its list or enter its ID. Each provider remembers its selection. Model support and charges vary by provider.

## Sound DNA and Device

In BOOM, open the A/B equalizer to compare five groups of frequencies while your music plays. Choose zero to keep a group unchanged. Save the profile to keep your choices.

Device search and alphabetical indexing run off the UI thread. Album and artist links from the player reuse local group indexes.

## Validation

Android unit tests cover ranking, voice announcements, model selection, equalizer limits and local links in a 12,000-track library.

## Versioning

- Version name: `4.3.0`
- Version code: `4030000`

## Upgrade notes

Install the ARM64 APK over version 4.2.0 from this fork. Keep the app installed and retain its data to preserve downloads and settings.

## Final note

Search for 4.3 in Settings › New features to find the DJ controls and the equalizer.

<!-- levyra-highlights
{
  "en": [
    "Learn from favorites and recent plays on this device",
    "Use light and motion to adjust mix energy",
    "Announce songs with an offline voice",
    "AI model",
    "Sound DNA · Equalizer · A/B"
  ],
  "ar": [
    "التعلم من المفضلات والاستماعات الأخيرة على الجهاز",
    "ضبط طاقة المزيج حسب الضوء والحركة",
    "الإعلان عن الأغاني بصوت دون إنترنت",
    "نموذج الذكاء الاصطناعي",
    "Sound DNA · معادل الصوت · A/B"
  ],
  "fil": [
    "Matuto sa device mula sa mga paborito at huling pinatugtog",
    "Iayon ang sigla ng mix sa liwanag at galaw",
    "Ipakilala ang mga kanta gamit ang offline na boses",
    "Modelo ng AI",
    "Sound DNA · Equalizer · A/B"
  ],
  "he": [
    "למידה במכשיר ממועדפים ומהאזנות אחרונות",
    "התאמת האנרגיה של המיקס לאור ולתנועה",
    "הכרזה על שירים בקול לא מקוון",
    "מודל בינה מלאכותית",
    "Sound DNA · אקולייזר · A/B"
  ],
  "id": [
    "Belajar dari favorit dan riwayat putar terbaru di perangkat",
    "Sesuaikan energi mix dengan cahaya dan gerakan",
    "Umumkan lagu dengan suara offline",
    "Model AI",
    "Sound DNA · Equalizer · A/B"
  ],
  "zh": [
    "在本机从收藏和最近播放中学习",
    "根据光线和运动调整混音活力",
    "用离线语音播报歌曲",
    "AI 模型",
    "Sound DNA · 均衡器 · A/B"
  ],
  "zh-Hant": [
    "在裝置上從喜愛的歌曲與最近播放中學習",
    "依光線與動作調整混音活力",
    "用離線語音播報歌曲",
    "AI 模型",
    "Sound DNA · 等化器 · A/B"
  ],
  "bg": [
    "Учене на устройството от любими и скорошни слушания",
    "Енергия на микса според светлина и движение",
    "Обявяване на песните с офлайн глас",
    "Модел с ИИ",
    "Sound DNA · Еквалайзер · A/B"
  ],
  "bn": [
    "এই ডিভাইসে পছন্দের ও সম্প্রতি শোনা গান থেকে শিখুন",
    "আলো ও নড়াচড়া অনুযায়ী মিক্সের উদ্দীপনা বদলান",
    "অফলাইন কণ্ঠে গানের নাম ঘোষণা করুন",
    "এআই মডেল",
    "Sound DNA · ইকুয়ালাইজার · A/B"
  ],
  "ca": [
    "Aprèn al dispositiu dels preferits i les escoltes recents",
    "Ajusta la intensitat de la mescla segons la llum i el moviment",
    "Anuncia les cançons amb veu sense connexió",
    "Model d’IA",
    "Sound DNA · Equalitzador · A/B"
  ],
  "cs": [
    "Učit se v zařízení z oblíbených a nedávno přehrávaných skladeb",
    "Upravit energii mixu podle světla a pohybu",
    "Oznamovat skladby hlasem offline",
    "Model AI",
    "Sound DNA · Ekvalizér · A/B"
  ],
  "da": [
    "Lær af favoritter og seneste afspilninger på enheden",
    "Tilpas mixets energi efter lys og bevægelse",
    "Annoncer sange med en offlinestemme",
    "AI-model",
    "Sound DNA · Equalizer · A/B"
  ],
  "de": [
    "Auf dem Gerät aus Favoriten und zuletzt gespielten Titeln lernen",
    "Energie des Mixes an Licht und Bewegung anpassen",
    "Titel mit einer Offline-Stimme ansagen",
    "KI-Modell",
    "Sound DNA · Equalizer · A/B"
  ],
  "el": [
    "Εκμάθηση στη συσκευή από αγαπημένα και πρόσφατες ακροάσεις",
    "Προσαρμογή της έντασης του μιξ στο φως και την κίνηση",
    "Αναγγελία τραγουδιών με φωνή εκτός σύνδεσης",
    "Μοντέλο ΤΝ",
    "Sound DNA · Ισοσταθμιστής · A/B"
  ],
  "es": [
    "Aprender de tus favoritos y escuchas recientes en este dispositivo",
    "Adaptar la energía del mix a la luz y al movimiento",
    "Anunciar canciones con voz sin conexión",
    "Modelo de IA",
    "Sound DNA · Ecualizador · A/B"
  ],
  "et": [
    "Õpi seadmes lemmikutest ja viimastest kuulamistest",
    "Kohanda miksi energiat valguse ja liikumise järgi",
    "Teata lugusid võrguühenduseta häälega",
    "Tehisaru mudel",
    "Sound DNA · Ekvalaiser · A/B"
  ],
  "fa": [
    "یادگیری روی دستگاه از موارد دلخواه و شنیده‌های اخیر",
    "تنظیم انرژی میکس بر اساس نور و حرکت",
    "اعلام آهنگ‌ها با صدای آفلاین",
    "مدل هوش مصنوعی",
    "Sound DNA · اکولایزر · A/B"
  ],
  "fi": [
    "Opi laitteella suosikeista ja viime kuunteluista",
    "Säädä miksauksen energiaa valon ja liikkeen mukaan",
    "Ilmoita kappaleet offline-äänellä",
    "Tekoälymalli",
    "Sound DNA · Taajuuskorjain · A/B"
  ],
  "fr": [
    "Apprendre des favoris et écoutes récentes sur cet appareil",
    "Adapter l’énergie du mix à la lumière et au mouvement",
    "Annoncer les titres avec une voix hors ligne",
    "Modèle d’IA",
    "Sound DNA · Égaliseur · A/B"
  ],
  "gu": [
    "ઉપકરણ પર મનપસંદ અને તાજેતરમાં સાંભળેલાં ગીતોમાંથી શીખો",
    "પ્રકાશ અને હલનચલન મુજબ મિક્સની ઊર્જા બદલો",
    "ઑફલાઇન અવાજથી ગીતોની જાહેરાત કરો",
    "AI મૉડલ",
    "Sound DNA · બરાબરી · A/B"
  ],
  "hi": [
    "डिवाइस पर पसंदीदा और हाल में सुने गानों से सीखें",
    "रोशनी और हलचल के अनुसार मिक्स का जोश बदलें",
    "ऑफ़लाइन आवाज़ में गानों की घोषणा करें",
    "एआई मॉडल",
    "Sound DNA · इक्वलाइज़र · A/B"
  ],
  "hr": [
    "Uči na uređaju iz omiljenih i nedavno slušanih pjesama",
    "Prilagodi energiju miksa svjetlu i kretanju",
    "Najavi pjesme izvanmrežnim glasom",
    "Model umjetne inteligencije",
    "Sound DNA · Ekvilajzer · A/B"
  ],
  "hu": [
    "Tanulás az eszközön a kedvencekből és a legutóbbi lejátszásokból",
    "A mix lendületének igazítása a fényhez és a mozgáshoz",
    "Számok bemondása offline hanggal",
    "MI-modell",
    "Sound DNA · Hangszínszabályzó · A/B"
  ],
  "it": [
    "Impara sul dispositivo dai preferiti e dagli ascolti recenti",
    "Adatta l’energia del mix alla luce e al movimento",
    "Annuncia i brani con voce offline",
    "Modello IA",
    "Sound DNA · Equalizer · A/B"
  ],
  "ja": [
    "端末上でお気に入りと最近の再生履歴から学習",
    "明るさと動きに合わせてミックスの活気を調整",
    "オフライン音声で曲を紹介",
    "AI モデル",
    "Sound DNA · イコライザー · A/B"
  ],
  "kk": [
    "Құрылғыда таңдаулылар мен соңғы тыңдаулардан үйрену",
    "Микс қарқынын жарық пен қозғалысқа бейімдеу",
    "Әндерді желісіз дауыспен хабарлау",
    "ЖИ моделі",
    "Sound DNA · Эквалайзер · A/B"
  ],
  "ko": [
    "기기에서 즐겨찾기 및 최근 재생 기록 학습",
    "빛과 움직임에 맞춰 믹스 활력 조절",
    "오프라인 음성으로 곡 소개",
    "AI 모델",
    "Sound DNA · 이퀄라이저 · A/B"
  ],
  "mr": [
    "डिव्हाइसवर आवडती व अलीकडे ऐकलेली गाणी वापरून शिका",
    "प्रकाश व हालचालीनुसार मिक्सची ऊर्जा बदला",
    "ऑफलाइन आवाजात गाण्यांची घोषणा करा",
    "एआय मॉडेल",
    "Sound DNA · तुल्यकारक · A/B"
  ],
  "ms": [
    "Belajar pada peranti daripada kegemaran dan lagu terkini",
    "Laraskan tenaga adunan mengikut cahaya dan pergerakan",
    "Umumkan lagu dengan suara luar talian",
    "Model AI",
    "Sound DNA · Penyama · A/B"
  ],
  "nb": [
    "Lær av favoritter og nylige avspillinger på enheten",
    "Tilpass energien i miksen til lys og bevegelse",
    "Annonser sanger med frakoblet stemme",
    "KI-modell",
    "Sound DNA · Equalizer · A/B"
  ],
  "nl": [
    "Leer op dit apparaat van favorieten en recent afgespeelde nummers",
    "Pas de energie van de mix aan licht en beweging aan",
    "Kondig nummers aan met een offline stem",
    "AI-model",
    "Sound DNA · Equalizer · A/B"
  ],
  "pl": [
    "Ucz się na urządzeniu z ulubionych i ostatnio odtwarzanych utworów",
    "Dostosuj energię miksu do światła i ruchu",
    "Zapowiadaj utwory głosem offline",
    "Model AI",
    "Sound DNA · Korektor · A/B"
  ],
  "pt": [
    "Aprender no dispositivo com os favoritos e as últimas reproduções",
    "Ajustar a energia da mistura à luz e ao movimento",
    "Anunciar músicas com voz offline",
    "Modelo de IA",
    "Sound DNA · Equalizador · A/B"
  ],
  "pt-BR": [
    "Aprender no dispositivo com favoritos e músicas ouvidas recentemente",
    "Adaptar a energia do mix à luz e ao movimento",
    "Anunciar músicas com voz offline",
    "Modelo de IA",
    "Sound DNA · Equalizador · A/B"
  ],
  "ro": [
    "Învață pe dispozitiv din favorite și audiții recente",
    "Adaptează energia mixului la lumină și mișcare",
    "Anunță piesele cu o voce offline",
    "Model IA",
    "Sound DNA · Egalizator · A/B"
  ],
  "ru": [
    "Учиться на устройстве по избранному и недавним прослушиваниям",
    "Менять энергию микса с учётом света и движения",
    "Объявлять треки голосом без интернета",
    "Модель ИИ",
    "Sound DNA · Эквалайзер · A/B"
  ],
  "sk": [
    "Učiť sa v zariadení z obľúbených a nedávno počúvaných skladieb",
    "Prispôsobiť energiu mixu svetlu a pohybu",
    "Oznamovať skladby hlasom offline",
    "Model AI",
    "Sound DNA · Ekvalizér · A/B"
  ],
  "sq": [
    "Mëso në pajisje nga të preferuarat dhe dëgjimet e fundit",
    "Përshtat energjinë e miksit me dritën dhe lëvizjen",
    "Njofto këngët me zë pa internet",
    "Modeli i IA-së",
    "Sound DNA · Barazuesi · A/B"
  ],
  "sr": [
    "Учи на уређају из омиљених и недавно слушаних песама",
    "Прилагоди енергију микса светлу и кретању",
    "Најави песме гласом ван мреже",
    "Модел ВИ",
    "Sound DNA · Еквилајзер · A/B"
  ],
  "sv": [
    "Lär av favoriter och senaste spelningar på enheten",
    "Anpassa mixens energi efter ljus och rörelse",
    "Presentera låtar med en offlineröst",
    "AI-modell",
    "Sound DNA · Equalizer · A/B"
  ],
  "ta": [
    "சாதனத்தில் பிடித்த மற்றும் சமீபத்தில் கேட்ட பாடல்களிலிருந்து கற்றுக்கொள்",
    "ஒளி, அசைவுக்கு ஏற்ப கலவையின் உற்சாகத்தை மாற்று",
    "இணையமில்லா குரலில் பாடல்களை அறிவி",
    "AI மாதிரி",
    "Sound DNA · சமநிலைப்படுத்தி · A/B"
  ],
  "te": [
    "పరికరంలో ఇష్టమైనవి, ఇటీవల విన్న పాటల నుంచి నేర్చుకోండి",
    "వెలుతురు, కదలికకు అనుగుణంగా మిక్స్ ఉత్సాహాన్ని మార్చండి",
    "ఆఫ్‌లైన్ స్వరంతో పాటలను ప్రకటించండి",
    "AI మోడల్",
    "Sound DNA · ఈక్వలైజర్ · A/B"
  ],
  "th": [
    "เรียนรู้จากเพลงโปรดและเพลงที่เพิ่งฟังในอุปกรณ์",
    "ปรับพลังของมิกซ์ตามแสงและการเคลื่อนไหว",
    "ประกาศเพลงด้วยเสียงออฟไลน์",
    "โมเดล AI",
    "Sound DNA · อีควอไลเซอร์ · A/B"
  ],
  "tr": [
    "Cihazda favorilerden ve son dinlemelerden öğren",
    "Miksin enerjisini ışığa ve harekete göre ayarla",
    "Şarkıları çevrimdışı sesle duyur",
    "Yapay zekâ modeli",
    "Sound DNA · Ekolayzır · A/B"
  ],
  "uk": [
    "Навчатися на пристрої з улюблених і нещодавніх прослуховувань",
    "Підлаштовувати енергію міксу під світло та рух",
    "Оголошувати пісні голосом офлайн",
    "Модель ШІ",
    "Sound DNA · Еквалайзер · A/B"
  ],
  "ur": [
    "ڈیوائس پر پسندیدہ اور حال ہی میں سنے گئے گانوں سے سیکھیں",
    "روشنی اور حرکت کے مطابق مکس کی توانائی بدلیں",
    "آف لائن آواز میں گانوں کا اعلان کریں",
    "اے آئی ماڈل",
    "Sound DNA · برابر کرنے والا · A/B"
  ],
  "vi": [
    "Học trên thiết bị từ bài yêu thích và các lượt nghe gần đây",
    "Điều chỉnh năng lượng bản phối theo ánh sáng và chuyển động",
    "Giới thiệu bài hát bằng giọng nói ngoại tuyến",
    "Mô hình AI",
    "Sound DNA · Equalizer · A/B"
  ]
}
-->
