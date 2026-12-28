package sh.rikka.probe;

import android.app.Activity;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Has the graphics processor decode textures, and compares them with what other decoders make of them. */
public final class TexturesActivity extends Activity implements GLSurfaceView.Renderer {
    private static final int COLUMNS = 16;
    private static final String VERTEX = "#version 300 es\nin vec2 at; void main() { gl_Position = vec4(at, 0.0, 1.0); }";
    private static final String FRAGMENT = "#version 300 es\nprecision highp float; uniform highp sampler2D image; out vec4 color;"
            + "void main() { color = texelFetch(image, ivec2(gl_FragCoord.xy), 0); }";
    private static final int[] ASTC = {4, 4, 5, 4, 5, 5, 6, 5, 6, 6, 8, 5, 8, 6, 8, 8, 10, 5, 10, 6, 10, 8, 10, 10, 12, 10, 12, 12};
    private final StringBuilder report = new StringBuilder();
    private TextView text;
    private int program;
    private boolean isDone;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        text = new TextView(this);
        GLSurfaceView view = new GLSurfaceView(this);
        view.setEGLContextClientVersion(3);
        view.setRenderer(this);
        column.addView(text);
        column.addView(view, new LinearLayout.LayoutParams(200, 200));
        setContentView(column);
    }

    private static int shader(int kind, String source) {
        int shader = GLES30.glCreateShader(kind);
        GLES30.glShaderSource(shader, source);
        GLES30.glCompileShader(shader);
        return shader;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        program = GLES30.glCreateProgram();
        GLES30.glAttachShader(program, shader(GLES30.GL_VERTEX_SHADER, VERTEX));
        GLES30.glAttachShader(program, shader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT));
        GLES30.glLinkProgram(program);
        String extensions = GLES30.glGetString(GLES30.GL_EXTENSIONS);
        say("astc known: " + extensions.contains("GL_KHR_texture_compression_astc_ldr"));
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {}

    @Override
    public void onDrawFrame(GL10 gl) {
        if (isDone) {
            return;
        }
        isDone = true;
        try {
            for (int i = 0; i < ASTC.length; i += 2) {
                check("astc_" + ASTC[i] + "x" + ASTC[i + 1], 0x93B0 + i / 2, ASTC[i], ASTC[i + 1], 16, 4);
            }
            check("etc2_rgb", GLES30.GL_COMPRESSED_RGB8_ETC2, 4, 4, 8, 4);
            check("etc2_rgb_a1", GLES30.GL_COMPRESSED_RGB8_PUNCHTHROUGH_ALPHA1_ETC2, 4, 4, 8, 4);
            check("etc2_rgba", GLES30.GL_COMPRESSED_RGBA8_ETC2_EAC, 4, 4, 16, 4);
            check("eac_r11", GLES30.GL_COMPRESSED_R11_EAC, 4, 4, 8, 1);
            check("eac_rg11", GLES30.GL_COMPRESSED_RG11_EAC, 4, 4, 16, 2);
        } catch (IOException error) {
            say("cannot read: " + error);
        }
    }

    private void say(String line) {
        Log.i("Probe", line);
        report.append(line).append('\n');
        runOnUiThread(() -> text.setText(report));
    }

    private byte[] data(String name) throws IOException {
        try (InputStream stream = getResources().openRawResource(getResources().getIdentifier(name, "raw", getPackageName()))) {
            return stream.readAllBytes();
        }
    }

    private void check(String name, int format, int width, int height, int bytes, int channels) throws IOException {
        byte[] data = data(name);
        int pixelBytes = channels == 4 ? 4 : channels * 2;
        int rows = data.length / (bytes + width * height * pixelBytes) / COLUMNS;
        int blocks = COLUMNS * rows * bytes;
        int across = COLUMNS * width;
        int down = rows * height;
        ByteBuffer source = ByteBuffer.allocateDirect(blocks).order(ByteOrder.nativeOrder());
        source.put(data, 0, blocks);
        int[] made = new int[3];
        GLES30.glGenTextures(2, made, 0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, made[0]);
        GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, format, across, down);
        int half = rows / 2 * height;
        source.position(0).limit(blocks / 2);
        GLES30.glCompressedTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, across, half, format, blocks / 2, source);
        source.limit(blocks).position(blocks / 2);
        GLES30.glCompressedTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, half, across, half, format, blocks / 2, source);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, made[1]);
        GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_RGBA8, across, down);
        GLES30.glGenFramebuffers(1, made, 2);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, made[2]);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, made[1], 0);
        GLES30.glViewport(0, 0, across, down);
        GLES30.glUseProgram(program);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, made[0]);
        FloatBuffer corners = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer();
        corners.put(new float[] {-1f, -1f, 3f, -1f, -1f, 3f}).position(0);
        int at = GLES30.glGetAttribLocation(program, "at");
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        GLES30.glEnableVertexAttribArray(at);
        GLES30.glVertexAttribPointer(at, 2, GLES30.GL_FLOAT, false, 0, corners);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
        ByteBuffer drawn = ByteBuffer.allocateDirect(across * down * 4);
        GLES30.glReadPixels(0, 0, across, down, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, drawn);
        int wrong = 0;
        for (int pixel = 0; pixel < across * down; pixel++) {
            for (int channel = 0; channel < channels; channel++) {
                int place = blocks + pixel * pixelBytes;
                int expected = channels == 4 ? data[place + channel] & 255 : data[place + channel * 2 + 1] & 255;
                if (Math.abs(expected - (drawn.get(pixel * 4 + channel) & 255)) > 1) {
                    wrong++;
                    break;
                }
            }
        }
        int error = GLES30.glGetError();
        say(name + ": " + wrong + " of " + across * down + " pixels differ" + (error == 0 ? "" : ", error " + Integer.toHexString(error)));
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glDeleteFramebuffers(1, made, 2);
        GLES30.glDeleteTextures(2, made, 0);
    }
}
