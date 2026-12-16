package com.locketapp.locket_app;
import android.content.Context;
import android.content.res.Configuration;
import android.view.*;
import android.widget.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class ResponsiveLayoutTest {
    @Test public void importantControlsGrowWithLargeTextOnSmallAndWideScreens() {
        Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
        int[][] sizes={{320,568},{360,640},{600,960},{568,320}};
        int[] layouts={R.layout.fragment_chat_list,R.layout.item_story_tray,R.layout.dialog_create_note_messenger,R.layout.activity_note_activity_log,R.layout.activity_manage_requests,R.layout.activity_friend_profile,R.layout.activity_profile,R.layout.activity_add_friend,R.layout.activity_edit_profile,R.layout.activity_auth,R.layout.item_friend_request};
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for(int[] size:sizes) for(float scale:new float[]{1f,1.6f,2f}) {
                Configuration config=new Configuration(target.getResources().getConfiguration());
                config.densityDpi=160; config.fontScale=scale; config.screenWidthDp=size[0]; config.screenHeightDp=size[1];
                Context themed=new android.view.ContextThemeWrapper(target.createConfigurationContext(config),target.getApplicationInfo().theme);
                for(int resource:layouts) {
                    View root=LayoutInflater.from(themed).inflate(resource,null,false);
                    root.measure(View.MeasureSpec.makeMeasureSpec(size[0],View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(size[1],View.MeasureSpec.EXACTLY));
                    root.layout(0,0,size[0],size[1]);
                    inspect(root,resource+" "+size[0]+"x"+size[1]+" font="+scale);
                }
            }
        });
    }
    private void inspect(View view,String scenario) {
        if(view.getVisibility()!=View.VISIBLE) return;
        if(view instanceof TextView) {
            TextView text=(TextView)view;
            if(text.getLayout()!=null && text.getText().length()>0 && text.getMaxLines()>1 && !(text instanceof EditText)) {
                int required=text.getLayout().getHeight()+text.getCompoundPaddingTop()+text.getCompoundPaddingBottom();
                assertTrue(scenario+" clipped id="+(text.getId()==View.NO_ID ? text.getText().toString() : text.getResources().getResourceEntryName(text.getId()))+" needs="+required+" actual="+text.getHeight(),text.getHeight()+2>=required);
            }
        }
        if(view instanceof ViewGroup) { ViewGroup group=(ViewGroup)view; for(int i=0;i<group.getChildCount();i++) inspect(group.getChildAt(i),scenario); }
    }
}