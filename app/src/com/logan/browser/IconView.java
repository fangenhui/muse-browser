package com.logan.browser;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Uniform line icons drawn on a 24x24 grid so every icon is the same visual size. */
public class IconView extends View {
    String type;
    int color;
    public IconView(Context c, String type, int color) {
        super(c); this.type = type; this.color = color;
    }
    public void setColor(int c) { color = c; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float s = Math.min(getWidth(), getHeight()) / 24f;
        float ox = (getWidth() - 24 * s) / 2f, oy = (getHeight() - 24 * s) / 2f;
        canvas.translate(ox, oy); canvas.scale(s, s);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.7f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        Path path = new Path();
        switch (type) {
            case "moon": {
                Path crescent = new Path();
                crescent.setFillType(Path.FillType.EVEN_ODD);
                crescent.addCircle(11.5f, 12, 8.5f, Path.Direction.CW);
                crescent.addCircle(16.5f, 9, 7.5f, Path.Direction.CW);
                Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(color);
                canvas.drawPath(crescent, fill);
                break;
            }
            case "sun":
                canvas.drawCircle(12, 12, 4.6f, p);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    canvas.drawLine(12 + (float) Math.cos(a) * 7.2f, 12 + (float) Math.sin(a) * 7.2f,
                            12 + (float) Math.cos(a) * 9.6f, 12 + (float) Math.sin(a) * 9.6f, p);
                }
                break;
            case "fullscreen":
                path.moveTo(4, 9); path.lineTo(4, 4); path.lineTo(9, 4);
                path.moveTo(15, 4); path.lineTo(20, 4); path.lineTo(20, 9);
                path.moveTo(20, 15); path.lineTo(20, 20); path.lineTo(15, 20);
                path.moveTo(9, 20); path.lineTo(4, 20); path.lineTo(4, 15);
                canvas.drawPath(path, p); break;
            case "star": case "starplus":
                canvas.drawPath(starPath(12, 12, 8.5f, 3.6f), p);
                if (type.equals("starplus")) {
                    canvas.drawLine(18.5f, 3.5f, 18.5f, 8.5f, p);
                    canvas.drawLine(16, 6, 21, 6, p);
                }
                break;
            case "clock":
                canvas.drawCircle(12, 12, 8.5f, p);
                canvas.drawLine(12, 7.5f, 12, 12, p);
                canvas.drawLine(12, 12, 15.5f, 14, p); break;
            case "download":
                canvas.drawLine(12, 4, 12, 15, p);
                path.moveTo(6.5f, 10); path.lineTo(12, 15.5f); path.lineTo(17.5f, 10);
                canvas.drawPath(path, p);
                canvas.drawLine(4.5f, 19.5f, 19.5f, 19.5f, p); break;
            case "incognito":
                canvas.drawCircle(7, 14, 3.6f, p);
                canvas.drawCircle(17, 14, 3.6f, p);
                canvas.drawLine(10.6f, 13, 13.4f, 13, p);
                path.moveTo(3.4f, 13); path.lineTo(4.5f, 7); path.lineTo(19.5f, 7); path.lineTo(20.6f, 13);
                canvas.drawPath(path, p); break;
            case "share":
                canvas.drawCircle(6, 12, 3, p);
                canvas.drawCircle(17.5f, 5.5f, 3, p);
                canvas.drawCircle(17.5f, 18.5f, 3, p);
                canvas.drawLine(8.7f, 10.6f, 14.8f, 7, p);
                canvas.drawLine(8.7f, 13.4f, 14.8f, 17, p); break;
            case "monitor":
                canvas.drawRoundRect(new RectF(3.5f, 5, 20.5f, 16), 1.5f, 1.5f, p);
                canvas.drawLine(12, 16, 12, 19.5f, p);
                canvas.drawLine(8, 20.5f, 16, 20.5f, p); break;
            case "toolbox":
                canvas.drawRoundRect(new RectF(3.5f, 8, 20.5f, 19.5f), 2, 2, p);
                path.moveTo(8.5f, 8); path.lineTo(8.5f, 5.5f);
                path.arcTo(new RectF(8.5f, 3.5f, 15.5f, 8), 180, 180, false);
                path.lineTo(15.5f, 8);
                canvas.drawPath(path, p);
                canvas.drawLine(3.5f, 13, 20.5f, 13, p); break;
            case "gear":
                canvas.drawCircle(12, 12, 6.2f, p);
                canvas.drawCircle(12, 12, 2.6f, p);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    canvas.drawLine(12 + (float) Math.cos(a) * 6.2f, 12 + (float) Math.sin(a) * 6.2f,
                            12 + (float) Math.cos(a) * 8.8f, 12 + (float) Math.sin(a) * 8.8f, p);
                }
                break;
            case "search":
                canvas.drawCircle(10.5f, 10.5f, 6.5f, p);
                canvas.drawLine(15.5f, 15.5f, 20.5f, 20.5f, p); break;
            case "back":
                path.moveTo(15.5f, 3.5f); path.lineTo(8.5f, 12); path.lineTo(15.5f, 20.5f);
                canvas.drawPath(path, p); break;
            case "forward":
                path.moveTo(8.5f, 3.5f); path.lineTo(15.5f, 12); path.lineTo(8.5f, 20.5f);
                canvas.drawPath(path, p); break;
            case "home":
                canvas.drawCircle(12, 12, 8.2f, p); break;
            case "menu":
                canvas.drawLine(3.8f, 6.5f, 20.2f, 6.5f, p);
                canvas.drawLine(3.8f, 12, 20.2f, 12, p);
                canvas.drawLine(3.8f, 17.5f, 20.2f, 17.5f, p); break;
            case "reload": {
                Paint thick = new Paint(Paint.ANTI_ALIAS_FLAG);
                thick.setStyle(Paint.Style.STROKE);
                thick.setStrokeWidth(1.9f);
                thick.setStrokeCap(Paint.Cap.BUTT);
                thick.setColor(color);
                canvas.drawArc(new RectF(5.2f, 5.2f, 18.8f, 18.8f), 190, 140, false, thick);
                canvas.drawArc(new RectF(5.2f, 5.2f, 18.8f, 18.8f), 10, 140, false, thick);
                Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(color);
                Path a1 = new Path();
                a1.moveTo(20.6f, 4.6f); a1.lineTo(20.6f, 11.4f); a1.lineTo(15.2f, 8.2f); a1.close();
                canvas.drawPath(a1, fill);
                Path a2 = new Path();
                a2.moveTo(3.4f, 19.4f); a2.lineTo(3.4f, 12.6f); a2.lineTo(8.8f, 15.8f); a2.close();
                canvas.drawPath(a2, fill);
                break;
            }
            case "chevdown":
                path.moveTo(5, 9); path.lineTo(12, 16); path.lineTo(19, 9);
                canvas.drawPath(path, p); break;
            case "arrowleft":
                canvas.drawCircle(12, 12, 9.5f, p);
                path.moveTo(14.5f, 7.5f); path.lineTo(9.5f, 12); path.lineTo(14.5f, 16.5f);
                canvas.drawPath(path, p); break;
            case "folder":
                path.moveTo(3.5f, 19.5f); path.lineTo(3.5f, 6);
                path.lineTo(9.5f, 6); path.lineTo(11.5f, 8.5f);
                path.lineTo(20.5f, 8.5f); path.lineTo(20.5f, 19.5f);
                path.close();
                canvas.drawPath(path, p); break;
            default:
                canvas.drawCircle(12, 12, 8, p);
        }
    }
    Path starPath(float cx, float cy, float r, float ir) {
        Path path = new Path();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rad = i % 2 == 0 ? r : ir;
            float x = cx + (float) Math.cos(a) * rad;
            float y = cy + (float) Math.sin(a) * rad;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        return path;
    }
}
