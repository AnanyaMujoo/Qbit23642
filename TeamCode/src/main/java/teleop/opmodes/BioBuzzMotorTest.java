package teleop.opmodes;

import com.qualcomm.hardware.rev.Rev2mDistanceSensor;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;

@TeleOp(name = "BioBuzz Motor Test", group = "Qbit")
public class BioBuzzMotorTest extends OpMode {

    DcMotor frontLeft, frontRight, backLeft, backRight;
    DcMotor intake, transfer, shooter, wedge;

    @Override
    public void init() {
        // Drivetrain
        frontLeft = hardwareMap.get(DcMotor.class, "front_left");
        frontRight = hardwareMap.get(DcMotor.class, "front_right");
        backLeft = hardwareMap.get(DcMotor.class, "back_left");
        backRight = hardwareMap.get(DcMotor.class, "back_right");

        // Mechanisms
        intake = hardwareMap.get(DcMotor.class, "intake");
        transfer = hardwareMap.get(DcMotor.class, "transfer");
        shooter = hardwareMap.get(DcMotor.class, "shooter");
        wedge = hardwareMap.get(DcMotor.class, "wedge");

        frontRight.setDirection(DcMotor.Direction.REVERSE);
        backRight.setDirection(DcMotor.Direction.REVERSE);
        intake.setDirection(DcMotorSimple.Direction.REVERSE);
        shooter.setDirection(DcMotorSimple.Direction.REVERSE);

        // Brake when released. Let the shooter spin down freely.
        frontLeft.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        frontRight.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        backLeft.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        backRight.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        transfer.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        wedge.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        shooter.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);

        telemetry.addLine("8 motor names found. Center sticks before Play.");
        telemetry.addLine("Wedge has no automatic stop. Use short taps.");
    }

    @Override
    public void loop() {
        // Gamepad 1 - Mecanum drive
        double forward = -gamepad1.right_stick_y;
        double strafe = gamepad1.right_stick_x;
        double turn = gamepad1.left_stick_x;
        double speed = 1.0;

        frontLeft.setPower((forward + strafe + turn) * speed);
        frontRight.setPower((forward - strafe - turn) * speed);
        backLeft.setPower((forward - strafe + turn) * speed);
        backRight.setPower((forward + strafe - turn) * speed);

        // Gamepad 1 - Right runs forward, left reverses.
        intake.setPower((gamepad1.right_trigger - gamepad1.left_trigger));

        if (gamepad1.right_bumper) {
            transfer.setPower(1);
        } else if (gamepad1.left_bumper) {
            transfer.setPower(-1);
        } else {
            transfer.setPower(0);
        }

        // Gamepad 2 - One vertical stick per motor.
        wedge.setPower(-gamepad2.left_stick_y);
        shooter.setPower(-gamepad2.right_stick_y);

        // Live motor power on the Driver Hub
        telemetry.addData("Front left", "%.2f", frontLeft.getPower());
        telemetry.addData("Front right", "%.2f", frontRight.getPower());
        telemetry.addData("Back left", "%.2f", backLeft.getPower());
        telemetry.addData("Back right", "%.2f", backRight.getPower());
        telemetry.addData("Intake", "%.2f", intake.getPower());
        telemetry.addData("Transfer", "%.2f", transfer.getPower());
        telemetry.addData("Shooter", "%.2f", shooter.getPower());
        telemetry.addData("Wedge", "%.2f", wedge.getPower());
    }
}
