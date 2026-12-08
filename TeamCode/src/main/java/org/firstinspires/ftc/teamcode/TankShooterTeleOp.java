package org.firstinspires.ftc.teamcode;

import android.content.Context;

import com.acmerobotics.dashboard.FtcDashboard;
import com.acmerobotics.dashboard.telemetry.MultipleTelemetry;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.Range;

/**
 * Two-driver TeleOp for tank drive, flywheel shooting, intake, transfer, and wedge positioning.
 */
@TeleOp(name = "Tank Shooter TeleOp", group = "Competition")
public class TankShooterTeleOp extends OpMode {
    private DcMotor leftDriver;
    private DcMotor rightDriver;
    private DcMotor intake;
    private DcMotorEx flywheel;
    private CRServo transfer;
    private Servo wedgeServo;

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
    private double lastAppliedP = Double.NaN;
    private double lastAppliedI = Double.NaN;
    private double lastAppliedD = Double.NaN;
    private double lastAppliedF = Double.NaN;

    @Override
    public void init() {
        telemetry = new MultipleTelemetry(telemetry, FtcDashboard.getInstance().getTelemetry());
        leftDriver = hardwareMap.get(DcMotor.class, RobotTuning.LEFT_DRIVER_NAME);
        rightDriver = hardwareMap.get(DcMotor.class, RobotTuning.RIGHT_DRIVER_NAME);
        flywheel = hardwareMap.get(DcMotorEx.class, RobotTuning.FLYWHEEL_NAME);
        intake = hardwareMap.get(DcMotor.class, RobotTuning.INTAKE_NAME);
        transfer = hardwareMap.get(CRServo.class, RobotTuning.TRANSFER_NAME);
        wedgeServo = hardwareMap.get(Servo.class, RobotTuning.WEDGE_SERVO_NAME);

        // Initial baseline: reverse the left side, as in a standard mirrored tank drivetrain.
        // If the robot drives backward when both sticks are pushed forward, change this direction.
        leftDriver.setDirection(DcMotor.Direction.REVERSE);
        rightDriver.setDirection(DcMotor.Direction.FORWARD);
        // Initial baseline assumption: intake, flywheel, and transfer wiring is forward-facing.
        // Reverse an individual direction if its gamepad control runs the mechanism backward.
        intake.setDirection(DcMotor.Direction.FORWARD);
        flywheel.setDirection(DcMotor.Direction.FORWARD);
        transfer.setDirection(DcMotor.Direction.FORWARD);

        leftDriver.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        rightDriver.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        flywheel.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        flywheel.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        transfer.setPower(0.0);

        maximumFlywheelSpeed = RobotTuning.getMaximumFlywheelTicksPerSecond(flywheel);
        targetFlywheelSpeed = RobotTuning.loadTargetSpeed(
                hardwareMap.appContext, maximumFlywheelSpeed);
        DashboardConfig.targetFlywheelTicksPerSecond = targetFlywheelSpeed;
        double[] savedPidf = RobotTuning.loadVelocityPidf(hardwareMap.appContext);
        if (savedPidf != null) {
            DashboardConfig.useCustomFlywheelPidf = true;
            DashboardConfig.flywheelP = savedPidf[0];
            DashboardConfig.flywheelI = savedPidf[1];
            DashboardConfig.flywheelD = savedPidf[2];
            DashboardConfig.flywheelF = savedPidf[3];
        }
        if (savedPidf == null) {
            com.qualcomm.robotcore.hardware.PIDFCoefficients defaults =
                    flywheel.getPIDFCoefficients(DcMotor.RunMode.RUN_USING_ENCODER);
            DashboardConfig.flywheelP = defaults.p;
            DashboardConfig.flywheelI = defaults.i;
            DashboardConfig.flywheelD = defaults.d;
            DashboardConfig.flywheelF = defaults.f;
        }
        applyDashboardPidf();

        // Initial baseline: start with the wedge down to keep it in a predictable state at init.
        wedgeServo.setPosition(RobotTuning.WEDGE_DOWN_POSITION);

        telemetry.addLine("Initialized: Tank Shooter TeleOp");
        telemetry.addLine("Drive: gamepad 1 left/right sticks (tank)");
        telemetry.addLine("Shooter: gamepad 2 X toggles; D-pad adjusts target; Y saves target");
        telemetry.addLine("Feed: gamepad 2 A when ready; B reverses transfer");
        telemetry.addLine("Intake: gamepad 2 triggers; wedge: LB down, RB up");
        telemetry.addData("Flywheel target (ticks/s)", "%.0f", targetFlywheelSpeed);
        telemetry.addData("Flywheel max from motor type (ticks/s)", "%.0f", maximumFlywheelSpeed);
        telemetry.update();
    }

    @Override
    public void loop() {
        targetFlywheelSpeed = Range.clip(
                DashboardConfig.targetFlywheelTicksPerSecond, 0.0, maximumFlywheelSpeed);
        applyDashboardPidf();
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
            RobotTuning.saveTargetSpeed(hardwareMap.appContext, targetFlywheelSpeed);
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
        runIntakeAndTransfer(flywheelReady);
        updateWedgePosition();

        telemetry.addData("Drive power", "left %.2f | right %.2f",
                leftDriver.getPower(), rightDriver.getPower());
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
        telemetry.addData("Intake power", "%.2f", intake.getPower());
        telemetry.addData("Transfer power", "%.2f", transfer.getPower());
        telemetry.addData("Wedge position", "%.2f", wedgeServo.getPosition());
        telemetry.addLine("Press gamepad 2 Y to save the target speed across Robot Controller restarts.");
        telemetry.update();
    }

    private void driveTank() {
        double leftPower = applyDeadzone(-gamepad1.left_stick_y);
        double rightPower = applyDeadzone(-gamepad1.right_stick_y);
        leftDriver.setPower(Range.clip(leftPower * DashboardConfig.driveSpeedMultiplier, -1.0, 1.0));
        rightDriver.setPower(Range.clip(rightPower * DashboardConfig.driveSpeedMultiplier, -1.0, 1.0));
    }

    private double updateFlywheel() {
        if (flywheelEnabled && targetFlywheelSpeed > 0.0) {
            flywheel.setVelocity(targetFlywheelSpeed);
            return flywheel.getVelocity();
        }

        flywheel.setPower(0.0);
        return flywheel.getVelocity();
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

    private void runIntakeAndTransfer(boolean flywheelReady) {
        // Initial baseline: trigger difference gives proportional intake control in either direction.
        // Full trigger power is the starting point; reduce it after testing actual ball flow if needed.
        intake.setPower(Range.clip((gamepad2.right_trigger - gamepad2.left_trigger)
                * DashboardConfig.intakePower, -1.0, 1.0));

        // Initial baseline: full CR-servo power feeds quickly. Adjust transfer power after testing
        // actual ball flow; forward feed is gated until flywheel speed is stable and reverse remains
        // available to clear a jam.
        if (gamepad2.b) {
            transfer.setPower(-Math.abs(DashboardConfig.transferPower));
        } else if (gamepad2.a && flywheelReady) {
            transfer.setPower(Math.abs(DashboardConfig.transferPower));
        } else {
            transfer.setPower(0.0);
        }
    }

    private void updateWedgePosition() {
        // These button-to-position assignments are baseline assumptions; swap the values if the
        // linkage moves opposite to the labels on the actual robot.
        if (gamepad2.left_bumper) {
            wedgeServo.setPosition(Range.clip(DashboardConfig.wedgeDownPosition, 0.0, 1.0));
        } else if (gamepad2.right_bumper) {
            wedgeServo.setPosition(Range.clip(DashboardConfig.wedgeUpPosition, 0.0, 1.0));
        }
    }

    private double applyDeadzone(double stickValue) {
        return Math.abs(stickValue) < RobotTuning.DRIVE_STICK_DEADZONE ? 0.0 : stickValue;
    }

    private void applyDashboardPidf() {
        if (!DashboardConfig.useCustomFlywheelPidf) return;
        if (DashboardConfig.flywheelP != lastAppliedP || DashboardConfig.flywheelI != lastAppliedI
                || DashboardConfig.flywheelD != lastAppliedD || DashboardConfig.flywheelF != lastAppliedF) {
            flywheel.setVelocityPIDFCoefficients(DashboardConfig.flywheelP, DashboardConfig.flywheelI,
                    DashboardConfig.flywheelD, DashboardConfig.flywheelF);
            lastAppliedP = DashboardConfig.flywheelP;
            lastAppliedI = DashboardConfig.flywheelI;
            lastAppliedD = DashboardConfig.flywheelD;
            lastAppliedF = DashboardConfig.flywheelF;
            RobotTuning.saveVelocityPidf(hardwareMap.appContext, lastAppliedP, lastAppliedI, lastAppliedD, lastAppliedF);
        }
    }

    @Override
    public void stop() {
        if (leftDriver != null) {
            leftDriver.setPower(0.0);
        }
        if (rightDriver != null) {
            rightDriver.setPower(0.0);
        }
        if (flywheel != null) {
            flywheel.setPower(0.0);
        }
        if (intake != null) {
            intake.setPower(0.0);
        }
        if (transfer != null) {
            transfer.setPower(0.0);
        }
    }
}
