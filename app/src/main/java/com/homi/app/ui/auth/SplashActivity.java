package com.homi.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;

public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AuthRepository authRepository = new AuthRepository();
        Class<?> destination = authRepository.isLoggedIn()
                ? GroupSelectionActivity.class
                : LoginActivity.class;
        startActivity(new Intent(this, destination));
        finish();
    }
}
