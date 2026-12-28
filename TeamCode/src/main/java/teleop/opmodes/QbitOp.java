package teleop.opmodes;

import static robotparts.RobotConfig.drive;
import static robotparts.RobotConfig.intake;
import static robotparts.RobotConfig.shooter;
import static robotparts.RobotConfig.wedge;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import teleop.Tele;
import teleop.teleutil.Button;

@TeleOp(name = "BioBuzz TeleOp", group = "Qbit")
public class QbitOp extends Tele {

    private double transferPower;

    @Override
    public void initTele() {
        transferPower = 0;

        // Click the left stick in to switch slow mode on or off.
        gpA.onClick(Button.LEFT_STICK_BUTTON, () -> drive.toggleSlowMode());

        // Hold a bumper to run the transfer. Right is last so it wins if both are held.
        gpA.onPress(Button.LEFT_BUMPER, () -> transferPower = -1);
        gpA.onPress(Button.RIGHT_BUMPER, () -> transferPower = 1);

        display("Before Play", "Center the sticks.");
        displayAndUpdateTelemetry("Wedge", "No automatic stop. Use short taps.");
    }

    @Override
    public void loopTele() {
        // Gamepad 1: right stick moves, left stick turns.
        drive.moveWithSticks(gpA.ry, gpA.rx, gpA.lx);

        // Gamepad 1: right trigger/bumper feeds, left reverses.
        intake.intake(gpA.rt - gpA.lt);
        intake.transfer(transferPower);
        transferPower = 0; // The bumper events set this again while held.

        // Gamepad 2: one vertical stick per motor.
        wedge.move(gpB.ly);
        shooter.shoot(gpB.ry);

        display("Slow mode", drive.isSlowMode() ? "ON" : "off");
        display("Front left", "%.2f", drive.frontLeft.getPower());
        display("Front right", "%.2f", drive.frontRight.getPower());
        display("Back left", "%.2f", drive.backLeft.getPower());
        display("Back right", "%.2f", drive.backRight.getPower());
        display("Intake", "%.2f", intake.intake.getPower());
        display("Transfer", "%.2f", intake.transfer.getPower());
        display("Shooter", "%.2f", shooter.shooter.getPower());
        display("Wedge", "%.2f", wedge.wedge.getPower());
    }
}
