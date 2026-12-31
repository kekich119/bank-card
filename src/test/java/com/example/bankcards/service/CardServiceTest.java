package com.example.bankcards.service;

import com.example.bankcards.entity.Card;
import com.example.bankcards.repository.CardRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CardRepository cardRepository;

    @InjectMocks
    private CardService cardService;

    private static Card card(String number, int balance) {
        return new Card(number, "ivan", "ACTIVE", balance,
                LocalDate.now(), LocalDate.now().plusYears(2));
    }

    @Test
    void createNumberCardUsesPrefixAndIncrementsLastFourDigits() {
        when(cardRepository.findTopByOrderByIdDesc())
                .thenReturn(Optional.of(card("1189 0014 1230 0007", 0)));

        String number = cardService.createNumberCard();

        assertThat(number).matches("1189 \\d{4} \\d{4} 0008");
    }

    @Test
    void incrementLast4SymbolStartsFromOneWhenNoCardsExist() {
        when(cardRepository.findTopByOrderByIdDesc()).thenReturn(Optional.empty());

        assertThat(cardService.incrementLast4Symbol()).isEqualTo("0001");
    }

    @Test
    void incrementLast4SymbolWrapsAroundAtTenThousand() {
        when(cardRepository.findTopByOrderByIdDesc())
                .thenReturn(Optional.of(card("1189 0014 1230 9999", 0)));

        assertThat(cardService.incrementLast4Symbol()).isEqualTo("0000");
    }

    @Test
    void maskCardNumberHidesAllButLastFourDigits() {
        assertThat(cardService.maskCardNumber("1234567812345678"))
                .isEqualTo("**** **** **** 5678");
    }

    @Test
    void maskCardNumberKeepsShortAndNullValues() {
        assertThat(cardService.maskCardNumber(null)).isNull();
        assertThat(cardService.maskCardNumber("123")).isEqualTo("123");
        assertThat(cardService.maskCardNumber("1234")).isEqualTo("**** **** **** 1234");
    }

    @Test
    void sendMoneyTransfersAmountWhenBalanceIsSufficient() {
        Card from = card("1189 0000 0000 0001", 500);
        Card to = card("1189 0000 0000 0002", 100);
        when(cardRepository.findByCardNumber("1189 0000 0000 0001")).thenReturn(from);
        when(cardRepository.findByCardNumber("1189 0000 0000 0002")).thenReturn(to);

        ResponseEntity<String> response =
                cardService.sendMoney("1189 0000 0000 0001", "1189 0000 0000 0002", 200);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("success");
        assertThat(from.getBalance()).isEqualTo(300);
        assertThat(to.getBalance()).isEqualTo(300);
        verify(cardRepository).save(from);
        verify(cardRepository).save(to);
    }

    @Test
    void sendMoneyFailsWhenBalanceIsNotGreaterThanAmount() {
        Card from = card("1189 0000 0000 0001", 100);
        Card to = card("1189 0000 0000 0002", 0);
        when(cardRepository.findByCardNumber("1189 0000 0000 0001")).thenReturn(from);
        when(cardRepository.findByCardNumber("1189 0000 0000 0002")).thenReturn(to);

        ResponseEntity<String> response =
                cardService.sendMoney("1189 0000 0000 0001", "1189 0000 0000 0002", 100);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(from.getBalance()).isEqualTo(100);
        assertThat(to.getBalance()).isZero();
        verify(cardRepository, never()).save(any());
    }

    @Test
    void getOwnerByCardNumberReturnsStoredOwner() {
        when(cardRepository.findCardByCardNumber("1189 0000 0000 0001"))
                .thenReturn(card("1189 0000 0000 0001", 0));

        assertThat(cardService.getOwnerByCardNumber("1189 0000 0000 0001")).isEqualTo("ivan");
    }

    @Test
    void deleteCardByCardNumberDeletesExistingCard() {
        when(cardRepository.findByCardNumber("1189 0000 0000 0001"))
                .thenReturn(card("1189 0000 0000 0001", 0));

        ResponseEntity<?> response = cardService.deleteCardByCardNumber("1189 0000 0000 0001");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("success delete");
        verify(cardRepository).deleteCardByCardNumber("1189 0000 0000 0001");
    }

    @Test
    void deleteCardByCardNumberReturnsNotFoundForUnknownCard() {
        when(cardRepository.findByCardNumber("unknown")).thenReturn(null);

        ResponseEntity<?> response = cardService.deleteCardByCardNumber("unknown");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo("Incorrect card number");
        verify(cardRepository, never()).deleteCardByCardNumber(any());
    }
}
