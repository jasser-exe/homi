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
import com.homi.app.utils.ValidationUtils;

public class ForgotPasswordActivity extends AppCompatActivity {
    private final AuthRepository authRepository = new AuthRepository();
    private TextInputLayout emailLayout;
    private TextInputEditText emailInput;
    private MaterialButton resetButton;
    private ProgressBar progressIndicator;
    private TextView statusMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        emailLayout = findViewById(R.id.emailLayout);
        emailInput = findViewById(R.id.emailInput);
        resetButton = findViewById(R.id.resetButton);
        progressIndicator = findViewById(R.id.progressIndicator);
        statusMessage = findViewById(R.id.statusMessage);

        resetButton.setOnClickListener(view -> sendResetEmail());
        findViewById(R.id.loginLink).setOnClickListener(view -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void sendResetEmail() {
        emailLayout.setError(null);
        statusMessage.setVisibility(View.GONE);
        String email = emailInput.getText() == null ? "" : emailInput.getText().toString().trim();
        if (!ValidationUtils.isValidEmail(email)) {
            emailLayout.setError(getString(R.string.error_invalid_email));
            return;
        }

        setLoading(true);
        authRepository.sendPasswordReset(email, new AuthRepository.Callback() {
            @Override
            public void onSuccess() {
                setLoading(false);
                statusMessage.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(ForgotPasswordActivity.this, friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        resetButton.setEnabled(!loading);
    }
}
