# Release notes (DRAFT, not released)

No tag, no version bump. This file is a draft for the owner's go-ahead.

## English

**Liquid Glass**
- Top bars float as a glass capsule over the content on home, chat and every settings screen. Lists scroll under the bar and show blurred through it.
- The chat composer is a glass card. Messages scroll under it.
- Glass is neutral (no color). Rows and cards stay flat. The quick-jump sheet stays opaque.
- Phones without the shader (Android 12 and below) get a blur with a thicker neutral surface. If the shader ever fails, the app falls back to that surface instead of crashing.
- A scroll-edge fade keeps text from showing behind the clock and status icons.

**Under the hood**
- One shader compile per surface. Tested bevel clamp.
- Accessibility: the composer + and / buttons now have a 48dp tap area. Known minor item: the chat bar title is 26dp tall (below the 48dp guideline), left as is to keep the bar design.

## العربية

**الزجاج السائل (Liquid Glass)**
- الشريط العلوي صار كبسولة زجاجية عائمة فوق المحتوى في الرئيسية والمحادثة وكل شاشات الإعدادات. القوائم تمر تحت الشريط وتظهر مموّهة من خلاله.
- شريط الكتابة في المحادثة صار بطاقة زجاجية، والرسائل تمر تحتها.
- الزجاج محايد بلا لون. الصفوف والبطاقات تبقى مسطحة. ورقة القفز السريع تبقى معتمة.
- الهواتف التي لا تدعم المظلل (أندرويد 12 وما دون) تحصل على تمويه مع سطح محايد أثخن. وإذا فشل المظلل يرجع التطبيق لهذا السطح بدل أن يتعطل.
- تلاشٍ عند حافة التمرير يمنع ظهور النص خلف الساعة وأيقونات الحالة.

**تحسينات داخلية**
- ترجمة المظلل مرة واحدة لكل سطح، وحدّ مختبَر للحافة.
- إمكانية الوصول: أزرار + و / في شريط الكتابة صار لها منطقة لمس 48dp. ملاحظة صغيرة معروفة: عنوان شريط المحادثة ارتفاعه 26dp (أقل من 48dp) وتُرك كما هو للحفاظ على تصميم الشريط.
