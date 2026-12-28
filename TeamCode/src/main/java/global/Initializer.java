package global;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;

import java.util.ArrayList;

import chains.ChainRunner;
import robotparts.RobotConfig;
import robotparts.RobotPart;
import robotparts.electronics.Electronic;
import robotparts.electronics.Encoder;
import robotparts.electronics.MotorWithEncoder;
import robotparts.electronics.MotorWithEncoderRotational;
import utility.AutoInstantiate;

public interface Initializer extends Common, Log {
    default void _init(OpMode thisOpMode) {
        Qtelemetry.set(thisOpMode.telemetry);
        resetTelemetryQueue();
        warnings.set(new ArrayList<>());
        displayAndUpdateTelemetry("Status", "Initializing...");


        QhardwareMap.set(thisOpMode.hardwareMap);
        gamepad1.set(thisOpMode.gamepad1);
        gamepad2.set(thisOpMode.gamepad2);
        allRobotParts.set(new ArrayList<>());
        allMotorWithEncoders.set(new ArrayList<>());
        allMotorWithEncoderRotational.set(new ArrayList<>());
        AutoInstantiate.initializeStaticFields(RobotConfig.class);
        allRobotParts.get().forEach(RobotPart::init);
        allRobotParts.get().forEach(RobotPart::turnOffIfMotorMissing);
        Encoder.setHubsToBulkRead(QhardwareMap.get());
        chainRunner.set(new ChainRunner());

        //
//        gameTime = new ElapsedTime();
//        gph1 = new GamepadHandler(gamepad1);
//        gph2 = new GamepadHandler(gamepad2);
//        fault = new Fault();
//        sync = new Synchroniser();
//        log = new Logger();
//        mainUser = User.getUserFromTypeOfOpMode(thisOpMode);
//        cameraMonitorViewId = Cameras.getCameraMonitorViewId();
//        voltageScale = RobotFramework.calculateVoltageScale(RobotFramework.getBatteryVoltage());
//        storage = new Storage();
//        bot = new TerraBot();
//        bot.init();
        displayAndUpdateTelemetry("Status", "Ready");
    }

    default void _start() {

//        bot.start();
//        sync.resetDelay();
//        log.clearTelemetry();
    }

    default void _loop() {
//        bot.update();
//        gph1.run();
//        gph2.run();
//        sync.update();
//        if (showTelemetry) {
//            log.showTelemetry();
//        }
        allMotorWithEncoders.get().forEach(MotorWithEncoder::updateEncoderPosition);
        allMotorWithEncoderRotational.get().forEach(MotorWithEncoderRotational::updateEncoderPosition);
        Electronic.runWithAccess(() -> {
            chainRunner.get().update();
            allRobotParts.get().forEach(RobotPart::update);
        });
        allMotorWithEncoders.get().forEach(MotorWithEncoder::updatePositionHolder);
        updateTelemetry();
    }

    default void _stop() {
        chainRunner.get().cancel();
//        bot.stop();
//        sync.logDelay();
//        log.showLogs();
//        storage.saveItems();
        displayAndUpdateTelemetry("Status", "Stopped");
    }
}
