package com.locketapp.locket_app.features.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.locketapp.locket_app.databinding.BottomSheetThemesBinding;
import java.util.Arrays;
import java.util.List;

public class ThemeBottomSheet extends BottomSheetDialogFragment {
    private BottomSheetThemesBinding binding;
    private OnThemeSelectedListener listener;

    public interface OnThemeSelectedListener {
        void onThemeSelected(String themeName);
    }

    public ThemeBottomSheet() {
        // Constructor rỗng bắt buộc cho Fragment Re-creation
    }

    public ThemeBottomSheet(OnThemeSelectedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = BottomSheetThemesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        List<String> themes = Arrays.asList("Mặc định", "Tối", "Neon", "Hồng", "Biển", "Ma thuật", "Tùy chỉnh");
        
        binding.rvThemes.setLayoutManager(new LinearLayoutManager(getContext()));
        // Giả sử có adapter đơn giản hiển thị danh sách string
        binding.rvThemes.setAdapter(new ThemeAdapter(themes, theme -> {
            if (listener != null) listener.onThemeSelected(theme);
            else {
                Bundle result = new Bundle(); result.putString("theme", theme);
                getParentFragmentManager().setFragmentResult("profile_theme", result);
            }
            dismiss();
        }));
    }

    @Override public void onDestroyView() { super.onDestroyView(); binding = null; }
}
