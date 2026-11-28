package com.example.biometry;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

public class EcgTemplateView extends View {

    private float[] template;
    private float[] comparisonTemplate;

    private final Paint referencePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint comparisonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path referencePath = new Path();
    private final Path comparisonPath = new Path();

    public EcgTemplateView(Context context) {
        super(context);
        init();
    }

    public EcgTemplateView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        referencePaint.setColor(Color.parseColor("#D32F2F")); // Wzorzec: czerwony
        referencePaint.setStyle(Paint.Style.STROKE);
        referencePaint.setStrokeWidth(5f);
        referencePaint.setStrokeJoin(Paint.Join.ROUND);
        referencePaint.setStrokeCap(Paint.Cap.ROUND);

        comparisonPaint.setColor(Color.parseColor("#1976D2")); // Weryfikowany: niebieski
        comparisonPaint.setStyle(Paint.Style.STROKE);
        comparisonPaint.setStrokeWidth(5f);
        comparisonPaint.setStrokeJoin(Paint.Join.ROUND);
        comparisonPaint.setStrokeCap(Paint.Cap.ROUND);

        axisPaint.setColor(Color.parseColor("#E0E0E0"));
        axisPaint.setStyle(Paint.Style.STROKE);
        axisPaint.setStrokeWidth(2f);
    }

    public void setTemplate(float[] samples) {
        this.template = samples;
        this.comparisonTemplate = null;
        invalidate();
    }

    public void setComparisonTemplates(float[] referenceSamples, float[] verifiedSamples) {
        this.template = referenceSamples;
        this.comparisonTemplate = verifiedSamples;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean hasRef = template != null && template.length >= 2;
        boolean hasComp = comparisonTemplate != null && comparisonTemplate.length >= 2;
        if (!hasRef && !hasComp) {
            return;
        }

        int width = getWidth();
        int height = getHeight();
        int padX = 24;
        int padY = 24;
        int drawW = Math.max(1, width - 2 * padX);
        int drawH = Math.max(1, height - 2 * padY);

        float minVal = Float.POSITIVE_INFINITY;
        float maxVal = Float.NEGATIVE_INFINITY;

        if (hasRef) {
            for (float v : template) {
                if (v < minVal) minVal = v;
                if (v > maxVal) maxVal = v;
            }
        }
        if (hasComp) {
            for (float v : comparisonTemplate) {
                if (v < minVal) minVal = v;
                if (v > maxVal) maxVal = v;
            }
        }

        float span = maxVal - minVal;
        if (span < 1e-6f) {
            span = 1f;
        }

        float zeroNorm = (0f - minVal) / span;
        float zeroY = padY + drawH - zeroNorm * drawH;
        canvas.drawLine(padX, zeroY, width - padX, zeroY, axisPaint);

        if (hasRef) {
            buildPath(template, minVal, span, padX, padY, drawW, drawH, referencePath);
            canvas.drawPath(referencePath, referencePaint);
        }
        if (hasComp) {
            buildPath(comparisonTemplate, minVal, span, padX, padY, drawW, drawH, comparisonPath);
            canvas.drawPath(comparisonPath, comparisonPaint);
        }
    }

    private void buildPath(
            float[] samples,
            float minVal,
            float span,
            int padX,
            int padY,
            int drawW,
            int drawH,
            Path outPath
    ) {
        outPath.reset();
        for (int i = 0; i < samples.length; i++) {
            float x = padX + ((float) i / (samples.length - 1)) * drawW;
            float normY = (samples[i] - minVal) / span;
            float y = padY + drawH - normY * drawH;
            if (i == 0) {
                outPath.moveTo(x, y);
            } else {
                outPath.lineTo(x, y);
            }
        }
    }
}