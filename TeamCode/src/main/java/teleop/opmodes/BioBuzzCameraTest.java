package teleop.opmodes;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import vision.Ball;
import vision.BallCamera;
import vision.BallCounter;

/**
 * Shows how many pollen and nectar the camera sees, and counts balls that leave through the bottom
 * of the picture. Doesn't use any motors, so it's safe to move balls by hand. A sets the count to 0.
 */
@TeleOp(name = "BioBuzz Camera Test", group = "Qbit")
public class BioBuzzCameraTest extends OpMode {

    private BallCamera camera;
    private BallCounter counter;

    @Override
    public void init() {
        counter = new BallCounter();
        camera = new BallCamera();
        camera.start(hardwareMap, "Webcam 1");
    }

    @Override
    public void init_loop() { showBalls(); }

    @Override
    public void loop() { showBalls(); }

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
