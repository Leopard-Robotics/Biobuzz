package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.Telemetry;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Wraps hardware calls in try/catch so a missing or failing device is logged to telemetry
 * instead of crashing the OpMode. A device that is missing from the Robot Configuration
 * comes back as null; every helper here skips null devices, so the rest of the robot still runs.
 *
 * Call {@link #addErrorsToTelemetry(Telemetry)} before each telemetry.update() to show problems.
 */
final class SafeHardware {
    /** A piece of code that may throw. */
    interface Action {
        void run() throws Exception;
    }

    /** A value read that may throw. */
    interface Reader {
        double read() throws Exception;
    }

    private final HardwareMap hardwareMap;
    private final Map<Object, String> deviceNames = new IdentityHashMap<>();
    // Keyed by label so a failure repeating every loop shows once instead of flooding telemetry.
    private final Map<String, String> errors = new LinkedHashMap<>();

    SafeHardware(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
    }

    /** Looks up a device by its configuration name; returns null and logs if it is missing. */
    <T> T get(Class<T> type, String name) {
        try {
            T device = hardwareMap.get(type, name);
            deviceNames.put(device, name);
            return device;
        } catch (Exception e) {
            errors.put("Missing '" + name + "'",
                    "not in Robot Configuration as " + type.getSimpleName() + " (" + describe(e) + ")");
            return null;
        }
    }

    /** Runs any code, logging instead of crashing if it throws. Returns true if it succeeded. */
    boolean run(String label, Action action) {
        try {
            action.run();
            return true;
        } catch (Exception e) {
            errors.put(label, describe(e));
            return false;
        }
    }

    /** Reads a value, returning the fallback and logging if the read throws. */
    double read(String label, double fallback, Reader reader) {
        try {
            return reader.read();
        } catch (Exception e) {
            errors.put(label, describe(e));
            return fallback;
        }
    }

    void setPower(DcMotorSimple device, double power) {
        if (device != null) run(nameOf(device) + " setPower", () -> device.setPower(power));
    }

    double getPower(DcMotorSimple device) {
        return device == null ? 0.0 : read(nameOf(device) + " getPower", 0.0, device::getPower);
    }

    void setDirection(DcMotorSimple device, DcMotorSimple.Direction direction) {
        if (device != null) run(nameOf(device) + " setDirection", () -> device.setDirection(direction));
    }

    void setZeroPowerBehavior(DcMotor motor, DcMotor.ZeroPowerBehavior behavior) {
        if (motor != null) {
            run(nameOf(motor) + " setZeroPowerBehavior", () -> motor.setZeroPowerBehavior(behavior));
        }
    }

    void setMode(DcMotor motor, DcMotor.RunMode mode) {
        if (motor != null) run(nameOf(motor) + " setMode", () -> motor.setMode(mode));
    }

    void setVelocity(DcMotorEx motor, double ticksPerSecond) {
        if (motor != null) run(nameOf(motor) + " setVelocity", () -> motor.setVelocity(ticksPerSecond));
    }

    double getVelocity(DcMotorEx motor) {
        return motor == null ? 0.0 : read(nameOf(motor) + " getVelocity", 0.0, motor::getVelocity);
    }

    /** Records an error caught somewhere else (for example around a whole loop). */
    void report(String label, Exception e) {
        errors.put(label, describe(e));
    }

    boolean hasErrors() {
        return !errors.isEmpty();
    }

    /** Adds every logged error to telemetry. Errors stay listed until the OpMode restarts. */
    void addErrorsToTelemetry(Telemetry telemetry) {
        if (errors.isEmpty()) return;
        telemetry.addLine("!!! HARDWARE ERRORS (" + errors.size() + ") !!!");
        for (Map.Entry<String, String> error : errors.entrySet()) {
            telemetry.addData("ERROR " + error.getKey(), error.getValue());
        }
    }

    private String nameOf(Object device) {
        String name = deviceNames.get(device);
        return name != null ? name : device.getClass().getSimpleName();
    }

    private static String describe(Exception e) {
        String message = e.getMessage();
        return e.getClass().getSimpleName() + (message != null ? ": " + message : "");
    }
}
