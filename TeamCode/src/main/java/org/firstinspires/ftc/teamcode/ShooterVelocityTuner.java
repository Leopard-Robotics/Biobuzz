package org.firstinspires.ftc.teamcode;

import com.acmerobotics.dashboard.FtcDashboard;
import com.acmerobotics.dashboard.config.Config;
import com.acmerobotics.dashboard.telemetry.TelemetryPacket;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.util.Range;

/**
 * Find the best flywheel speed for shooting. Uses the Hub's built-in velocity control
 * (no PIDF tuning). Open FTC Dashboard at http://192.168.43.1:8080/dash:
 *  - Config tab → ShooterVelocityTuner → TARGET_TICKS_PER_SECOND to change speed live.
 *  - Graph tab → plot "target" and "measured" (ticks/s) to see spin-up and the dip after each shot.
 *
 * Gamepad 1: RB flywheel on/off, D-pad up/down ±50 ticks/s, A feed (hold), B reverse transfer,
 * right/left trigger intake in/out, Y saves the current target for Tank Shooter TeleOp.
 */
@Config
@TeleOp(name = "Shooter Velocity Tuner", group = "Tuning")
public class ShooterVelocityTuner extends OpMode {
    // Live-editable from the Dashboard Config tab.
    public static double TARGET_TICKS_PER_SECOND = RobotTuning.DEFAULT_FLYWHEEL_TARGET_TICKS_PER_SECOND;
    public static double TRANSFER_POWER = 1.0;
    public static double INTAKE_POWER = 1.0;

    private SafeHardware safe;
    private DcMotorEx flywheel;
    private DcMotor intake;
    private CRServo transfer;
    private FtcDashboard dashboard;
    private double maximumFlywheelSpeed;

    private boolean flywheelEnabled;
    private boolean previousToggle;
    private boolean previousUp;
    private boolean previousDown;
    private boolean previousSave;
    private long readySinceNanos;
    private String lastSaveMessage = "not saved yet";

    @Override
    public void init() {
        safe = new SafeHardware(hardwareMap);
        try {
            initHardware();
        } catch (Exception e) {
            safe.report("init", e);
        }
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();
    }

    private void initHardware() {
        try {
            dashboard = FtcDashboard.getInstance();
        } catch (Exception e) {
            safe.report("Dashboard", e);
        }
        flywheel = safe.get(DcMotorEx.class, RobotTuning.FLYWHEEL_NAME);
        intake = safe.get(DcMotor.class, RobotTuning.INTAKE_NAME);
        transfer = safe.get(CRServo.class, RobotTuning.TRANSFER_NAME);

        // Keep these directions the same as in TankShooterTeleOp.
        safe.setDirection(flywheel, DcMotor.Direction.FORWARD);
        safe.setDirection(intake, DcMotor.Direction.FORWARD);
        safe.setDirection(transfer, DcMotor.Direction.FORWARD);

        safe.setZeroPowerBehavior(flywheel, DcMotor.ZeroPowerBehavior.FLOAT);
        safe.setMode(flywheel, DcMotor.RunMode.RUN_USING_ENCODER);
        safe.setZeroPowerBehavior(intake, DcMotor.ZeroPowerBehavior.BRAKE);

        maximumFlywheelSpeed = safe.read("flywheel max speed",
                RobotTuning.getMaximumFlywheelTicksPerSecond(null),
                () -> RobotTuning.getMaximumFlywheelTicksPerSecond(flywheel));
        TARGET_TICKS_PER_SECOND = safe.read("load saved target speed",
                Math.min(RobotTuning.DEFAULT_FLYWHEEL_TARGET_TICKS_PER_SECOND, maximumFlywheelSpeed),
                () -> RobotTuning.loadTargetSpeed(hardwareMap.appContext, maximumFlywheelSpeed));

        telemetry.addLine("Shooter Velocity Tuner ready. Secure the robot and keep hands clear.");
        telemetry.addLine("Dashboard: 192.168.43.1:8080/dash  (Config + Graph tabs)");
        telemetry.addLine("RB flywheel | D-pad ±50 | A feed | B reverse | triggers intake | Y save");
        telemetry.addData("Starting target (ticks/s)", "%.0f", TARGET_TICKS_PER_SECOND);
        telemetry.addData("Motor-type max (ticks/s)", "%.0f", maximumFlywheelSpeed);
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
        handleButtons();
        double target = Range.clip(TARGET_TICKS_PER_SECOND, 0.0, maximumFlywheelSpeed);

        if (flywheelEnabled && target > 0.0) {
            safe.setVelocity(flywheel, target);
        } else {
            safe.setPower(flywheel, 0.0);
        }
        double measured = safe.getVelocity(flywheel);
        boolean ready = isReady(target, measured);

        safe.setPower(intake, Range.clip(
                (gamepad1.right_trigger - gamepad1.left_trigger) * INTAKE_POWER, -1.0, 1.0));
        if (gamepad1.b) {
            safe.setPower(transfer, -Math.abs(TRANSFER_POWER));
        } else if (gamepad1.a) {
            // Feeds even if not ready, so you can see how speed recovers between shots.
            safe.setPower(transfer, Math.abs(TRANSFER_POWER));
        } else {
            safe.setPower(transfer, 0.0);
        }

        double shownTarget = flywheelEnabled ? target : 0.0;

        // Numbers sent with put() can be plotted in the Dashboard Graph tab.
        TelemetryPacket packet = new TelemetryPacket();
        packet.put("target", shownTarget);
        packet.put("measured", measured);
        packet.put("error", shownTarget - measured);
        packet.put("measured RPM", RobotTuning.ticksPerSecondToRpm(measured));
        packet.put("ready", ready ? 1 : 0);
        packet.put("feeding", gamepad1.a ? 1 : 0);
        if (dashboard != null) {
            safe.run("send Dashboard packet", () -> dashboard.sendTelemetryPacket(packet));
        }

        telemetry.addData("Flywheel", flywheelEnabled ? "ON" : "OFF");
        telemetry.addData("Target", "%.0f ticks/s (%.0f RPM)",
                target, RobotTuning.ticksPerSecondToRpm(target));
        telemetry.addData("Measured", "%.0f ticks/s (%.0f RPM)",
                measured, RobotTuning.ticksPerSecondToRpm(measured));
        telemetry.addData("Error", "%.0f ticks/s", shownTarget - measured);
        telemetry.addData("Status", ready ? "READY" : (flywheelEnabled ? "SPINNING UP" : "OFF"));
        telemetry.addData("Saved", lastSaveMessage);
    }

    private void handleButtons() {
        boolean toggle = gamepad1.right_bumper;
        if (toggle && !previousToggle) {
            flywheelEnabled = !flywheelEnabled;
            readySinceNanos = 0L;
        }
        previousToggle = toggle;

        boolean up = gamepad1.dpad_up;
        if (up && !previousUp) {
            TARGET_TICKS_PER_SECOND = Math.min(maximumFlywheelSpeed,
                    TARGET_TICKS_PER_SECOND + RobotTuning.FLYWHEEL_TARGET_ADJUSTMENT_TICKS_PER_SECOND);
        }
        previousUp = up;

        boolean down = gamepad1.dpad_down;
        if (down && !previousDown) {
            TARGET_TICKS_PER_SECOND = Math.max(0.0,
                    TARGET_TICKS_PER_SECOND - RobotTuning.FLYWHEEL_TARGET_ADJUSTMENT_TICKS_PER_SECOND);
        }
        previousDown = down;

        boolean save = gamepad1.y;
        if (save && !previousSave) {
            double target = Range.clip(TARGET_TICKS_PER_SECOND, 0.0, maximumFlywheelSpeed);
            if (safe.run("save target speed",
                    () -> RobotTuning.saveTargetSpeed(hardwareMap.appContext, target))) {
                lastSaveMessage = String.format("%.0f ticks/s", target);
            } else {
                lastSaveMessage = "SAVE FAILED (see errors)";
            }
        }
        previousSave = save;
    }

    private boolean isReady(double target, double measured) {
        if (!flywheelEnabled || target <= 0.0
                || Math.abs(target - measured) > DashboardConfig.flywheelReadyToleranceTicksPerSecond) {
            readySinceNanos = 0L;
            return false;
        }
        if (readySinceNanos == 0L) {
            readySinceNanos = System.nanoTime();
        }
        return (System.nanoTime() - readySinceNanos) / 1_000_000.0
                >= DashboardConfig.flywheelReadyDwellMilliseconds;
    }

    @Override
    public void stop() {
        if (safe == null) return;
        safe.setPower(flywheel, 0.0);
        safe.setPower(intake, 0.0);
        safe.setPower(transfer, 0.0);
    }
}
