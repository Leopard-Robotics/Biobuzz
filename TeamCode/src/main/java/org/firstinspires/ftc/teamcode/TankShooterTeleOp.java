package org.firstinspires.ftc.teamcode;

import com.acmerobotics.dashboard.FtcDashboard;
import com.acmerobotics.dashboard.telemetry.MultipleTelemetry;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
// import com.qualcomm.robotcore.hardware.Servo; // wedge servo disabled
import com.qualcomm.robotcore.util.Range;

import java.util.ArrayDeque;

/**
 * Two-driver TeleOp for tank drive, flywheel shooting, intake, transfer, and wedge positioning.
 */
@TeleOp(name = "Tank Shooter TeleOp", group = "Competition")
public class TankShooterTeleOp extends OpMode {
    private SafeHardware safe;
    private DcMotor leftDriver;
    private DcMotor rightDriver;
    private DcMotor intake;
    private DcMotorEx flywheel;
    private CRServo transfer;
    // private Servo wedgeServo; // wedge servo disabled

    private double maximumFlywheelSpeed;
    private double targetFlywheelSpeed;
    private boolean flywheelEnabled;
    private boolean previousShooterToggle;
    private boolean previousTargetIncrease;
    private boolean previousTargetDecrease;
    private boolean previousTargetSave;
    private long flywheelInReadyRangeSinceNanos;
    private double previousFlywheelVelocity;
    private long previousVelocitySampleNanos;
    private boolean previousFlywheelReady;
    private static final int VELOCITY_RANGE_LOG_LENGTH = 5;
    private final ArrayDeque<String> velocityRangeLog = new ArrayDeque<>();

    @Override
    public void init() {
        safe = new SafeHardware(hardwareMap);
        try {
            telemetry = new MultipleTelemetry(telemetry, FtcDashboard.getInstance().getTelemetry());
        } catch (Exception e) {
            safe.report("Dashboard telemetry", e);
        }
        try {
            initHardware();
        } catch (Exception e) {
            safe.report("init", e);
        }
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();
    }

    private void initHardware() {
        leftDriver = safe.get(DcMotor.class, RobotTuning.LEFT_DRIVER_NAME);
        rightDriver = safe.get(DcMotor.class, RobotTuning.RIGHT_DRIVER_NAME);
        flywheel = safe.get(DcMotorEx.class, RobotTuning.FLYWHEEL_NAME);
        intake = safe.get(DcMotor.class, RobotTuning.INTAKE_NAME);
        transfer = safe.get(CRServo.class, RobotTuning.TRANSFER_NAME);
        // wedgeServo = hardwareMap.get(Servo.class, RobotTuning.WEDGE_SERVO_NAME); // wedge servo disabled

        // Initial baseline: reverse the left side, as in a standard mirrored tank drivetrain.
        // If the robot drives backward when both sticks are pushed forward, change this direction.
        safe.setDirection(leftDriver, DcMotor.Direction.REVERSE);
        safe.setDirection(rightDriver, DcMotor.Direction.FORWARD);
        // Initial baseline assumption: intake, flywheel, and transfer wiring is forward-facing.
        // Reverse an individual direction if its gamepad control runs the mechanism backward.
        safe.setDirection(intake, DcMotor.Direction.FORWARD);
        safe.setDirection(flywheel, DcMotor.Direction.FORWARD);
        safe.setDirection(transfer, DcMotor.Direction.FORWARD);

        safe.setZeroPowerBehavior(leftDriver, DcMotor.ZeroPowerBehavior.BRAKE);
        safe.setZeroPowerBehavior(rightDriver, DcMotor.ZeroPowerBehavior.BRAKE);
        safe.setZeroPowerBehavior(intake, DcMotor.ZeroPowerBehavior.BRAKE);
        safe.setZeroPowerBehavior(flywheel, DcMotor.ZeroPowerBehavior.FLOAT);
        safe.setMode(flywheel, DcMotor.RunMode.RUN_USING_ENCODER);
        safe.setPower(transfer, 0.0);

        maximumFlywheelSpeed = safe.read("flywheel max speed",
                RobotTuning.getMaximumFlywheelTicksPerSecond(null),
                () -> RobotTuning.getMaximumFlywheelTicksPerSecond(flywheel));
        targetFlywheelSpeed = safe.read("load saved target speed",
                Math.min(RobotTuning.DEFAULT_FLYWHEEL_TARGET_TICKS_PER_SECOND, maximumFlywheelSpeed),
                () -> RobotTuning.loadTargetSpeed(hardwareMap.appContext, maximumFlywheelSpeed));
        DashboardConfig.targetFlywheelTicksPerSecond = targetFlywheelSpeed;
        // Flywheel speed uses the Hub's built-in velocity control (setVelocity) with the
        // default PIDF for the motor type selected in the Robot Configuration. No tuning needed.

        // Wedge servo disabled for now.
        // // Initial baseline: start with the wedge down to keep it in a predictable state at init.
        // wedgeServo.setPosition(RobotTuning.WEDGE_DOWN_POSITION);

        telemetry.addLine("Initialized: Tank Shooter TeleOp");
        telemetry.addLine("Drive: gamepad 1 left/right sticks (tank)");
        telemetry.addLine("Shooter: gamepad 2 X toggles; D-pad adjusts target; Y saves target");
        telemetry.addLine("Feed: hold gamepad 2 right bumper; B reverses transfer");
        telemetry.addLine("Intake: gamepad 2 triggers");
        // telemetry.addLine("Intake: gamepad 2 triggers; wedge: LB down, RB up"); // wedge servo disabled
        telemetry.addData("Flywheel target (ticks/s)", "%.0f", targetFlywheelSpeed);
        telemetry.addData("Flywheel max from motor type (ticks/s)", "%.0f", maximumFlywheelSpeed);
    }

    @Override
    public void loop() {
        try {
            runLoop();
        } catch (Exception e) {
            // Last-resort catch so an unexpected error is shown instead of stopping the robot.
            safe.report("loop", e);
        }
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();
    }

    private void runLoop() {
        targetFlywheelSpeed = Range.clip(
                DashboardConfig.targetFlywheelTicksPerSecond, 0.0, maximumFlywheelSpeed);
        driveTank();

        boolean shooterTogglePressed = gamepad2.x;
        if (shooterTogglePressed && !previousShooterToggle) {
            flywheelEnabled = !flywheelEnabled;
            flywheelInReadyRangeSinceNanos = 0L;
        }
        previousShooterToggle = shooterTogglePressed;

        boolean targetIncreasePressed = gamepad2.dpad_up;
        if (targetIncreasePressed && !previousTargetIncrease) {
            targetFlywheelSpeed = Math.min(
                    maximumFlywheelSpeed,
                    targetFlywheelSpeed
                            + RobotTuning.FLYWHEEL_TARGET_ADJUSTMENT_TICKS_PER_SECOND);
            DashboardConfig.targetFlywheelTicksPerSecond = targetFlywheelSpeed;
            flywheelInReadyRangeSinceNanos = 0L;
        }
        previousTargetIncrease = targetIncreasePressed;

        boolean targetDecreasePressed = gamepad2.dpad_down;
        if (targetDecreasePressed && !previousTargetDecrease) {
            targetFlywheelSpeed = Math.max(
                    0.0,
                    targetFlywheelSpeed
                            - RobotTuning.FLYWHEEL_TARGET_ADJUSTMENT_TICKS_PER_SECOND);
            DashboardConfig.targetFlywheelTicksPerSecond = targetFlywheelSpeed;
            flywheelInReadyRangeSinceNanos = 0L;
        }
        previousTargetDecrease = targetDecreasePressed;

        boolean saveTargetPressed = gamepad2.y;
        if (saveTargetPressed && !previousTargetSave) {
            safe.run("save target speed",
                    () -> RobotTuning.saveTargetSpeed(hardwareMap.appContext, targetFlywheelSpeed));
        }
        previousTargetSave = saveTargetPressed;

        double measuredFlywheelSpeed = updateFlywheel();
        long sampleNanos = System.nanoTime();
        double sampleSeconds = previousVelocitySampleNanos == 0L ? 0.0
                : (sampleNanos - previousVelocitySampleNanos) / 1_000_000_000.0;
        double flywheelAcceleration = sampleSeconds > 0.0
                ? (measuredFlywheelSpeed - previousFlywheelVelocity) / sampleSeconds : 0.0;
        previousFlywheelVelocity = measuredFlywheelSpeed;
        previousVelocitySampleNanos = sampleNanos;
        boolean flywheelReady = isFlywheelReady(measuredFlywheelSpeed);
        logVelocityRangeChange(flywheelReady, measuredFlywheelSpeed);
        runIntakeAndTransfer();
        // updateWedgePosition(); // wedge servo disabled

        telemetry.addData("Drive power", "left %.2f | right %.2f",
                safe.getPower(leftDriver), safe.getPower(rightDriver));
        telemetry.addData("Flywheel enabled", flywheelEnabled);
        telemetry.addData("Flywheel target (ticks/s)", "%.0f", targetFlywheelSpeed);
        telemetry.addData("Flywheel measured (ticks/s)", "%.0f", measuredFlywheelSpeed);
        telemetry.addData("Flywheel error (ticks/s)", "%.0f",
                targetFlywheelSpeed - measuredFlywheelSpeed);
        telemetry.addData("Flywheel acceleration (ticks/s^2)", "%.0f", flywheelAcceleration);
        telemetry.addData("Target velocity", targetFlywheelSpeed);
        telemetry.addData("Measured velocity", measuredFlywheelSpeed);
        telemetry.addData("Velocity error", targetFlywheelSpeed - measuredFlywheelSpeed);
        telemetry.addData("Flywheel ready", flywheelReady
                ? "READY" : (flywheelEnabled ? "WAITING FOR SPEED" : "OFF"));
        telemetry.addData("Intake power", "%.2f", safe.getPower(intake));
        telemetry.addData("Transfer power", "%.2f", safe.getPower(transfer));
        addVelocityRangeLog();
        // telemetry.addData("Wedge position", "%.2f", wedgeServo.getPosition()); // wedge servo disabled
        telemetry.addLine("Press gamepad 2 Y to save the target speed across Robot Controller restarts.");
    }

    private void driveTank() {
        double leftPower = applyDeadzone(-gamepad1.left_stick_y);
        double rightPower = applyDeadzone(-gamepad1.right_stick_y);
        safe.setPower(leftDriver, Range.clip(leftPower * DashboardConfig.driveSpeedMultiplier, -1.0, 1.0));
        safe.setPower(rightDriver, Range.clip(rightPower * DashboardConfig.driveSpeedMultiplier, -1.0, 1.0));
    }

    private double updateFlywheel() {
        if (flywheelEnabled && targetFlywheelSpeed > 0.0) {
            safe.setVelocity(flywheel, targetFlywheelSpeed);
            return safe.getVelocity(flywheel);
        }

        safe.setPower(flywheel, 0.0);
        return safe.getVelocity(flywheel);
    }

    private boolean isFlywheelReady(double measuredSpeed) {
        if (!flywheelEnabled || targetFlywheelSpeed <= 0.0) {
            flywheelInReadyRangeSinceNanos = 0L;
            return false;
        }

        double speedTolerance = Math.max(0.0,
                DashboardConfig.flywheelReadyToleranceTicksPerSecond);
        boolean withinTolerance = Math.abs(targetFlywheelSpeed - measuredSpeed) <= speedTolerance;
        if (!withinTolerance) {
            flywheelInReadyRangeSinceNanos = 0L;
            return false;
        }

        if (flywheelInReadyRangeSinceNanos == 0L) {
            flywheelInReadyRangeSinceNanos = System.nanoTime();
        }

        long stableNanos = System.nanoTime() - flywheelInReadyRangeSinceNanos;
        return stableNanos >= Math.max(0.0, DashboardConfig.flywheelReadyDwellMilliseconds)
                * 1_000_000.0;
    }

    /**
     * Records an event each time the flywheel enters or leaves the ready range. The recent events
     * are re-sent as normal telemetry lines every loop (see addVelocityRangeLog), so they stay
     * visible on both the Driver Hub and FTC Dashboard. telemetry.log() alone is not enough:
     * Dashboard only shows a log line for the single update it was sent in.
     */
    private void logVelocityRangeChange(boolean flywheelReady, double measuredSpeed) {
        if (flywheelReady != previousFlywheelReady) {
            String event = String.format("%5.1fs  %s velocity range: %.0f ticks/s (target %.0f)",
                    getRuntime(), flywheelReady ? "IN " : "OUT of", measuredSpeed,
                    targetFlywheelSpeed);
            velocityRangeLog.addFirst(event);
            while (velocityRangeLog.size() > VELOCITY_RANGE_LOG_LENGTH) {
                velocityRangeLog.removeLast();
            }
        }
        previousFlywheelReady = flywheelReady;
    }

    private void addVelocityRangeLog() {
        telemetry.addLine("Velocity range log (newest first):");
        if (velocityRangeLog.isEmpty()) {
            telemetry.addLine("  (no changes yet)");
        }
        for (String event : velocityRangeLog) {
            telemetry.addLine("  " + event);
        }
    }

    private void runIntakeAndTransfer() {
        // Initial baseline: trigger difference gives proportional intake control in either direction.
        // Full trigger power is the starting point; reduce it after testing actual ball flow if needed.
        safe.setPower(intake, Range.clip((gamepad2.right_trigger - gamepad2.left_trigger)
                * DashboardConfig.intakePower, -1.0, 1.0));

        // Initial baseline: full CR-servo power feeds quickly. Adjust transfer power after testing
        // actual ball flow. Forward feed runs only while right bumper is held (no flywheel speed gate);
        // B reverses to clear a jam.
        if (gamepad2.b) {
            safe.setPower(transfer, -Math.abs(DashboardConfig.transferPower));
        } else if (gamepad2.right_bumper) {
            safe.setPower(transfer, Math.abs(DashboardConfig.transferPower));
        } else {
            safe.setPower(transfer, 0.0);
        }
    }

    // Wedge servo disabled for now.
    // private void updateWedgePosition() {
    //     // These button-to-position assignments are baseline assumptions; swap the values if the
    //     // linkage moves opposite to the labels on the actual robot.
    //     if (gamepad2.left_bumper) {
    //         wedgeServo.setPosition(Range.clip(DashboardConfig.wedgeDownPosition, 0.0, 1.0));
    //     } else if (gamepad2.right_bumper) {
    //         wedgeServo.setPosition(Range.clip(DashboardConfig.wedgeUpPosition, 0.0, 1.0));
    //     }
    // }

    private double applyDeadzone(double stickValue) {
        return Math.abs(stickValue) < RobotTuning.DRIVE_STICK_DEADZONE ? 0.0 : stickValue;
    }

    @Override
    public void stop() {
        if (safe == null) return;
        safe.setPower(leftDriver, 0.0);
        safe.setPower(rightDriver, 0.0);
        safe.setPower(flywheel, 0.0);
        safe.setPower(intake, 0.0);
        safe.setPower(transfer, 0.0);
    }
}
