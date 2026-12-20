# FootballStream

مشروع Android لمتابعة مباريات كرة القدم والقنوات ومصادر المشاهدة المصرّح بها.

## ما تم تجهيزه
- Backend: FastAPI على Render.
- مباريات اليوم: موصل 365Scores مع تخزين مؤقت لخمس دقائق.
- القنوات: لا تُعرض إلا إذا كان `rights_status=verified` و`redistribution_allowed=true`.
- تنظيم جدول المباريات وربطه باسم القناة.
- Android: Kotlin + Jetpack Compose.
- مشغل داخلي HLS باستخدام AndroidX Media3، ويقبل روابط HTTPS فقط.
- GitHub Actions لبناء APK تجريبي ورفعه كـ Artifact.

## روابط
- API: https://footballstream-api-m09e.onrender.com
- API docs: https://footballstream-api-m09e.onrender.com/docs
- Health: https://footballstream-api-m09e.onrender.com/health

## Backend محلياً
```bash
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# Linux/macOS: source .venv/bin/activate
pip install -r requirements.txt
uvicorn backend.main:app --reload
```

## Endpoints
- `GET /health`
- `GET /api/matches`
- `GET /api/channels`
- `GET /api/schedule`

تُحدّث بيانات المباريات عند الطلب مع cache لمدة خمس دقائق. يمكن تشغيل `python backend/fetch_matches.py` لحفظ نسخة محلية، ثم `python backend/organizer.py` لبناء `schedule.json`.

## إدارة مصادر القنوات
أضف إلى `backend/channels.json` المصادر التي تملك حقوق استخدامها وإعادة توزيعها فقط. شغّل `python backend/link_checker.py` لفحص قوائم HLS للمصادر المصرح بها. الفحص يتحقق من manifest فقط ولا يثبت حقوق البث أو ضمان استمرار الخدمة.

لا تضع بيانات دخول Xtream أو رموزاً أو روابط خاصة داخل المستودع العام. لا يحتوي المشروع على روابط beIN أو قنوات مدفوعة غير مرخصة.

## Android APK
يفتح مجلد `android` في Android Studio باستخدام JDK 17. كما يبني GitHub Actions نسخة Debug APK عند تحديث ملفات Android. ستجد ملف APK في Artifacts ضمن تشغيل workflow بعد اكتمال البناء بنجاح.

## ملاحظة بيانات المباريات
موصل 365Scores يستخدم endpoint الويب العام والحقول المتاحة حالياً؛ قد يتغير endpoint أو يخضع لشروط استخدام المزوّد. إذا تعذر الاتصال، يعيد API آخر نسخة محلية متاحة.
