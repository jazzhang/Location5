package com.example.location5;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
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

    private List<Satellite> satellites = new ArrayList<>();
    private Bitmap ringBitmap;
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dirPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cn0Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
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

        bgPaint.setColor(Color.rgb(24, 24, 24));

        gridPaint.setColor(Color.rgb(0, 165, 0));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1.1f * density);

        tickPaint.setColor(Color.rgb(210, 210, 210));
        tickPaint.setStrokeWidth(1.0f * density);

        labelPaint.setColor(Color.rgb(225, 225, 225));
        labelPaint.setTextSize(10f * density);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        dirPaint.setColor(Color.WHITE);
        dirPaint.setTypeface(Typeface.DEFAULT_BOLD);
        dirPaint.setTextSize(13f * density);
        dirPaint.setTextAlign(Paint.Align.CENTER);

        cn0Paint.setColor(Color.rgb(0, 255, 0));
        cn0Paint.setTypeface(Typeface.DEFAULT_BOLD);
        cn0Paint.setTextSize(13f * density);
        cn0Paint.setTextAlign(Paint.Align.LEFT);
    }

    public void setSatellites(List<Satellite> sats) {
        satellites = new ArrayList<>(sats);
        invalidate();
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

        float pad = 18 * density;
        float diameter = Math.min(w, h) - pad * 2;
        if (diameter <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        float outerR = diameter / 2f;
        float plotR = outerR * 0.80f;

        canvas.drawColor(Color.rgb(18, 18, 18));
        canvas.drawCircle(cx, cy, outerR, bgPaint);

        if (ringBitmap != null) {
            Rect dst = new Rect((int) (cx - outerR), (int) (cy - outerR),
                    (int) (cx + outerR), (int) (cy + outerR));
            canvas.drawBitmap(ringBitmap, null, dst, null);
        }

        // Azimuth ticks and labels around the outer ring
        for (int deg = 0; deg < 360; deg += 10) {
            double rad = Math.toRadians(deg);
            float sin = (float) Math.sin(rad);
            float cos = (float) Math.cos(rad);
            boolean major = (deg % 30 == 0);
            float r1 = outerR * (major ? 0.89f : 0.93f);
            float r2 = outerR * 0.97f;
            canvas.drawLine(cx + r1 * sin, cy - r1 * cos,
                    cx + r2 * sin, cy - r2 * cos, tickPaint);
            if (major && deg % 90 != 0) {
                float lr = outerR * 0.83f;
                canvas.save();
                canvas.translate(cx + lr * sin, cy - lr * cos);
                canvas.rotate(deg);
                canvas.drawText(String.format("%03d", deg), 0, 3.5f * density, labelPaint);
                canvas.restore();
            }
        }

        String[] dirs = {"N", "E", "S", "W"};
        for (int i = 0; i < 4; i++) {
            double rad = Math.toRadians(i * 90);
            float lr = outerR * 0.83f;
            canvas.drawText(dirs[i],
                    cx + lr * (float) Math.sin(rad),
                    cy - lr * (float) Math.cos(rad) + 4.5f * density,
                    dirPaint);
        }

        // Elevation rings (30°, 60° and horizon 0°) and azimuth spokes
        for (int i = 1; i <= 3; i++) {
            canvas.drawCircle(cx, cy, plotR * i / 3f, gridPaint);
        }
        for (int deg = 0; deg < 360; deg += 30) {
            double rad = Math.toRadians(deg);
            canvas.drawLine(cx, cy,
                    cx + plotR * (float) Math.sin(rad),
                    cy - plotR * (float) Math.cos(rad), gridPaint);
        }

        // Satellites
        int flagSize = (int) (20 * density);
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
    }
}
