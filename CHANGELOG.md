# سجل التغييرات — CHANGELOG (ذِكري | DHIKRI)


## [5.5.2] - 2026-12-31

- عرض صفحات المصحف الـ٦٠٤ بألوان ذِكري وإطاراته في الوضعين الليلي والنهاري، مع التقليب بالسحب.
- افتح قائمة ☰ لتغيير حجم الخط ووضع القراءة والبحث باسم السورة أو رقمها في فهرس السور الـ١١٤.
- اضغط على الآية للاستماع بصوت الحصري وعرض المعاني والتفسير.

## [5.5.1] - 2026-12-31

- تصغير عدّاد الصلاة وعبارة الوقت المتبقي، وعرض الأرقام العربية بخط النسخ.
- التحقق من إذن التثبيت قبل التنزيل ومتابعة التحديث عند العودة بعد منح الإذن.
- عرض حالة التحديث على الرئيسية وإضافة مسار بديل لفتح مثبّت الحزم.

## [5.5.0] - 2026-12-31

- جولة تفاعلية على الرئيسية عند أول استخدام. لإعادتها افتح «الإعدادات» ثم «دليل المستخدم».
- رتّب بطاقات الرئيسية وأضف ويدجت الصلاة الزجاجي بخط النسخ الأبيض.
- أذكار عائمة اختيارية تدخل من اليمين وتختفي تلقائيًا. تفعيلها يحتاج إذن الظهور فوق التطبيقات.
- من «القائمة والأدوات» يمكنك مراجعة التجويد بالصوت والسنن اليومية وقصص الصحابة ومحطات التاريخ الهجري.
- وضع رمضان وخطة ختمة من ٢٩ أو ٣٠ يومًا ودليل الحج والعمرة.
- تحسين مزامنة المواقيت والتنبيهات وتصحيح انتقال العدّاد عند تأخّر العشاء إلى ما بعد منتصف الليل.

## [5.4.0] - 2026-12-29

- إذاعة القرآن الكريم — اختر من ١٤ محطة، واحفظ المفضلة واستمع في الخلفية.
- إنجازاتي — تابع صفحات المصحف التي تصفّحتها والأذكار المكتملة والتسبيح والاستغفار اليوم وخلال أسبوع.
- القائمة والأدوات — افتحها من البطاقة بجانب المفضلة على الرئيسية للوصول إلى الإذاعة والإنجازات.
- الرقية والحفظ — تصميم جديد للقراءة والاستماع والتكرار، مع عرض مصادر الرقية وتوضيح أعداد التكرار.
- التحديث والخصوصية — تشديد التحقق من روابط التحديث وحفظ سجل الإنجازات على الجهاز.

## [5.0.0] - 2026-12-27

- اعتماد مشهد المسجد الليلي الثابت على الرئيسية، مع العد التنازلي ونسبة التقدم في المصحف واختصارات الصوتيات والمسبحة.
- فصل التطبيق التجريبي عن التثبيت الرسمي والاحتفاظ بمعرّف الإصدار الرسمي ومخطط قاعدة البيانات.
- معالجة سحب إذن الإشعارات عند إرسال التذكيرات.
- دعم ملفات SQLite الرسمية من QuranEnc عند غياب الكتب العربية عن الفهرس، والتحقق من محتوى السراج وحجب بطاقات الشرح الفارغة.

## [4.4.3] - 2026-12-21
### Security & Reliability
- **PodcastStorage.kt**: Fixed `return@repeat` retry loop bug, added per-episode concurrency lock, safe HTTP `Range` resume with `Content-Range` validation, exact `Content-Length` & minimum size checks, atomic `.part` -> `.bak` -> target promotion, `CancellationException` propagation, and hop-by-hop HTTPS redirect verification.
- **AppUpdater.kt**: Replaced weak `contentHashCode()` certificate check with full SHA-256 digest compared in constant time (`MessageDigest.isEqual`), enforced fail-closed SHA-256 asset verification, added `versionCode` downgrade protection, hop-by-hop trusted HTTPS redirect checks, and cleanup on failure.
- **Release Signing (`app/build.gradle.kts` & `.github/workflows/android-release-apk.yml`)**: Removed Debug signing fallback from Release builds, enforced all 4 signing env vars/secrets, separated `verify-and-debug` from `build-release-apk`, added `verify_database.py` gate, and added `apksigner verify` blocking Debug certificates.
- **PrayerTimesCalculator.kt**: Fixed potential `coerceIn` empty-range crash under extreme manual minute offsets and normalized `eqTime` to `[-12, 12]`.
- **Database Verification (`scripts/verify_database.py`)**: Added automated SQLite integrity, FK, row-count, duplicate, and tafsir-completeness verification script.
- **WhatsNewDialog.kt**: Updated release cards for `v4.4.3` and moved previous highlights into the collapsible section.
- **Tests**: Added `PodcastStorageAndUpdaterTest.kt` covering constant-time SHA-256, downgrade protection, checksum parsing, trusted URLs, and extreme prayer offsets.

## [4.0.0] — 2026-11-23 (`versionCode = 28`)

### إصلاحات وتطويرات مواقيت الصلاة (`PrayerTimesCalculator.kt`)
- إضافة دعم 6 طرق حساب عالمية ومحلية: **وزارة الأوقاف الأردنية (تقريبي 18°/18°)**، **أم القرى**، **رابطة العالم الإسلامي (MWL)**، **الهيئة المصرية العامة للمساحة**، **ISNA**، و**كراتشي**.
- دعم اختيار المذهب في صلاة العصر (**الجمهور/الشافعي** و**الحنفي**).
- ربط كل مدينة بمنطقتها الزمنية الفعلية (`TimeZone`) لمعالجة **التوقيت الصيفي والشتوي (DST)** تلقائياً بدلاً من الاعتماد على توقيت الهاتف فقط.
- دعم **خطوط العرض المرتفعة والمناطق القطبية** (منتصف الليل / سُبع الليل / الزاوية النسبية 1/60) مع ضمان الترتيب الزمني المنطقي ومنع القيم الشاذة.
- دعم **تعديلات يدوية بالدقائق** لكل صلاة، وتوحيد التقريب لأقرب دقيقة، ومعالجة عبور منتصف الليل.
- إضافة مدن عالمية للاختبار والاستخدام (لندن، نيويورك، أوسلو) وتوضيح أن المواقيت الفلكية تقريبية (بفارق 1-2 دقيقة عن التقاويم الرسمية المطبوعة).

### إصلاحات بوصلة القبلة (`QiblaMath.kt`, `QiblaCompassScreen.kt`)
- اعتماد إحداثيات الكعبة المشرفة الدقيقة (`21.422487° N, 39.826206° E`) وحساب المسافة بالكيلومتر (Haversine).
- تصحيح الفرق بين الشمال المغناطيسي والشمال الجغرافي الحقيقي باستخدام `android.hardware.GeomagneticField`.
- تفعيل مراقبة دقة الحساس (`onAccuracyChanged`) وإظهار تنبيه معايرة على شكل رقم (8) عند انخفاض الدقة.
- إضافة مرشّح تنعيم دائري (Circular Low-Pass Filter) لمنع اهتزاز الإبرة خاصة عند عبور زاوية `0°/360°`.
- إضافة نافذة لإدخال إحداثيات الموقع يدوياً (خط العرض والطول) دون الحاجة لإذن GPS، وتوحيد قائمة المدن مع `PrayerTimesCalculator`.

### توحيد الإشعارات والتنبيهات (`UserSettingsDataStore.kt`, `PreAdhanReminderWorker.kt`, `PrayerAlarmReceiver.kt`, `DhikriApplication.kt`)
- توحيد مصدر إعدادات الإشعارات وإصلاح التعارض بين القيمة الافتراضية والجدولة الفعلية.
- دعم إعدادات مستقلة لكل صلاة، وإعادة الجدولة التلقائية عند تغيير المدينة أو طريقة الحساب أو المذهب أو التعديلات اليدوية أو تحديث التطبيق (`MY_PACKAGE_REPLACED`) أو إعادة التشغيل (`BOOT_COMPLETED`).
- منع تكرار الإشعارات ومنع إرسال إشعار متأخر بعد انتهاء موعده (> 20 دقيقة).
- إرسال إشعار الاستغفار تلقائياً بعد كل صلاة (15 دقيقة) وتذكير أذكار الصباح بعد الفجر والمساء بعد العشاء.

### قاعدة البيانات والبيانات الشرعية (`DhikriDatabase.kt`, `dhikri_database.db`)
- ترقية Room إلى الإصدار `2` مع تفعيل `exportSchema = true` وإعداد `room.schemaLocation` في KSP.
- إضافة ترحيل غير هدّام (`MIGRATION_1_2`) يحافظ على جميع بيانات المستخدم (العلامات المرجعية، المفضلة، سجل القراءة، عدادات التسبيح).
- تصحيح عنوان القصة رقم 7 ليطابق محتواها (قصة صبر نبي الله أيوب عليه السلام).
- تصحيح تصنيف سجود التلاوة لبيان الخلاف الفقهي بدقة (سنة مؤكدة عند الجمهور وواجبة عند الحنفية، مع توضيح خلاف السجدة الثانية في سورة الحج).

### الأمن والتحديثات وCI/CD (`AppUpdater.kt`, `android-release-apk.yml`)
- تقييد روابط التحديث بنطاقات HTTPS الموثوقة فقط (`github.com` / `githubusercontent.com`).
- إضافة التحقق من بصمة **SHA-256** لملف التحديث والتحقق من تطابق **شهادة توقيع الـ APK** مع التطبيق المثبّت قبل السماح بالتثبيت.
- تحديث GitHub Actions لتشغيل `testDebugUnitTest` وبناء `Debug` و`Release` ونشر ملف `.sha256` تلقائياً.

### الاختبارات الآلية (`app/src/test/`)
- إضافة `PrayerTimesCalculatorTest.kt` و`QiblaAndSecurityTest.kt` لتغطية المواقيت والمذاهب وDST والقطبين والقبلة وأمان التحديثات.
