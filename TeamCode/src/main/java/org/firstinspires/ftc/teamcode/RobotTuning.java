package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.DcMotorEx;

/**
 * Hardware names, safe starting values, and persistent flywheel tuning values for this robot.
 */
final class RobotTuning {
    static final String LEFT_DRIVER_NAME = "left_driver";
    static final String RIGHT_DRIVER_NAME = "right_driver";
    static final String FLYWHEEL_NAME = "flywheel";
    static final String INTAKE_NAME = "intake";
    static final String TRANSFER_NAME = "transfer";
    static final String WEDGE_SERVO_NAME = "wedge_servo";

    // Initial baseline: 1800 encoder ticks/second is a moderate starting speed for a geared FTC
    // flywheel. Adjust after testing the actual motor, wheel, game element, and launch distance.
    static final double DEFAULT_FLYWHEEL_TARGET_TICKS_PER_SECOND = 1800.0;

    // Initial baseline: 50 ticks/second makes target-speed changes small enough for practical tuning.
    static final double FLYWHEEL_TARGET_ADJUSTMENT_TICKS_PER_SECOND = 50.0;

    // Initial baseline: the motor must stay within 5% of target (at least 25 ticks/second tolerance)
    // for a quarter second before feeding. Adjust from observed speed variation and shot consistency.
    static final double READY_TOLERANCE_FRACTION = 0.05;
    static final double MINIMUM_READY_TOLERANCE_TICKS_PER_SECOND = 25.0;
    static final long READY_STABLE_TIME_MILLISECONDS = 250L;

    // Initial baseline: these normalized positions avoid commanding hard servo endpoints.
    // Adjust to the real wedge linkage so both positions clear the mechanism without binding.
    static final double WEDGE_DOWN_POSITION = 0.15;
    static final double WEDGE_UP_POSITION = 0.85;

    // Initial baseline: small stick values are ignored to prevent drive creep from controller drift.
    static final double DRIVE_STICK_DEADZONE = 0.05;

    // Initial baseline fallback for motor configurations without an achievable-speed value.
    // Correctly selecting the flywheel motor type in the Robot Configuration is preferred.
    private static final double FALLBACK_MAXIMUM_FLYWHEEL_TICKS_PER_SECOND = 3000.0;

    private static final String PREFERENCES_NAME = "ftc_robot_tuning";
    private static final String TARGET_SPEED_KEY = "flywheel_target_ticks_per_second";
    private static final String PIDF_P_KEY = "flywheel_velocity_p";
    private static final String PIDF_I_KEY = "flywheel_velocity_i";
    private static final String PIDF_D_KEY = "flywheel_velocity_d";
    private static final String PIDF_F_KEY = "flywheel_velocity_f";

    private RobotTuning() {
    }

    static double getMaximumFlywheelTicksPerSecond(DcMotorEx flywheel) {
        double configuredMaximum = flywheel.getMotorType().getAchieveableMaxTicksPerSecond();
        return configuredMaximum > 0.0
                ? configuredMaximum
                : FALLBACK_MAXIMUM_FLYWHEEL_TICKS_PER_SECOND;
    }

    static double loadTargetSpeed(Context context, double maximumSpeed) {
        SharedPreferences preferences = context.getSharedPreferences(
                PREFERENCES_NAME, Context.MODE_PRIVATE);
        double savedTarget = readDouble(
                preferences, TARGET_SPEED_KEY, DEFAULT_FLYWHEEL_TARGET_TICKS_PER_SECOND);
        return Math.max(0.0, Math.min(savedTarget, maximumSpeed));
    }

    static void saveTargetSpeed(Context context, double targetSpeed) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(TARGET_SPEED_KEY, Double.toString(targetSpeed))
                .apply();
    }

    /**
     * Returns saved P, I, D, F values, or null so the Hub's motor-type defaults remain active.
     */
    static double[] loadVelocityPidf(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(
                PREFERENCES_NAME, Context.MODE_PRIVATE);
        if (!preferences.contains(PIDF_P_KEY)) {
            return null;
        }

        return new double[] {
                readDouble(preferences, PIDF_P_KEY, 0.0),
                readDouble(preferences, PIDF_I_KEY, 0.0),
                readDouble(preferences, PIDF_D_KEY, 0.0),
                readDouble(preferences, PIDF_F_KEY, 0.0)
        };
    }

    static void saveVelocityPidf(Context context, double p, double i, double d, double f) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PIDF_P_KEY, Double.toString(p))
                .putString(PIDF_I_KEY, Double.toString(i))
                .putString(PIDF_D_KEY, Double.toString(d))
                .putString(PIDF_F_KEY, Double.toString(f))
                .apply();
    }

    private static double readDouble(
            SharedPreferences preferences, String key, double defaultValue) {
        String storedValue = preferences.getString(key, null);
        if (storedValue == null) {
            return defaultValue;
        }

        try {
            return Double.parseDouble(storedValue);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }
}
