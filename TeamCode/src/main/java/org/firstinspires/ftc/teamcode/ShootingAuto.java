package org.firstinspires.ftc.teamcode;

import com.acmerobotics.dashboard.FtcDashboard;
import com.acmerobotics.dashboard.config.Config;
import com.acmerobotics.dashboard.telemetry.MultipleTelemetry;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.util.ElapsedTime;

/**
 * Shoots preloaded balls without moving: spins the flywheel up for SPIN_UP_SECONDS, then runs
 * the intake and transfer together for FEED_SECONDS while the flywheel keeps spinning.
 * The flywheel speed is the target saved with Y in TeleOp or the Shooter Velocity Tuner.
 * Times and powers can be changed live in FTC Dashboard (Config tab → ShootingAuto).
 */
@Config
@Autonomous(name = "Shooting Auto", group = "Autonomous")
public class ShootingAuto extends LinearOpMode {
    public static double SPIN_UP_SECONDS = 3.0;
    public static double FEED_SECONDS = 4.0;
    public static double INTAKE_POWER = 1.0;
    public static double TRANSFER_POWER = 1.0;

    @Override
    public void runOpMode() {
        SafeHardware safe = new SafeHardware(hardwareMap);
        try {
            telemetry = new MultipleTelemetry(telemetry, FtcDashboard.getInstance().getTelemetry());
        } catch (Exception e) {
            safe.report("Dashboard telemetry", e);
        }

        DcMotorEx flywheel = safe.get(DcMotorEx.class, RobotTuning.FLYWHEEL_NAME);
        DcMotor intake = safe.get(DcMotor.class, RobotTuning.INTAKE_NAME);
        CRServo transfer = safe.get(CRServo.class, RobotTuning.TRANSFER_NAME);

        // Same setup as TankShooterTeleOp.
        safe.setDirection(flywheel, DcMotor.Direction.FORWARD);
        safe.setDirection(intake, DcMotor.Direction.FORWARD);
        safe.setDirection(transfer, DcMotor.Direction.FORWARD);
        safe.setZeroPowerBehavior(flywheel, DcMotor.ZeroPowerBehavior.FLOAT);
        safe.setMode(flywheel, DcMotor.RunMode.RUN_USING_ENCODER);
        safe.setZeroPowerBehavior(intake, DcMotor.ZeroPowerBehavior.BRAKE);
        safe.setPower(transfer, 0.0);

        double maximumSpeed = safe.read("flywheel max speed",
                RobotTuning.getMaximumFlywheelTicksPerSecond(null),
                () -> RobotTuning.getMaximumFlywheelTicksPerSecond(flywheel));
        double targetSpeed = safe.read("load saved target speed",
                Math.min(RobotTuning.DEFAULT_FLYWHEEL_TARGET_TICKS_PER_SECOND, maximumSpeed),
                () -> RobotTuning.loadTargetSpeed(hardwareMap.appContext, maximumSpeed));

        telemetry.addLine("Shooting Auto ready. Keep hands clear of the flywheel.");
        telemetry.addData("Flywheel target (ticks/s)", "%.0f", targetSpeed);
        telemetry.addData("Spin up", "%.1f s, then feed %.1f s", SPIN_UP_SECONDS, FEED_SECONDS);
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();

        waitForStart();
        if (isStopRequested()) return;

        // Step 1: spin up the flywheel.
        safe.setVelocity(flywheel, targetSpeed);
        ElapsedTime timer = new ElapsedTime();
        while (opModeIsActive() && timer.seconds() < SPIN_UP_SECONDS) {
            showStatus(safe, "Spinning up", timer, SPIN_UP_SECONDS, flywheel, targetSpeed);
        }

        // Step 2: keep the flywheel at speed and feed with intake + transfer.
        safe.setPower(intake, Math.abs(INTAKE_POWER));
        safe.setPower(transfer, Math.abs(TRANSFER_POWER));
        timer.reset();
        while (opModeIsActive() && timer.seconds() < FEED_SECONDS) {
            showStatus(safe, "Feeding", timer, FEED_SECONDS, flywheel, targetSpeed);
        }

        // Step 3: stop everything. The flywheel coasts down.
        safe.setPower(intake, 0.0);
        safe.setPower(transfer, 0.0);
        safe.setPower(flywheel, 0.0);
        telemetry.addLine("Done");
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();
    }

    private void showStatus(SafeHardware safe, String step, ElapsedTime timer, double stepSeconds,
                            DcMotorEx flywheel, double targetSpeed) {
        double measured = safe.getVelocity(flywheel);
        telemetry.addData("Step", "%s (%.1f / %.1f s)", step, timer.seconds(), stepSeconds);
        telemetry.addData("Flywheel target (ticks/s)", "%.0f", targetSpeed);
        telemetry.addData("Flywheel measured (ticks/s)", "%.0f", measured);
        telemetry.addData("Flywheel error (ticks/s)", "%.0f", targetSpeed - measured);
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();
    }
}
