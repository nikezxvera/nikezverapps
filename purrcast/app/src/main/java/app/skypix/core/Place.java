package app.skypix.core;

public final class Place {
    public double lat, lon;
    public float accuracyM = Float.NaN;
    public double altitudeM = Double.NaN;
    public long fixTimeMs;
    public String provider = "";
    public boolean precise;

    public String neighborhood = "";
    public String city = "";
    public String region = "";
    public String country = "";
    /** Two letters, "MY". Empty for a place saved by an older version; {@link Season#code} then goes by the name. */
    public String code = "";

    /** The city as people say it: a municipal body stored by an older version ("Majlis Perbandaran ...") shows as the place it governs. */
    private String cityName() {
        return PlaceNames.isBody(city) ? PlaceNames.stripBody(city) : city;
    }

    public String title() {
        String city = cityName();
        String c = city.length() > 0 ? city : region.length() > 0 ? region : neighborhood;
        if (c.length() == 0) return Fmt.coord(lat, true) + " " + Fmt.coord(lon, false);
        // the state or region tells apart towns that share a name ("Florence, Colorado" is not "Florence, Italy")
        if (city.length() > 0 && region.length() > 0 && !region.equals(city)) return city + ", " + region;
        return country.length() > 0 && !country.equals(c) ? c + ", " + country : c;
    }

    public String shortName() {
        String city = cityName();
        if (city.length() > 0) return city;
        if (region.length() > 0) return region;   // the town or city, else the state; a suburb only when nothing broader is known
        if (neighborhood.length() > 0) return neighborhood;
        return Fmt.coord(lat, true);
    }

    public String subtitle() {
        String city = cityName();
        StringBuilder sb = new StringBuilder();
        if (neighborhood.length() > 0 && !neighborhood.equals(city)) sb.append(neighborhood);
        if (region.length() > 0 && !region.equals(city) && !region.equals(neighborhood)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(region);
        }
        return sb.toString();
    }

    public org.json.JSONObject toJson() {
        org.json.JSONObject o = new org.json.JSONObject();
        try {
            o.put("lat", lat).put("lon", lon).put("acc", Double.isNaN(accuracyM) ? -1 : accuracyM)
                    .put("alt", Double.isNaN(altitudeM) ? -9999 : altitudeM).put("t", fixTimeMs)
                    .put("prov", provider).put("precise", precise).put("nb", neighborhood)
                    .put("city", city).put("region", region).put("country", country).put("cc", code);
        } catch (org.json.JSONException ignored) {
        }
        return o;
    }

    public static Place fromJson(String json) {
        try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            Place p = new Place();
            p.lat = o.getDouble("lat");
            p.lon = o.getDouble("lon");
            double acc = o.optDouble("acc", -1);
            p.accuracyM = acc < 0 ? Float.NaN : (float) acc;
            double alt = o.optDouble("alt", -9999);
            p.altitudeM = alt < -9000 ? Double.NaN : alt;
            p.fixTimeMs = o.optLong("t", 0);
            p.provider = o.optString("prov", "");
            p.precise = o.optBoolean("precise", false);
            p.neighborhood = o.optString("nb", "");
            p.city = o.optString("city", "");
            p.region = o.optString("region", "");
            p.country = o.optString("country", "");
            p.code = o.optString("cc", "");
            return p;
        } catch (Exception e) {
            return null;
        }
    }
}
