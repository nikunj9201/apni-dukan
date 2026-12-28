package com.apnidukan.apnidukan.util;

public final class GeoDistance {
    private static final double EARTH_RADIUS_KM = 6371.0;

    private GeoDistance() {
    }

    public static double haversineKm(double latitudeA, double longitudeA,
                                    double latitudeB, double longitudeB) {
        double latitudeDelta = Math.toRadians(latitudeB - latitudeA);
        double longitudeDelta = Math.toRadians(longitudeB - longitudeA);
        double a = Math.pow(Math.sin(latitudeDelta / 2.0), 2)
                + Math.cos(Math.toRadians(latitudeA)) * Math.cos(Math.toRadians(latitudeB))
                * Math.pow(Math.sin(longitudeDelta / 2.0), 2);
        return EARTH_RADIUS_KM * 2.0 * Math.asin(Math.sqrt(Math.min(1.0, Math.max(0.0, a))));
    }
}
