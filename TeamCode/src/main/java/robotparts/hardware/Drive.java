package robotparts.hardware;

import robotparts.hardware.templates.DriveTemplate;

public class Drive extends DriveTemplate {

    // Tune these with the drivers.
    public static double DRIVE_SPEED = 1.0;     // top speed, 0 to 1
    public static double TURN_SPEED = 0.6;      // top turning speed, 0 to 1
    public static double SLOW_SPEED = 0.4;      // multiplies everything in slow mode
    public static double STRAFE_BOOST = 1.1;    // makes up for mecanum wheels slipping sideways
    public static double STICK_DEADZONE = 0.05; // ignores a stick that doesn't quite center

    // Same mecanum move() as the template, with the BioBuzz motor names.
    @Override
    public void init() {
        frontRight = createMotor("front_right", MOTOR_REVERSE, MOTOR_FLOAT);
        backRight = createMotor("back_right", MOTOR_REVERSE, MOTOR_FLOAT);
        frontLeft = createMotor("front_left", MOTOR_FORWARD, MOTOR_FLOAT);
        backLeft = createMotor("back_left", MOTOR_FORWARD, MOTOR_FLOAT);
    }

    private boolean slowMode = false;

    public void toggleSlowMode() { slowMode = !slowMode; }
    public boolean isSlowMode() { return slowMode; }

    public void moveWithSticks(double forward, double strafe, double turn) {
        moveWithSticks(forward, strafe, turn, slowMode);
    }

    /** Driver control. Takes raw stick values and makes small stick movements gentler. */
    public void moveWithSticks(double forward, double strafe, double turn, boolean slow) {
        double speed = slow ? SLOW_SPEED : 1;

        // Shape how far the stick is pushed, not each axis, so the direction stays the same.
        double push = Math.hypot(forward, strafe);
        double driveScale = push == 0 ? 0 : shape(push) / push * DRIVE_SPEED * speed;
        double turnPower = Math.signum(turn) * shape(Math.abs(turn)) * TURN_SPEED * speed;

        move(forward * driveScale, strafe * driveScale * STRAFE_BOOST, turnPower);
    }

    // 0 inside the deadzone, then a squared curve up to 1 at full stick.
    private static double shape(double amount) {
        double x = (Math.min(amount, 1) - STICK_DEADZONE) / (1 - STICK_DEADZONE);
        return x <= 0 ? 0 : x * x;
    }
}
