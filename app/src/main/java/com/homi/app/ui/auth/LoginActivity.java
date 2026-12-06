package com.homi.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.homi.app.R;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.utils.ValidationUtils;

public class LoginActivity extends AppCompatActivity {
    private final AuthRepository authRepository = new AuthRepository();
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private MaterialButton loginButton;
    private ProgressBar progressIndicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        emailLayout = findViewById(R.id.emailLayout);
        passwordLayout = findViewById(R.id.passwordLayout);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        loginButton = findViewById(R.id.loginButton);
        progressIndicator = findViewById(R.id.progressIndicator);

        loginButton.setOnClickListener(view -> login());
        findViewById(R.id.forgotPasswordLink).setOnClickListener(view ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        findViewById(R.id.registerLink).setOnClickListener(view ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void login() {
        clearErrors();
        String email = textOf(emailInput).trim();
        String password = textOf(passwordInput);
        boolean valid = true;

        if (!ValidationUtils.isValidEmail(email)) {
            emailLayout.setError(getString(R.string.error_invalid_email));
            valid = false;
        }
        if (!ValidationUtils.isValidPassword(password)) {
            passwordLayout.setError(getString(R.string.error_password_too_short));
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoading(true);
        authRepository.login(email, password, new AuthRepository.Callback() {
            @Override
            public void onSuccess() {
                setLoading(false);
                openGroupSelection();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(LoginActivity.this, friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void clearErrors() {
        emailLayout.setError(null);
        passwordLayout.setError(null);
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private void openGroupSelection() {
        Intent intent = new Intent(this, GroupSelectionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
