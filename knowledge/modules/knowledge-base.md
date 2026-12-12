---
updated: 2026-12-13
tags: [gf]
---
# knowledge-base

## هدف
پایگاه دانش کاربر برای AI: قانون، معیار، لحن و دانستنی، برای «همه»، «استخدام» یا «فریلنسی»؛ در همهٔ پرامپت‌ها.

## فایل‌ها
- `data/knowledge/KnowledgeStore.kt` — `filesDir/knowledge/knowledge.json`؛ سقف ۳۰۰ نویسه و ۶۰ مورد در هر دسته؛ حذف تکراری با `key()` (ی/ک عربی، نیم‌فاصله، نشانه‌گذاری، ارقام).
- `data/knowledge/KnowledgePrompt.kt` — تنها جای ساخت متن پرامپت: `block(entries, category)` (روشن‌ها، دسته + همه، قانون→معیار→لحن→دانستنی، بودجهٔ ۲۴۰۰ نویسه)، `system(base, block)`، `resumeLine(picked, category)`.
- `data/knowledge/KnowledgeInterview.kt` — «از من بپرس»: `questionsPrompt/parseQuestions`، `proposalsPrompt/parseProposals`، `drafts` (فقط تیک‌خورده‌ها).
- سازنده‌های خالص پرامپت: `AnalysisRepository.analysisPrompt/profilePrompt`، `FreelanceRepository.bidPrompt`، `ResumeTailor.tailorPrompt`، `RecordsRepository.explainPrompt`. دانش از `AppContainer.knowledgeBlock` تزریق می‌شود.
- UI: `ui/ai/KnowledgeScreens.kt` (`AiHubScreen`، `KnowledgeScreen`، `KnowledgeInterviewScreen`)، `ui/ai/KnowledgeViewModel.kt`.
- تست‌ها: `KnowledgeStoreTest`، `KnowledgePromptTest`، `PromptsCarryKnowledgeTest`، `KnowledgeInterviewTest`.

## نکته‌ها
- کلید کش توضیح سوابق شامل هش دانش است.
- پروفایل‌سازی دانش را نمی‌گیرد (پروفایل فقط از رزومه).
