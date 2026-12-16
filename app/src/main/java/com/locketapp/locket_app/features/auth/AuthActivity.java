package com.locketapp.locket_app.features.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import com.locketapp.locket_app.MainActivity;
import com.locketapp.locket_app.R;

public class AuthActivity extends AppCompatActivity {
    private static final int RC_SIGN_IN = 9001;
    private AuthViewModel viewModel;
    private GoogleSignInClient googleSignInClient;
    private boolean isSignUpMode = false;
    private boolean isPasswordVisible = false;

    private EditText etDisplayName;
    private EditText etEmail;
    private EditText etPassword;
    private Button btnMain;
    private ProgressBar progressBar;
    private TextView btnToggleMode;
    private TextView btnForgotPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        etDisplayName = findViewById(R.id.etDisplayName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnMain = findViewById(R.id.btnMain);
        progressBar = findViewById(R.id.progressBar);
        btnToggleMode = findViewById(R.id.btnToggleMode);
        btnForgotPassword = findViewById(R.id.btnForgotPassword);
        ImageButton btnTogglePassword = findViewById(R.id.btnTogglePassword);
        Button btnGoogle = findViewById(R.id.btnGoogle);
        TextView btnTerms = findViewById(R.id.btnTerms);

        btnTogglePassword.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            if (isPasswordVisible) {
                etPassword.setInputType(InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                btnTogglePassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
            } else {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                btnTogglePassword.setImageResource(android.R.drawable.ic_menu_view);
            }
            etPassword.setSelection(etPassword.getText().length());
        });

        btnToggleMode.setOnClickListener(v -> {
            isSignUpMode = !isSignUpMode;
            if (isSignUpMode) {
                etDisplayName.setVisibility(View.VISIBLE);
                btnMain.setText("Đăng ký");
                btnToggleMode.setText("Đã có tài khoản? Đăng nhập");
                btnForgotPassword.setVisibility(View.GONE);
            } else {
                etDisplayName.setVisibility(View.GONE);
                btnMain.setText("Đăng nhập");
                btnToggleMode.setText("Chưa có tài khoản? Đăng ký");
                btnForgotPassword.setVisibility(View.VISIBLE);
            }
        });

        btnMain.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show();
                return;
            }

            if (isSignUpMode) {
                String displayName = etDisplayName.getText().toString().trim();
                viewModel.signUp(email, password, displayName);
            } else {
                viewModel.signIn(email, password);
            }
        });

        btnForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());

        btnGoogle.setOnClickListener(v -> {
            signInWithGoogle();
        });

        btnTerms.setOnClickListener(v -> {
            Intent intent = new Intent(this, TermsActivity.class);
            startActivity(intent);
        });

        setupObservers();

        String webClientId = "2864883170-n46pnipllgqmlq63q9nbu8h8rbtakhc7.apps.googleusercontent.com";
        try {
            String resId = getString(R.string.default_web_client_id);
            if (resId != null && !resId.isEmpty()) {
                webClientId = resId;
            }
        } catch (Exception ignored) {}

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);
    }

    private void signInWithGoogle() {
        Intent signInIntent = googleSignInClient.getSignInIntent();
        startActivityForResult(signInIntent, RC_SIGN_IN);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == RC_SIGN_IN) {
            Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
            try {
                GoogleSignInAccount account = task.getResult(ApiException.class);
                firebaseAuthWithGoogle(account.getIdToken());
            } catch (ApiException e) {
                int statusCode = e.getStatusCode();
                String errorMsg = e.getMessage();
                String reason = "Mã lỗi: " + statusCode;
                if (statusCode == 10) {
                    reason = "DEVELOPER_ERROR: Cần thêm SHA-1 certificate vào Firebase Console.";
                } else if (statusCode == 12500) {
                    reason = "SIGN_IN_FAILED: OAuth Client ID không khớp.";
                } else if (statusCode == 7) {
                    reason = "NETWORK_ERROR: Lỗi mạng.";
                }
                Toast.makeText(this, "Google Sign-In thất bại (" + reason + "): " + errorMsg, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful() && task.getResult() != null && task.getResult().getUser() != null) {
                        com.google.firebase.auth.FirebaseUser firebaseUser = task.getResult().getUser();
                        String uid = firebaseUser.getUid();
                        String email = firebaseUser.getEmail();
                        String displayName = firebaseUser.getDisplayName();
                        String photoUrl = firebaseUser.getPhotoUrl() != null ? firebaseUser.getPhotoUrl().toString() : "";

                        // Nếu đăng nhập Google thì lấy trực tiếp photoUrl từ tài khoản Google
                        new AuthRepository().createUserProfileWithAvatar(uid, email, displayName, photoUrl, new com.google.android.gms.tasks.TaskCompletionSource<Void>() {
                            @Override
                            public void setResult(Void result) {
                                super.setResult(result);
                                runOnUiThread(() -> viewModel.handleGoogleSignInSuccess(firebaseUser));
                            }

                            @Override
                            public void setException(Exception e) {
                                super.setException(e);
                                runOnUiThread(() -> Toast.makeText(AuthActivity.this, "Lỗi lưu tài khoản Google: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                            }
                        });
                    } else {
                        Toast.makeText(this, "Lỗi xác thực Firebase", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void setupObservers() {
        viewModel.getLoading().observe(this, isLoading -> {
            if (isLoading) {
                progressBar.setVisibility(View.VISIBLE);
                btnMain.setEnabled(false);
            } else {
                progressBar.setVisibility(View.GONE);
                btnMain.setEnabled(true);
            }
        });

        viewModel.getError().observe(this, errorMsg -> {
            if (errorMsg != null) {
                Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                viewModel.clearError();
            }
        });

        viewModel.getAuthSuccess().observe(this, success -> {
            if (success != null && success) {
                Intent intent = new Intent(this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
    }

    private void showForgotPasswordDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Quên mật khẩu");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setHint("Nhập email của bạn");
        builder.setView(input);

        MutableLiveData<String> resetStatus = new MutableLiveData<>();
        resetStatus.observe(this, status -> {
            if (status != null) {
                if (status.equals("Success")) {
                    Toast.makeText(this, "Đã gửi link đặt lại mật khẩu", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, status, Toast.LENGTH_LONG).show();
                }
            }
        });

        builder.setPositiveButton("Gửi", (dialog, which) -> {
            String email = input.getText().toString().trim();
            if (!email.isEmpty()) {
                viewModel.resetPassword(email, resetStatus);
            } else {
                Toast.makeText(this, "Vui lòng nhập email", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Huỷ", (dialog, which) -> dialog.cancel());

        builder.show();
    }
}
