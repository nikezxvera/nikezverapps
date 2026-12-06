package app.mapsandcats;

import android.content.Intent;
import androidx.annotation.NonNull;
import androidx.car.app.Screen;
import androidx.car.app.Session;

public class CarMapSession extends Session {
    private CarMapScreen screen;

    @NonNull @Override public Screen onCreateScreen(@NonNull Intent intent) {
        screen = new CarMapScreen(getCarContext());
        screen.handleIntent(intent);
        return screen;
    }

    @Override public void onNewIntent(@NonNull Intent intent) {
        if (screen != null) screen.handleIntent(intent);
    }
}
