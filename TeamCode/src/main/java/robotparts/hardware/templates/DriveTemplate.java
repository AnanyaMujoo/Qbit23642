package robotparts.hardware.templates;
import chains.Stage;
import robotparts.RobotPart;
import robotparts.electronics.Motor;


public class DriveTemplate extends RobotPart {

    public Motor frontRight, backRight, frontLeft, backLeft;

    @Override
    public void init() {
        frontRight = createMotor("fr", MOTOR_REVERSE, MOTOR_FLOAT);
        backRight = createMotor("br", MOTOR_REVERSE, MOTOR_FLOAT);
        frontLeft = createMotor("fl", MOTOR_FORWARD, MOTOR_FLOAT);
        backLeft = createMotor("bl", MOTOR_FORWARD, MOTOR_FLOAT);
    }

    /**
     * Mecanum mix for rollers that form an X seen from above.
     * If a wheel would need more than full power, all four are scaled down together,
     * so the robot slows down instead of changing direction.
     */
    public void move(double forwardPower, double strafePower, double turnPower) {
        double scale = Math.max(1, Math.abs(forwardPower) + Math.abs(strafePower) + Math.abs(turnPower));
        frontRight.setPower((forwardPower - strafePower - turnPower) / scale);
        backRight.setPower((forwardPower + strafePower - turnPower) / scale);
        frontLeft.setPower((forwardPower + strafePower + turnPower) / scale);
        backLeft.setPower((forwardPower - strafePower + turnPower) / scale);
    }

}
