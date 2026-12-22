
package com.blade.aipro;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.util.DisplayMetrics;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.nio.ByteBuffer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;

public class CaptureService extends Service {

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private HandlerThread thread;
    private Handler handler;
    private TextRecognizer recognizer;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        createNotification();

        int resultCode = intent.getIntExtra("resultCode", 0);

        Intent data;
        if (Build.VERSION.SDK_INT >= 33) {
            data = intent.getParcelableExtra("data", Intent.class);
        } else {
            data = intent.getParcelableExtra("data");
        }

        if (data == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        MediaProjectionManager manager =
            (MediaProjectionManager) getSystemService(
                Context.MEDIA_PROJECTION_SERVICE);

        projection = manager.getMediaProjection(resultCode, data);

        if (projection == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        DisplayMetrics metrics = getResources().getDisplayMetrics();

        int width = metrics.widthPixels;
        int height = metrics.heightPixels;
        int density = metrics.densityDpi;

        thread = new HandlerThread("BladeCapture");
        thread.start();
        handler = new Handler(thread.getLooper());

        reader = ImageReader.newInstance(
            width, height, PixelFormat.RGBA_8888, 2);

        recognizer = TextRecognition.getClient(
            TextRecognizerOptions.DEFAULT_OPTIONS);

        reader.setOnImageAvailableListener(source -> {
            Image image = null;

            try {
                image = source.acquireLatestImage();

                if (image == null) return;

                Image.Plane plane = image.getPlanes()[0];
                ByteBuffer buffer = plane.getBuffer();

                int pixelStride = plane.getPixelStride();
                int rowStride = plane.getRowStride();
                int rowPadding = rowStride - pixelStride * width;

                Bitmap bitmap = Bitmap.createBitmap(
                    width + rowPadding / pixelStride,
                    height,
                    Bitmap.Config.ARGB_8888);

                bitmap.copyPixelsFromBuffer(buffer);

                Bitmap cropped = Bitmap.createBitmap(
                    bitmap, 0, 0, width, height);

                InputImage input = InputImage.fromBitmap(cropped, 0);

                recognizer.process(input)
                    .addOnSuccessListener(this::readText)
                    .addOnFailureListener(e -> {});

            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (image != null) image.close();
            }

        }, handler);

        display = projection.createVirtualDisplay(
            "BLADE_SCREEN",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.getSurface(),
            null,
            handler);

        projection.registerCallback(
            new MediaProjection.Callback() {
                @Override
                public void onStop() {
                    stopSelf();
                }
            },
            handler);

        return START_NOT_STICKY;
    }

    private void readText(Text result) {

        ArrayList<String> digits = new ArrayList<>();

        Pattern pattern = Pattern.compile(
            "\\\\b([0-9])\\\\s*(?:Small|Big)\\\\b",
            Pattern.CASE_INSENSITIVE);

        for (Text.TextBlock block : result.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {

                Matcher matcher = pattern.matcher(line.getText());

                while (matcher.find()) {
                    digits.add(matcher.group(1));
                }
            }
        }

        if (!digits.isEmpty()) {

            StringBuilder history = new StringBuilder();

            for (String digit : digits) {
                if (history.length() > 0) history.append(",");
                history.append(digit);
            }

            Intent broadcast = new Intent(
                "com.blade.aipro.HISTORY_READ");

            broadcast.setPackage(getPackageName());
            broadcast.putExtra("digits", history.toString());

            sendBroadcast(broadcast);
        }
    }

    private void createNotification() {

        String channel = "blade_capture";

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel notificationChannel =
                new NotificationChannel(
                    channel,
                    "BLADE Screen Reading",
                    NotificationManager.IMPORTANCE_LOW);

            NotificationManager manager =
                getSystemService(NotificationManager.class);

            manager.createNotificationChannel(notificationChannel);
        }

        Notification notification;

        if (Build.VERSION.SDK_INT >= 26) {
            notification = new Notification.Builder(this, channel)
                .setContentTitle("BLADE AI PRO")
                .setContentText("Reading game history")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();
        } else {
            notification = new Notification.Builder(this)
                .setContentTitle("BLADE AI PRO")
                .setContentText("Reading game history")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();
        }

        startForeground(1, notification);
    }

    @Override
    public void onDestroy() {

        if (display != null) display.release();
        if (reader != null) reader.close();
        if (projection != null) projection.stop();
        if (recognizer != null) recognizer.close();

        if (thread != null) thread.quitSafely();

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
