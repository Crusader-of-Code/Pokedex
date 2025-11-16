package com.example.mainactivity1;

import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import android.media.MediaPlayer;
import android.os.Bundle;

import android.provider.MediaStore;
import android.util.Log;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;

public class MainActivity extends AppCompatActivity {

    private EditText etId;
    private Button btnFetch;
    private ImageView ivSprite;

    private MediaPlayer mediaPlayer;



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });




        /////////////////////////////////////////////////////////////////
        //oh no!!  We don't want to use this code!  Remove it!
        //StrictMode.ThreadPolicy pol = new StrictMode.ThreadPolicy.Builder().permitAll().build();
        //StrictMode.setThreadPolicy(pol);
        /////////////////////////////////////////////////////////////////



        etId = findViewById(R.id.etId);
        btnFetch = findViewById(R.id.btnFetch);
        ivSprite = findViewById(R.id.ivSprite);
        btnFetch.setOnClickListener(v -> {
            String id = etId.getText().toString().trim();
            if (id.isEmpty()) {
                Toast.makeText(this, "Enter a Pokémon ID (e.g., 132 for Ditto).", Toast.LENGTH_SHORT).show();
                return;
            }

            doWebApiCall(id);



        });


    }






    void doWebApiCall(String id) {



        //make a new thread
        new Thread(() -> {
            HttpURLConnection connection = null;
            BufferedReader br = null;
            try {
                URL url = new URL("https://pokeapi.co/api/v2/pokemon/" + id);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                //wait longer for it to load
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(15000);
                connection.connect();





                int code = connection.getResponseCode();
                if (code != 200) {
                    throw new IOException("Pokémon Identification error " + code);
                }




                InputStream stream = connection.getInputStream();
                br = new BufferedReader(new InputStreamReader(stream));

                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }





                String data = sb.toString();

                JSONObject jo = new JSONObject(data);
                Log.i("bruh", data);

                //get sprite image URL
                String spriteUrl = null;
                if (jo.has("sprites")) {
                    JSONObject sprites = jo.getJSONObject("sprites");
                    if (!sprites.isNull("front_default")) {
                        spriteUrl = sprites.getString("front_default");
                    }
                }





                //  extract cry URL
                String cryUrl = null;
                if (jo.has("cries")) {
                    JSONObject cries = jo.getJSONObject("cries");
                    if (cries.has("latest") && !cries.isNull("latest")) {
                        cryUrl = cries.getString("latest");
                    } else if (cries.has("legacy") && !cries.isNull("legacy")) {
                        cryUrl = cries.getString("legacy");
                    }
                }





                //download the sprite (still on background thread)
                Drawable spriteDrawable = null;
                if (spriteUrl != null) {
                    try (InputStream is = new URL(spriteUrl).openStream()) {
                        spriteDrawable = Drawable.createFromStream(is, "sprite");
                    } catch (IOException ignored) { /* handle below */ }
                }





                Drawable finalSprite = spriteDrawable;
                String finalCry = cryUrl;

                // switch back to UI thread to update views and play sound
                runOnUiThread(() -> {
                    // show sprite (or clear if unavailable)
                    if (finalSprite != null) {
                        ivSprite.setImageDrawable(finalSprite);
                    } else {
                        ivSprite.setImageDrawable(null);
                        Toast.makeText(this, "No sprite found for that ID.", Toast.LENGTH_SHORT).show();
                    }






                    // stop any prior sound
                    stopAndReleasePlayer();

                    // play cry if available
                    if (finalCry != null && !finalCry.isEmpty()) {
                        mediaPlayer = new MediaPlayer();
                        try {
                            mediaPlayer.setDataSource(this, Uri.parse(finalCry));
                            mediaPlayer.setOnPreparedListener(MediaPlayer::start);
                            mediaPlayer.setOnCompletionListener(mp -> stopAndReleasePlayer());
                            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                                stopAndReleasePlayer();
                                Toast.makeText(this, "Couldn't play cry.", Toast.LENGTH_SHORT).show();
                                return true;
                            });
                            mediaPlayer.prepareAsync();
                        } catch (Exception e) {
                            stopAndReleasePlayer();
                            Toast.makeText(this, "Couldn't play cry.", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Toast.makeText(this, "No cry available for this Pokémon.", Toast.LENGTH_SHORT).show();
                    }
                });





            } catch (MalformedURLException e) {

                postError("Bad URL");
            } catch (IOException e) {

                postError("Network error thingy: " + e.getMessage());


            } catch (JSONException e) {


                postError("Bad JSON.");

            } finally {
                try { if (br != null) br.close(); } catch (Exception ignored) {}
                if (connection != null) connection.disconnect();
            }
        }).start();
    }





    // helper to post a toast from background
    private void postError(String msg) {
        runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
    }

    // tidy MediaPlayer lifecycle
    private void stopAndReleasePlayer() {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); } catch (Exception ignored) {}
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopAndReleasePlayer();
    }
}

