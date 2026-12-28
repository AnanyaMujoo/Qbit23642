package vision;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.Size;

import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.robotcore.internal.camera.calibration.CameraCalibration;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.VisionProcessor;
import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;

/** Finds pollen and nectar with a USB webcam. The SDK closes the camera when the OpMode ends. */
public class BallCamera implements VisionProcessor {

    public static final int WIDTH = 320, HEIGHT = 240;

    public static double MIN_AREA = 40;         // Pixels. Smaller spots are ignored.
    public static double MIN_CIRCULARITY = 0.6; // 1 is a perfect circle.
    public static double CHECKS_PER_SEC = 20;   // The camera sends up to 100 pictures a second. We skip most.

    private final Mat ycrcb = new Mat();
    private final Mat mask = new Mat();
    private final Mat hierarchy = new Mat();
    private final Mat kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, new org.opencv.core.Size(3, 3));
    private final Paint paint = new Paint();

    private long lastCheck;
    private volatile List<Ball> balls = new ArrayList<>();
    private VisionPortal portal;

    public void start(HardwareMap hardwareMap, String webcamName) {
        portal = new VisionPortal.Builder()
                .setCamera(hardwareMap.get(WebcamName.class, webcamName))
                .setCameraResolution(new Size(WIDTH, HEIGHT))
                .setStreamFormat(VisionPortal.StreamFormat.YUY2)
                .addProcessor(this)
                .build();
    }

    /** The balls in the latest picture. Every checked picture gives a new list. */
    public List<Ball> getBalls() { return balls; }

    public int count(Ball.Type type) {
        int count = 0;
        for (Ball ball : balls) if (ball.type == type) count++;
        return count;
    }

    public VisionPortal.CameraState getState() { return portal.getCameraState(); }

    @Override
    public void init(int width, int height, CameraCalibration calibration) {}

    @Override
    public Object processFrame(Mat frame, long captureTimeNanos) {
        long now = System.nanoTime();
        if (now - lastCheck < 1e9 / CHECKS_PER_SEC) return balls;
        lastCheck = now;

        Imgproc.cvtColor(frame, ycrcb, Imgproc.COLOR_RGB2YCrCb);
        Imgproc.GaussianBlur(ycrcb, ycrcb, new org.opencv.core.Size(5, 5), 0);

        List<Ball> found = new ArrayList<>();
        for (Ball.Type type : Ball.Type.values()) findBalls(type, found);
        balls = found;
        return found;
    }

    private void findBalls(Ball.Type type, List<Ball> found) {
        Core.inRange(ycrcb, type.min, type.max, mask);
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_OPEN, kernel); // Removes specks.

        List<MatOfPoint> outlines = new ArrayList<>();
        Imgproc.findContours(mask, outlines, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);

        for (MatOfPoint outline : outlines) {
            double area = Imgproc.contourArea(outline);
            if (area >= MIN_AREA) {
                MatOfPoint2f points = new MatOfPoint2f(outline.toArray());
                double length = Imgproc.arcLength(points, true);
                if (4 * Math.PI * area / (length * length) >= MIN_CIRCULARITY) {
                    Point center = new Point();
                    float[] radius = new float[1];
                    Imgproc.minEnclosingCircle(points, center, radius);
                    found.add(new Ball(type, center.x, center.y, radius[0]));
                }
                points.release();
            }
            outline.release(); // Frees the memory now instead of letting it pile up.
        }
    }

    /** Circles each ball in its own color on the camera stream. */
    @Override
    public void onDrawFrame(Canvas canvas, int onscreenWidth, int onscreenHeight,
                            float scaleBmpPxToCanvasPx, float scaleCanvasDensity, Object userContext) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4 * scaleCanvasDensity);
        for (Ball ball : (List<Ball>) userContext) {
            paint.setColor(ball.type.drawColor);
            canvas.drawCircle((float) ball.x * scaleBmpPxToCanvasPx, (float) ball.y * scaleBmpPxToCanvasPx,
                    (float) ball.radius * scaleBmpPxToCanvasPx, paint);
        }
    }
}
