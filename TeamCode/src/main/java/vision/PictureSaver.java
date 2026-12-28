package vision;

import android.graphics.Bitmap;
import android.os.Environment;
import android.os.Process;

import com.qualcomm.robotcore.util.RobotLog;

import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Saves a few pictures a second to look at after a run, without holding up the camera. */
public class PictureSaver {

    public static double PER_SEC = 5;
    public static int MAX_PICTURES = 300;             // One minute at 5 a second.
    private static final long MIN_FREE = 200_000_000; // Bytes. With less space than this, nothing is saved.

    private final File folder;
    private final Mat copy = new Mat();
    private volatile boolean saving, stopped;
    private long lastSaved;
    private int number;

    /** Each run gets a new folder, such as /sdcard/FIRST/ballpictures/20261227-223000. */
    public PictureSaver() {
        File storage = Environment.getExternalStorageDirectory();
        folder = new File(storage, "FIRST/ballpictures/" + format("yyyyMMdd-HHmmss", new Date()));
        if (storage.getUsableSpace() < MIN_FREE) stop("not enough free space");
        else if (!folder.mkdirs()) stop("can't make the folder " + folder);
        else RobotLog.ii("BallTiming", "saving pictures in %s", folder);
    }

    /** Call with every picture. Skips it if it's too soon or the last one is still being saved. */
    public void add(Mat picture) {
        long now = System.nanoTime();
        if (stopped || saving || (number > 0 && now - lastSaved < 1e9 / PER_SEC)) return;
        lastSaved = now;
        saving = true;
        picture.copyTo(copy); // The camera reuses its picture, so the other thread needs its own.
        String name = String.format(Locale.US, "%03d-%s.jpg", ++number, format("HHmmss.SSS", new Date()));
        new Thread(() -> save(name), "PictureSaver").start();
    }

    private void save(String name) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        long start = System.nanoTime();
        try {
            Scalar average = Core.mean(copy);
            Bitmap bitmap = Bitmap.createBitmap(copy.cols(), copy.rows(), Bitmap.Config.ARGB_8888);
            Utils.matToBitmap(copy, bitmap);
            try (OutputStream file = new FileOutputStream(new File(folder, name))) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, file);
            }
            bitmap.recycle();
            RobotLog.ii("BallTiming", "picture %s brightness %.0f, saved in %.0f ms", name,
                    (average.val[0] + average.val[1] + average.val[2]) / 3, (System.nanoTime() - start) / 1e6);
            if (number >= MAX_PICTURES) stop("reached " + MAX_PICTURES + " pictures");
        } catch (IOException | RuntimeException e) {
            stop("couldn't save " + name + ": " + e);
        }
        saving = false;
    }

    private void stop(String reason) {
        stopped = true;
        RobotLog.ii("BallTiming", "stopped saving pictures, %s", reason);
    }

    private static String format(String pattern, Date date) {
        return new SimpleDateFormat(pattern, Locale.US).format(date);
    }
}
