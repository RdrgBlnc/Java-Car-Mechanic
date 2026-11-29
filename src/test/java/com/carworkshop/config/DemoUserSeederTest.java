package com.carworkshop.config;

import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DemoUserSeederTest {

    @Autowired
    private AppUserRepository users;

    @Test
    void createsOneUserPerRoleAndCanRunTwice() {
        DemoUserSeeder seeder = new DemoUserSeeder(users);

        seeder.run(null);
        seeder.run(null);

        assertThat(users.count()).isEqualTo(7);
        assertThat(users.findByUsername("reception1").orElseThrow().getRole()).isEqualTo(UserRole.RECEPTIONIST);
        assertThat(users.findAll()).extracting(u -> u.getRole()).contains(UserRole.values());
    }
}
