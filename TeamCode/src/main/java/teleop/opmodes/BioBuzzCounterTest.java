package teleop.opmodes;

import static robotparts.RobotConfig.drive;
import static robotparts.RobotConfig.intake;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.util.RobotLog;

import org.firstinspires.ftc.vision.VisionPortal.StreamFormat;

import global.Common;
import teleop.Tele;
import teleop.teleutil.Button;
import vision.Ball;
import vision.BallCamera;
import vision.BallCounter;

/**
 * Drive around with the intake on. The intake and transfer stop once 4 balls have gone in.
 * Gamepad 1: right stick moves, left stick turns, right bumper switches the intake and transfer together,
 * A sets the count to 0.
 * Gamepad 2: hold a bumper to run only the transfer by hand, right is forward and left is reverse.
 */
@TeleOp(name = "BioBuzz Counter Test", group = "Qbit")
public class BioBuzzCounterTest extends Tele {

    private static final int MAX_BALLS = 4;

    private BallCamera camera;
    private BallCounter counter;
    private boolean feedOn; // Intake and transfer together.
    private double manualTransfer;

    // Only for the BallTiming log.
    private long lastLoop;
    private boolean lastFeedOn;

    @Override
    public void initTele() {
        feedOn = false;
        manualTransfer = 0;
        counter = new BallCounter();
        camera = new BallCamera();
        camera.checkAll = true;
        // The pictures from this camera often pause for 0.1 to 0.2 seconds in YUY2, but not in MJPEG.
        camera.start(Common.QhardwareMap.get(), "Webcam 1", StreamFormat.MJPEG);

        gpA.onClick(Button.RIGHT_BUMPER, () -> feedOn = !feedOn);
        gpA.onClick(Button.A, () -> counter.reset());
        gpB.onPress(Button.LEFT_BUMPER, () -> manualTransfer = -1);
        gpB.onPress(Button.RIGHT_BUMPER, () -> manualTransfer = 1);
    }

    @Override
    public void loopTele() {
        long now = System.nanoTime();
        if (lastLoop != 0 && now - lastLoop > 1e8) RobotLog.ii("BallTiming", "loop gap %.0f ms", (now - lastLoop) / 1e6);
        if (lastLoop == 0) camera.savePictures(); // Temporary, to see why balls are missed.
        lastLoop = now;

        drive.moveWithSticks(gpA.ry, gpA.rx, gpA.lx, false);

        boolean ballWentIn = counter.update(camera.getBalls(), feedOn, getRuntime());
        if (ballWentIn && counter.getCount() >= MAX_BALLS) {
            feedOn = false;
        }
        if (feedOn != lastFeedOn) RobotLog.ii("BallTiming", "intake and transfer %s", feedOn ? "ON" : "off");
        lastFeedOn = feedOn;

        double feedPower = feedOn ? 1 : 0;
        intake.intake(feedPower);
        intake.transfer(manualTransfer != 0 ? manualTransfer : feedPower);
        manualTransfer = 0; // The bumper events set this again while held.

        display("Balls in", counter.getCount() + " of " + MAX_BALLS);
        display("Reset count", "press A on gamepad 1");
        display("Right bumper", (gamepad1Bumper() ? "gamepad 1 pressed" : "")
                + (gamepad2Bumper() ? " gamepad 2 pressed" : ""));
        display("Intake and transfer", feedOn ? "ON" : "off");
        display("Camera", camera.getState());
        display("Sees", camera.count(Ball.Type.POLLEN) + " pollen, "
                + camera.count(Ball.Type.RED_NECTAR) + " red, "
                + camera.count(Ball.Type.BLUE_NECTAR) + " blue");
    }

    // Shown on the Driver Station so we can tell if a controller isn't connected.
    private boolean gamepad1Bumper() { return Common.gamepad1.get().right_bumper; }
    private boolean gamepad2Bumper() { return Common.gamepad2.get().right_bumper; }
}
