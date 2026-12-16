package com.locketapp.locket_app.features.feed;

import android.content.Context;
import android.util.AttributeSet;
import com.google.android.material.card.MaterialCardView;

public class SquareMediaFrame extends MaterialCardView {
    public SquareMediaFrame(Context context) {
        super(context);
    }
    public SquareMediaFrame(Context context, AttributeSet attrs) {
        super(context, attrs);
    }
    public SquareMediaFrame(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, widthMeasureSpec);
    }
}
