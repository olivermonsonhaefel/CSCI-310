package com.example.trojan_rideshare;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Bottom bar for the four sections that already exist: home, search, ride history, and profile.
 */
public final class SectionNav {
    private SectionNav() {
    }

    public static void attach(AppCompatActivity activity, int selectedItem) {
        BottomNavigationView nav = activity.findViewById(R.id.bottomNav);
        if (nav == null) {
            return;
        }
        nav.setSelectedItemId(selectedItem);
        nav.setOnItemSelectedListener(item -> open(activity, item.getItemId(), selectedItem));
        nav.setOnItemReselectedListener(item -> { });
    }

    private static boolean open(AppCompatActivity activity, int itemId, int selectedItem) {
        if (itemId == selectedItem) {
            return true;
        }
        Class<?> destination = destinationFor(itemId);
        if (destination == null) {
            return false;
        }
        Intent intent = new Intent(activity, destination);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (destination == ProfileActivity.class) {
            intent.putExtra(ProfileActivity.EXTRA_OWN_SECTION, true);
        }
        activity.startActivity(intent);
        if (Build.VERSION.SDK_INT >= 34) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0);
        } else {
            activity.overridePendingTransition(0, 0);
        }
        return true;
    }

    private static Class<?> destinationFor(int itemId) {
        if (itemId == R.id.nav_home) {
            return MainActivity.class;
        }
        if (itemId == R.id.nav_find) {
            return SearchRideActivity.class;
        }
        if (itemId == R.id.nav_rides) {
            return RideHistoryActivity.class;
        }
        if (itemId == R.id.nav_profile) {
            return ProfileActivity.class;
        }
        return null;
    }
}
