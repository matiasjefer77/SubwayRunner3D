package com.runner.subway3d;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class RunnerRenderer implements GLSurfaceView.Renderer {
    private int program;
    private FloatBuffer cubeBuffer;
    private final float[] projMatrix = new float[16];
    private final float[] viewMatrix = new float[16];
    private final float[] mvpMatrix = new float[16];
    private final float[] modelMatrix = new float[16];

    private int currentLane = 0; // -1 kiri, 0 tengah, 1 kanan
    private float playerX = 0f, playerY = 0.5f, velocityY = 0f;
    private boolean isJumping = false, isSliding = false;
    private int slideTimer = 0;
    private float gameSpeed = 0.25f;
    private boolean gameOver = false;

    private static class Obstacle {
        int lane;
        float z;
        float height;
        float r, g, b;
        Obstacle(int lane, float z, float height, float r, float g, float b) {
            this.lane = lane; this.z = z; this.height = height;
            this.r = r; this.g = g; this.b = b;
        }
    }

    private final List<Obstacle> obstacles = new ArrayList<>();
    private final Random random = new Random();
    private float spawnTimer = 0f;

    private final float[] cubeCoords = {
        -0.5f,-0.5f, 0.5f,  0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,  0.5f,-0.5f,-0.5f,
        -0.5f, 0.5f,-0.5f, -0.5f, 0.5f, 0.5f,  0.5f, 0.5f, 0.5f,
        -0.5f, 0.5f,-0.5f,  0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f,  0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f,
         0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,  0.5f, 0.5f, 0.5f,
         0.5f,-0.5f,-0.5f,  0.5f, 0.5f, 0.5f,  0.5f,-0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f,-0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f,-0.5f
    };

    public void moveLeft() {
        if (gameOver) { resetGame(); return; }
        if (currentLane > -1) currentLane--;
    }

    public void moveRight() {
        if (gameOver) { resetGame(); return; }
        if (currentLane < 1) currentLane++;
    }

    public void jump() {
        if (gameOver) { resetGame(); return; }
        if (!isJumping) {
            isJumping = true;
            isSliding = false;
            velocityY = 0.28f;
        }
    }

    public void slide() {
        if (gameOver) { resetGame(); return; }
        isSliding = true;
        slideTimer = 35;
        if (isJumping) velocityY = -0.35f;
    }

    private void resetGame() {
        currentLane = 0;
        playerX = 0f;
        playerY = 0.5f;
        velocityY = 0f;
        isJumping = false;
        isSliding = false;
        obstacles.clear();
        gameOver = false;
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES20.glClearColor(0.53f, 0.81f, 0.92f, 1.0f); // Langit biru cerah
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);

        ByteBuffer bb = ByteBuffer.allocateDirect(cubeCoords.length * 4);
        bb.order(ByteOrder.nativeOrder());
        cubeBuffer = bb.asFloatBuffer();
        cubeBuffer.put(cubeCoords);
        cubeBuffer.position(0);

        String vShader =
            "uniform mat4 uMVPMatrix;" +
            "attribute vec4 vPosition;" +
            "void main() { gl_Position = uMVPMatrix * vPosition; }";
        String fShader =
            "precision mediump float;" +
            "uniform vec4 vColor;" +
            "void main() { gl_FragColor = vColor; }";

        int vs = loadShader(GLES20.GL_VERTEX_SHADER, vShader);
        int fs = loadShader(GLES20.GL_FRAGMENT_SHADER, fShader);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        float ratio = (float) width / height;
        Matrix.perspectiveM(projMatrix, 0, 60f, ratio, 0.1f, 100f);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        Matrix.setLookAtM(viewMatrix, 0, 0f, 3.8f, 6.5f, 0f, 1.2f, -10f, 0f, 1f, 0f);

        if (!gameOver) updateLogic();

        // Gambar Lintasan Rel (3 Jalur)
        drawBox(0f, -0.1f, -20f, 6.5f, 0.2f, 60f, 0.25f, 0.25f, 0.28f);
        drawBox(-2f, 0.01f, -20f, 0.2f, 0.05f, 60f, 0.7f, 0.7f, 0.75f);
        drawBox(0f, 0.01f, -20f, 0.2f, 0.05f, 60f, 0.7f, 0.7f, 0.75f);
        drawBox(2f, 0.01f, -20f, 0.2f, 0.05f, 60f, 0.7f, 0.7f, 0.75f);

        // Gambar Pemain
        float pHeight = isSliding ? 0.5f : 1.2f;
        float pCenterY = isSliding ? 0.25f : (playerY + 0.1f);
        if (gameOver) {
            drawBox(playerX, pCenterY, 0f, 0.8f, pHeight, 0.8f, 1f, 0.1f, 0.1f);
        } else {
            drawBox(playerX, pCenterY, 0f, 0.8f, pHeight, 0.8f, 0.1f, 0.4f, 1f);
        }

        // Gambar Rintangan (Kereta & Palang)
        for (Obstacle obs : obstacles) {
            float obsX = obs.lane * 2f;
            float obsZScale = obs.height > 1.5f ? 5.0f : 0.6f;
            drawBox(obsX, obs.height / 2f, obs.z, 1.4f, obs.height, obsZScale, obs.r, obs.g, obs.b);
        }
    }

    private void updateLogic() {
        float targetX = currentLane * 2f;
        playerX += (targetX - playerX) * 0.25f;

        if (isJumping) {
            playerY += velocityY;
            velocityY -= 0.018f;
            if (playerY <= 0.5f) {
                playerY = 0.5f;
                isJumping = false;
            }
        }

        if (isSliding) {
            slideTimer--;
            if (slideTimer <= 0) isSliding = false;
        }

        spawnTimer += gameSpeed;
        if (spawnTimer > 6.5f) {
            spawnTimer = 0f;
            int lane = random.nextInt(3) - 1;
            boolean isTrain = random.nextBoolean();
            if (isTrain) {
                obstacles.add(new Obstacle(lane, -45f, 2.2f, 0.9f, 0.6f, 0.1f)); // Kereta Kuning
            } else {
                obstacles.add(new Obstacle(lane, -45f, 0.9f, 0.9f, 0.2f, 0.2f)); // Palang Merah
            }
        }

        for (int i = obstacles.size() - 1; i >= 0; i--) {
            Obstacle obs = obstacles.get(i);
            obs.z += gameSpeed;
            float obsHalfLen = obs.height > 1.5f ? 2.5f : 0.3f;

            if (obs.lane == currentLane && Math.abs(obs.z) < (obsHalfLen + 0.35f)) {
                float playerBottom = playerY - 0.5f;
                if (playerBottom < obs.height - 0.1f) {
                    gameOver = true;
                }
            }
            if (obs.z > 10f) obstacles.remove(i);
        }
    }

    private void drawBox(float x, float y, float z, float sx, float sy, float sz, float r, float g, float b) {
        GLES20.glUseProgram(program);
        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, x, y, z);
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz);

        float[] temp = new float[16];
        Matrix.multiplyMM(temp, 0, viewMatrix, 0, modelMatrix, 0);
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, temp, 0);

        int posHandle = GLES20.glGetAttribLocation(program, "vPosition");
        GLES20.glEnableVertexAttribArray(posHandle);
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 12, cubeBuffer);

        int colorHandle = GLES20.glGetUniformLocation(program, "vColor");
        GLES20.glUniform4f(colorHandle, r, g, b, 1.0f);

        int mvpHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix");
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0);

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
        GLES20.glDisableVertexAttribArray(posHandle);
    }

    private int loadShader(int type, String code) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, code);
        GLES20.glCompileShader(shader);
        return shader;
    }
}
