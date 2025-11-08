package com.example.andrey.location;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class MainActivity extends Activity {

    boolean CheckboxPreference;
    String ListPreference;
    String editTextPreference;
    String ringtonePreference;
    String secondEditTextPreference;
    String customPref;
    TextView outTestString;
    Intent curService = null;
    boolean canWriteSms = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setTitle("Where you are?");
        final Button btnStart = (Button) findViewById(R.id.button_start);
        final Button btnStop = (Button) findViewById(R.id.button_stop);
        outTestString = (TextView)findViewById(R.id.outTestString);

        // запуск службы
        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                // используем явный вызов службы
                if(curService == null) {
                    curService = new Intent(MainActivity.this, MyGPService.class);
                    startService(curService);
                }
            }
        });

        // остановка службы
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if(curService != null) {
                    stopService(curService);
                } else {
                    stopService(
                        new Intent(MainActivity.this, MyGPService.class));
                }
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        getPrefs();
    }

    private void getPrefs() {
        // Get the xml/preferences.xml preferences
        SharedPreferences prefs = PreferenceManager
                .getDefaultSharedPreferences(getBaseContext());
        editTextPreference = prefs.getString("editTextPref",
                "Nothing has been entered");
    }

    public void onClickSettings(View view) {
        Intent settingsActivity = new Intent(getBaseContext(),
                Preferences.class);
        startActivity(settingsActivity);
    };
}

