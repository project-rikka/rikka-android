package sh.rikka.probe;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.TextView;

/** Tells what controllers and a captured pointer do. */
public final class InputActivity extends Activity {
    private static final int[] AXES = {MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ,
        MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y};
    private final StringBuilder lines = new StringBuilder();
    private TextView text;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        text = new TextView(this);
        text.setFocusable(true);
        text.setFocusableInTouchMode(true);
        text.setOnClickListener(view -> view.requestPointerCapture());
        text.setOnCapturedPointerListener((view, event) -> {
            say("captured " + MotionEvent.actionToString(event.getActionMasked()) + " " + event.getX() + " " + event.getY());
            if (event.getActionMasked() == MotionEvent.ACTION_BUTTON_PRESS && event.getActionButton() == MotionEvent.BUTTON_SECONDARY) {
                view.releasePointerCapture();
            }
            return true;
        });
        setContentView(text);
        text.requestFocus();
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            say("device " + id + " " + device.getName() + " sources " + Integer.toHexString(device.getSources())
                    + " axes " + device.getMotionRanges().size() + " vibrates " + device.getVibratorManager().getVibratorIds().length);
        }
    }

    private void say(String line) {
        Log.i("Probe", line);
        lines.insert(0, line + "\n");
        lines.setLength(Math.min(lines.length(), 2000));
        text.setText(lines);
    }

    @Override
    public void onPointerCaptureChanged(boolean has) {
        say("capture " + has);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        say("key " + KeyEvent.keyCodeToString(event.getKeyCode()) + " " + event.getAction() + " from " + event.getDeviceId()
                + " source " + Integer.toHexString(event.getSource()));
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            StringBuilder values = new StringBuilder("stick");
            for (int axis : AXES) {
                values.append(' ').append(event.getAxisValue(axis));
            }
            say(values.toString());
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
}
