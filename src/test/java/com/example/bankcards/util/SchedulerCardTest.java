package com.example.bankcards.util;

import com.example.bankcards.entity.Card;
import com.example.bankcards.service.CardService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SchedulerCardTest {

    @Mock
    private CardService cardService;

    @InjectMocks
    private SchedulerCard schedulerCard;

    @Test
    void scheduledCardDeactivatesOnlyExpiredCards() {
        Card expired = new Card("1189 0000 0000 0001", "ivan", "ACTIVE", 10,
                LocalDate.now().minusYears(3), LocalDate.now().minusDays(1));
        Card active = new Card("1189 0000 0000 0002", "ivan", "ACTIVE", 10,
                LocalDate.now(), LocalDate.now().plusDays(1));
        when(cardService.findAll()).thenReturn(List.of(expired, active));

        schedulerCard.scheduledCard();

        assertThat(expired.getStatus()).isEqualTo("DEACTIVATED");
        assertThat(active.getStatus()).isEqualTo("ACTIVE");
        verify(cardService).save(expired);
        verify(cardService, never()).save(active);
    }
}
