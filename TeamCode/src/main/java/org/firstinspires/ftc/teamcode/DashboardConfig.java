package org.firstinspires.ftc.teamcode;

import com.acmerobotics.dashboard.config.Config;

/**
 * Live-tunable values for Tank Shooter TeleOp. Edit them from FTC Dashboard
 * (http://192.168.43.1:8080/dash) while the OpMode runs. Changes made in Dashboard
 * reset when the Robot Controller restarts; copy good values back here to keep them.
 */
@Config
public class DashboardConfig {
    // Flywheel target speed. TeleOp overwrites this at init with the saved target speed.
    public static double targetFlywheelTicksPerSecond =
            RobotTuning.DEFAULT_FLYWHEEL_TARGET_TICKS_PER_SECOND;

    // "Ready to feed": within this many ticks/s of target (5% of 1800) for this long.
    public static double flywheelReadyToleranceTicksPerSecond = 90.0;
    public static double flywheelReadyDwellMilliseconds =
            RobotTuning.READY_STABLE_TIME_MILLISECONDS;

    // Drive is scaled by this; lower it (e.g. 0.5) for first tests.
    public static double driveSpeedMultiplier = 1.0;

    public static double intakePower = 1.0;
    public static double transferPower = 1.0;

    // Wedge servo disabled for now.
    // public static double wedgeDownPosition = RobotTuning.WEDGE_DOWN_POSITION;
    // public static double wedgeUpPosition = RobotTuning.WEDGE_UP_POSITION;
}
