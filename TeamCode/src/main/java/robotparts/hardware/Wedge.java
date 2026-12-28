package robotparts.hardware;

import robotparts.RobotPart;
import robotparts.electronics.Motor;

public class Wedge extends RobotPart {

    public Motor wedge;

    // No limit switch or encoder, so nothing stops the wedge at the end of its travel.
    @Override
    public void init() {
        wedge = createMotor("wedge", MOTOR_FORWARD, MOTOR_BRAKE);
    }

    public void move(double power) {
        wedge.setPower(power);
    }
}
