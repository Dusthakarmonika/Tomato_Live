package com.tomato.tomato_live.eval;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_live.restaurant.Restaurant;
import com.tomato.tomato_live.restaurant.RestaurantRepository;
import com.tomato.tomato_live.rider.Rider;
import com.tomato.tomato_live.rider.RiderRepository;
import com.tomato.tomato_live.security.JwtService;
import com.tomato.tomato_live.user.User;
import com.tomato.tomato_live.user.UserRepository;
import com.tomato.tomato_live.user.UserRole;

@Service
public class EvalActorsService {

    private final UserRepository userRepository;
    private final RiderRepository riderRepository;
    private final RestaurantRepository restaurantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public EvalActorsService(
            UserRepository userRepository,
            RiderRepository riderRepository,
            RestaurantRepository restaurantRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.riderRepository = riderRepository;
        this.restaurantRepository = restaurantRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public EvalActorsResponse createActors(EvalActorsRequest request) {

        List<EvalActorsResponse.Actor> riders = new ArrayList<>();
        List<EvalActorsResponse.Actor> restaurants = new ArrayList<>();
        List<EvalActorsResponse.Actor> customers = new ArrayList<>();

        for (int i = 0; i < request.riders(); i++) {
            User user = createUser(UserRole.RIDER);

            Rider rider = new Rider();
            rider.setUserId(user.getId());
            rider.setLatitude(request.near().lat());
            rider.setLongitude(request.near().lng());
            rider.setAvailable(true);
            rider.setLastLocationUpdate(LocalDateTime.now());
            rider.setCapacity(request.rider_capacity());

            rider = riderRepository.save(rider);

            riders.add(new EvalActorsResponse.Actor(
                    rider.getId(),
                    jwtService.generateToken(user.getEmail()),
                    rider.getCapacity()
            ));
        }

        for (int i = 0; i < request.restaurants(); i++) {
            User user = createUser(UserRole.RESTAURANT);

            Restaurant restaurant = new Restaurant();
            restaurant.setUserId(user.getId());
            restaurant.setName("Eval Restaurant " + UUID.randomUUID());
            restaurant.setLatitude(request.near().lat());
            restaurant.setLongitude(request.near().lng());

            restaurant = restaurantRepository.save(restaurant);

            restaurants.add(new EvalActorsResponse.Actor(
                    restaurant.getId(),
                    jwtService.generateToken(user.getEmail()),
                    null
            ));
        }

        for (int i = 0; i < request.customers(); i++) {
            User user = createUser(UserRole.CUSTOMER);

            customers.add(new EvalActorsResponse.Actor(
                    user.getId(),
                    jwtService.generateToken(user.getEmail()),
                    null
            ));
        }

        return new EvalActorsResponse(riders, restaurants, customers);
    }

    private User createUser(UserRole role) {
        String email = "eval-" + role.name().toLowerCase()
                + "-" + UUID.randomUUID() + "@tomato-live.test";

        User user = new User();
        user.setName("Eval " + role.name());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setRole(role);

        return userRepository.save(user);
    }
}