package com.arcengtr.test;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Timer;
import java.util.TimerTask;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private GameView gameView;
    private SensorManager sensorManager;
    private Sensor accelerometer;

    private float tiltX = 0;
    private float tiltY = 0;

    private int laneCount = 3;
    private float baseSpeed = 10f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        showDifficultyDialog();
    }

    private void showDifficultyDialog() {
        String[] options = {"Łatwy (3 tory, wolno)", "Średni (4 tory, szybko)", "Trudny (5 torów, hardcore)"};

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Wybierz poziom trudności");
        builder.setItems(options, (dialog, which) -> {
            switch (which) {
                case 0: laneCount = 3; baseSpeed = 10f; break;
                case 1: laneCount = 4; baseSpeed = 15f; break;
                case 2: laneCount = 5; baseSpeed = 22f; break;
            }
            startGame();
        });
        builder.setCancelable(false);
        builder.show();
    }

    private void startGame() {
        gameView = new GameView(this, laneCount, baseSpeed);
        setContentView(gameView);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            tiltX = -event.values[0];
            tiltY = event.values[1];

            if (gameView != null) {
                gameView.updateSensorInput(tiltX, tiltY);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override
    protected void onResume() {
        super.onResume();
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
        if (gameView != null) gameView.stopGame();
    }

    class GameView extends View {
        private Paint paint;
        private int lanes;
        private float currentSpeed;
        private float initialSpeed;

        private float playerX;
        private float playerY;
        private float playerRadius = 40f;

        private List<Obstacle> obstacles = new ArrayList<>();
        private Random random = new Random();

        private boolean isRunning = true;
        private int score = 0;
        private Handler handler = new Handler(Looper.getMainLooper());

        private String currentEvent = "Norma";
        private int eventColor = Color.DKGRAY;
        private Timer eventTimer;

        public GameView(Context context, int lanes, float speed) {
            super(context);
            this.lanes = lanes;
            this.initialSpeed = speed;
            this.currentSpeed = speed;
            this.paint = new Paint();

            startEventTimer();

            final Runnable gameLoop = new Runnable() {
                @Override
                public void run() {
                    if (isRunning) {
                        update();
                        invalidate();
                        handler.postDelayed(this, 16);
                    }
                }
            };
            handler.post(gameLoop);
        }

        private void startEventTimer() {
            eventTimer = new Timer();
            eventTimer.schedule(new TimerTask() {
                @Override
                public void run() {
                    if (!isRunning) return;

                    int eventType = random.nextInt(4);
                    runOnUiThread(() -> applyEvent(eventType));
                }
            }, 2000, 5000); // Start po 2s, co 5s zmiana
        }

        private void applyEvent(int type) {
            switch (type) {
                case 0:
                    currentEvent = "Warunki: Normalne";
                    eventColor = Color.parseColor("#333333");
                    break;
                case 1:
                    currentEvent = "Warunki: Kałuże! (Ślisko)";
                    eventColor = Color.parseColor("#2c3e50");
                    break;
                case 2:
                    currentEvent = "Warunki: Żwir! (Trzęsie)";
                    eventColor = Color.parseColor("#5d4037");
                    break;
                case 3:
                    currentEvent = "Warunki: Z górki! (Szybko)";
                    eventColor = Color.DKGRAY;
                    currentSpeed += 10;
                    break;
            }
        }

        public void updateSensorInput(float x, float y) {
            float moveX = x * 5;

            float speedMod = y * 2;
            currentSpeed = Math.max(5, initialSpeed + speedMod);

            playerX += moveX;

            if (playerX < playerRadius) playerX = playerRadius;
            if (playerX > getWidth() - playerRadius) playerX = getWidth() - playerRadius;
        }

        private void update() {

            if (random.nextInt(100) < 5) {
                float laneWidth = getWidth() / (float) lanes;
                int randomLane = random.nextInt(lanes);
                float obsX = (randomLane * laneWidth) + (laneWidth / 2);
                obstacles.add(new Obstacle(obsX, -100));
            }

            Iterator<Obstacle> iter = obstacles.iterator();
            while (iter.hasNext()) {
                Obstacle obs = iter.next();
                obs.y += currentSpeed;

                float dx = playerX - obs.x;
                float dy = playerY - obs.y;
                double distance = Math.sqrt(dx*dx + dy*dy);

                if (distance < (playerRadius + obs.radius)) {
                    gameOver();
                }

                if (obs.y > getHeight()) {
                    iter.remove();
                    score++;
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            canvas.drawColor(eventColor);

            if (playerY == 0) {
                playerY = getHeight() - 200;
                playerX = getWidth() / 2f;
            }

            paint.setColor(Color.GRAY);
            paint.setStrokeWidth(5);
            float laneWidth = getWidth() / (float) lanes;
            for (int i = 1; i < lanes; i++) {
                canvas.drawLine(i * laneWidth, 0, i * laneWidth, getHeight(), paint);
            }

            paint.setColor(Color.CYAN);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(playerX, playerY, playerRadius, paint);

            paint.setColor(Color.BLUE);
            canvas.drawCircle(playerX, playerY, playerRadius/2, paint);

            for (Obstacle obs : obstacles) {
                paint.setColor(Color.RED);
                canvas.drawCircle(obs.x, obs.y, obs.radius, paint);
                paint.setColor(Color.parseColor("#8B0000"));
                canvas.drawCircle(obs.x, obs.y, obs.radius/2, paint);
            }

            paint.setColor(Color.WHITE);
            paint.setTextSize(60);
            paint.setFakeBoldText(true);
            canvas.drawText("Wynik: " + score, 50, 100, paint);

            paint.setTextSize(40);
            paint.setFakeBoldText(false);
            canvas.drawText(currentEvent, 50, 160, paint);
            canvas.drawText("Prędkość: " + (int)currentSpeed, 50, 210, paint);
        }

        private void gameOver() {
            isRunning = false;
            if (eventTimer != null) eventTimer.cancel();

            runOnUiThread(() -> {
                new AlertDialog.Builder(getContext())
                        .setTitle("Kraksa!")
                        .setMessage("Twój ślimak zderzył się z rywalem!\nWynik końcowy: " + score)
                        .setPositiveButton("Jeszcze raz", (d, w) -> showDifficultyDialog())
                        .setNegativeButton("Wyjdź", (d, w) -> finish())
                        .setCancelable(false)
                        .show();
            });
        }

        public void stopGame() {
            isRunning = false;
            if (eventTimer != null) eventTimer.cancel();
        }
    }

    private static class Obstacle {
        float x, y;
        float radius = 40f;
        Obstacle(float x, float y) { this.x = x; this.y = y; }
    }
}