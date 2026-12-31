package com.example.bankcards.controller;

import com.example.bankcards.entity.User;
import com.example.bankcards.security.JWT;
import com.example.bankcards.service.CardService;
import com.example.bankcards.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserControllerSendMoneyTest {

    private static final String BODY = """
            {"amount": 100, "cardNumberFrom": "FROM", "cardNumberTo": "TO"}
            """;

    @Mock
    private UserService userService;
    @Mock
    private CardService cardService;
    @Mock
    private JWT jwt;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserController controller = new UserController(userService, jwt, cardService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private static User userNamed(String name) {
        User user = new User();
        user.setName(name);
        user.setEmail("ivan@example.com");
        return user;
    }

    private void authenticateAs(String email) {
        when(jwt.getToken(any())).thenReturn("token");
        when(jwt.getEmailFromToken("token")).thenReturn(email);
    }

    @Test
    void sendMoneyTransfersFundsWhenUserOwnsSourceCard() throws Exception {
        authenticateAs("ivan@example.com");
        when(userService.findByEmail("ivan@example.com")).thenReturn(userNamed("ivan"));
        when(cardService.getOwnerByCardNumber("FROM")).thenReturn("ivan");
        when(cardService.sendMoney("FROM", "TO", 100))
                .thenReturn(new ResponseEntity<>("success", HttpStatus.OK));

        mockMvc.perform(post("/user/send-money")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(content().string("success"));
    }

    @Test
    void sendMoneyForbidsTransferFromAnotherUsersCard() throws Exception {
        authenticateAs("ivan@example.com");
        when(userService.findByEmail("ivan@example.com")).thenReturn(userNamed("ivan"));
        when(cardService.getOwnerByCardNumber("FROM")).thenReturn("petr");

        mockMvc.perform(post("/user/send-money")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(content().string("You not the owner of the card"));

        verify(cardService, never()).sendMoney(any(), any(), any(Integer.class));
    }
}
