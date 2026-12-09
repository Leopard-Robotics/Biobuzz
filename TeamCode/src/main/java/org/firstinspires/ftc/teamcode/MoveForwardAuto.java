package org.firstinspires.ftc.teamcode;

import com.acmerobotics.dashboard.config.Config;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.Range;

/**
 * Drives straight forward for a set time, then stops. Time and power can be changed live
 * in FTC Dashboard (Config tab → MoveForwardAuto) before pressing start.
 */
@Config
@Autonomous(name = "Move Forward Auto", group = "Autonomous")
public class MoveForwardAuto extends LinearOpMode {
    public static double DRIVE_SECONDS = 0.2;
    public static double DRIVE_POWER = 0.5;

    @Override
    public void runOpMode() {
        SafeHardware safe = new SafeHardware(hardwareMap);
        DcMotor leftDriver = safe.get(DcMotor.class, RobotTuning.LEFT_DRIVER_NAME);
        DcMotor rightDriver = safe.get(DcMotor.class, RobotTuning.RIGHT_DRIVER_NAME);

        // Same directions as TankShooterTeleOp, so positive power drives forward.
        safe.setDirection(leftDriver, DcMotor.Direction.REVERSE);
        safe.setDirection(rightDriver, DcMotor.Direction.FORWARD);
        safe.setZeroPowerBehavior(leftDriver, DcMotor.ZeroPowerBehavior.BRAKE);
        safe.setZeroPowerBehavior(rightDriver, DcMotor.ZeroPowerBehavior.BRAKE);

        telemetry.addLine("Move Forward Auto ready");
        telemetry.addData("Drive", "%.2f s at power %.2f", DRIVE_SECONDS, DRIVE_POWER);
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();

        waitForStart();
        if (isStopRequested()) return;

        double power = Range.clip(DRIVE_POWER, -1.0, 1.0);
        ElapsedTime timer = new ElapsedTime();
        safe.setPower(leftDriver, power);
        safe.setPower(rightDriver, power);
        while (opModeIsActive() && timer.seconds() < DRIVE_SECONDS) {
            telemetry.addData("Driving", "%.2f / %.2f s", timer.seconds(), DRIVE_SECONDS);
            safe.addErrorsToTelemetry(telemetry);
            telemetry.update();
        }

        safe.setPower(leftDriver, 0.0);
        safe.setPower(rightDriver, 0.0);
        telemetry.addLine("Done");
        safe.addErrorsToTelemetry(telemetry);
        telemetry.update();
    }
}
