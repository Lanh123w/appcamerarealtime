package com.locketapp.locket_app.features.profile;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomViewTarget;
import com.bumptech.glide.request.transition.Transition;
import com.google.android.material.card.MaterialCardView;
import com.locketapp.locket_app.R;
import java.util.WeakHashMap;

final class ProfileTheme {
    private static final WeakHashMap<View, Integer> ORIGINAL = new WeakHashMap<>();
    private ProfileTheme() {}
    static void apply(View root, String theme, String imageUrl) {
        Glide.with(root).clear(root);
        int panel = Color.parseColor("#242526"), background = Color.parseColor("#18191A"), accent = Color.parseColor("#1877F2");
        if ("Tối".equals(theme)) { panel = Color.parseColor("#121212"); background = Color.BLACK; }
        else if ("Hồng".equals(theme)) { panel = Color.parseColor("#33242D"); background = Color.parseColor("#211820"); accent = Color.parseColor("#E91E63"); }
        else if ("Biển".equals(theme)) { panel = Color.parseColor("#18313B"); background = Color.parseColor("#10212A"); accent = Color.parseColor("#00BCD4"); }
        else if ("Neon".equals(theme)) { panel = Color.parseColor("#1C3027"); background = Color.parseColor("#101F18"); accent = Color.parseColor("#00A65A"); }
        else if ("Ma thuật".equals(theme)) { panel = Color.parseColor("#2B2342"); background = Color.parseColor("#1B172A"); accent = Color.parseColor("#7C4DFF"); }
        boolean custom = "Custom".equals(theme) && imageUrl != null && !imageUrl.isEmpty();
        recolor(root, custom ? Color.parseColor("#DF242526") : panel, custom ? Color.TRANSPARENT : background);
        View edit = root.findViewById(R.id.btnEditProfile);
        if (edit instanceof MaterialCardView) ((MaterialCardView) edit).setCardBackgroundColor(accent);
        if (custom) {
            Glide.with(root).load(imageUrl).into(new CustomViewTarget<View, Drawable>(root) {
                @Override protected void onResourceCleared(@Nullable Drawable placeholder) { view.setBackgroundColor(Color.parseColor("#18191A")); }
                @Override public void onLoadFailed(@Nullable Drawable error) { view.setBackgroundColor(Color.parseColor("#18191A")); }
                @Override public void onResourceReady(@NonNull Drawable resource, @Nullable Transition<? super Drawable> transition) { view.setBackground(resource); }
            });
        }
    }
    private static void recolor(View view, int panel, int background) {
        if (view.getBackground() instanceof ColorDrawable && !ORIGINAL.containsKey(view)) ORIGINAL.put(view, ((ColorDrawable) view.getBackground()).getColor());
        Integer original = ORIGINAL.get(view);
        if (original != null) {
            if (original == Color.parseColor("#242526")) view.setBackgroundColor(panel);
            else if (original == Color.parseColor("#18191A")) view.setBackgroundColor(background);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) recolor(group.getChildAt(i), panel, background);
        }
    }
}
