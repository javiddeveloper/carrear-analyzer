---
updated: 2026-12-19
tags: [gf]
---
# salary

## هدف
نمایش عدد واقعی حقوق پیشنهادی در بالای گزارش تحلیل آگهی با سینک زندهٔ حقوق سال جاری از جاب‌ویژن و امکان انتخاب پوزیشن یا وارد کردن دستی بازه.

## فایل‌ها
- `data/salary/JobvisionSalary.kt`:
  - `JobvisionSalaryClient`: لیست رسمی پوزیشن‌ها از `SalaryInsight/v1.0/BaseData/GetJobCategories` و `GetJobCategoryChildren?jobCategoryId=30` (عمومی، کش ۷روزه) + محاسبهٔ کمینه/چارک/میانه/بیشینه از آگهی‌های زندهٔ `v1/JobPost/List` (بدون لاگین و کپچا).
  - `SalaryBenchmarkStore`: ذخیرهٔ بازهٔ سینک‌شده یا دستی به‌ازای آگهی و نقش هدف (`StateFlow`).
- `ui/analysis/SalaryPanel.kt`:
  - `SalaryAdvicePanel`: کارت برجستهٔ «حقوق پیشنهادی شما» بلافاصله بعد از «پیشنهاد نهایی» در `SummaryTab`.
  - `SalaryPickerSheet`: باتم‌شیت با تب سینک از جاب‌ویژن (جستجو در پوزیشن‌ها + فیلتر سطح ارشدیت) و تب وارد کردن دستی بازه.
- `app/src/test/java/com/careear/analyzer/data/salary/JobvisionSalaryTest.kt` — تست‌های پارس حقوق، محاسبهٔ آمار، تشخیص سطح و تطبیق پوزیشن.

## نکته‌ها
- `SalaryInsight/v1.0/Search/GetHistogram` جاب‌ویژن نیاز به Bearer token و Arcaptcha داشت؛ بنابراین از `BaseData` + `JobPost/List` عمومی استفاده شد.
