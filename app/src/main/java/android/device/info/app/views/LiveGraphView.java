package android.device.info.app.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Smooth scrolling area chart for live values in the range 0..1. */
public class LiveGraphView extends View {

    private static final int N = 48;

    private final float[] data = new float[N];
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint area = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path areaPath = new Path();
    private int color = 0xFF8B5CF6;
    private int count;
    private long lastPoint;

    public LiveGraphView(Context c) { this(c, null); }

    public LiveGraphView(Context c, AttributeSet a) {
        super(c, a);
        float d = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * d);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(1f * d);
        grid.setColor(0x1A6D28D9);
    }

    public void setColor(int c) {
        color = c;
        area.setShader(null);
        invalidate();
    }

    public void addPoint(float v) {
        v = Math.max(0f, Math.min(1f, v));
        if (count < N) {
            data[count++] = v;
        } else {
            System.arraycopy(data, 1, data, 0, N - 1);
            data[N - 1] = v;
        }
        lastPoint = System.currentTimeMillis();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        area.setShader(null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float pad = 6 * getResources().getDisplayMetrics().density;
        for (int i = 1; i < 4; i++) {
            float y = pad + (h - 2 * pad) * i / 4f;
            canvas.drawLine(0, y, w, y, grid);
        }
        if (count < 2) return;
        float step = w / (N - 1f);
        float startX = w - (count - 1) * step;
        linePath.reset();
        areaPath.reset();
        float px = 0, py = 0;
        for (int i = 0; i < count; i++) {
            float x = startX + i * step;
            float y = pad + (h - 2 * pad) * (1f - data[i]);
            if (i == 0) {
                linePath.moveTo(x, y);
                areaPath.moveTo(x, h);
                areaPath.lineTo(x, y);
            } else {
                float mx = (px + x) / 2f;
                linePath.cubicTo(mx, py, mx, y, x, y);
                areaPath.cubicTo(mx, py, mx, y, x, y);
            }
            px = x;
            py = y;
        }
        areaPath.lineTo(px, h);
        areaPath.close();
        if (area.getShader() == null) {
            area.setShader(new LinearGradient(0, 0, 0, h, (color & 0x00FFFFFF) | 0x66000000, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        }
        canvas.drawPath(areaPath, area);
        line.setColor(color);
        canvas.drawPath(linePath, line);
        // pulsing head
        float pulse = 0.5f + 0.5f * (float) Math.sin((System.currentTimeMillis() - lastPoint) / 140.0);
        float d = getResources().getDisplayMetrics().density;
        dot.setColor((color & 0x00FFFFFF) | 0x44000000);
        canvas.drawCircle(px, py, (6 + 4 * pulse) * d, dot);
        dot.setColor(0xFFFFFFFF);
        canvas.drawCircle(px, py, 4 * d, dot);
        dot.setColor(color);
        canvas.drawCircle(px, py, 2.5f * d, dot);
        postInvalidateDelayed(60);
    }
}
