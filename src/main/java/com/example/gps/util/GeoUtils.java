package com.example.gps.util;

/**
 * Tien ich tinh toan dia ly.
 */
public final class GeoUtils {

    /** Ban kinh trung binh cua Trai Dat (met). */
    public static final double EARTH_RADIUS_M = 6_371_000.0;

    private GeoUtils() {
    }

    /**
     * Khoang cach Haversine giua hai toa do (lat/lon, don vi do), tra ve MET.
     *
     * @param lat1 vi do diem 1 (do)
     * @param lon1 kinh do diem 1 (do)
     * @param lat2 vi do diem 2 (do)
     * @param lon2 kinh do diem 2 (do)
     * @return khoang cach theo duong tron lon, tinh bang met
     */
    public static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLambda = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dPhi / 2) * Math.sin(dPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2)
                * Math.sin(dLambda / 2) * Math.sin(dLambda / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_M * c;
    }

    /**
     * Chuyen (lat, lon) sang toa do met cuc bo (Dong, Bac) so voi diem goc
     * (refLat, refLon), dung phep chieu phang gan dung (equirectangular).
     * Phu hop cho khu vuc nho (vai km) nhu trong bai toan loc nhieu cuc bo.
     *
     * @return mang [east, north] tinh bang met
     */
    public static double[] toLocalEastNorth(double lat, double lon,
                                            double refLat, double refLon) {
        double refLatRad = Math.toRadians(refLat);
        double east = Math.toRadians(lon - refLon) * Math.cos(refLatRad) * EARTH_RADIUS_M;
        double north = Math.toRadians(lat - refLat) * EARTH_RADIUS_M;
        return new double[]{east, north};
    }

    /**
     * Phep nguoc lai cua {@link #toLocalEastNorth}: tu (Dong, Bac) ve (lat, lon).
     *
     * @return mang [lat, lon] tinh bang do
     */
    public static double[] fromLocalEastNorth(double east, double north,
                                              double refLat, double refLon) {
        double refLatRad = Math.toRadians(refLat);
        double lat = refLat + Math.toDegrees(north / EARTH_RADIUS_M);
        double lon = refLon + Math.toDegrees(east / (EARTH_RADIUS_M * Math.cos(refLatRad)));
        return new double[]{lat, lon};
    }
}
