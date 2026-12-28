package vision;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.Size;

import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.RobotLog;

import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.robotcore.external.hardware.camera.controls.CameraControl;
import org.firstinspires.ftc.robotcore.internal.camera.calibration.CameraCalibration;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.VisionProcessor;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfInt;
import org.opencv.core.MatOfPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Finds pollen and nectar with a USB webcam. The SDK closes the camera when the OpMode ends. */
public class BallCamera implements VisionProcessor {

    public static final int WIDTH = 320, HEIGHT = 240;

    public static double MIN_AREA = 40;         // Pixels. Smaller spots are ignored.
    public static double MIN_ROUNDNESS = 0.6;   // How much of the circle around it the spot fills, 0 to 1.
    public static double MAX_TINT_FIX = 1.4;    // Most that one color is raised or lowered against the others.
    public static double MAX_GRAY_SATURATION = 110; // Stronger colors than this are left out of the lighting average, 0 to 255.
    public static int MIN_GRAY_PIXELS = 3000;       // With fewer than this, the lighting isn't corrected.

    // Shiny spots on pollen look almost white, so bright pixels get a looser limit. Y, Cr, Cb like in Ball.
    private static final Scalar SHINY_MIN = new Scalar(170, 120, 0), SHINY_MAX = new Scalar(255, 175, 120);
    public static double MAX_AVERAGE_CB = 104;  // A whole pollen must be at least this yellow. Lower is yellower.

    // Touching balls make one long spot, which we split into circles.
    public static double MAX_FILL = 0.95;       // Touching balls have a waist, so they fill less of their outer outline.
    public static double MIN_SPLIT_RADIUS = 6, MAX_SPLIT_RADIUS = 50; // Pixels.
    public static double MIN_SIZE_RATIO = 0.6;  // The smallest ball compared to the biggest.
    public static double MIN_COVERED = 0.8;     // How much of the spot the circles must cover.
    public static int MAX_SPLIT = 4;            // More circles than this means it's a strip, not balls.
    public static double CHECKS_PER_SEC = 20;   // The camera sends up to 100 pictures a second. We skip most.

    private final Mat gray = new Mat();
    private final Mat hsv = new Mat();
    private final Mat grayish = new Mat();
    private final Mat balanced = new Mat();
    private final Mat ycrcb = new Mat();
    private final Mat mask = new Mat();
    private final Mat shiny = new Mat();
    private final Mat spot = new Mat();
    private final Mat padded = new Mat();
    private final Mat distance = new Mat();
    private final Mat hierarchy = new Mat();
    private final Mat smallSquare = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, new org.opencv.core.Size(3, 3));
    private final Mat bigSquare = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, new org.opencv.core.Size(5, 5));
    private final Paint paint = new Paint();

    private long lastCheck;
    private long lastPicture, lastCheckTook; // Only for the BallTiming log. In nanoseconds.
    private int pictures;                    // Pictures that arrived since the last check.

    public volatile boolean checkAll; // Starts on the next picture right away, without the CHECKS_PER_SEC limit.

    // Only for the picture test in BioBuzzCameraTest.
    public volatile boolean skipChecks; // Only times the pictures and doesn't look for balls.
    public static class Stats {
        public int pictures, checks, withPollen, gaps, pictureGaps;
        public double longestGap, longestPictureGap, checkTime, slowestCheck; // Milliseconds.
    }
    private long lastCaptured;
    private Stats stats = new Stats();

    private long lastLog = System.nanoTime();
    private long checkNanos;
    private int checks;
    private volatile List<Ball> balls = new ArrayList<>();
    private VisionPortal portal;
    private volatile PictureSaver saver;

    public void start(HardwareMap hardwareMap, String webcamName) {
        start(hardwareMap, webcamName, VisionPortal.StreamFormat.YUY2);
    }

    public void start(HardwareMap hardwareMap, String webcamName, VisionPortal.StreamFormat format) {
        portal = new VisionPortal.Builder()
                .setCamera(hardwareMap.get(WebcamName.class, webcamName))
                .setCameraResolution(new Size(WIDTH, HEIGHT))
                .setStreamFormat(format)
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

    /** For the exposure and gain. Only works while the camera is streaming. */
    public <T extends CameraControl> T getControl(Class<T> type) { return portal.getCameraControl(type); }

    /** From now on, saves a few pictures a second in a new folder. */
    public void savePictures() { saver = new PictureSaver(); }

    /** What happened since the last call. */
    public synchronized Stats takeStats() {
        Stats taken = stats;
        stats = new Stats();
        return taken;
    }

    private synchronized void addPicture(double gap) {
        stats.pictures++;
        if (gap > 100) stats.pictureGaps++;
        stats.longestPictureGap = Math.max(stats.longestPictureGap, gap);
    }

    private synchronized void addCheck(double gap, double took) {
        stats.checks++;
        stats.checkTime += took;
        stats.slowestCheck = Math.max(stats.slowestCheck, took);
        if (count(Ball.Type.POLLEN) > 0) stats.withPollen++;
        if (gap > 100) stats.gaps++;
        stats.longestGap = Math.max(stats.longestGap, gap);
    }

    /** Saves the next picture as /sdcard/VisionPortal-NAME.png and logs what we think is in view. */
    public void saveSnapshot(String name) {
        portal.saveNextFrameRaw(name);
        RobotLog.ii("BallCamera", "snapshot %s, %d balls", name, balls.size());
        for (Ball ball : balls) {
            RobotLog.ii("BallCamera", "  %s x=%.0f y=%.0f radius=%.0f", ball.type, ball.x, ball.y, ball.radius);
        }
    }

    @Override
    public void init(int width, int height, CameraCalibration calibration) {}

    @Override
    public Object processFrame(Mat frame, long captureTimeNanos) {
        long now = System.nanoTime();
        long sincePicture = now - lastPicture;
        lastPicture = now;
        pictures++;
        double captured = (captureTimeNanos - lastCaptured) / 1e6;
        lastCaptured = captureTimeNanos;
        addPicture(sincePicture / 1e6);
        PictureSaver current = saver;
        if (current != null) current.add(frame);
        if (skipChecks) {
            if (sincePicture > 1e8) RobotLog.ii("BallTiming", "picture gap %.0f ms, captured %.0f ms apart", sincePicture / 1e6, captured);
            lastCheck = now;
            return balls;
        }
        if (!checkAll && now - lastCheck < 1e9 / CHECKS_PER_SEC) return balls;
        if (lastCheck != 0 && now - lastCheck > 1e8) {
            RobotLog.ii("BallTiming", "camera gap %.0f ms, %d pictures, last picture %.0f ms ago, captured %.0f ms apart, last check took %.0f ms",
                    (now - lastCheck) / 1e6, pictures, sincePicture / 1e6, captured, lastCheckTook / 1e6);
        }
        double gap = lastCheck == 0 ? 0 : (now - lastCheck) / 1e6;
        pictures = 0;
        lastCheck = now;

        correctLighting(frame);
        Imgproc.cvtColor(balanced, ycrcb, Imgproc.COLOR_RGB2YCrCb);
        Imgproc.GaussianBlur(ycrcb, ycrcb, new org.opencv.core.Size(5, 5), 0);

        List<Ball> found = new ArrayList<>();
        for (Ball.Type type : Ball.Type.values()) findBalls(type, found);
        balls = found;
        lastCheckTook = System.nanoTime() - now;
        addCheck(gap, lastCheckTook / 1e6);
        if (lastCheckTook > 6e7) RobotLog.ii("BallTiming", "slow check %.0f ms", lastCheckTook / 1e6);
        logSpeed(now);
        return found;
    }

    /** Brings dark, bright, warm or cool pictures to about the same brightness and color. */
    private void correctLighting(Mat frame) {
        // Leave out pixels that are nearly black or washed out.
        Imgproc.cvtColor(frame, gray, Imgproc.COLOR_RGB2GRAY);
        Core.inRange(gray, new Scalar(20), new Scalar(250), mask);

        // Use only grayish pixels, such as the floor, so a big colorful robot doesn't throw off the average.
        Imgproc.cvtColor(frame, hsv, Imgproc.COLOR_RGB2HSV);
        Core.inRange(hsv, new Scalar(0, 0, 0), new Scalar(180, MAX_GRAY_SATURATION, 255), grayish);
        Core.bitwise_and(mask, grayish, mask);
        if (Core.countNonZero(mask) < MIN_GRAY_PIXELS) {
            frame.copyTo(balanced);
            return;
        }
        double[] average = Core.mean(frame, mask).val;

        double brightness = Math.max(1, (average[0] + average[1] + average[2]) / 3);
        double gain = limit(130 / brightness, 0.4, 4);
        double red = gain * limit(brightness / Math.max(1, average[0]), 1 / MAX_TINT_FIX, MAX_TINT_FIX);
        double green = gain * limit(brightness / Math.max(1, average[1]), 1 / MAX_TINT_FIX, MAX_TINT_FIX);
        double blue = gain * limit(brightness / Math.max(1, average[2]), 1 / MAX_TINT_FIX, MAX_TINT_FIX);
        Core.multiply(frame, new Scalar(red, green, blue, 1), balanced);
    }

    private static double limit(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private void findBalls(Ball.Type type, List<Ball> found) {
        Core.inRange(ycrcb, type.min, type.max, mask);
        if (type == Ball.Type.POLLEN) {
            Core.inRange(ycrcb, SHINY_MIN, SHINY_MAX, shiny);
            Core.bitwise_or(mask, shiny, mask);
        }
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_OPEN, smallSquare); // Removes specks.
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_CLOSE, bigSquare);  // Fills small gaps.

        List<MatOfPoint> outlines = new ArrayList<>();
        Imgproc.findContours(mask, outlines, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);

        for (MatOfPoint outline : outlines) {
            double area = Imgproc.contourArea(outline);
            if (area >= MIN_AREA && isRightColor(type, outline)) {
                Ball ball = circleAround(type, outline);
                if (area / (Math.PI * ball.radius * ball.radius) >= MIN_ROUNDNESS) found.add(ball);
                else if (hasWaist(outline, area)) splitSpot(type, area, found);
            }
            outline.release(); // Frees the memory now instead of letting it pile up.
        }
    }

    /** Also draws the filled outline on spot, which splitSpot() uses. */
    private boolean isRightColor(Ball.Type type, MatOfPoint outline) {
        spot.create(mask.size(), CvType.CV_8U);
        spot.setTo(new Scalar(0));
        Imgproc.drawContours(spot, Collections.singletonList(outline), -1, new Scalar(255), -1);
        return type != Ball.Type.POLLEN || Core.mean(ycrcb, spot).val[2] <= MAX_AVERAGE_CB;
    }

    private static Ball circleAround(Ball.Type type, MatOfPoint outline) {
        MatOfPoint2f points = new MatOfPoint2f(outline.toArray());
        Point center = new Point();
        float[] radius = new float[1];
        Imgproc.minEnclosingCircle(points, center, radius);
        points.release();
        return new Ball(type, center.x, center.y, radius[0]);
    }

    private static boolean hasWaist(MatOfPoint outline, double area) {
        MatOfInt corners = new MatOfInt();
        Imgproc.convexHull(outline, corners);
        Point[] points = outline.toArray();
        List<Point> outer = new ArrayList<>();
        for (int corner : corners.toArray()) outer.add(points[corner]);
        MatOfPoint outerOutline = new MatOfPoint(outer.toArray(new Point[0]));
        double outerArea = Imgproc.contourArea(outerOutline);
        corners.release();
        outerOutline.release();
        return area <= MAX_FILL * outerArea;
    }

    /** Takes the biggest circle that fits in the spot, erases it, and repeats. */
    private void splitSpot(Ball.Type type, double area, List<Ball> found) {
        Core.copyMakeBorder(spot, padded, 1, 1, 1, 1, Core.BORDER_CONSTANT, new Scalar(0));
        List<Ball> split = new ArrayList<>();
        double covered = 0;
        while (true) {
            Imgproc.distanceTransform(padded, distance, Imgproc.DIST_L2, 5);
            Core.MinMaxLocResult peak = Core.minMaxLoc(distance); // The point farthest from any edge.
            double radius = peak.maxVal;
            if (radius < MIN_SPLIT_RADIUS) break;
            if (!split.isEmpty() && radius < MIN_SIZE_RATIO * split.get(0).radius) break;
            if (radius > MAX_SPLIT_RADIUS || split.size() == MAX_SPLIT) return;

            split.add(new Ball(type, peak.maxLoc.x - 1, peak.maxLoc.y - 1, radius));
            covered += Math.PI * radius * radius;
            Imgproc.circle(padded, peak.maxLoc, (int) Math.round(1.15 * radius), new Scalar(0), -1);
        }
        if (split.size() >= 2 && covered >= MIN_COVERED * area) found.addAll(split);
    }

    /** Logs how long one check takes, every 5 seconds. */
    private void logSpeed(long start) {
        checkNanos += System.nanoTime() - start;
        checks++;
        if (start - lastLog < 5e9) return;
        RobotLog.ii("BallCamera", "one check takes %.1f ms", checkNanos / 1e6 / checks);
        lastLog = start;
        checkNanos = checks = 0;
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
