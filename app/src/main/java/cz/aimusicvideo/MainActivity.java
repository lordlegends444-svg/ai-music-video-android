package cz.aimusicvideo;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;

public class MainActivity extends Activity {
    private final ArrayList<Uri> photos = new ArrayList<>();
    private Uri audio;
    private TextView status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 40, 32, 32);
        layout.setGravity(Gravity.TOP);
        TextView title = new TextView(this);
        title.setText("AI Music Video 2.4");
        title.setTextSize(26);
        layout.addView(title);

        Button addPhotos = new Button(this);
        addPhotos.setText("Vybrat fotografie");
        addPhotos.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("image/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, 10);
        });
        layout.addView(addPhotos);

        Button addAudio = new Button(this);
        addAudio.setText("Vybrat písničku");
        addAudio.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("audio/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, 11);
        });
        layout.addView(addAudio);

        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, 24, 0, 24);
        layout.addView(status);
        Button clear = new Button(this);
        clear.setText("Odebrat vše");
        clear.setOnClickListener(v -> { photos.clear(); audio = null; update(); });
        layout.addView(clear);

        TextView note = new TextView(this);
        note.setText("Testovací balíček 2.4: výběr médií je připraven. Export MP4 a generování AI scén nejsou v této rekonstruované verzi implementovány.");
        note.setPadding(0, 28, 0, 0);
        layout.addView(note);
        setContentView(layout);
        update();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) return;
        if (request == 10) {
            if (data.getClipData() != null) {
                for (int n = 0; n < data.getClipData().getItemCount(); n++)
                    photos.add(data.getClipData().getItemAt(n).getUri());
            } else if (data.getData() != null) photos.add(data.getData());
        } else if (request == 11) audio = data.getData();
        update();
    }

    private void update() {
        if (status != null) status.setText("Vybrané fotografie: " + photos.size()
            + "\nHudba: " + (audio == null ? "není vybrána" : "vybrána"));
    }
}
