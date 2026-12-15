package com.runner.subway3d;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private GLSurfaceView glView;
    private RunnerRenderer renderer;
    private TextView hudText, gameOverText;
    private float startX, startY;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FrameLayout root = new FrameLayout(this);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        renderer = new RunnerRenderer(this);
        glView.setRenderer(renderer);
        root.addView(glView);

        hudText = new TextView(this);
        hudText.setTextColor(Color.WHITE);
        hudText.setTextSize(20f);
        hudText.setTypeface(Typeface.DEFAULT_BOLD);
        hudText.setShadowLayer(4f, 2f, 2f, Color.BLACK);
        hudText.setPadding(36, 48, 36, 0);
        root.addView(hudText, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));

        gameOverText = new TextView(this);
        gameOverText.setTextColor(Color.YELLOW);
        gameOverText.setTextSize(26f);
        gameOverText.setTypeface(Typeface.DEFAULT_BOLD);
        gameOverText.setShadowLayer(6f, 3f, 3f, Color.BLACK);
        gameOverText.setGravity(Gravity.CENTER);
        gameOverText.setText("TERTABRAK!\nGeser layar untuk main lagi");
        gameOverText.setVisibility(TextView.GONE);
        root.addView(gameOverText, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        setContentView(root);
    }

    public void updateHUD(final int score, final int coins, final boolean isGameOver) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                hudText.setText("SKOR: " + score + "   |   KOIN: " + coins);
                gameOverText.setVisibility(isGameOver ? TextView.VISIBLE : TextView.GONE);
            }
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            startX = event.getX();
            startY = event.getY();
            return true;
        } else if (event.getAction() == MotionEvent.ACTION_UP) {
            float dx = event.getX() - startX;
            float dy = event.getY() - startY;
            if (Math.abs(dx) > Math.abs(dy)) {
                if (dx > 45) renderer.moveRight();
                else if (dx < -45) renderer.moveLeft();
            } else {
                if (dy < -45) renderer.jump();
                else if (dy > 45) renderer.slide();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onPause() { super.onPause(); glView.onPause(); }

    @Override
    protected void onResume() { super.onResume(); glView.onResume(); }
}
