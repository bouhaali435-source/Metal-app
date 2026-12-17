const METAL_MAP = {
  gold: 'الذهب',
  copper: 'النحاس',
  iron: 'الحديد',
  other: 'أخرى',
  unknown: 'غير محدد'
};

const CONFIDENCE_VALUES = new Set(['high', 'medium', 'low']);
const FORBIDDEN_PRICE_TOKENS = ['$', '€', '£', 'دولار', 'ريال', 'درهم', 'دينار', 'يورو', 'سعر الغرام', 'سعر الجرام'];

export function stripMarkdownFences(rawText) {
  const trimmed = String(rawText ?? '').trim();
  if (!trimmed.startsWith('```')) return trimmed;
  const lines = trimmed.split('\n');
  const withoutFirst = lines[0]?.trim().startsWith('```') ? lines.slice(1) : lines;
  const withoutLast =
    withoutFirst.length > 0 && withoutFirst[withoutFirst.length - 1].trim() === '```'
      ? withoutFirst.slice(0, -1)
      : withoutFirst;
  return withoutLast.join('\n').trim();
}

export function validateMetalContract(rawText) {
  const cleaned = stripMarkdownFences(rawText);
  if (!cleaned) {
    throw new Error('Empty model response');
  }

  let parsed;
  try {
    parsed = JSON.parse(cleaned);
  } catch {
    throw new Error('Invalid JSON syntax');
  }

  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    throw new Error('Response root must be an object');
  }

  const requiredKeys = [
    'identified_metal',
    'arabic_name',
    'confidence',
    'confidence_percent',
    'visual_evidence',
    'alternative_candidates',
    'possible_false_indicators',
    'suggested_field_test',
    'capture_guidance',
    'disclaimer',
    'speech',
    'user_message'
  ];

  for (const key of requiredKeys) {
    if (!(key in parsed)) {
      throw new Error(`Missing required field: ${key}`);
    }
  }

  const expectedArabic = METAL_MAP[parsed.identified_metal];
  if (!expectedArabic) {
    throw new Error(`Invalid identified_metal: ${parsed.identified_metal}`);
  }
  if (String(parsed.arabic_name).trim() !== expectedArabic) {
    throw new Error('arabic_name mismatch');
  }
  if (!CONFIDENCE_VALUES.has(parsed.confidence)) {
    throw new Error(`Invalid confidence: ${parsed.confidence}`);
  }
  if (
    typeof parsed.confidence_percent !== 'number' ||
    !Number.isInteger(parsed.confidence_percent) ||
    parsed.confidence_percent < 0 ||
    parsed.confidence_percent > 100
  ) {
    throw new Error('confidence_percent must be an integer between 0 and 100');
  }

  if (
    !Array.isArray(parsed.visual_evidence) ||
    !Array.isArray(parsed.alternative_candidates) ||
    !Array.isArray(parsed.possible_false_indicators)
  ) {
    throw new Error('Array fields must be arrays');
  }

  for (const alt of parsed.alternative_candidates) {
    if (!alt || typeof alt.metal !== 'string' || typeof alt.reason !== 'string') {
      throw new Error('Invalid alternative_candidates item');
    }
  }

  if (typeof parsed.speech !== 'string' || !parsed.speech.trim()) {
    throw new Error('speech must be a non-empty string');
  }
  if (typeof parsed.user_message !== 'string' || !parsed.user_message.trim()) {
    throw new Error('user_message must be a non-empty string');
  }

  const normalizedSpeech = parsed.speech.replace(/%/g, ' بالمئة').replace(/[*_`#~]/g, ' ').replace(/\s+/g, ' ').trim();
  const combinedText = `${normalizedSpeech} ${parsed.user_message}`;
  if (FORBIDDEN_PRICE_TOKENS.some((tok) => combinedText.includes(tok))) {
    throw new Error('Price or currency token detected');
  }

  return {
    identified_metal: parsed.identified_metal,
    arabic_name: expectedArabic,
    confidence: parsed.confidence,
    confidence_percent: parsed.confidence_percent,
    visual_evidence: parsed.visual_evidence.map((s) => String(s).trim()).filter(Boolean),
    alternative_candidates: parsed.alternative_candidates.map((c) => ({
      metal: c.metal.trim(),
      reason: c.reason.trim()
    })),
    possible_false_indicators: parsed.possible_false_indicators.map((s) => String(s).trim()).filter(Boolean),
    suggested_field_test: String(parsed.suggested_field_test ?? '').trim(),
    capture_guidance:
      parsed.capture_guidance === null || parsed.capture_guidance === 'null'
        ? null
        : String(parsed.capture_guidance).trim() || null,
    disclaimer:
      String(parsed.disclaimer ?? '').trim() ||
      'هذا التحليل تقديري فقط وليس يقيناً ولا يصلح للبيع أو الشراء أو التقييم المالي.',
    speech: normalizedSpeech,
    user_message: parsed.user_message.trim()
  };
}
