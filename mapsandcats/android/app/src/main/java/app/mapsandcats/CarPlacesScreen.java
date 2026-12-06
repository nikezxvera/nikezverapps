package app.mapsandcats;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.ItemList;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.model.PlaceListNavigationTemplate;
import org.json.JSONArray;
import org.json.JSONObject;

/** "Where to?": Home, Work, favourites and recent places, read from the phone app. Tap one to start. */
public class CarPlacesScreen extends Screen {
    private final CarMapScreen map;
    private String json;

    CarPlacesScreen(CarContext cc, CarMapScreen map, String json) { super(cc); this.map = map; this.json = json; }

    void update(String json) { this.json = json; invalidate(); }

    @NonNull @Override public Template onGetTemplate() {
        ItemList.Builder list = new ItemList.Builder();
        int n = 0;
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length() && n < 6; i++) {   // the car limits a list to 6 rows while driving
                final JSONObject o = a.getJSONObject(i);
                String label = o.optString("label", ""), name = o.optString("name", "");
                Row.Builder r = new Row.Builder().setTitle(label.isEmpty() || label.equals(name) ? name : label + ": " + name);
                String sub = o.optString("sub", "");
                if (!sub.isEmpty()) r.addText(sub);
                final double lat = o.getDouble("lat"), lon = o.getDouble("lon"); final String nm = name;
                r.setOnClickListener(() -> { map.go(lat, lon, nm); getScreenManager().pop(); });
                list.addItem(r.build()); n++;
            }
        } catch (Exception ignored) {}
        if (n == 0) list.setNoItemsMessage("Save Home, Work or favourites in Maps and Cats on your phone, or search for a place there once. They show up here.");
        return new PlaceListNavigationTemplate.Builder()
            .setItemList(list.build()).setTitle("Where to?").setHeaderAction(Action.BACK).build();
    }
}
