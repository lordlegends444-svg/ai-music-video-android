package cz.aimusicvideo;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

@UnstableApi
public class MainActivity extends Activity {
    private final ArrayList<Uri> photos = new ArrayList<>();
    private Uri audio;
    private TextView status;
    private Button createButton;
    private Transformer activeTransformer;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 40, 32, 32);
        layout.setGravity(Gravity.TOP);

        TextView title = new TextView(this);
        title.setText("AI Music Video 2.5");
        title.setTextSize(26);
        layout.addView(title);

        Button addPhotos = new Button(this);
        addPhotos.setText("Vybrat fotografie");
        addPhotos.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("image/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, 10);
        });
        layout.addView(addPhotos);

        Button addAudio = new Button(this);
        addAudio.setText("Vybrat písničku");
        addAudio.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("audio/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, 11);
        });
        layout.addView(addAudio);

        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, 24, 0, 24);
        layout.addView(status);

        Button clear = new Button(this);
        clear.setText("Odebrat vše");
        clear.setOnClickListener(v -> {
            photos.clear();
            audio = null;
            update();
        });
        layout.addView(clear);

        createButton = new Button(this);
        createButton.setText("VYTVOŘIT VIDEO MP4");
        createButton.setOnClickListener(v -> createVideo());
        layout.addView(createButton);

        TextView note = new TextView(this);
        note.setText("Verze 2.5: vytvoří jednoduché video z fotografií s vybranou hudbou a uloží MP4 do složky Filmy/AIMusicVideo. AI scény a automatické střihy podle rytmu zatím nejsou součástí této verze.");
        note.setPadding(0, 28, 0, 0);
        layout.addView(note);

        setContentView(layout);
        update();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) return;
        Uri single = data.getData();
        if (single != null) {
            try {
                getContentResolver().takePersistableUriPermission(
                    single, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
        }
        if (request == 10) {
            photos.clear();
            if (data.getClipData() != null) {
                for (int n = 0; n < data.getClipData().getItemCount(); n++) {
                    Uri uri = data.getClipData().getItemAt(n).getUri();
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) { }
                    photos.add(uri);
                }
            } else if (single != null) {
                photos.add(single);
            }
        } else if (request == 11) {
            audio = single;
        }
        update();
    }

    private void createVideo() {
        if (photos.isEmpty() || audio == null) {
            Toast.makeText(this, "Nejdřív vyber fotografie a písničku.", Toast.LENGTH_LONG).show();
            return;
        }
        File movies = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (movies == null) {
            Toast.makeText(this, "Nelze připravit složku pro video.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!movies.exists()) movies.mkdirs();
        File output = new File(movies, "ai_music_video_" + System.currentTimeMillis() + ".mp4");

        List<EditedMediaItem> imageItems = new ArrayList<>();
        for (Uri photo : photos) {
            MediaItem image = new MediaItem.Builder()
                .setUri(photo)
                .setImageDurationMs(5000)
                .build();
            imageItems.add(new EditedMediaItem.Builder(image).setFrameRate(30).build());
        }

        EditedMediaItemSequence videoSequence = EditedMediaItemSequence.withVideoFrom(imageItems);
        EditedMediaItem music = new EditedMediaItem.Builder(MediaItem.fromUri(audio)).build();
        EditedMediaItemSequence audioSequence = EditedMediaItemSequence
            .withAudioFrom(java.util.Collections.singletonList(music))
            .buildUpon()
            .setIsLooping(true)
            .build();
        Composition composition = new Composition.Builder(videoSequence, audioSequence).build();

        createButton.setEnabled(false);
        status.setText("Vytvářím video… Nech aplikaci otevřenou.");
        activeTransformer = new Transformer.Builder(this)
            .addListener(new Transformer.Listener() {
                @Override public void onCompleted(Composition composition, ExportResult exportResult) {
                    runOnUiThread(() -> {
                        boolean saved = copyToGallery(output);
                        createButton.setEnabled(true);
                        if (saved) {
                            status.setText("Video je hotové a uložené ve složce Filmy/AIMusicVideo.");
                            Toast.makeText(MainActivity.this, "Hotové video MP4 je uložené v galerii.", Toast.LENGTH_LONG).show();
                        } else {
                            status.setText("Video bylo vytvořeno, ale nepodařilo se ho zkopírovat do galerie: " + output.getAbsolutePath());
                            Toast.makeText(MainActivity.this, "Video vzniklo, ale uložení do galerie se nepodařilo.", Toast.LENGTH_LONG).show();
                        }
                    });
                }

                @Override public void onError(Composition composition, ExportResult exportResult, ExportException exportException) {
                    runOnUiThread(() -> {
                        createButton.setEnabled(true);
                        status.setText("Export se nezdařil: " + exportException.getMessage());
                        Toast.makeText(MainActivity.this, "Export videa se nezdařil.", Toast.LENGTH_LONG).show();
                    });
                }
            })
            .build();
        try {
            activeTransformer.start(composition, output.getAbsolutePath());
        } catch (Exception e) {
            createButton.setEnabled(true);
            status.setText("Export se nepodařilo spustit: " + e.getMessage());
        }
    }

    private boolean copyToGallery(File source) {
        if (!source.exists()) return false;
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, "AI_Music_Video_" + System.currentTimeMillis() + ".mp4");
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/AIMusicVideo");
        values.put(MediaStore.Video.Media.IS_PENDING, 1);
        Uri item = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
        if (item == null) return false;
        try (FileInputStream input = new FileInputStream(source);
             OutputStream output = getContentResolver().openOutputStream(item)) {
            if (output == null) throw new IllegalStateException("Nelze otevřít cílový soubor.");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
            ContentValues done = new ContentValues();
            done.put(MediaStore.Video.Media.IS_PENDING, 0);
            getContentResolver().update(item, done, null, null);
            source.delete();
            return true;
        } catch (Exception e) {
            getContentResolver().delete(item, null, null);
            return false;
        }
    }

    private void update() {
        if (status != null && (status.getText() == null || !status.getText().toString().startsWith("Vytvářím"))) {
            status.setText("Vybrané fotografie: " + photos.size()
                + "\nHudba: " + (audio == null ? "není vybrána" : "vybrána"));
        }
    }
}
