package com.locketapp.locket_app.features.profile;

import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.AppExecutors;
import java.util.HashMap;
import java.util.Map;

public class ActivityLogger {
    private static ActivityLogger sInstance;
    private final FirebaseFirestore db;

    private ActivityLogger() {
        db = FirebaseFirestore.getInstance();
    }

    public static synchronized ActivityLogger getInstance() {
        if (sInstance == null) {
            sInstance = new ActivityLogger();
        }
        return sInstance;
    }

    public void log(String uid, String email, String displayName, String action, Map<String, Object> details) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            Map<String, Object> activityData = new HashMap<>();
            activityData.put(Constants.FIELD_ACT_USER_ID, uid != null ? uid : "");
            activityData.put(Constants.FIELD_ACT_USER_EMAIL, email != null ? email : "");
            activityData.put(Constants.FIELD_ACT_USER_DISPLAY_NAME, displayName != null ? displayName : "");
            activityData.put(Constants.FIELD_ACT_ACTION, action != null ? action : "");
            activityData.put(Constants.FIELD_ACT_DETAILS, details != null ? details : new HashMap<>());
            activityData.put(Constants.FIELD_ACT_TIMESTAMP, FieldValue.serverTimestamp());

            db.collection(Constants.COLLECTION_ACTIVITIES).add(activityData);
        });
    }
}
