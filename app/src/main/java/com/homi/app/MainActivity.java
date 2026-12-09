package com.homi.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.homi.app.data.models.Group;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.ui.expenses.ExpensesFragment;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.ui.home.HomeFragment;
import com.homi.app.ui.profile.ProfileActivity;
import com.homi.app.ui.shopping.ShoppingFragment;
import com.homi.app.ui.tasks.TasksFragment;
import com.homi.app.utils.SessionManager;

public class MainActivity extends AppCompatActivity {
    private final GroupRepository groupRepository = new GroupRepository();
    private SessionManager sessionManager;
    private MaterialToolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        sessionManager = new SessionManager(this);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        BottomNavigationView bottomNavigation = findViewById(R.id.bottomNavigationView);

        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            openGroupSelection();
            return;
        }
        String savedGroupName = sessionManager.getActiveGroupName();
        toolbar.setTitle(savedGroupName == null ? getString(R.string.app_name) : savedGroupName);
        loadActiveGroup(groupId);

        if (savedInstanceState == null) {
            bottomNavigation.setSelectedItemId(R.id.navigation_home);
            showTab(R.id.navigation_home);
        }
        bottomNavigation.setOnItemSelectedListener(item -> showTab(item.getItemId()));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_toolbar_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_profile) {
            startActivity(new Intent(this, ProfileActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private boolean showTab(int itemId) {
        Fragment fragment;
        if (itemId == R.id.navigation_home) {
            fragment = new HomeFragment();
        } else if (itemId == R.id.navigation_tasks) {
            fragment = new TasksFragment();
        } else if (itemId == R.id.navigation_shopping) {
            fragment = new ShoppingFragment();
        } else if (itemId == R.id.navigation_expenses) {
            fragment = new ExpensesFragment();
        } else {
            return false;
        }

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
        return true;
    }

    private void loadActiveGroup(String groupId) {
        groupRepository.getGroup(groupId, new GroupRepository.Callback<Group>() {
            @Override
            public void onSuccess(Group group) {
                if (isFinishing()) {
                    return;
                }
                toolbar.setTitle(group.getName());
                sessionManager.saveActiveGroup(group.getId(), group.getName());
            }

            @Override
            public void onError(String friendlyMessage) {
                if (isFinishing()) {
                    return;
                }
                Toast.makeText(MainActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
                sessionManager.clearActiveGroup();
                openGroupSelection();
            }
        });
    }

    private void openGroupSelection() {
        Intent intent = new Intent(this, GroupSelectionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
