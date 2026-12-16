package com.locketapp.locket_app;

import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;
import com.locketapp.locket_app.core.LocaleManager;
import com.locketapp.locket_app.databinding.ActivityMainBinding;
import com.locketapp.locket_app.features.chat.ChatListFragment;
import com.locketapp.locket_app.features.feed.HomeFragment;
import com.locketapp.locket_app.features.feed.MemoriesFragment;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.locketapp.locket_app.core.Constants;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply saved locale before super.onCreate
        LocaleManager.applyLocale(this);
        super.onCreate(savedInstanceState);
        
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupViewPager();
        setupFloatingDock();
        setupLanguageToggle();
        scaleDock();

    }

    private void setupViewPager() {
        binding.viewPager.setUserInputEnabled(false);
        binding.viewPager.setOffscreenPageLimit(2);
        binding.viewPager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                switch (position) {
                    case 0:
                        return new MemoriesFragment();
                    case 2:
                        return new ChatListFragment();
                    case 1:
                    default:
                        return new HomeFragment();
                }
            }

            @Override
            public int getItemCount() {
                return 3;
            }
        });

        // Set default to page 1 (Home/Camera)
        binding.viewPager.setCurrentItem(1, false);

        binding.viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateDockSelection(position);
            }
        });
    }

    private void setupFloatingDock() {
        binding.dockMemories.setOnClickListener(v -> binding.viewPager.setCurrentItem(0, true));
        binding.dockHome.setOnClickListener(v -> binding.viewPager.setCurrentItem(1, true));
        binding.dockChat.setOnClickListener(v -> binding.viewPager.setCurrentItem(2, true));
        binding.dockStory.setOnClickListener(v -> {
            startActivity(new android.content.Intent(this, com.locketapp.locket_app.features.stories.CreateStoryActivity.class));
        });
        binding.dockFriends.setOnClickListener(v -> {
            startActivity(new android.content.Intent(this, com.locketapp.locket_app.features.friends.ManageRequestsActivity.class));
        });

        // Initial selection styling
        updateDockSelection(1);
    }

    private void updateDockSelection(int position) {
        binding.dockMemories.setBackgroundResource(position == 0 ? R.drawable.dock_item_selected_bg : android.R.color.transparent);
        binding.dockHome.setBackgroundResource(position == 1 ? R.drawable.dock_item_selected_bg : android.R.color.transparent);
        binding.dockChat.setBackgroundResource(position == 2 ? R.drawable.dock_item_selected_bg : android.R.color.transparent);
        
        // Update home outer ring color based on status
        binding.vHomeOuterRing.setBackgroundResource(position == 1 ? R.drawable.dock_camera_ring_amber : R.drawable.dock_camera_circle_white);
    }

    private void setupLanguageToggle() {
        // Language toggle removed from MainActivity
    }

    private void scaleDock() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float shortestSide = Math.min(dm.widthPixels / dm.density, dm.heightPixels / dm.density);
        float dockScale = shortestSide / 430f;
        if (dockScale < 0.68f) dockScale = 0.68f;
        if (dockScale > 0.92f) dockScale = 0.92f;
        
        binding.floatingDockCard.setScaleX(dockScale);
        binding.floatingDockCard.setScaleY(dockScale);
    }
}
