package vision;

import android.graphics.Color;

import org.opencv.core.Scalar;

/** One ball in the picture. Position and radius are in pixels. */
public class Ball {

    // Color limits are Y, Cr, Cb: brightness, redness, blueness. Same numbers as the FTC SDK's colors.
    public enum Type {
        POLLEN(Color.YELLOW, new Scalar(32, 128, 0), new Scalar(255, 170, 120)),
        RED_NECTAR(Color.RED, new Scalar(32, 176, 0), new Scalar(255, 255, 132)),
        BLUE_NECTAR(Color.BLUE, new Scalar(16, 0, 155), new Scalar(255, 127, 255));

        final int drawColor;
        final Scalar min, max;

        Type(int drawColor, Scalar min, Scalar max) {
            this.drawColor = drawColor;
            this.min = min;
            this.max = max;
        }
    }

    public final Type type;
    public final double x, y, radius;

    public Ball(Type type, double x, double y, double radius) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.radius = radius;
    }
}
