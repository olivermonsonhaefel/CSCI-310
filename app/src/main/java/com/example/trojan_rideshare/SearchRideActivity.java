package com.example.trojan_rideshare;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Find a Ride. The same form used to be embedded on the home screen.
 */
public class SearchRideActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenInsets.enable(this);
        setContentView(R.layout.activity_search_ride);
        ScreenInsets.pad(findViewById(R.id.sectionRoot));
        SectionNav.attach(this, R.id.nav_find);

        if (AuthManager.getInstance().getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        new RideSearchController(this).start();
    }
}
