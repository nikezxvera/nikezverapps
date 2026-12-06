package app.mapsandcats;

import androidx.annotation.NonNull;
import androidx.car.app.CarAppService;
import androidx.car.app.Session;
import androidx.car.app.validation.HostValidator;

/** Maps and Cats on the car screen (Android Auto). Sideloaded: needs "Unknown sources" in Android Auto's developer settings. */
public class CarMapService extends CarAppService {
    @NonNull @Override public HostValidator createHostValidator() {
        // Sideloaded build: the Play-signed host list does not apply, so accept the host Android Auto connects with.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR;
    }
    @NonNull @Override public Session onCreateSession() { return new CarMapSession(); }
}
