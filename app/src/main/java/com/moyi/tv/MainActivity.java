package com.moyi.tv;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.moyi.tv.ui.HomeFragment;
import com.moyi.tv.ui.MineFragment;
import com.moyi.tv.ui.SearchFragment;

public class MainActivity extends AppCompatActivity {

    private ViewPager2 pager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        pager = findViewById(R.id.pager);
        pager.setAdapter(new Adapter(this));
        pager.setUserInputEnabled(false);
        BottomNavigationView nav = findViewById(R.id.nav);
        nav.setOnItemSelectedListener(item -> {
            int index = 0;
            if (item.getItemId() == R.id.tab_search) index = 1;
            if (item.getItemId() == R.id.tab_mine) index = 2;
            pager.setCurrentItem(index, false);
            return true;
        });
        nav.setSelectedItemId(R.id.tab_home);
    }

    private static class Adapter extends FragmentStateAdapter {

        Adapter(@NonNull AppCompatActivity activity) {
            super(activity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == 1) return new SearchFragment();
            if (position == 2) return new MineFragment();
            return new HomeFragment();
        }

        @Override
        public int getItemCount() {
            return 3;
        }
    }
}
