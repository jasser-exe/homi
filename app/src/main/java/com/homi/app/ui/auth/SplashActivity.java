package com.homi.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.homi.app.MainActivity;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.utils.SessionManager;

public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AuthRepository authRepository = new AuthRepository();
        SessionManager sessionManager = new SessionManager(this);
        Class<?> destination;
        if (!authRepository.isLoggedIn()) {
            sessionManager.clearActiveGroup();
            destination = LoginActivity.class;
        } else if (sessionManager.getActiveGroupId() != null) {
            destination = MainActivity.class;
        } else {
            destination = GroupSelectionActivity.class;
        }
        startActivity(new Intent(this, destination));
        finish();
    }
}
