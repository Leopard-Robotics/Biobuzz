# Tank Shooter Robot Setup

The FTC hardware configuration is stored on the Robot Controller/Control Hub, not in this Android project. Create or update a Robot Configuration with these exact device names and device types:

| Configuration name | FTC device type | Assigned mechanism |
| --- | --- | --- |
| `left_driver` | DC Motor | Left tank-drive motor |
| `right_driver` | DC Motor | Right tank-drive motor |
| `flywheel` | DC Motor | Shooter flywheel motor with a working encoder |
| `intake` | DC Motor | Intake motor |
| `transfer` | CR Servo | Ball transfer |
| `wedge_servo` | Standard Servo | Up/down wedge |

Select the actual motor model for each motor in the Robot Configuration. The flywheel target is in encoder ticks per second, so velocity control depends on the flywheel motor type and encoder being configured correctly. The source uses `left_driver` reversed and the other motors forward as its initial wiring assumption. Verify drive and mechanism direction with the robot safely raised or mechanisms clear before running at full speed.

## Driver controls

- **Gamepad 1:** left and right sticks independently drive the left and right sides.
- **Gamepad 2 X:** toggle the flywheel on or off.
- **Gamepad 2 D-pad up/down:** adjust flywheel target by 50 ticks/second per press.
- **Gamepad 2 Y:** save the current target speed on the Robot Controller.
- **Gamepad 2 A:** feed forward only after measured flywheel speed stays within the ready window.
- **Gamepad 2 B:** reverse the transfer to clear a jam.
- **Gamepad 2 right/left trigger:** intake forward/reverse.
- **Gamepad 2 right/left bumper:** wedge up/down.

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
