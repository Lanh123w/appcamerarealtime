package com.locketapp.locket_app.features.profile;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.locketapp.locket_app.databinding.ItemPremiumPlanBinding;
import java.text.DecimalFormat;
import java.util.List;

public class PremiumPlanAdapter extends RecyclerView.Adapter<PremiumPlanAdapter.ViewHolder> {
    private final List<PremiumSheet.PremiumPlan> plans;
    private int selectedPosition = 0;
    private final DecimalFormat priceFormat = new DecimalFormat("#,###₫");

    public PremiumPlanAdapter(List<PremiumSheet.PremiumPlan> plans) {
        this.plans = plans;
    }

    public PremiumSheet.PremiumPlan getSelectedPlan() {
        return plans.get(selectedPosition);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPremiumPlanBinding binding = ItemPremiumPlanBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(plans.get(position), position);
    }

    @Override
    public int getItemCount() {
        return plans.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemPremiumPlanBinding binding;

        public ViewHolder(ItemPremiumPlanBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(PremiumSheet.PremiumPlan plan, int position) {
            binding.tvPlanLabel.setText(plan.label);
            binding.tvPlanPrice.setText(priceFormat.format(plan.discountedPrice));
            
            if (plan.discountedPrice < plan.originalPrice) {
                binding.tvDiscountBadge.setVisibility(android.view.View.VISIBLE);
            } else {
                binding.tvDiscountBadge.setVisibility(android.view.View.GONE);
            }

            boolean isSelected = position == selectedPosition;
            binding.cardPlan.setStrokeWidth(isSelected ? 4 : 0);
            
            binding.getRoot().setOnClickListener(v -> {
                int old = selectedPosition;
                selectedPosition = position;
                notifyItemChanged(old);
                notifyItemChanged(selectedPosition);
            });
        }
    }
}
