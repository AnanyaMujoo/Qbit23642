package robotparts.hardware;

import robotparts.RobotPart;
import robotparts.electronics.Motor;

public class Shooter extends RobotPart {

    public Motor shooter;

    // Float so the shooter spins down freely.
    @Override
    public void init() {
        shooter = createMotor("shooter", MOTOR_REVERSE, MOTOR_FLOAT);
    }

    public void shoot(double power) {
        shooter.setPower(power);
    }
}
