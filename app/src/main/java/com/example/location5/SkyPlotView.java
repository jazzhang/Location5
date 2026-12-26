package com.example.location5;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Choreographer;
import android.view.View;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * Polar sky plot: azimuth around the circle (0° at top / North),
 * elevation from the horizon (outer edge, 0°) to the zenith (center, 90°).
 */
public class SkyPlotView extends View {

    public static class Satellite {
        public final int constellation;
        public final float azimuth;
        public final float elevation;
        public final float cn0;
        public final boolean used;

        public Satellite(int constellation, float azimuth, float elevation, float cn0, boolean used) {
            this.constellation = constellation;
            this.azimuth = azimuth;
            this.elevation = elevation;
            this.cn0 = cn0;
            this.used = used;
        }
    }

    // Smooth heading follow: capped angular speed + exponential ease-out,
    // so quick turns move calmly and always settle exactly on the target heading.
    private static final float MAX_ROTATION_SPEED = 110f;   // degrees per second
    private static final float ROTATION_SMOOTH_RATE = 6.5f; // approach rate per second
    private static final float ROTATION_SETTLE_DELTA = 0.08f;

    private List<Satellite> satellites = new ArrayList<>();
    private float targetAzimuth = 0f;
    private float displayAzimuth = 0f;
    private boolean rotating = false;
    private long lastFrameTimeNanos = 0L;
    private final Choreographer.FrameCallback rotationFrameCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (lastFrameTimeNanos == 0L) {
                lastFrameTimeNanos = frameTimeNanos;
                Choreographer.getInstance().postFrameCallback(this);
                return;
            }
            float dt = (frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000f;
            lastFrameTimeNanos = frameTimeNanos;
            if (dt > 0.05f) dt = 0.05f;

            float delta = shortestAngleDelta(displayAzimuth, targetAzimuth);
            float absDelta = Math.abs(delta);
            if (absDelta <= ROTATION_SETTLE_DELTA) {
                displayAzimuth = targetAzimuth;
                rotating = false;
                lastFrameTimeNanos = 0L;
                invalidate();
                return;
            }
            float step = Math.min(MAX_ROTATION_SPEED * dt,
                    absDelta * Math.min(1f, ROTATION_SMOOTH_RATE * dt));
            displayAzimuth = normalizeAngle(displayAzimuth + Math.copySign(step, delta));
            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private static float normalizeAngle(float degrees) {
        float a = degrees % 360f;
        return a < 0f ? a + 360f : a;
    }

    private static float shortestAngleDelta(float from, float to) {
        float d = (to - from + 180f) % 360f;
        if (d < 0f) d += 360f;
        return d - 180f;
    }

    private Bitmap ringBitmap;
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dialPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wedgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wedgeStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dirPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cn0Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint northPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    public SkyPlotView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        init();
    }

    public SkyPlotView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        init();
    }

    public SkyPlotView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;
        init();
    }

    private void init() {
        ringBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.sky_sat);

        bgPaint.setColor(Color.rgb(26, 26, 26));

        gridPaint.setColor(Color.rgb(0, 165, 0));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1.1f * density);

        tickPaint.setColor(Color.rgb(190, 190, 190));
        tickPaint.setStrokeWidth(1.4f * density);

        dialPaint.setColor(Color.rgb(90, 90, 90));
        dialPaint.setStyle(Paint.Style.STROKE);
        dialPaint.setStrokeWidth(0.8f * density);

        wedgePaint.setColor(Color.rgb(72, 72, 72));
        wedgePaint.setStyle(Paint.Style.FILL);

        wedgeStrokePaint.setColor(Color.rgb(150, 30, 30));
        wedgeStrokePaint.setStyle(Paint.Style.STROKE);
        wedgeStrokePaint.setStrokeWidth(1.0f * density);
        wedgeStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        labelPaint.setColor(Color.WHITE);
        labelPaint.setTypeface(Typeface.DEFAULT_BOLD);
        labelPaint.setTextSize(10.5f * density);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        dirPaint.setColor(Color.WHITE);
        dirPaint.setTypeface(Typeface.DEFAULT_BOLD);
        dirPaint.setTextSize(11f * density);
        dirPaint.setTextAlign(Paint.Align.CENTER);

        northPaint.setColor(Color.rgb(230, 30, 30));
        northPaint.setStyle(Paint.Style.FILL);

        cn0Paint.setColor(Color.rgb(0, 255, 0));
        cn0Paint.setTypeface(Typeface.DEFAULT_BOLD);
        cn0Paint.setTextSize(13f * density);
        cn0Paint.setTextAlign(Paint.Align.LEFT);
    }

    public void setSatellites(List<Satellite> sats) {
        satellites = new ArrayList<>(sats);
        invalidate();
    }

    public void setAzimuth(float degrees) {
        targetAzimuth = normalizeAngle(degrees);
        if (!rotating) {
            rotating = true;
            lastFrameTimeNanos = 0L;
            Choreographer.getInstance().postFrameCallback(rotationFrameCallback);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (rotating) {
            Choreographer.getInstance().removeFrameCallback(rotationFrameCallback);
            rotating = false;
            lastFrameTimeNanos = 0L;
        }
    }

    public static int flagRes(int constellation) {
        switch (constellation) {
            case 1: return R.mipmap.satellite_us;   // GPS
            case 2: return R.mipmap.satellite_sbas; // SBAS
            case 3: return R.mipmap.satellite_ru;   // GLONASS
            case 4: return R.mipmap.satellite_jp;   // QZSS
            case 5: return R.mipmap.satellite_cn;   // BeiDou
            case 6: return R.mipmap.satellite_eu;   // Galileo
            case 7: return R.mipmap.satellite_in;   // IRNSS
            default: return R.mipmap.satellite_xx;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float pad = 2 * density;
        float diameter = Math.min(w, h) - pad * 2;
        if (diameter <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        float outerR = diameter / 2f;
        // Inner dial is slightly shrunk so a thin black gap separates it from the silver bezel
        float dialK = 0.97f;
        float plotR = outerR * 0.72f * dialK;

        canvas.drawCircle(cx, cy, outerR, bgPaint);

        if (ringBitmap != null) {
            Rect dst = new Rect((int) (cx - outerR), (int) (cy - outerR),
                    (int) (cx + outerR), (int) (cy + outerR));
            canvas.drawBitmap(ringBitmap, null, dst, null);
        }

        // Rotate the dial and satellites opposite to device heading so N points to true north
        canvas.save();
        canvas.rotate(-displayAzimuth, cx, cy);

        // Full 360° clock-style azimuth tick ring INSIDE the silver bezel:
        // fine ticks every 2°, long ticks every 10°, bold labels every 10° (no zero padding).
        float tickOuterR = outerR * dialK * 0.885f;
        canvas.drawCircle(cx, cy, tickOuterR, dialPaint);
        for (int deg = 0; deg < 360; deg += 2) {
            double rad = Math.toRadians(deg);
            float sin = (float) Math.sin(rad);
            float cos = (float) Math.cos(rad);
            float r1 = outerR * dialK * (deg % 30 == 0 ? 0.825f : (deg % 10 == 0 ? 0.842f : 0.862f));
            canvas.drawLine(cx + r1 * sin, cy - r1 * cos,
                    cx + tickOuterR * sin, cy - tickOuterR * cos, tickPaint);
            if (deg % 10 == 0 && deg % 90 != 0) {
                float lr = outerR * dialK * 0.775f;
                canvas.save();
                canvas.translate(cx + lr * sin, cy - lr * cos);
                canvas.rotate(deg);
                canvas.drawText(String.valueOf(deg), 0, 3.6f * density, labelPaint);
                canvas.restore();
            }
        }

        String[] dirs = {"N", "E", "S", "W"};
        for (int i = 0; i < dirs.length; i++) {
            canvas.save();
            canvas.rotate(i * 90, cx, cy);
            // Wide base toward the center, sharp apex pointing outward at the tick ring (as in the reference)
            float baseR = outerR * dialK * 0.745f;
            float tipR = outerR * dialK * 0.825f;
            float halfW = outerR * dialK * 0.042f;
            Path wedge = new Path();
            wedge.moveTo(cx - halfW, cy - baseR);
            wedge.lineTo(cx + halfW, cy - baseR);
            wedge.lineTo(cx, cy - tipR);
            wedge.close();
            canvas.drawPath(wedge, wedgePaint);
            canvas.drawPath(wedge, wedgeStrokePaint);
            canvas.drawText(dirs[i], cx, cy - outerR * dialK * 0.778f + 3.5f * density, dirPaint);
            canvas.restore();
        }

        // Red north marker on the rotating dial (matches the large red arrow in the reference)
        float northR = outerR * dialK * 0.875f;
        Path northArrow = new Path();
        northArrow.moveTo(cx, cy - northR - 6 * density);
        northArrow.lineTo(cx - 6 * density, cy - northR + 4 * density);
        northArrow.lineTo(cx + 6 * density, cy - northR + 4 * density);
        northArrow.close();
        canvas.drawPath(northArrow, northPaint);

        // Elevation rings (30°, 60° and horizon 0°) and azimuth spokes
        for (int i = 1; i <= 3; i++) {
            canvas.drawCircle(cx, cy, plotR * i / 3f, gridPaint);
        }
        for (int deg = 0; deg < 360; deg += 60) {
            double rad = Math.toRadians(deg);
            canvas.drawLine(cx, cy,
                    cx + plotR * (float) Math.sin(rad),
                    cy - plotR * (float) Math.cos(rad), gridPaint);
        }

        // Satellites
        int flagSize = (int) (13 * density);
        for (Satellite s : satellites) {
            float el = Math.max(0f, Math.min(90f, s.elevation));
            float r = plotR * (90f - el) / 90f;
            double rad = Math.toRadians(s.azimuth);
            float x = cx + r * (float) Math.sin(rad);
            float y = cy - r * (float) Math.cos(rad);

            Drawable flag = ContextCompat.getDrawable(getContext(), flagRes(s.constellation));
            if (flag != null) {
                flag.setBounds((int) (x - flagSize / 2f), (int) (y - flagSize / 2f),
                        (int) (x + flagSize / 2f), (int) (y + flagSize / 2f));
                flag.draw(canvas);
            }
            canvas.drawText(String.format("%.0f", s.cn0),
                    x + flagSize / 2f + 2 * density, y + 4.5f * density, cn0Paint);
        }
        canvas.restore();
    }
}
