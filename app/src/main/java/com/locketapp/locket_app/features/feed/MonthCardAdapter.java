package com.locketapp.locket_app.features.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.locketapp.locket_app.R;
import java.util.List;

public class MonthCardAdapter extends RecyclerView.Adapter<MonthCardAdapter.ViewHolder> {
    private final List<MonthCardItem> monthCards;
    private final CalendarDayAdapter.OnDayClickListener listener;

    public MonthCardAdapter(List<MonthCardItem> monthCards, CalendarDayAdapter.OnDayClickListener listener) {
        this.monthCards = monthCards;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_month_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MonthCardItem item = monthCards.get(position);
        holder.tvMonthTitle.setText(item.monthTitle);
        
        holder.rvMonthGrid.setLayoutManager(new GridLayoutManager(holder.itemView.getContext(), 7));
        CalendarDayAdapter dayAdapter = new CalendarDayAdapter(item.days, listener);
        holder.rvMonthGrid.setAdapter(dayAdapter);

        if (position == getItemCount() - 1) {
            holder.vDashedConnector.setVisibility(View.GONE);
        } else {
            holder.vDashedConnector.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public int getItemCount() { return monthCards.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvMonthTitle;
        RecyclerView rvMonthGrid;
        View vDashedConnector;

        ViewHolder(View itemView) {
            super(itemView);
            tvMonthTitle = itemView.findViewById(R.id.tvMonthTitle);
            rvMonthGrid = itemView.findViewById(R.id.rvMonthGrid);
            vDashedConnector = itemView.findViewById(R.id.vDashedConnector);
        }
    }

    public static class MonthCardItem {
        public String monthTitle;
        public List<CalendarDayAdapter.CalendarDayItem> days;

        public MonthCardItem(String monthTitle, List<CalendarDayAdapter.CalendarDayItem> days) {
            this.monthTitle = monthTitle;
            this.days = days;
        }
    }
}
