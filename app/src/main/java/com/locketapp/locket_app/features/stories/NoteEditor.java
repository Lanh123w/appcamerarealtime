package com.locketapp.locket_app.features.stories;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.services.NoteService;
public final class NoteEditor {
    private NoteEditor() {}
    public static void show(AppCompatActivity activity,String initial,Runnable saved) {
        BottomSheetDialog dialog=new BottomSheetDialog(activity);
        View content=activity.getLayoutInflater().inflate(R.layout.dialog_create_note_messenger,null);
        dialog.setContentView(content);
        EditText input=content.findViewById(R.id.etNoteContentInput); input.setText(initial == null ? "" : initial); input.setSelection(input.length());
        View share=content.findViewById(R.id.btnShareNoteAction);
        content.findViewById(R.id.btnCloseNoteDialog).setOnClickListener(v -> dialog.dismiss());
        com.google.firebase.auth.FirebaseUser user=FirebaseAuth.getInstance().getCurrentUser();
        if(user != null && user.getPhotoUrl() != null) com.bumptech.glide.Glide.with(activity).load(user.getPhotoUrl()).into((ImageView)content.findViewById(R.id.ivNoteUserAvatar));
        share.setOnClickListener(v -> {
            String text=input.getText().toString().trim();
            if(text.isEmpty()) { input.setError("Nhập nội dung ghi chú."); return; }
            if(user == null) return;
            share.setEnabled(false);
            NoteService.getInstance().uploadNote(user.getUid(),user.getDisplayName(),"",text).addOnCompleteListener(result -> {
                if(activity.isDestroyed()) return;
                share.setEnabled(true);
                if(result.isSuccessful()) { dialog.dismiss(); if(saved != null) saved.run(); }
                else Toast.makeText(activity,"Chưa lưu được ghi chú. Hãy thử lại.",Toast.LENGTH_LONG).show();
            });
        });
        dialog.setOnShowListener(d -> {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            com.google.android.material.bottomsheet.BottomSheetBehavior<android.widget.FrameLayout> behavior=dialog.getBehavior();
            behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED); behavior.setSkipCollapsed(true);
            input.requestFocus(); ((android.view.inputmethod.InputMethodManager)activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
        dialog.show();
    }
}
