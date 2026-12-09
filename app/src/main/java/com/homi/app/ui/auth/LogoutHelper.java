package com.homi.app.ui.auth;

import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.homi.app.R;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.utils.SessionManager;

/** Shows the shared logout confirmation and returns the user to the login screen. */
public final class LogoutHelper {
    private LogoutHelper() {
    }

    public static void showConfirmation(AppCompatActivity activity,
                                        AuthRepository authRepository,
                                        SessionManager sessionManager) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.logout_confirmation_title)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.logout, (dialog, which) -> {
                    authRepository.logout();
                    sessionManager.clearActiveGroup();
                    Intent intent = new Intent(activity, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    activity.startActivity(intent);
                    activity.finishAffinity();
                })
                .show();
    }
}
