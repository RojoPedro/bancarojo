package bancarojo_backend.service;

import bancarojo_backend.exception.AccountNotActiveException;
import bancarojo_backend.exception.InsufficientFundsException;
import bancarojo_backend.exception.ResourceNotFoundException;
import bancarojo_backend.model.Account;
import bancarojo_backend.model.Transaction;
import bancarojo_backend.repository.AccountRepository;
import bancarojo_backend.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private FraudDetectionService fraudDetectionService;

    @InjectMocks
    private TransactionService transactionService;

    private UUID sourceId;
    private UUID destId;
    private Account sourceAccount;
    private Account destAccount;

    @BeforeEach
    void setUp() {
        sourceId = UUID.randomUUID();
        destId = UUID.randomUUID();

        sourceAccount = Account.builder()
                .id(sourceId)
                .iban("IT60X0542811101000000123456")
                .accountType(Account.AccountType.CHECKING)
                .balance(new BigDecimal("20000.00"))
                .currency("EUR")
                .status(Account.AccountStatus.ACTIVE)
                .build();

        destAccount = Account.builder()
                .id(destId)
                .iban("IT60X0542811101000000654321")
                .accountType(Account.AccountType.CHECKING)
                .balance(new BigDecimal("500.00"))
                .currency("EUR")
                .status(Account.AccountStatus.ACTIVE)
                .build();
    }

    @Test
    void transfer_validRequest_updatesBalancesPersistsAndAnalyzesFraud() {
        when(accountRepository.findById(sourceId)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findById(destId)).thenReturn(Optional.of(destAccount));
        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Transaction result = transactionService.transfer(
                sourceId, destId, new BigDecimal("1500.00"), "Invoice payment"
        );

        assertEquals(new BigDecimal("18500.00"), sourceAccount.getBalance());
        assertEquals(new BigDecimal("2000.00"), destAccount.getBalance());
        assertEquals(Transaction.TransactionType.TRANSFER, result.getType());
        assertEquals(Transaction.TransactionStatus.COMPLETED, result.getStatus());
        assertNotNull(result.getReferenceCode());
        assertTrue(result.getReferenceCode().startsWith("TXN-"));

        verify(accountRepository).save(sourceAccount);
        verify(accountRepository).save(destAccount);
        verify(fraudDetectionService).analyze(result);
    }

    @Test
    void transfer_insufficientFunds_throwsAndDoesNotPersist() {
        sourceAccount.setBalance(new BigDecimal("100.00"));
        when(accountRepository.findById(sourceId)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findById(destId)).thenReturn(Optional.of(destAccount));

        assertThrows(
                InsufficientFundsException.class,
                () -> transactionService.transfer(sourceId, destId, new BigDecimal("250.00"), "Rent")
        );

        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
        verify(fraudDetectionService, never()).analyze(any());
    }

    @Test
    void transfer_exceedsDailyLimit_throwsInsufficientFundsException() {
        when(accountRepository.findById(sourceId)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findById(destId)).thenReturn(Optional.of(destAccount));

        assertThrows(
                InsufficientFundsException.class,
                () -> transactionService.transfer(sourceId, destId, new BigDecimal("10000.01"), "Large wire")
        );

        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transfer_frozenSourceAccount_throwsAccountNotActiveException() {
        sourceAccount.setStatus(Account.AccountStatus.FROZEN);
        when(accountRepository.findById(sourceId)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findById(destId)).thenReturn(Optional.of(destAccount));

        assertThrows(
                AccountNotActiveException.class,
                () -> transactionService.transfer(sourceId, destId, new BigDecimal("100.00"), "Test")
        );

        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transfer_nonPositiveAmount_throwsIllegalArgumentException() {
        when(accountRepository.findById(sourceId)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findById(destId)).thenReturn(Optional.of(destAccount));

        assertThrows(
                IllegalArgumentException.class,
                () -> transactionService.transfer(sourceId, destId, BigDecimal.ZERO, "Zero")
        );

        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transfer_missingSourceAccount_throwsResourceNotFoundException() {
        when(accountRepository.findById(sourceId)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> transactionService.transfer(sourceId, destId, new BigDecimal("50.00"), "Missing")
        );

        verify(transactionRepository, never()).save(any());
    }

    @Test
    void deposit_validActiveAccount_creditsBalanceAndRunsFraudCheck() {
        when(accountRepository.findById(destId)).thenReturn(Optional.of(destAccount));
        when(accountRepository.findById(sourceId)).thenReturn(Optional.of(sourceAccount));
        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Transaction result = transactionService.deposit(
                destId, sourceId, new BigDecimal("300.00"), "Cash deposit"
        );

        assertEquals(new BigDecimal("800.00"), destAccount.getBalance());
        assertEquals(Transaction.TransactionType.DEPOSIT, result.getType());
        verify(fraudDetectionService).analyze(result);
    }
}
