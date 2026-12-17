import test from 'node:test';
import assert from 'node:assert/strict';
import { validateMetalContract } from '../src/validator.js';

test('validateMetalContract accepts valid markdown-wrapped response and normalizes percent', () => {
  const input = `\`\`\`json
  {
    "identified_metal": "iron",
    "arabic_name": "الحديد",
    "confidence": "high",
    "confidence_percent": 85,
    "visual_evidence": ["بقع صدأ بنية"],
    "alternative_candidates": [],
    "possible_false_indicators": [],
    "suggested_field_test": "قرّب مغناطيساً من العينة",
    "capture_guidance": null,
    "disclaimer": "التحليل تقديري وليس يقيناً",
    "speech": "العينة على الأرجح حديد بنسبة 85% والتحليل تقديري.",
    "user_message": "تظهر آثار أكسدة حديدية."
  }
  \`\`\``;

  const out = validateMetalContract(input);
  assert.equal(out.identified_metal, 'iron');
  assert.equal(out.arabic_name, 'الحديد');
  assert.ok(out.speech.includes('بالمئة'));
  assert.ok(!out.speech.includes('%'));
});

test('validateMetalContract rejects invalid JSON and pricing mentions', () => {
  assert.throws(() => validateMetalContract('not-json'));
  assert.throws(() =>
    validateMetalContract(
      JSON.stringify({
        identified_metal: 'gold',
        arabic_name: 'الذهب',
        confidence: 'high',
        confidence_percent: 90,
        visual_evidence: [],
        alternative_candidates: [],
        possible_false_indicators: [],
        suggested_field_test: 'الوزن',
        capture_guidance: null,
        disclaimer: 'تقديري',
        speech: 'ذهب سعره 50 دولار',
        user_message: 'ذهب'
      })
    )
  );
});
