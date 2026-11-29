package com.carworkshop.config;

import com.carworkshop.model.AppUser;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


/**
 * TEMPORARY (Person B, step B8): creates one user per role so the X-User-Id header works
 * in the running app before Person D's DataLoader (D5) exists. Only users are created:
 * mechanics are still registered through the API and linked with PUT /api/mechanics/{code}/user.
 *
 * Safe to run repeatedly (existing usernames are skipped). Person D: move these users into
 * the DataLoader and delete this class, or keep it and set workshop.seed-users=false.
 */
@Component
@ConditionalOnProperty(name = "workshop.seed-users", havingValue = "true", matchIfMissing = true)
public class DemoUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUserSeeder.class);


    private final AppUserRepository appUserRepository;

    public DemoUserSeeder(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int created = 0;
        created += create("admin1", "Alex Admin", UserRole.ADMIN);
        created += create("reception1", "Rita Reception", UserRole.RECEPTIONIST);
        created += create("finance1", "Frank Finance", UserRole.FINANCE);
        created += create("parts1", "Paula Parts", UserRole.PARTS_MANAGER);
        created += create("engine1", "Michael Brown (engine)", UserRole.MECHANIC);
        created += create("body1", "Sara Lopez (bodywork)", UserRole.MECHANIC);
        created += create("electric1", "Ivan Ruiz (electrical)", UserRole.MECHANIC);
        if (created > 0) {
            log.info("Created {} demo user(s) for the X-User-Id header (workshop.seed-users=true)", created);
        }
    }

    private int create(String username, String fullName, UserRole role) {
        if (appUserRepository.existsByUsername(username)) {
            return 0;
        }
        appUserRepository.save(new AppUser(username, fullName, role));
        return 1;
    }
}
