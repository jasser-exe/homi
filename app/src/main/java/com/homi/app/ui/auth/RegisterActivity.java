package com.homi.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.homi.app.R;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.utils.ValidationUtils;

public class RegisterActivity extends AppCompatActivity {
    private final AuthRepository authRepository = new AuthRepository();
    private TextInputLayout nameLayout;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputLayout confirmPasswordLayout;
    private TextInputEditText nameInput;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private TextInputEditText confirmPasswordInput;
    private MaterialButton registerButton;
    private ProgressBar progressIndicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        nameLayout = findViewById(R.id.nameLayout);
        emailLayout = findViewById(R.id.emailLayout);
        passwordLayout = findViewById(R.id.passwordLayout);
        confirmPasswordLayout = findViewById(R.id.confirmPasswordLayout);
        nameInput = findViewById(R.id.nameInput);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        registerButton = findViewById(R.id.registerButton);
        progressIndicator = findViewById(R.id.progressIndicator);

        registerButton.setOnClickListener(view -> register());
        findViewById(R.id.loginLink).setOnClickListener(view ->
                startActivity(new Intent(this, LoginActivity.class)));
    }

    private void register() {
        clearErrors();
        String name = textOf(nameInput).trim();
        String email = textOf(emailInput).trim();
        String password = textOf(passwordInput);
        String confirmation = textOf(confirmPasswordInput);
        boolean valid = true;

        if (!ValidationUtils.isValidName(name)) {
            nameLayout.setError(getString(R.string.error_name_required));
            valid = false;
        }
        if (!ValidationUtils.isValidEmail(email)) {
            emailLayout.setError(getString(R.string.error_invalid_email));
            valid = false;
        }
        if (!ValidationUtils.isValidPassword(password)) {
            passwordLayout.setError(getString(R.string.error_password_too_short));
            valid = false;
        }
        if (!ValidationUtils.passwordsMatch(password, confirmation)) {
            confirmPasswordLayout.setError(getString(R.string.error_password_mismatch));
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoading(true);
        authRepository.register(name, email, password, new AuthRepository.Callback() {
            @Override
            public void onSuccess() {
                setLoading(false);
                openGroupSelection();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(RegisterActivity.this, friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void clearErrors() {
        nameLayout.setError(null);
        emailLayout.setError(null);
        passwordLayout.setError(null);
        confirmPasswordLayout.setError(null);
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        registerButton.setEnabled(!loading);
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
