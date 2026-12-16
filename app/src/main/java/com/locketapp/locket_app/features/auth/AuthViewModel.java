package com.locketapp.locket_app.features.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class AuthViewModel extends ViewModel {
    private final AuthRepository repository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> authSuccess = new MutableLiveData<>(false);

    public AuthViewModel() {
        this.repository = new AuthRepository();
    }

    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<String> getError() { return error; }
    public LiveData<Boolean> getAuthSuccess() { return authSuccess; }

    public void clearError() { error.setValue(null); }

    public void signIn(String email, String password) {
        loading.setValue(true);
        error.setValue(null);
        repository.signIn(email, password)
                .addOnSuccessListener(authResult -> {
                    loading.setValue(false);
                    authSuccess.setValue(true);
                })
                .addOnFailureListener(e -> {
                    loading.setValue(false);
                    error.setValue(translateException(e));
                });
    }

    public void handleGoogleSignInSuccess(com.google.firebase.auth.FirebaseUser user) {
        if (user != null) {
            authSuccess.setValue(true);
        } else {
            error.setValue("Đăng nhập thất bại");
        }
    }

    public void signUp(String email, String password, String displayName) {
        loading.setValue(true);
        error.setValue(null);
        repository.signUp(email, password, displayName)
                .addOnSuccessListener(aVoid -> {
                    loading.setValue(false);
                    authSuccess.setValue(true);
                })
                .addOnFailureListener(e -> {
                    loading.setValue(false);
                    error.setValue(translateException(e));
                });
    }

    public void resetPassword(String email, MutableLiveData<String> resetStatus) {
        loading.setValue(true);
        repository.resetPassword(email)
                .addOnSuccessListener(aVoid -> {
                    loading.setValue(false);
                    resetStatus.setValue("Success");
                })
                .addOnFailureListener(e -> {
                    loading.setValue(false);
                    resetStatus.setValue(translateException(e));
                });
    }

    private String translateException(Exception e) {
        String msg = e.getMessage() != null ? e.getMessage() : "";
        String lower = msg.toLowerCase();
        if (lower.contains("wrong") || lower.contains("no user") || lower.contains("credential")) {
            return "Email hoặc mật khẩu không đúng";
        } else if (lower.contains("already in use") || lower.contains("already exists")) {
            return "Email này đã được đăng ký";
        } else if (lower.contains("invalid email") || lower.contains("badly formatted")) {
            return "Email không hợp lệ";
        } else if (lower.contains("network") || lower.contains("timeout")) {
            return "Lỗi kết nối, kiểm tra mạng nhé";
        }
        return "Có lỗi xảy ra: " + msg;
    }
}
