package sh.rikka.probe;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.util.Log;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** A turning triangle in OpenGL ES, on a surface of its own. */
final class TriangleView extends GLSurfaceView implements GLSurfaceView.Renderer {
    private static final String VERTEX = "attribute vec2 at; uniform float turn; varying vec3 color;"
            + "void main() { float c = cos(turn), s = sin(turn);"
            + "gl_Position = vec4(mat2(c, s, -s, c) * at, 0.0, 1.0); color = vec3(at + 0.5, 0.8); }";
    private static final String FRAGMENT = "precision mediump float; varying vec3 color;"
            + "void main() { gl_FragColor = vec4(color, 1.0); }";
    private final FloatBuffer corners = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder())
            .asFloatBuffer().put(new float[] {0f, .8f, -.7f, -.4f, .7f, -.4f});
    private int program;
    private int frames;

    TriangleView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setRenderer(this);
    }

    private static int shader(int kind, String text) {
        int shader = GLES20.glCreateShader(kind);
        GLES20.glShaderSource(shader, text);
        GLES20.glCompileShader(shader);
        return shader;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        Log.i("Probe", "gles renderer " + GLES20.glGetString(GLES20.GL_RENDERER));
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, VERTEX));
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT));
        GLES20.glLinkProgram(program);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClearColor(.1f, .1f, .15f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glUseProgram(program);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "turn"), frames * .02f);
        int at = GLES20.glGetAttribLocation(program, "at");
        corners.position(0);
        GLES20.glEnableVertexAttribArray(at);
        GLES20.glVertexAttribPointer(at, 2, GLES20.GL_FLOAT, false, 0, corners);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
        if (++frames == 60) {
            Log.i("Probe", "drew 60 frames");
        }
    }
}
