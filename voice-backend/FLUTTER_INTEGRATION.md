# Fatora Voice Backend - Flutter Integration Guide

هذا الملف موجّه لمطور Flutter لربط زر الميكروفون
(تسجيل معاملة) مع Fatora Voice Backend.

---

## 1. الإعدادات الأساسية

### Base URL

- Android Emulator:
  `http://10.0.2.2:8080`

- Android جهاز حقيقي على نفس الشبكة:
  `http://<PC_LOCAL_IP>:8080`

- Production:
  `https://<your-deployed-domain>`

### Authentication

إذا تم تفعيل `APP_API_KEY` على السيرفر، أرسل الهيدر التالي
مع كل طلب تحت `/api/v1/voice/*`:

```http
X-API-Key: <APP_API_KEY>