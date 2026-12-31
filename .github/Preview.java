package test.kanakk.host;

import android.app.Activity;
import android.appwidget.*;
import android.content.ComponentName;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;

// Disposable launcher surface for the signed APK upgrade test.
public class Preview extends Activity {
    private AppWidgetHost host;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        host = new AppWidgetHost(this, 77);
        int id = host.allocateAppWidgetId();
        ComponentName receiver = new ComponentName("app.kanakk.personal","app.kanakk.tracker.KanakkReceiver");
        Bundle sizes = new Bundle();
        sizes.putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
        for (String key : new String[]{AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
                AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT}) sizes.putInt(key,360);
        sizes.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,260);
        sizes.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,260);
        if (!manager.bindAppWidgetIdIfAllowed(id,receiver,sizes)) throw new AssertionError("Cannot bind widget");
        AppWidgetHostView widget = host.createView(this,id,manager.getAppWidgetInfo(id));
        int size = Math.round(376 * getResources().getDisplayMetrics().density);
        FrameLayout root = new FrameLayout(this);
        root.addView(widget, new FrameLayout.LayoutParams(size,Math.round(276 * getResources().getDisplayMetrics().density),Gravity.CENTER));
        setContentView(root);
        host.startListening();
    }
    @Override public void onDestroy() {
        host.stopListening();
        host.deleteHost();
        super.onDestroy();
    }
}
