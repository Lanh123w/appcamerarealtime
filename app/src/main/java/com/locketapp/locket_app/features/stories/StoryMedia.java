package com.locketapp.locket_app.features.stories;
import android.view.*;
import android.widget.ImageView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.media3.common.MediaItem;
public final class StoryMedia implements DefaultLifecycleObserver {
    private final AppCompatActivity activity; private final ImageView image; private final PlayerView video; private ExoPlayer player;
    public StoryMedia(AppCompatActivity owner,ImageView target) {
        activity=owner; image=target; video=new PlayerView(owner); video.setUseController(true); video.setVisibility(View.GONE);
        ViewGroup parent=(ViewGroup)image.getParent(); parent.addView(video,parent.indexOfChild(image),image.getLayoutParams());
        owner.getLifecycle().addObserver(this);
    }
    public void show(String url,boolean isVideo) {
        if(player != null) { player.release(); player=null; }
        com.bumptech.glide.Glide.with(activity).clear(image);
        video.setVisibility(isVideo ? View.VISIBLE : View.GONE); image.setVisibility(isVideo ? View.INVISIBLE : View.VISIBLE);
        if(isVideo) {
            player=new ExoPlayer.Builder(activity).build(); video.setPlayer(player); player.setMediaItem(MediaItem.fromUri(url));
            player.setRepeatMode(androidx.media3.common.Player.REPEAT_MODE_ONE); player.prepare(); player.setPlayWhenReady(activity.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED));
            player.addListener(new androidx.media3.common.Player.Listener() { @Override public void onPlayerError(androidx.media3.common.PlaybackException error) { android.widget.Toast.makeText(activity,"Không phát được video. Kiểm tra kết nối.",android.widget.Toast.LENGTH_LONG).show(); } });
        } else com.bumptech.glide.Glide.with(activity).load(url).into(image);
    }
    @Override public void onStart(LifecycleOwner owner) { if(player != null) player.play(); }
    @Override public void onStop(LifecycleOwner owner) { if(player != null) player.pause(); }
    public void release() {
        activity.getLifecycle().removeObserver(this);
        video.setPlayer(null);
        if(player != null) { player.release(); player=null; }
        ViewGroup parent = (ViewGroup) video.getParent();
        if (parent != null) parent.removeView(video);
    }
    @Override public void onDestroy(LifecycleOwner owner) { release(); }
}
