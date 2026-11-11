package fx.analytics;
import android.content.Context; import android.os.Bundle;
import com.google.firebase.analytics.FirebaseAnalytics;
public class Track { public static void ping(Context c) { FirebaseAnalytics.getInstance(c).logEvent("fixture_ping", new Bundle()); } }
