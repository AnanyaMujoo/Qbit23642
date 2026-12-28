package teleop.opmodes;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.util.RobotLog;

import org.firstinspires.ftc.robotcore.external.hardware.camera.controls.ExposureControl;
import org.firstinspires.ftc.vision.VisionPortal.CameraState;
import org.firstinspires.ftc.vision.VisionPortal.StreamFormat;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

import vision.Ball;
import vision.BallCamera;
import vision.BallCounter;

/**
 * Shows how many pollen and nectar the camera sees, and counts balls that leave through the bottom
 * of the picture. Doesn't use any motors, so it's safe to move balls by hand. A sets the count to 0.
 *
 * Temporary: uses the MJPEG picture format. After Play it runs 3 steps of 8 seconds, to see if the
 * pictures still pause, and logs the results under BallTiming. Keep everything still until it says Done.
 */
@TeleOp(name = "BioBuzz Camera Test", group = "Qbit")
public class BioBuzzCameraTest extends OpMode {

    private static final String[] NAMES = {"mjpeg", "mjpeg-nocheck", "mjpeg-checkall"};

    // Seconds from the start of a step. Snapshots come after measuring, because saving them could cause gaps.
    private static final double MEASURE = 1, SNAPSHOT_1 = 7, SNAPSHOT_2 = 7.5, END = 8;
    private static final double TIMEOUT = 10; // Seconds to wait for the camera to open.

    private BallCamera camera;
    private BallCounter counter;

    private enum Phase { OPENING, MEASURING, FINISHED }
    private Phase phase;
    private double phaseStart;
    private int step, part;
    private long startMillis;
    private long[] processorStart;
    private String message;

    // The SDK makes a new OpMode for every Init, and closes the camera on Stop.
    @Override
    public void init() {
        counter = new BallCounter();
        camera = new BallCamera();
        camera.start(hardwareMap, "Webcam 1", StreamFormat.MJPEG);
    }

    @Override
    public void init_loop() { showBalls(); }

    @Override
    public void start() {
        startMillis = System.currentTimeMillis();
        step = 0;
        message = "Waiting for the camera";
        startPhase(Phase.OPENING);
    }

    @Override
    public void loop() {
        try {
            runTest();
        } catch (RuntimeException e) {
            RobotLog.ee("BallTiming", e, "MJPEG test failed at " + NAMES[step]);
            finish("Stopped at " + NAMES[step] + ", camera problem: " + e);
        }
        telemetry.addData("MJPEG test", message);
        showBalls();
    }

    private void runTest() {
        double time = getRuntime() - phaseStart;
        if (phase == Phase.MEASURING) {
            measure(time);
        } else if (phase == Phase.OPENING) {
            if (camera.getState() == CameraState.STREAMING) {
                useAutomaticExposure();
                startStep();
            } else if (camera.getState() == CameraState.ERROR || time > TIMEOUT) {
                finish("Stopped, the camera didn't open in MJPEG, state " + camera.getState());
            }
        }
    }

    private void startStep() {
        camera.skipChecks = NAMES[step].endsWith("nocheck");
        camera.checkAll = NAMES[step].endsWith("checkall");
        part = 0;
        message = "Step " + (step + 1) + " of " + NAMES.length + ": " + NAMES[step] + ". Keep still.";
        log("start " + NAMES[step]);
        startPhase(Phase.MEASURING);
    }

    private void measure(double time) {
        if (part == 0 && time >= MEASURE) {
            camera.takeStats(); // Leaves out the first second.
            processorStart = readProcessor();
            part++;
        } else if (part == 1 && time >= SNAPSHOT_1) {
            BallCamera.Stats stats = camera.takeStats();
            log(String.format("step %s: %.1f pictures/s, %d picture gaps, longest %.0f ms, %d check gaps, longest %.0f ms, "
                            + "check %.1f ms, slowest %.0f ms, pollen in %d of %d checks, processor %s, %.1f s",
                    NAMES[step], stats.pictures / (time - MEASURE), stats.pictureGaps, stats.longestPictureGap,
                    stats.gaps, stats.longestGap, stats.checkTime / Math.max(1, stats.checks), stats.slowestCheck,
                    stats.withPollen, stats.checks, processorLoad(processorStart, readProcessor()), time - MEASURE));
            saveSnapshot(1);
            part++;
        } else if (part == 2 && time >= SNAPSHOT_2) {
            saveSnapshot(2);
            part++;
        } else if (part == 3 && time >= END) {
            if (step == NAMES.length - 1) {
                finish("Done");
            } else {
                step++;
                startStep();
            }
        }
    }

    private void saveSnapshot(int number) {
        camera.saveSnapshot("ball-" + startMillis + "-" + NAMES[step] + "-" + number);
    }

    private void useAutomaticExposure() {
        ExposureControl exposure = camera.getControl(ExposureControl.class);
        // This camera calls its automatic mode AperturePriority.
        ExposureControl.Mode mode = ExposureControl.Mode.AperturePriority;
        if (exposure != null && exposure.isModeSupported(mode)) {
            log("automatic exposure set " + exposure.setMode(mode) + ", now " + exposure.getMode());
        }
    }

    /** Busy and total time of all processor cores together, or null if we can't read it. */
    private static long[] readProcessor() {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/stat"))) {
            String[] parts = reader.readLine().trim().split("\\s+"); // cpu user nice system idle iowait ...
            long total = 0;
            for (int i = 1; i < parts.length; i++) total += Long.parseLong(parts[i]);
            return new long[] {total - Long.parseLong(parts[4]) - Long.parseLong(parts[5]), total};
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static String processorLoad(long[] from, long[] to) {
        if (from == null || to == null || to[1] <= from[1]) return "unknown";
        return Math.round(100.0 * (to[0] - from[0]) / (to[1] - from[1])) + "%";
    }

    private void startPhase(Phase newPhase) {
        phase = newPhase;
        phaseStart = getRuntime();
    }

    private void finish(String result) {
        camera.skipChecks = camera.checkAll = false;
        message = result;
        log("MJPEG test: " + result);
        startPhase(Phase.FINISHED);
    }

    private static void log(String text) { RobotLog.ii("BallTiming", "%s", text); }

    private void showBalls() {
        if (gamepad1.a && !gamepad1.start) counter.reset();
        counter.update(camera.getBalls(), true, getRuntime());

        telemetry.addData("Balls in", counter.getCount());
        telemetry.addData("Reset count", "press A on gamepad 1");
        telemetry.addData("Camera", camera.getState());
        telemetry.addData("Pollen", camera.count(Ball.Type.POLLEN));
        telemetry.addData("Red nectar", camera.count(Ball.Type.RED_NECTAR));
        telemetry.addData("Blue nectar", camera.count(Ball.Type.BLUE_NECTAR));
    }
}
