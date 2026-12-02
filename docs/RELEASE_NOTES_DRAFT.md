# Release notes (DRAFT, not released)

No tag, no version bump. This file is a draft for the owner's go-ahead.

## English

**Liquid Glass**
- Top bars float as a glass capsule over the content on home, chat and every settings screen. Lists scroll under the bar and show blurred through it.
- The chat composer is a glass card. Messages scroll under it.
- Glass is neutral (no color). Rows and cards stay flat. The quick-jump sheet stays opaque.
- Fresh installs now start with Standard glass on. If you already chose a glass level (or turned it off), your choice is kept.
- Phones without the shader (Android 12 and below) get a blur with a thicker neutral surface. If the shader ever fails, the app falls back to that surface instead of crashing.
- A scroll-edge fade keeps text from showing behind the clock and status icons.

**Quick jump**
- The sheet floats inset from the screen edges with rounded corners, iOS-style.
- It opens at medium height with a grabber and expands to large, so the keyboard never hides the result rows.
- The search field is a filled capsule and gets focused as soon as the sheet settles, so typing starts right away.
- The close control is a circular button.

**16 KB page-size work (Google Play requirement)**
- The app's own three native libraries now carry the required 16 KB ELF alignment, verified in the built APK.
- Known item: the bundled 32-bit loader (libproot-loader32) is still 4 KB aligned. It is a prebuilt third-party binary; left as is this release.
- Testing in a real 16 KB environment is still open, so full 16 KB compatibility is not yet claimed.

**Under the hood**
- One shader compile per surface. Tested bevel clamp.
- Accessibility: the composer + and / buttons now have a 48dp tap area. Known minor item: the chat bar title is 26dp tall (below the 48dp guideline), left as is to keep the bar design.
- Verified by 6,405 unit tests (22 skipped, 0 failures, 0 errors) plus automated screenshot checks of the glass default and the quick-jump sheet.

## العربية

**الزجاج السائل (Liquid Glass)**
- الشريط العلوي صار كبسولة زجاجية عائمة فوق المحتوى في الرئيسية والمحادثة وكل شاشات الإعدادات. القوائم تمر تحت الشريط وتظهر مموّهة من خلاله.
- شريط الكتابة في المحادثة صار بطاقة زجاجية، والرسائل تمر تحتها.
- الزجاج محايد بلا لون. الصفوف والبطاقات تبقى مسطحة. ورقة القفز السريع تبقى معتمة.
- التثبيت الجديد يبدأ الآن بمستوى الزجاج القياسي (Standard). وإذا كنت اخترت مستوى من قبل (أو أطفأته) يبقى اختيارك كما هو.
- الهواتف التي لا تدعم المظلل (أندرويد 12 وما دون) تحصل على تمويه مع سطح محايد أثخن. وإذا فشل المظلل يرجع التطبيق لهذا السطح بدل أن يتعطل.
- تلاشٍ عند حافة التمرير يمنع ظهور النص خلف الساعة وأيقونات الحالة.

**القفز السريع**
- الورقة تطفو الآن بحواف داخلية وزوايا مستديرة بنمط iOS.
- تفتح بارتفاع متوسط مع مقبض سحب وتتوسع للارتفاع الكبير، فلا تخفي لوحة المفاتيح صفوف النتائج أبداً.
- حقل البحث كبسولة معبأة ويحصل على التركيز فور استقرار الورقة، فتبدأ الكتابة مباشرة.
- زر الإغلاق دائري.

**عمل صفحات 16 كيلوبايت (متطلب Google Play)**
- مكتبات التطبيق الأصلية الثلاث الخاصة تحمل الآن محاذاة ELF المطلوبة 16 كيلوبايت، وتم التحقق من ذلك في حزمة APK المبنية.
- ملاحظة معروفة: المحمّل المدمج 32-بت (libproot-loader32) ما زال بمحاذاة 4 كيلوبايت. وهو ملف ثنائي جاهز من طرف ثالث؛ تُرك كما هو في هذا الإصدار.
- الاختبار في بيئة 16 كيلوبايت حقيقية ما زال مفتوحاً، لذا لا ندّعي توافقاً كاملاً مع 16 كيلوبايت بعد.

**تحسينات داخلية**
- ترجمة المظلل مرة واحدة لكل سطح، وحدّ مختبَر للحافة.
- إمكانية الوصول: أزرار + و / في شريط الكتابة صار لها منطقة لمس 48dp. ملاحظة صغيرة معروفة: عنوان شريط المحادثة ارتفاعه 26dp (أقل من 48dp) وتُرك كما هو للحفاظ على تصميم الشريط.
- تم التحقق عبر 6,405 اختبارات وحدة (22 متخطّاة، 0 فشل، 0 أخطاء) إضافة إلى فحوص لقطات شاشة آلية للوضع الافتراضي للزجاج وورقة القفز السريع.
