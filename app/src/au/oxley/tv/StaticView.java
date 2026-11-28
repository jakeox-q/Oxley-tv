package au.oxley.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;

import java.util.Random;

/** Old-TV snow, shown while a channel tunes in. */
final class StaticView extends View {
    private static final int W = 160, H = 90;
    private final Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final int[] px = new int[W * H];
    private final Random rnd = new Random();
    private final Paint paint = new Paint();   // no filtering: keeps the chunky pixels
    private final Rect dst = new Rect();

    StaticView(Context c) { super(c); }

    @Override protected void onDraw(Canvas canvas) {
        for (int i = 0; i < px.length; i++) {
            int g = rnd.nextInt(256);
            px[i] = 0xFF000000 | (g << 16) | (g << 8) | g;
        }
        bmp.setPixels(px, 0, W, 0, 0, W, H);
        dst.set(0, 0, getWidth(), getHeight());
        canvas.drawBitmap(bmp, null, dst, paint);
        if (getVisibility() == VISIBLE) postInvalidateDelayed(50);
    }
}
