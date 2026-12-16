package com.locketapp.locket_app.core.services;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldPath;
import com.locketapp.locket_app.data.model.UserModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

public final class UserDirectory {
    private UserDirectory() {}
    public static UserModel from(DocumentSnapshot doc) {
        UserModel user = doc.toObject(UserModel.class);
        if (user != null) user.setUid(doc.getId());
        return user;
    }
    public static Task<List<UserModel>> load(List<String> ids) {
        if (ids == null || ids.isEmpty()) return Tasks.forResult(new ArrayList<>());
        List<String> unique = new ArrayList<>(new LinkedHashSet<>(ids));
        List<Task<com.google.firebase.firestore.QuerySnapshot>> requests = new ArrayList<>();
        for (int i = 0; i < unique.size(); i += 10) requests.add(FirebaseFirestore.getInstance().collection("users")
            .whereIn(FieldPath.documentId(), unique.subList(i, Math.min(i + 10, unique.size()))).get());
        return Tasks.whenAllSuccess(requests).continueWith(result -> {
            if (!result.isSuccessful()) throw result.getException();
            List<UserModel> users = new ArrayList<>();
            for (Task<com.google.firebase.firestore.QuerySnapshot> request : requests)
                for (DocumentSnapshot doc : request.getResult()) { UserModel user = from(doc); if (user != null) users.add(user); }
            Collections.sort(users, (a, b) -> String.valueOf(a.getDisplayName()).compareToIgnoreCase(String.valueOf(b.getDisplayName())));
            return users;
        });
    }
}
