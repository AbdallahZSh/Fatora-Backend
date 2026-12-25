# Fatora Voice Backend (Ktor + Kotlin)

باك اند كامل وخفيف (Stateless) لميزة **تسجيل المعاملات بالصوت** في تطبيق **فاتورة (Fatora)** — متطابق 100% مع الـ Room Entities و الـ UseCases في مشروعك (`com.abdellahshabat.fatora`).

## لماذا هذا التصميم؟
- باقي تطبيق فاتورة يعمل **Offline** بقاعدة بيانات **Room** المحلية.
- فقط عند ضغط زر الميكروفون، يرسل تطبيق Flutter التسجيل الصوتي (مع قائمة الزبائن النشطين `isArchived = false`) إلى هذا السيرفر.
- السيرفر يحلل الصوت ويرجع **JSON جاهز ومُتحقق منه** مطابق تماماً لـ `Transaction` و `TransactionType`:
  - `type`: `DEBT` | `PAYMENT` | `PAID`
  - `amount`: `Long` بالأغورات (**نفس `ShekelConverter`** — مثلاً `35` شيكل = `3500`)
  - `amountInShekels`: `"35.00"` (جاهز لـ `AddDebtUseCase` / `AddPaymentUseCase` / `AddPaidTransactionUseCase`)
  - `currency`: `"ILS"`
  - `product`: اسم المنتج أو الملاحظة (إن ذُكرت)
  - `matchedCustomerId`: مطابق لـ `customerId` في جدول `customers` عبر **مطابقة ذكية للعربي** (`أبو أحمد` == `ابو احمد` == أخطاء بسيطة)
- **بدون دفع (0\$):**
  - يستخدم **Gemini Free Tier** (`gemini-3.5-flash-lite` افتراضياً، بدون بطاقة دفع) عبر مفتاح مجاني من Google AI Studio.
  - يتضمن أيضاً **محلل نصي عربي مجاني بالكامل (Rule-based)** داخل Kotlin (`POST /api/v1/voice/parse-text`) للتجربة الفورية بدون مفتاح API أو كـ Fallback عند امتلاء الحد المجاني مؤقتاً.

---

## التشغيل السريع داخل Android Studio (أو IntelliJ IDEA)
1. فك الضغط عن `fatora-voice-backend.zip`.
2. افتح **Android Studio** ← **Open** ← اختر مجلد `fatora-voice-backend`.
3. انتظر حتى يكتمل **Gradle Sync** (المشروع يحتوي على Gradle Wrapper 8.8 جاهز).
4. من قائمة التشغيل العلوية (Run Configuration) ستجد إعدادين جاهزين:
   - **`FatoraVoiceServer`**: لتشغيل السيرفر مباشرة على `http://localhost:8080`.
   - **`RunAllTests`**: لتشغيل جميع الاختبارات (22 اختبار).
5. لتفعيل تحليل الصوت عبر Gemini (مجاناً بدون بطاقة)، اضغط **Edit Configurations...** ← اختر `FatoraVoiceServer` ← أضف متغير البيئة:
   ```
   GEMINI_API_KEY=ضع_مفتاحك_من_Google_AI_Studio
   ```

> **ملاحظة:** المشروع يعمل كـ **Kotlin/JVM Backend** داخل Android Studio (وليس تطبيق APK للهاتف). عند تشغيله على جهازك، يتصل به تطبيق Flutter عبر `http://10.0.2.2:8080` (محاكي أندرويد) أو `http://<IP_جهازك>:8080` (جهاز حقيقي على نفس الشبكة).

---

## التشغيل السريع عبر Terminal (Local Setup)

### 1. الحصول على مفتاح Gemini المجاني (اختياري للصوت)
1. افتح Google AI Studio: https://aistudio.google.com/apikey
2. أنشئ API Key مجاني (بدون ربط بطاقة بنكية).

### 2. ضبط متغيرات البيئة وتشغيل السيرفر
```bash
export GEMINI_API_KEY="ضع_المفتاح_هنا"
export GEMINI_MODEL="gemini-3.5-flash-lite"   # أو gemini-3.8-flash
# اختياري لحماية السيرفر في الإنتاج:
# export APP_API_KEY="your-secret-mobile-key"

gradle run
```

سيعمل السيرفر على: `http://localhost:8080`

> ملاحظة: حتى بدون `GEMINI_API_KEY`، يمكنك تجربة السيرفر مباشرةً عبر `/health` و `/api/v1/voice/parse-text` باستخدام المحلل العربي المجاني المدمج.

### 3. تجربة سريعة بـ `curl`
```bash
# فحص الحالة
curl http://localhost:8080/health

# تحليل نص (مجاني بدون أي مفتاح)
curl -X POST http://localhost:8080/api/v1/voice/parse-text \
  -H "Content-Type: application/json" \
  -d '{
    "text": "سجل دين على أبو أحمد 35 شيكل سكر وشاي",
    "customers": [
      {"id": "uuid-1", "name": "أبو أحمد"},
      {"id": "uuid-2", "name": "أم محمد"}
    ]
  }'

# تحليل صوت (يتطلب GEMINI_API_KEY)
curl -X POST http://localhost:8080/api/v1/voice/parse-audio \
  -F "audio=@recording.m4a" \
  -F 'customers=[{"id":"uuid-1","name":"أبو أحمد"},{"id":"uuid-2","name":"أم محمد"}]' \
  -F "dialect=palestinian"
```

---

## ملاحظة مهمة جداً بخصوص `PAID` (بيع نقدي) في Room
في ملف `Transaction.kt` في مشروعك، حقل `customerId` مرتبط بـ `ForeignKey` مع جدول `customers` (غير قابل لـ `null`).
لذلك عند تسجيل عملية **"بيع نقدي 20 شيكل"** بدون اسم زبون:
- يرجع الباك اند `type: "PAID"`, `customerName: null`, `matchedCustomerId: null`, `isNewCustomer: false`.
- **الحل الموصى به في التطبيق:** أنشئ عميلاً افتراضياً واحداً في جدول `customers` (مثلاً `id = "cash-sale-customer"`, `name = "بيع نقدي"`, `isArchived = false`)، وعندما تكون `PAID` و `matchedCustomerId == null` مرّر هذا الـ `id` عند استدعاء `AddPaidTransactionUseCase`!

---

## هيكل المشروع
```text
src/main/kotlin/com/abdellahshabat/fatora/voice/
├── Application.kt                     # نقطة التشغيل وربط الـ DI
├── config/AppConfig.kt                # قراءة متغيرات البيئة
├── model/
│   ├── TransactionType.kt             # مطابق حرفياً لـ enum في Room (DEBT, PAYMENT, PAID)
│   ├── VoiceDtos.kt                   # DTOs الطلب والاستجابة
│   └── ApiError.kt                    # صيغة الأخطاء الموحدة (عربي + إنجليزي)
├── util/
│   ├── ShekelConverter.kt             # التحويل بين الشيكل والأغورات (Long)
│   ├── ArabicTextNormalizer.kt        # تطبيع الحروف العربية والأرقام الهندية
│   ├── ArabicNumberParser.kt          # قراءة الأرقام العربية المنطوقة (خمسة وثلاثين، ونص...)
│   └── CustomerMatcher.kt             # مطابقة أسماء الزبائن (Exact + Normalized + Fuzzy)
├── service/
│   ├── VoiceTransactionParser.kt      # Interface مرنة لإضافة أي مزود آخر لاحقاً
│   ├── GeminiVoiceParser.kt           # استدعاء Gemini REST API مباشرة للصوت (Structured JSON)
│   ├── ArabicRuleBasedParser.kt       # محلل عربي محلي مجاني 100% داخل Kotlin
│   └── VoiceTransactionService.kt     # التنسيق والتحقق وبناء الرسالة العربية للمستخدم
├── plugins/
│   ├── Serialization.kt
│   ├── StatusPages.kt
│   └── HTTPAndMonitoring.kt           # CORS + CallLogging + RateLimit
└── routes/
    └── VoiceRoutes.kt                 # /health, /parse-audio, /parse-text
```

---

## تشغيل الاختبارات والبناء (Build & Docker)
```bash
# تشغيل جميع اختبارات الوحدة والتكامل
gradle test

# بناء ملف JAR جاهز
gradle fatJar

# تشغيل عبر Docker
docker build -t fatora-voice-backend .
docker run -p 8080:8080 -e GEMINI_API_KEY="YOUR_KEY" fatora-voice-backend
```

> للتفاصيل الكاملة للربط مع تطبيق **Flutter** مع كود Dart جاهز، راجع ملف [FLUTTER_INTEGRATION.md](./FLUTTER_INTEGRATION.md).
