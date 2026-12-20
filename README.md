# FootballStream

تطبيق لمتابعة جدول مباريات كرة القدم والقنوات ومصادر المشاهدة المصرّح بها.

## الوضع الحالي
هذه نسخة تأسيسية: API للمباريات والجدول والقنوات، مع كتالوج قنوات فارغ افتراضياً. لا يتضمن المشروع روابط بث مقرصنة أو بيانات اشتراكات.

## تشغيل Backend محلياً
```bash
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# Linux/macOS: source .venv/bin/activate
pip install -r requirements.txt
uvicorn backend.main:app --reload
```

افتح `/docs` لتجربة API و`/health` لفحص الخدمة.

## API
- `GET /health`
- `GET /api/matches`
- `GET /api/channels`
- `GET /api/schedule`

## البيانات والحقوق
موصل بيانات المباريات الخارجي لم يُفعّل بعد. راجع شروط مزوّد البيانات قبل استخدام أي endpoint عام أو إعادة نشر بياناته. أضف فقط مصادر بث تملك حق استخدامها وإتاحتها للمستخدمين. لا تضع كلمات مرور أو رموز Xtream أو روابط خاصة داخل المستودع العام.

لا يظهر أي مصدر قناة في API إلا إذا كان `rights_status` يساوي `verified` و`redistribution_allowed` يساوي `true`.

## النشر
ملف `render.yaml` يعرّف خدمة Web Service على Render. اربط المستودع من Render ثم انشر Blueprint.
