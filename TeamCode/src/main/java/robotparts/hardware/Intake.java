package robotparts.hardware;

import robotparts.RobotPart;
import robotparts.electronics.Motor;

public class Intake extends RobotPart {

    public Motor intake, transfer;

    @Override
    public void init() {
        intake = createMotor("intake", MOTOR_REVERSE, MOTOR_FLOAT);
        transfer = createMotor("transfer", MOTOR_FORWARD, MOTOR_FLOAT);
    }

    public void intake(double power) {
        intake.setPower(power);
    }

    public void transfer(double power) {
        transfer.setPower(power);
    }
}
