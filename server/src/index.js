import 'dotenv/config';
import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import { GoogleGenAI } from '@google/genai';
import { METAL_SYSTEM_PROMPT, buildUserPrompt } from './prompt.js';
import { validateMetalContract } from './validator.js';

const PORT = Number(process.env.PORT || 3000);
const GEMINI_MODEL = process.env.GEMINI_MODEL || 'gemini-2.5-flash';
const API_KEY = process.env.GEMINI_API_KEY;

if (!API_KEY) {
  console.error('FATAL: GEMINI_API_KEY is missing from environment variables.');
  process.exit(1);
}

const ai = new GoogleGenAI({ apiKey: API_KEY });
const app = express();

app.use(helmet());
app.use(cors());
// Hard 10MB request size limit
app.use(express.json({ limit: '10mb' }));

// Per-device / per-IP rate limiting
const identifyLimiter = rateLimit({
  windowMs: Number(process.env.RATE_LIMIT_WINDOW_MS || 60_000),
  max: Number(process.env.RATE_LIMIT_MAX_REQUESTS || 20),
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: (req) => String(req.headers['x-device-id'] || req.ip || 'unknown'),
  message: {
    error: 'RATE_LIMIT_EXCEEDED',
    message: 'تم تجاوز الحد الأقصى لعدد الطلبات. يُرجى الانتظار دقيقة ثم المحاولة مجدداً.'
  }
});

app.get('/health', (_req, res) => {
  res.json({ status: 'ok' });
});

app.post('/api/identify-metal', identifyLimiter, async (req, res) => {
  // Image and location remain strictly in-memory for this request and are never logged or saved
  const imageBase64 = typeof req.body?.imageBase64 === 'string' ? req.body.imageBase64.trim() : '';
  const mimeType = req.body?.mimeType === 'image/png' ? 'image/png' : 'image/jpeg';
  const location = req.body?.location ?? null;

  if (!imageBase64 || imageBase64.length < 100) {
    return res.status(400).json({
      error: 'INVALID_IMAGE',
      message: 'الصورة غير صالحة أو مفقودة. يُرجى إعادة التقاط العينة.'
    });
  }

  try {
    const response = await ai.models.generateContent({
      model: GEMINI_MODEL,
      contents: [
        {
          role: 'user',
          parts: [
            {
              inlineData: {
                mimeType,
                data: imageBase64
              }
            },
            {
              text: buildUserPrompt(location)
            }
          ]
        }
      ],
      config: {
        systemInstruction: METAL_SYSTEM_PROMPT,
        responseMimeType: 'application/json'
      }
    });

    const rawText = response.text ?? '';
    const validated = validateMetalContract(rawText);
    return res.status(200).json(validated);
  } catch (err) {
    // Log only non-sensitive error reason (never log API key, image bytes, or user location)
    console.error('Identification error:', err?.message || 'Unknown error');
    return res.status(502).json({
      error: 'INVALID_MODEL_RESPONSE',
      message: 'تعذر الحصول على تحليل صالح من النموذج. يُرجى المحاولة مرة أخرى.'
    });
  }
});

app.use((err, _req, res, _next) => {
  if (err?.type === 'entity.too.large') {
    return res.status(413).json({
      error: 'PAYLOAD_TOO_LARGE',
      message: 'حجم الصورة يتجاوز الحد الأقصى المسموح به (10 ميغابايت).'
    });
  }
  return res.status(500).json({
    error: 'INTERNAL_SERVER_ERROR',
    message: 'حدث خطأ داخلي في الخادم.'
  });
});

app.listen(PORT, () => {
  console.log(`Basira Metals proxy listening on port ${PORT}`);
});
