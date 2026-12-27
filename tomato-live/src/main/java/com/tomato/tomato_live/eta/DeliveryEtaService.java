package com.tomato.tomato_live.eta;

import org.springframework.stereotype.Service;

@Service
public class DeliveryEtaService {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double AVERAGE_SPEED_KMH = 20.0;

    public Integer calculateEta(
            Double riderLatitude,
            Double riderLongitude,
            Double restaurantLatitude,
            Double restaurantLongitude,
            Double deliveryLatitude,
            Double deliveryLongitude,
            boolean pickedUp) {

        if (riderLatitude == null || riderLongitude == null
                || deliveryLatitude == null || deliveryLongitude == null) {
            return null;
        }

        double distanceKm;

        if (pickedUp) {
            distanceKm = calculateDistance(
                    riderLatitude, riderLongitude,
                    deliveryLatitude, deliveryLongitude);
        } else {
            if (restaurantLatitude == null || restaurantLongitude == null) {
                return null;
            }

            double riderToRestaurant = calculateDistance(
                    riderLatitude, riderLongitude,
                    restaurantLatitude, restaurantLongitude);

            double restaurantToCustomer = calculateDistance(
                    restaurantLatitude, restaurantLongitude,
                    deliveryLatitude, deliveryLongitude);

            distanceKm = riderToRestaurant + restaurantToCustomer;
        }

        double timeMinutes = (distanceKm / AVERAGE_SPEED_KMH) * 60.0;

        return (int) Math.ceil(timeMinutes);
    }

    private double calculateDistance(
            double lat1, double lon1,
            double lat2, double lon2) {

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c;
    }
}