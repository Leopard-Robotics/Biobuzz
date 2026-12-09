# Tank Shooter Robot Setup

The FTC hardware configuration is stored on the Robot Controller/Control Hub, not in this Android project. Create or update a Robot Configuration with these exact device names and device types:

| Configuration name | FTC device type | Assigned mechanism |
| --- | --- | --- |
| `left_driver` | DC Motor | Left tank-drive motor |
| `right_driver` | DC Motor | Right tank-drive motor |
| `flywheel` | DC Motor | Shooter flywheel motor with a working encoder |
| `intake` | DC Motor | Intake motor |
| `transfer` | CR Servo | Ball transfer |
| ~~`wedge_servo`~~ | Standard Servo | Up/down wedge (disabled in code for now; not needed in the config) |

Select the actual motor model for each motor in the Robot Configuration. The flywheel target is in encoder ticks per second, so velocity control depends on the flywheel motor type and encoder being configured correctly. The source uses `left_driver` reversed and the other motors forward as its initial wiring assumption. Verify drive and mechanism direction with the robot safely raised or mechanisms clear before running at full speed.

## Driver controls

- **Gamepad 1:** left and right sticks independently drive the left and right sides.
- **Gamepad 2 X:** toggle the flywheel on or off.
- **Gamepad 2 D-pad up/down:** adjust flywheel target by 50 ticks/second per press.
- **Gamepad 2 Y:** save the current target speed on the Robot Controller.
- **Gamepad 2 right bumper:** hold to feed forward (runs whether or not the flywheel is up to speed).
- **Gamepad 2 B:** reverse the transfer to clear a jam.
- **Gamepad 2 right/left trigger:** intake forward/reverse.
- ~~**Gamepad 2 right/left bumper:** wedge up/down.~~ (wedge disabled for now)

The initial target is 1800 ticks/second, the ready window is 5% of target (with a 25 ticks/second minimum), and speed must remain in that window for 250 ms before feeding. These are starting values; tune them with the real flywheel, game element, and shooting position. Use the telemetry target, measured speed, error, and readiness indicators while testing.

## Flywheel PIDF tuning

Run **Shooter Velocity Tuner** with the robot stable and the flywheel area clear.

- **Right bumper:** toggle flywheel.
- **D-pad up/down:** change target speed by 50 ticks/second.
- **X:** select the next PIDF coefficient (P, I, D, F).
- **D-pad right/left:** increase/decrease the selected coefficient by its displayed small tuning step.
- **A:** save the target speed and PIDF values for later use by **Tank Shooter TeleOp**.
- **B:** restore the velocity PIDF values read from the flywheel when this tuner was initialized. Press A afterward if those values should become the saved values.

Start with the motor type's Hub coefficients. Adjust the target speed to find the trajectory from the chosen repeatable shooting position; then adjust PIDF only if measured speed does not track that target smoothly. The saved values live in Robot Controller app preferences and remain available across OpMode changes and normal app restarts.

## FTC Dashboard

The project now includes FTC Dashboard 0.6.0. Connect your laptop/phone to the Control Hub Wi-Fi, start **Tank Shooter TeleOp**, then open **http://192.168.43.1:8080/dash** in a browser. With a Robot Controller phone, use **http://192.168.49.1:8080/dash**.

The OpMode sends its regular telemetry to both the Driver Station and Dashboard. In Dashboard, open the **Graph** view and select the numeric series **Target velocity**, **Measured velocity**, and **Velocity error**. The OpMode also publishes **Flywheel acceleration (ticks/s^2)** to help show spin-up and recovery. Keep the robot connected and the TeleOp running while graphing.

Open the **Config** view and select **DashboardConfig**. Changes are read while the OpMode runs:

- `targetFlywheelTicksPerSecond`: live velocity setpoint, bounded by the configured motor's achievable maximum.
- `useCustomFlywheelPidf`: enable custom velocity-loop coefficients. Leave false to retain the Hub/motor-type coefficients.
- `flywheelP`, `flywheelI`, `flywheelD`, `flywheelF`: live coefficients; edits are applied to the motor controller and saved for later OpModes.
- `flywheelReadyToleranceTicksPerSecond`, `flywheelReadyDwellMilliseconds`: feed readiness window and required stable time.
- `driveSpeedMultiplier`: scales both drive motors.
- `intakePower`, `transferPower`: scale existing gamepad-operated mechanisms.
- ~~`wedgeDownPosition`, `wedgeUpPosition`: servo positions, clipped to the legal 0–1 range.~~ (wedge disabled for now)

Only tune on a secured robot with the mechanism area clear. Dashboard access and graphing were verified from the SDK integration and compilation; actual motor response and shot performance still need testing on the robot.
