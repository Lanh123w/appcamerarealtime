package com.locketapp.locket_app.features.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.locketapp.locket_app.core.PremiumManager;
import com.locketapp.locket_app.databinding.LayoutPremiumSheetBinding;
import java.util.ArrayList;
import java.util.List;

public class PremiumSheet extends BottomSheetDialogFragment {
    private LayoutPremiumSheetBinding binding;
    private PremiumPlanAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = LayoutPremiumSheetBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupPlans();
        binding.btnPurchase.setEnabled(false);
        binding.btnPurchase.setText("Thanh toán chưa khả dụng");
        
        binding.btnPurchase.setOnClickListener(v -> {
            PremiumPlan selected = adapter.getSelectedPlan();
            if (selected != null) {
                PremiumManager.getInstance().purchasePremium(selected.months, selected.label, new PremiumManager.OnPurchaseCompleteListener() {
                    @Override
                    public void onSuccess() {
                        Toast.makeText(getContext(), "Đăng ký gói " + selected.label + " thành công", Toast.LENGTH_SHORT).show();
                        dismiss();
                    }

                    @Override
                    public void onFailure(Exception e) {
                        Toast.makeText(getContext(), "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                Toast.makeText(getContext(), "Vui lòng chọn gói", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupPlans() {
        List<PremiumPlan> plans = new ArrayList<>();
        plans.add(new PremiumPlan("1 tháng", 1, 49000));
        plans.add(new PremiumPlan("3 tháng", 3, 147000, 132000)); // 10% off
        plans.add(new PremiumPlan("6 tháng", 6, 294000, 264000));
        plans.add(new PremiumPlan("9 tháng", 9, 441000, 396000));
        plans.add(new PremiumPlan("19 tháng", 19, 931000, 837000));

        adapter = new PremiumPlanAdapter(plans);
        binding.rvPremiumPlans.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.rvPremiumPlans.setAdapter(adapter);
    }

    public static class PremiumPlan {
        String label;
        int months;
        long originalPrice;
        long discountedPrice;

        public PremiumPlan(String label, int months, long price) {
            this(label, months, price, price);
        }

        public PremiumPlan(String label, int months, long originalPrice, long discountedPrice) {
            this.label = label;
            this.months = months;
            this.originalPrice = originalPrice;
            this.discountedPrice = discountedPrice;
        }
    }
}
