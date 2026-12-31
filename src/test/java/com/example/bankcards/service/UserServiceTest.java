package com.example.bankcards.service;

import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.User;
import com.example.bankcards.repository.CardRepository;
import com.example.bankcards.repository.UserRepository;
import com.example.bankcards.util.RoleType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CardRepository cardRepository;

    @InjectMocks
    private UserService userService;

    private static User user(int roleId) {
        User user = new User();
        user.setId(5L);
        user.setName("ivan");
        user.setEmail("ivan@example.com");
        user.setPassword("hash");
        user.setRoleId(roleId);
        return user;
    }

    @Test
    void loadUserByUsernameReturnsUserDetails() {
        when(userRepository.findByName("ivan")).thenReturn(Optional.of(user(1)));

        UserDetails details = userService.loadUserByUsername("ivan");

        assertThat(details.getUsername()).isEqualTo("ivan");
        assertThat(details.getPassword()).isEqualTo("hash");
    }

    @Test
    void loadUserByUsernameThrowsWhenUserIsMissing() {
        when(userRepository.findByName("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void getRoleByEmailMapsRoleIdToRoleType() {
        when(userRepository.existsByEmail("admin@example.com")).thenReturn(true);
        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(user(2)));

        assertThat(userService.getRoleByEmail("admin@example.com")).isEqualTo(RoleType.ADMIN);
    }

    @Test
    void getRoleByEmailReturnsNullForUnknownEmail() {
        when(userRepository.existsByEmail("nobody@example.com")).thenReturn(false);

        assertThat(userService.getRoleByEmail("nobody@example.com")).isNull();
    }

    @Test
    void getRoleByEmailThrowsWhenUserDisappearsBetweenQueries() {
        when(userRepository.existsByEmail("ivan@example.com")).thenReturn(true);
        when(userRepository.findByEmail("ivan@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getRoleByEmail("ivan@example.com"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("User not found");
    }

    @Test
    void getUserCardsByEmailLooksUpCardsByOwnerName() {
        Card card = new Card("1189 0000 0000 0001", "ivan", "ACTIVE", 10,
                LocalDate.now(), LocalDate.now().plusYears(2));
        when(userRepository.findUserByEmail("ivan@example.com")).thenReturn(user(1));
        when(cardRepository.findCardsByOwner("ivan")).thenReturn(List.of(card));

        assertThat(userService.getUserCardsByEmail("ivan@example.com"))
                .containsExactly(card);
    }
}
