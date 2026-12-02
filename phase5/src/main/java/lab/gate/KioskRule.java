package lab.gate;
// Pure: asking for kiosk mode is not the same as having it. Without the device-owner role it cannot be enforced.
final class KioskRule {
 enum State { OFF, NEEDS_OWNER, ON }
 static State state(boolean wanted,boolean owner){ return !wanted?State.OFF:owner?State.ON:State.NEEDS_OWNER; }
}
