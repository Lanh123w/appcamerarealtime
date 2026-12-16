package com.locketapp.locket_app.features.profile;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.locketapp.locket_app.R;
import java.util.List;

public class ThemeAdapter extends RecyclerView.Adapter<ThemeAdapter.ViewHolder> {
    private final List<String> themes;
    private final ThemeBottomSheet.OnThemeSelectedListener listener;

    public ThemeAdapter(List<String> themes, ThemeBottomSheet.OnThemeSelectedListener listener) {
        this.themes = themes;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_theme, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String theme = themes.get(position);
        holder.tvThemeName.setText(theme);
        
        int color = Color.parseColor("#FFC107");
        if ("Tối".equals(theme)) color = Color.parseColor("#000000");
        else if ("Neon".equals(theme)) color = Color.parseColor("#00E676");
        else if ("Hồng".equals(theme)) color = Color.parseColor("#E91E63");
        else if ("Biển".equals(theme)) color = Color.parseColor("#00BCD4");
        else if ("Ma thuật".equals(theme)) color = Color.parseColor("#7C4DFF");
        else if ("Tùy chỉnh".equals(theme)) color = Color.parseColor("#2D88FF");

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        drawable.setStroke(3, Color.WHITE);
        holder.vThemeColor.setBackground(drawable);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onThemeSelected(theme);
            }
        });
    }

    @Override
    public int getItemCount() { return themes.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvThemeName;
        View vThemeColor;
        ViewHolder(View itemView) {
            super(itemView);
            tvThemeName = itemView.findViewById(R.id.tvThemeName);
            vThemeColor = itemView.findViewById(R.id.vThemeColor);
        }
    }
}
