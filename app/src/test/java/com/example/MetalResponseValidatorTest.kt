package com.example

import com.example.domain.IdentifiedMetal
import com.example.domain.MetalResponseValidator
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetalResponseValidatorTest {

    private val validator = MetalResponseValidator(Gson())

    @Test
    fun `parseAndValidate parses valid copper JSON with markdown fences and normalizes percent`() {
        val raw = """
            ```json
            {
              "identified_metal": "copper",
              "arabic_name": "النحاس",
              "confidence": "medium",
              "confidence_percent": 72,
              "visual_evidence": ["بريق محمر مع آثار خضرة أكسدة"],
              "alternative_candidates": [{"metal": "البرونز", "reason": "تقارب اللون المعدني"}],
              "possible_false_indicators": ["إضاءة صفراء دافئة"],
              "suggested_field_test": "جرّب اختبار المغناطيس والوزن باليد.",
              "capture_guidance": null,
              "disclaimer": "التحليل تقديري فقط ولا يصلح للبيع أو الشراء.",
              "speech": "العينة على الأرجح نحاس، بنسبة ثقة 72%. التحليل تقديري وليس يقيناً ولا يصلح للبيع أو الشراء.",
              "user_message": "تشير المؤشرات إلى النحاس مع احتمال وجود برونز."
            }
            ```
        """.trimIndent()

        val result = validator.parseAndValidate(raw)
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals(IdentifiedMetal.COPPER, parsed.metalEnum())
        assertEquals(72, parsed.confidencePercent)
        assertNull(parsed.captureGuidance)
        assertTrue(parsed.speech.contains("بالمئة"))
        assertTrue(!parsed.speech.contains("%"))
    }

    @Test
    fun `parseAndValidate handles pyrite ambiguous unknown sample`() {
        val raw = """
            {
              "identified_metal": "unknown",
              "arabic_name": "غير محدد",
              "confidence": "low",
              "confidence_percent": 35,
              "visual_evidence": ["لمعان معدني أصفر باهت مع حواف مكعبة"],
              "alternative_candidates": [
                {"metal": "البيريت", "reason": "بلورات مكعبة ولمعان نحاسي باهت"},
                {"metal": "الذهب", "reason": "لون أصفر معدني"}
              ],
              "possible_false_indicators": ["انعكاس إضاءة قوية"],
              "suggested_field_test": "اختبر الوزن النسبي باليد مقارنة بقطعة حديد.",
              "capture_guidance": "أمِل العينة قليلاً لتقليل الانعكاس وأعد التصوير.",
              "disclaimer": "هذا تقدير أولي وليس فحصاً مخبرياً.",
              "speech": "النتيجة غير محددة بنسبة ثقة 35 بالمئة لوجود تشابه بين الذهب والبيريت. هذا التحليل تقديري وليس يقيناً.",
              "user_message": "العينة غير حاسمة وتتشابه مع البيريت."
            }
        """.trimIndent()

        val result = validator.parseAndValidate(raw)
        assertTrue(result.isSuccess)
        assertEquals(IdentifiedMetal.UNKNOWN, result.getOrThrow().metalEnum())
    }

    @Test
    fun `parseAndValidate rejects mismatched arabic_name or pricing tokens`() {
        val mismatched = """
            {
              "identified_metal": "gold",
              "arabic_name": "الحديد",
              "confidence": "high",
              "confidence_percent": 90,
              "visual_evidence": [],
              "alternative_candidates": [],
              "possible_false_indicators": [],
              "suggested_field_test": "الوزن",
              "capture_guidance": null,
              "disclaimer": "تقديري",
              "speech": "ذهب",
              "user_message": "ذهب"
            }
        """.trimIndent()
        assertTrue(validator.parseAndValidate(mismatched).isFailure)

        val priced = """
            {
              "identified_metal": "gold",
              "arabic_name": "الذهب",
              "confidence": "high",
              "confidence_percent": 85,
              "visual_evidence": ["بريق أصفر"],
              "alternative_candidates": [],
              "possible_false_indicators": [],
              "suggested_field_test": "الوزن",
              "capture_guidance": null,
              "disclaimer": "تقديري",
              "speech": "ذهب وسعر الغرام 80 دولار تقديري",
              "user_message": "عينة ذهب"
            }
        """.trimIndent()
        assertTrue(validator.parseAndValidate(priced).isFailure)
    }
}
