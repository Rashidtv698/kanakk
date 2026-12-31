package test.kanakk.host;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import java.util.ArrayList;

// Disposable emulator only. Simulate recognizer responses without recording audio.
public class Speech extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        android.content.SharedPreferences prefs = getSharedPreferences("ci",MODE_PRIVATE);
        int i = prefs.getInt("attempt",0);
        prefs.edit().putInt("attempt",i + 1).commit();
        if (i == 0) {
            setResult(RESULT_CANCELED);
        } else {
            String language = getIntent().getStringExtra(RecognizerIntent.EXTRA_LANGUAGE);
            ArrayList<String> words = new ArrayList<>();
            if (i == 1) words.add("Tea twenty or thirty");
            else if ("ml-IN".equals(language)) words.add("ചായയ്ക്ക് ഇരുപത് രൂപ");
            else if ("en-IN".equals(language)) words.add("Tea twenty rupees");
            setResult(RESULT_OK,new Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS,words));
        }
        finish();
    }
}
