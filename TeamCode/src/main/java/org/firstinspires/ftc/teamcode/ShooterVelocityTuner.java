package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;

/**
 * Bench OpMode for adjusting flywheel target velocity and velocity PIDF coefficients.
 * Save button A stores the values on the Robot Controller for use by Tank Shooter TeleOp.
 */
@TeleOp(name = "Shooter Velocity Tuner", group = "Tuning")
public class ShooterVelocityTuner extends OpMode {
    private enum Coefficient {
        P, I, D, F
    }

    private DcMotorEx flywheel;
    private double maximumFlywheelSpeed;
    private double targetFlywheelSpeed;
    private double originalP;
    private double originalI;
    private double originalD;
    private double originalF;
    private double p;
    private double i;
    private double d;
    private double f;
    private Coefficient selectedCoefficient = Coefficient.P;
    private boolean flywheelEnabled;
    private boolean previousFlywheelToggle;
    private boolean previousTargetIncrease;
    private boolean previousTargetDecrease;
    private boolean previousCoefficientIncrease;
    private boolean previousCoefficientDecrease;
    private boolean previousSave;
    private boolean previousRestore;
    private boolean previousSelect;

    // Initial baseline tuning steps: small changes allow safe incremental adjustment of Hub PIDF.
    // Increase the step only if repeated button presses make tuning impractically slow.
    private static final double P_ADJUSTMENT_STEP = 0.1;
    private static final double I_ADJUSTMENT_STEP = 0.001;
    private static final double D_ADJUSTMENT_STEP = 0.01;
    private static final double F_ADJUSTMENT_STEP = 0.1;

    @Override
    public void init() {
        flywheel = hardwareMap.get(DcMotorEx.class, RobotTuning.FLYWHEEL_NAME);
        flywheel.setDirection(DcMotor.Direction.FORWARD);
        flywheel.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        flywheel.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        maximumFlywheelSpeed = RobotTuning.getMaximumFlywheelTicksPerSecond(flywheel);
        targetFlywheelSpeed = RobotTuning.loadTargetSpeed(
                hardwareMap.appContext, maximumFlywheelSpeed);

        PIDFCoefficients hubDefaults =
                flywheel.getPIDFCoefficients(DcMotor.RunMode.RUN_USING_ENCODER);
        originalP = hubDefaults.p;
        originalI = hubDefaults.i;
        originalD = hubDefaults.d;
        originalF = hubDefaults.f;

        double[] savedPidf = RobotTuning.loadVelocityPidf(hardwareMap.appContext);
        if (savedPidf == null) {
            copyOriginalPidf();
        } else {
            p = savedPidf[0];
            i = savedPidf[1];
            d = savedPidf[2];
            f = savedPidf[3];
            applyPidf();
        }

        telemetry.addLine("Keep the robot secured and the flywheel area clear while tuning.");
        telemetry.addLine("RB toggles flywheel; D-pad adjusts target speed by 50 ticks/s.");
        telemetry.addLine("X selects P/I/D/F; left/right adjusts the selected coefficient.");
        telemetry.addLine("A saves target and PIDF for Tank Shooter TeleOp; B restores Hub defaults.");
        telemetry.addData("Motor type maximum (ticks/s)", "%.0f", maximumFlywheelSpeed);
        telemetry.update();
    }

    @Override
    public void loop() {
        handleControls();

        double measuredSpeed;
        if (flywheelEnabled && targetFlywheelSpeed > 0.0) {
            flywheel.setVelocity(targetFlywheelSpeed);
            measuredSpeed = flywheel.getVelocity();
        } else {
            flywheel.setPower(0.0);
            measuredSpeed = flywheel.getVelocity();
        }

        telemetry.addData("Flywheel", flywheelEnabled ? "ON" : "OFF");
        telemetry.addData("Target speed (ticks/s)", "%.0f", targetFlywheelSpeed);
        telemetry.addData("Measured speed (ticks/s)", "%.0f", measuredSpeed);
        telemetry.addData("Speed error (ticks/s)", "%.0f",
                targetFlywheelSpeed - measuredSpeed);
        telemetry.addData("Selected coefficient", selectedCoefficient);
        telemetry.addData("Coefficient adjustment step", "%.5f", getSelectedCoefficientStep());
        telemetry.addData("PIDF", "P %.5f | I %.5f | D %.5f | F %.5f", p, i, d, f);
        telemetry.addLine("Target should hold steady before feeding a ball in the main TeleOp.");
        telemetry.update();
    }

    private void handleControls() {
        boolean togglePressed = gamepad1.right_bumper;
        if (togglePressed && !previousFlywheelToggle) {
            flywheelEnabled = !flywheelEnabled;
        }
        previousFlywheelToggle = togglePressed;

        boolean targetIncreasePressed = gamepad1.dpad_up;
        if (targetIncreasePressed && !previousTargetIncrease) {
            targetFlywheelSpeed = Math.min(
                    maximumFlywheelSpeed,
                    targetFlywheelSpeed
                            + RobotTuning.FLYWHEEL_TARGET_ADJUSTMENT_TICKS_PER_SECOND);
        }
        previousTargetIncrease = targetIncreasePressed;

        boolean targetDecreasePressed = gamepad1.dpad_down;
        if (targetDecreasePressed && !previousTargetDecrease) {
            targetFlywheelSpeed = Math.max(
                    0.0,
                    targetFlywheelSpeed
                            - RobotTuning.FLYWHEEL_TARGET_ADJUSTMENT_TICKS_PER_SECOND);
        }
        previousTargetDecrease = targetDecreasePressed;

        boolean selectPressed = gamepad1.x;
        if (selectPressed && !previousSelect) {
            Coefficient[] coefficients = Coefficient.values();
            selectedCoefficient = coefficients[
                    (selectedCoefficient.ordinal() + 1) % coefficients.length];
        }
        previousSelect = selectPressed;

        boolean increasePressed = gamepad1.dpad_right;
        if (increasePressed && !previousCoefficientIncrease) {
            adjustSelectedCoefficient(1.0);
        }
        previousCoefficientIncrease = increasePressed;

        boolean decreasePressed = gamepad1.dpad_left;
        if (decreasePressed && !previousCoefficientDecrease) {
            adjustSelectedCoefficient(-1.0);
        }
        previousCoefficientDecrease = decreasePressed;

        boolean restorePressed = gamepad1.b;
        if (restorePressed && !previousRestore) {
            copyOriginalPidf();
            applyPidf();
        }
        previousRestore = restorePressed;

        boolean savePressed = gamepad1.a;
        if (savePressed && !previousSave) {
            RobotTuning.saveTargetSpeed(hardwareMap.appContext, targetFlywheelSpeed);
            RobotTuning.saveVelocityPidf(hardwareMap.appContext, p, i, d, f);
        }
        previousSave = savePressed;
    }

    private void adjustSelectedCoefficient(double direction) {
        switch (selectedCoefficient) {
            case P:
                p = Math.max(0.0, p + direction * P_ADJUSTMENT_STEP);
                break;
            case I:
                i = Math.max(0.0, i + direction * I_ADJUSTMENT_STEP);
                break;
            case D:
                d = Math.max(0.0, d + direction * D_ADJUSTMENT_STEP);
                break;
            case F:
                f = Math.max(0.0, f + direction * F_ADJUSTMENT_STEP);
                break;
        }
        applyPidf();
    }

    private double getSelectedCoefficientStep() {
        switch (selectedCoefficient) {
            case P:
                return P_ADJUSTMENT_STEP;
            case I:
                return I_ADJUSTMENT_STEP;
            case D:
                return D_ADJUSTMENT_STEP;
            case F:
                return F_ADJUSTMENT_STEP;
            default:
                return 0.0;
        }
    }

    private void applyPidf() {
        flywheel.setVelocityPIDFCoefficients(p, i, d, f);
    }

    private void copyOriginalPidf() {
        p = originalP;
        i = originalI;
        d = originalD;
        f = originalF;
    }

    @Override
    public void stop() {
        if (flywheel != null) {
            flywheel.setPower(0.0);
        }
    }
}
