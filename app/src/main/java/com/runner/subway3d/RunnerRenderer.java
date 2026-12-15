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
    private final MainActivity activity;
    private int program, coinVertexCount = 0, playerTex = 0, trainTex = 0, coinTex = 0;
    private FloatBuffer cubeBuffer, normalBuffer, uvBuffer, coinBuffer, coinNormalBuffer;
    private ObjLoader playerModel, trainModel, coinModel;
    private final float[] projMatrix = new float[16], viewMatrix = new float[16], mvpMatrix = new float[16], modelMatrix = new float[16];
    private int currentLane = 0, slideTimer = 0, score = 0, coins = 0, frameCount = 0;
    private float playerX = 0f, playerY = 0f, velocityY = 0f, gameSpeed = 0.28f, runCycle = 0f, trackOffset = 0f, spawnTimer = 0f, coinSpin = 0f;
    private boolean isJumping = false, isSliding = false, gameOver = false;

    private static class Obstacle { int lane; float z, r, g, b; boolean isTrain; Obstacle(int l, float z, boolean t, float r, float g, float b) { this.lane=l; this.z=z; this.isTrain=t; this.r=r; this.g=g; this.b=b; } }
    private static class Coin { int lane; float y, z; Coin(int l, float y, float z) { this.lane=l; this.y=y; this.z=z; } }
    private final List<Obstacle> obstacles = new ArrayList<>();
    private final List<Coin> coinList = new ArrayList<>();
    private final Random random = new Random();

    private final float[] cubeCoords = {
        -0.5f,-0.5f, 0.5f, 0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f, 0.5f,-0.5f, -0.5f,-0.5f,-0.5f, 0.5f, 0.5f,-0.5f,  0.5f,-0.5f,-0.5f,
        -0.5f, 0.5f,-0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f,-0.5f, 0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f,
         0.5f,-0.5f,-0.5f, 0.5f, 0.5f,-0.5f, 0.5f, 0.5f, 0.5f,  0.5f,-0.5f,-0.5f, 0.5f, 0.5f, 0.5f,  0.5f,-0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f, 0.5f, -0.5f,-0.5f,-0.5f,-0.5f, 0.5f, 0.5f, -0.5f, 0.5f,-0.5f
    };
    private final float[] cubeNormals = {
        0,0,1,0,0,1,0,0,1,0,0,1,0,0,1,0,0,1, 0,0,-1,0,0,-1,0,0,-1,0,0,-1,0,0,-1,0,0,-1,
        0,1,0,0,1,0,0,1,0,0,1,0,0,1,0,0,1,0, 0,-1,0,0,-1,0,0,-1,0,0,-1,0,0,-1,0,0,-1,0,
        1,0,0,1,0,0,1,0,0,1,0,0,1,0,0,1,0,0, -1,0,0,-1,0,0,-1,0,0,-1,0,0,-1,0,0,-1,0,0
    };

    public RunnerRenderer(MainActivity activity) { this.activity = activity; }
    public void moveLeft() { if (gameOver) resetGame(); else if (currentLane > -1) currentLane--; }
    public void moveRight() { if (gameOver) resetGame(); else if (currentLane < 1) currentLane++; }
    public void jump() { if (gameOver) { resetGame(); return; } if (!isJumping) { isJumping = true; isSliding = false; velocityY = 0.30f; } }
    public void slide() { if (gameOver) { resetGame(); return; } isSliding = true; slideTimer = 32; if (isJumping) velocityY = -0.38f; }
    private void resetGame() { currentLane = 0; playerX = 0f; playerY = 0f; velocityY = 0f; isJumping = false; isSliding = false; gameSpeed = 0.28f; score = 0; coins = 0; obstacles.clear(); coinList.clear(); gameOver = false; }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES20.glClearColor(0.55f, 0.80f, 0.98f, 1.0f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        cubeBuffer = makeBuffer(cubeCoords); normalBuffer = makeBuffer(cubeNormals); uvBuffer = makeBuffer(new float[600]);
        buildCoinMesh(20);

        playerModel = ObjLoader.loadFromAsset(activity, "player.obj");
        playerTex = TextureHelper.loadTextureFromAsset(activity, "player.png");
        trainModel = ObjLoader.loadFromAsset(activity, "train.obj");
        trainTex = TextureHelper.loadTextureFromAsset(activity, "train.png");
        coinModel = ObjLoader.loadFromAsset(activity, "coin.obj");
        coinTex = TextureHelper.loadTextureFromAsset(activity, "coin.png");

        String vShader = "uniform mat4 uMVPMatrix; uniform mat4 uModelMatrix; attribute vec4 vPosition; attribute vec3 vNormal; attribute vec2 vTexCoord; varying vec3 vWorldNormal; varying float vDepth; varying vec2 vUV; void main() { vec4 pos = uMVPMatrix * vPosition; gl_Position = pos; vDepth = pos.z; vUV = vTexCoord; vWorldNormal = normalize(mat3(uModelMatrix) * vNormal); }";
        String fShader = "precision mediump float; uniform vec4 vColor; uniform sampler2D uTexture; uniform int uHasTex; varying vec3 vWorldNormal; varying float vDepth; varying vec2 vUV; void main() { vec4 base = (uHasTex == 1) ? texture2D(uTexture, vUV) : vColor; float diff = max(dot(normalize(vWorldNormal), normalize(vec3(0.45, 0.85, 0.35))), 0.0); vec3 lit = base.rgb * (0.50 + 0.55 * diff); float fog = clamp((vDepth - 35.0) / 55.0, 0.0, 1.0); gl_FragColor = vec4(mix(lit, vec3(0.55, 0.80, 0.98), fog), base.a); }";
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, loadShader(GLES20.GL_VERTEX_SHADER, vShader));
        GLES20.glAttachShader(program, loadShader(GLES20.GL_FRAGMENT_SHADER, fShader));
        GLES20.glLinkProgram(program);
    }

    private void buildCoinMesh(int segs) {
        float[] v = new float[segs * 36], n = new float[segs * 36]; int idx = 0; float r = 0.5f, h = 0.12f;
        for (int i = 0; i < segs; i++) {
            double a1 = 2.0 * Math.PI * i / segs, a2 = 2.0 * Math.PI * (i + 1) / segs;
            float x1 = (float)(Math.cos(a1) * r), y1 = (float)(Math.sin(a1) * r), x2 = (float)(Math.cos(a2) * r), y2 = (float)(Math.sin(a2) * r);
            idx = addTri(v, n, idx, 0,0,h, x1,y1,h, x2,y2,h, 0,0,1); idx = addTri(v, n, idx, 0,0,-h, x2,y2,-h, x1,y1,-h, 0,0,-1);
            idx = addTri(v, n, idx, x1,y1,h, x1,y1,-h, x2,y2,-h, x1,y1,0); idx = addTri(v, n, idx, x1,y1,h, x2,y2,-h, x2,y2,h, x2,y2,0);
        }
        coinVertexCount = idx / 3; coinBuffer = makeBuffer(v); coinNormalBuffer = makeBuffer(n);
    }
    private int addTri(float[] v, float[] n, int i, float x1,float y1,float z1, float x2,float y2,float z2, float x3,float y3,float z3, float nx,float ny,float nz) {
        float[] p = {x1,y1,z1, x2,y2,z2, x3,y3,z3};
        for (int k = 0; k < 3; k++) { v[i]=p[k*3]; n[i++]=nx; v[i]=p[k*3+1]; n[i++]=ny; v[i]=p[k*3+2]; n[i++]=nz; }
        return i;
    }
    private FloatBuffer makeBuffer(float[] a) { ByteBuffer bb = ByteBuffer.allocateDirect(a.length * 4); bb.order(ByteOrder.nativeOrder()); FloatBuffer fb = bb.asFloatBuffer(); fb.put(a); fb.position(0); return fb; }
    @Override public void onSurfaceChanged(GL10 u, int w, int h) { GLES20.glViewport(0, 0, w, h); Matrix.perspectiveM(projMatrix, 0, 62f, (float)w/h, 0.1f, 120f); }

    @Override
    public void onDrawFrame(GL10 u) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        Matrix.setLookAtM(viewMatrix, 0, playerX * 0.4f, 4.2f + playerY * 0.5f, 6.8f, playerX * 0.3f, 1.4f + playerY * 0.4f, -12f, 0f, 1f, 0f);
        if (!gameOver) { updateLogic(); if (++frameCount % 4 == 0) score++; }
        activity.updateHUD(score, coins, gameOver);
        drawScene();
    }

    private void drawScene() {
        drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, 0f, -0.15f, -35f, 0f, 7.2f, 0.3f, 95f, 0.32f, 0.30f, 0.28f);
        drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, -4.3f, 0.12f, -35f, 0f, 1.4f, 0.55f, 95f, 0.68f, 0.68f, 0.72f);
        drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, 4.3f, 0.12f, -35f, 0f, 1.4f, 0.55f, 95f, 0.68f, 0.68f, 0.72f);
        for (int lane = -1; lane <= 1; lane++) {
            drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, lane*2f - 0.45f, 0.04f, -35f, 0f, 0.11f, 0.09f, 95f, 0.82f, 0.85f, 0.90f);
            drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, lane*2f + 0.45f, 0.04f, -35f, 0f, 0.11f, 0.09f, 95f, 0.82f, 0.85f, 0.90f);
        }
        for (float z = 6f; z > -80f; z -= 3.0f) {
            for (int lane = -1; lane <= 1; lane++) drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, lane*2f, 0.01f, z + trackOffset, 0f, 1.35f, 0.04f, 0.48f, 0.44f, 0.27f, 0.16f);
        }
        for (float z = 0f; z > -85f; z -= 12f) {
            float gz = z + (trackOffset * 4f) % 12f;
            drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, -7.6f, 4.8f, gz, 0f, 4.6f, 9.6f, 9.2f, 0.86f, 0.44f, 0.34f);
            drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, 7.6f, 5.6f, gz - 4f, 0f, 4.6f, 11.2f, 9.2f, 0.32f, 0.54f, 0.76f);
            for (float wy = 2.0f; wy <= 8.0f; wy += 2.0f) {
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, -5.28f, wy, gz - 2.0f, 0f, 0.06f, 1.1f, 2.2f, 0.75f, 0.92f, 1.0f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, -5.28f, wy, gz + 2.0f, 0f, 0.06f, 1.1f, 2.2f, 0.75f, 0.92f, 1.0f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, 5.28f, wy, gz - 6.0f, 0f, 0.06f, 1.1f, 2.2f, 0.98f, 0.92f, 0.65f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, 5.28f, wy, gz - 2.0f, 0f, 0.06f, 1.1f, 2.2f, 0.98f, 0.92f, 0.65f);
            }
        }
        drawObj(coinBuffer, coinNormalBuffer, uvBuffer, coinVertexCount, 0, playerX, 0.06f, 0f, 90f, 0.75f, 0.75f, 0.05f, 0.1f, 0.1f, 0.12f);

        if (playerModel != null) {
            drawObj(playerModel.vertexBuffer, playerModel.normalBuffer, playerModel.uvBuffer, playerModel.vertexCount, playerTex, playerX, playerY, 0f, 180f, 1.7f, (isSliding ? 0.75f : 1.7f), 1.7f, 1f, 1f, 1f);
        } else {
            float swing = (float) Math.sin(runCycle) * 0.35f;
            if (isSliding) {
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX, playerY + 0.35f, 0f, 0f, 0.7f, 0.5f, 0.9f, 0.1f, 0.48f, 0.96f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX, playerY + 0.65f, -0.2f, 0f, 0.45f, 0.35f, 0.45f, 0.95f, 0.15f, 0.15f);
            } else {
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX - 0.18f, playerY + 0.35f, swing * 0.6f, 0f, 0.22f, 0.7f, 0.25f, 0.15f, 0.22f, 0.38f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX + 0.18f, playerY + 0.35f, -swing * 0.6f, 0f, 0.22f, 0.7f, 0.25f, 0.15f, 0.22f, 0.38f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX, playerY + 1.05f, 0f, 0f, 0.62f, 0.75f, 0.38f, 0.12f, 0.52f, 0.98f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX, playerY + 1.08f, 0.24f, 0f, 0.42f, 0.52f, 0.18f, 0.92f, 0.22f, 0.18f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX - 0.42f, playerY + 1.02f, -swing * 0.7f, 0f, 0.18f, 0.65f, 0.2f, 0.96f, 0.76f, 0.60f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX + 0.42f, playerY + 1.02f, swing * 0.7f, 0f, 0.18f, 0.65f, 0.2f, 0.96f, 0.76f, 0.60f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX, playerY + 1.65f, 0f, 0f, 0.44f, 0.44f, 0.44f, 0.96f, 0.76f, 0.60f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, playerX, playerY + 1.88f, -0.05f, 0f, 0.48f, 0.16f, 0.56f, 0.95f, 0.15f, 0.15f);
            }
        }

        for (Obstacle obs : obstacles) {
            float ox = obs.lane * 2f;
            if (obs.isTrain && trainModel != null) {
                drawObj(trainModel.vertexBuffer, trainModel.normalBuffer, trainModel.uvBuffer, trainModel.vertexCount, trainTex, ox, 0f, obs.z, 0f, 1.5f, 2.5f, 7.5f, obs.r, obs.g, obs.b);
            } else if (obs.isTrain) {
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, ox, 1.25f, obs.z, 0f, 1.55f, 2.5f, 7.5f, obs.r, obs.g, obs.b);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, ox, 1.15f, obs.z, 0f, 1.58f, 0.25f, 7.52f, 0.96f, 0.96f, 0.98f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, ox, 2.53f, obs.z, 0f, 1.45f, 0.12f, 7.4f, 0.85f, 0.88f, 0.92f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, ox, 1.78f, obs.z + 3.77f, 0f, 1.25f, 0.65f, 0.06f, 0.12f, 0.22f, 0.32f);
            } else {
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, ox - 0.6f, 0.5f, obs.z, 0f, 0.15f, 1.0f, 0.15f, 0.4f, 0.4f, 0.45f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, ox + 0.6f, 0.5f, obs.z, 0f, 0.15f, 1.0f, 0.15f, 0.4f, 0.4f, 0.45f);
                drawObj(cubeBuffer, normalBuffer, uvBuffer, 36, 0, ox, 0.82f, obs.z, 0f, 1.45f, 0.32f, 0.18f, 0.95f, 0.18f, 0.18f);
            }
        }
        for (Coin c : coinList) {
            if (coinModel != null) drawObj(coinModel.vertexBuffer, coinModel.normalBuffer, coinModel.uvBuffer, coinModel.vertexCount, coinTex, c.lane*2f, c.y, c.z, coinSpin, 0.58f, 0.58f, 0.58f, 1f, 0.84f, 0.05f);
            else drawObj(coinBuffer, coinNormalBuffer, uvBuffer, coinVertexCount, 0, c.lane*2f, c.y, c.z, coinSpin, 0.58f, 0.58f, 0.58f, 1f, 0.84f, 0.05f);
        }
    }

    private void updateLogic() {
        runCycle += 0.35f; coinSpin = (coinSpin + 5.0f) % 360f; trackOffset = (trackOffset + gameSpeed) % 3.0f;
        if (gameSpeed < 0.55f) gameSpeed += 0.00008f;
        playerX += ((currentLane * 2f) - playerX) * 0.28f;
        float groundHeight = 0f;
        for (Obstacle obs : obstacles) if (obs.isTrain && obs.lane == currentLane && Math.abs(obs.z) < 3.9f && playerY >= 2.2f) { groundHeight = 2.55f; break; }
        if (isJumping || playerY > groundHeight) { playerY += velocityY; velocityY -= 0.020f; if (playerY <= groundHeight) { playerY = groundHeight; velocityY = 0f; isJumping = false; } }
        if (isSliding && --slideTimer <= 0) isSliding = false;
        if ((spawnTimer += gameSpeed) > 9.5f) {
            spawnTimer = 0f; int lane = random.nextInt(3) - 1;
            if (random.nextInt(10) < 6) {
                int ct = random.nextInt(3);
                obstacles.add(new Obstacle(lane, -65f, true, ct==0?0.95f:(ct==1?0.15f:0.85f), ct==0?0.55f:(ct==1?0.65f:0.22f), ct==0?0.10f:(ct==1?0.45f:0.25f)));
                for (int k = 0; k < 4; k++) coinList.add(new Coin(lane, 3.05f, -62f - k*1.8f));
            } else {
                obstacles.add(new Obstacle(lane, -65f, false, 0.9f, 0.2f, 0.2f));
                for (int k = 0; k < 4; k++) coinList.add(new Coin(lane==1?0:lane+1, 0.7f, -63f - k*1.8f));
            }
        }
        for (int i = obstacles.size() - 1; i >= 0; i--) {
            Obstacle o = obstacles.get(i); o.z += gameSpeed;
            if (o.lane == currentLane && Math.abs(o.z) < ((o.isTrain?3.7f:0.25f) + 0.25f) && playerY < (o.isTrain?2.4f:0.9f) - 0.15f) gameOver = true;
            if (o.z > 12f) obstacles.remove(i);
        }
        for (int i = coinList.size() - 1; i >= 0; i--) {
            Coin c = coinList.get(i); c.z += gameSpeed;
            if (c.lane == currentLane && Math.abs(c.z) < 0.8f && Math.abs((playerY + 0.8f) - c.y) < 1.1f) { coins++; score += 10; coinList.remove(i); }
            else if (c.z > 10f) coinList.remove(i);
        }
    }

    private void drawObj(FloatBuffer vb, FloatBuffer nb, FloatBuffer tb, int count, int texId, float x, float y, float z, float rotY, float sx, float sy, float sz, float r, float g, float b) {
        GLES20.glUseProgram(program);
        Matrix.setIdentityM(modelMatrix, 0); Matrix.translateM(modelMatrix, 0, x, y, z);
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, (rotY==90f?1f:0f), (rotY==90f?0f:1f), 0f);
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz);
        float[] temp = new float[16]; Matrix.multiplyMM(temp, 0, viewMatrix, 0, modelMatrix, 0); Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, temp, 0);

        int pos = GLES20.glGetAttribLocation(program, "vPosition"); GLES20.glEnableVertexAttribArray(pos); GLES20.glVertexAttribPointer(pos, 3, GLES20.GL_FLOAT, false, 12, vb);
        int norm = GLES20.glGetAttribLocation(program, "vNormal"); GLES20.glEnableVertexAttribArray(norm); GLES20.glVertexAttribPointer(norm, 3, GLES20.GL_FLOAT, false, 12, nb);
        int uv = GLES20.glGetAttribLocation(program, "vTexCoord"); GLES20.glEnableVertexAttribArray(uv); GLES20.glVertexAttribPointer(uv, 2, GLES20.GL_FLOAT, false, 8, tb);

        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uHasTex"), texId > 0 ? 1 : 0);
        if (texId > 0) { GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId); GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0); }
        GLES20.glUniform4f(GLES20.glGetUniformLocation(program, "vColor"), r, g, b, 1.0f);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uMVPMatrix"), 1, false, mvpMatrix, 0);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uModelMatrix"), 1, false, modelMatrix, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
        GLES20.glDisableVertexAttribArray(pos); GLES20.glDisableVertexAttribArray(norm); GLES20.glDisableVertexAttribArray(uv);
    }

    private int loadShader(int t, String c) { int s = GLES20.glCreateShader(t); GLES20.glShaderSource(s, c); GLES20.glCompileShader(s); return s; }
}
