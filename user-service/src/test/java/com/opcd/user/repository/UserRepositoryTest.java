package com.opcd.user.repository;

import com.opcd.user.entity.Role;
import com.opcd.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
class UserRepositoryTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private UserRepository userRepository;

    @Test
    void findByEmailAndActiveTrue_shouldReturnActiveUser() {
        var user = new User("test@mail.com", "password", "Test", Role.USER);
        entityManager.persistAndFlush(user);

        var result = userRepository.findByEmailAndActiveTrue("test@mail.com");

        assertThat(result).isPresent();
        assertThat(result.get().getEmail()).isEqualTo("test@mail.com");
    }

    @Test
    void findByEmailAndActiveTrue_shouldNotReturnInactiveUser() {
        var user = new User("inactive@mail.com", "password", "Inactive", Role.USER);
        user.setActive(false);
        entityManager.persistAndFlush(user);

        var result = userRepository.findByEmailAndActiveTrue("inactive@mail.com");

        assertThat(result).isEmpty();
    }

    @Test
    void existsByEmailAndActiveTrue_shouldReturnTrueForExistingUser() {
        var user = new User("exists@mail.com", "password", "Exists", Role.USER);
        entityManager.persistAndFlush(user);

        assertThat(userRepository.existsByEmailAndActiveTrue("exists@mail.com")).isTrue();
    }

    @Test
    void existsByEmailAndActiveTrue_shouldReturnFalseForNonExistingEmail() {
        assertThat(userRepository.existsByEmailAndActiveTrue("nonexistent@mail.com")).isFalse();
    }

    @Test
    void findAllByActiveTrue_shouldReturnOnlyActiveUsers() {
        var activeUser = new User("active@mail.com", "password", "Active", Role.USER);
        var inactiveUser = new User("inactive@mail.com", "password", "Inactive", Role.USER);
        inactiveUser.setActive(false);
        entityManager.persistAndFlush(activeUser);
        entityManager.persistAndFlush(inactiveUser);

        var result = userRepository.findAllByActiveTrue();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getEmail()).isEqualTo("active@mail.com");
    }
}
