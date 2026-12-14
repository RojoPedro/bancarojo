package bancarojo_backend.service;

import bancarojo_backend.model.Account;
import bancarojo_backend.model.FraudAlert;
import bancarojo_backend.model.Transaction;
import bancarojo_backend.repository.FraudAlertRepository;
import bancarojo_backend.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FraudDetectionServiceTest {

    @Mock
    private FraudAlertRepository fraudAlertRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private FraudDetectionService fraudDetectionService;

    private Account sourceAccount;

    @BeforeEach
    void setUp() {
        sourceAccount = Account.builder()
                .id(UUID.randomUUID())
                .iban("IT60X0542811101000000123456")
                .status(Account.AccountStatus.ACTIVE)
                .build();
    }

    @Test
    void analyze_normalAmountAndLowFrequency_createsNoAlerts() {
        Transaction tx = Transaction.builder()
                .sourceAccount(sourceAccount)
                .amount(new BigDecimal("500.00"))
                .referenceCode("TXN-NORMAL01")
                .build();

        when(transactionRepository.countBySourceAccountAndCreatedAtBetween(
                eq(sourceAccount), any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(2);

        fraudDetectionService.analyze(tx);

        verify(fraudAlertRepository, never()).save(any());
    }

    @Test
    void analyze_amountAbove5000_createsHighSeverityUnusualAmountAlert() {
        Transaction tx = Transaction.builder()
                .sourceAccount(sourceAccount)
                .amount(new BigDecimal("7500.00"))
                .referenceCode("TXN-LARGE001")
                .build();

        when(transactionRepository.countBySourceAccountAndCreatedAtBetween(
                eq(sourceAccount), any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(1);

        fraudDetectionService.analyze(tx);

        ArgumentCaptor<FraudAlert> captor = ArgumentCaptor.forClass(FraudAlert.class);
        verify(fraudAlertRepository, times(1)).save(captor.capture());

        FraudAlert alert = captor.getValue();
        assertEquals(FraudAlert.AlertType.UNUSUAL_AMOUNT, alert.getAlertType());
        assertEquals(FraudAlert.Severity.HIGH, alert.getSeverity());
        assertEquals(FraudAlert.AlertStatus.OPEN, alert.getStatus());
    }

    @Test
    void analyze_moreThanFiveTransactionsPerHour_createsRapidSuccessionAlert() {
        Transaction tx = Transaction.builder()
                .sourceAccount(sourceAccount)
                .amount(new BigDecimal("100.00"))
                .referenceCode("TXN-RAPID001")
                .build();

        when(transactionRepository.countBySourceAccountAndCreatedAtBetween(
                eq(sourceAccount), any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(6);

        fraudDetectionService.analyze(tx);

        ArgumentCaptor<FraudAlert> captor = ArgumentCaptor.forClass(FraudAlert.class);
        verify(fraudAlertRepository, times(1)).save(captor.capture());

        FraudAlert alert = captor.getValue();
        assertEquals(FraudAlert.AlertType.RAPID_SUCCESSION, alert.getAlertType());
        assertEquals(FraudAlert.Severity.MEDIUM, alert.getSeverity());
    }

    @Test
    void analyze_largeAmountAndRapidSuccession_createsBothAlerts() {
        Transaction tx = Transaction.builder()
                .sourceAccount(sourceAccount)
                .amount(new BigDecimal("9000.00"))
                .referenceCode("TXN-BOTH0001")
                .build();

        when(transactionRepository.countBySourceAccountAndCreatedAtBetween(
                eq(sourceAccount), any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(8);

        fraudDetectionService.analyze(tx);

        ArgumentCaptor<FraudAlert> captor = ArgumentCaptor.forClass(FraudAlert.class);
        verify(fraudAlertRepository, times(2)).save(captor.capture());

        List<FraudAlert.AlertType> types = captor.getAllValues().stream()
                .map(FraudAlert::getAlertType)
                .toList();
        assertTrue(types.contains(FraudAlert.AlertType.UNUSUAL_AMOUNT));
        assertTrue(types.contains(FraudAlert.AlertType.RAPID_SUCCESSION));
    }
}
