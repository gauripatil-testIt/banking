package com.techverito.banking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techverito.banking.dto.DepositRequest;
import com.techverito.banking.dto.TransactionResponse;
import com.techverito.banking.dto.TransferRequest;
import com.techverito.banking.dto.WithdrawalRequest;
import com.techverito.banking.entity.TransactionType;
import com.techverito.banking.exception.GlobalExceptionHandler;
import com.techverito.banking.exception.InsufficientFundsException;
import com.techverito.banking.exception.InvalidTransactionException;
import com.techverito.banking.exception.ResourceNotFoundException;
import com.techverito.banking.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({TransactionController.class, GlobalExceptionHandler.class})
class TransactionControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    TransactionService transactionService;

    @Autowired
    ObjectMapper objectMapper;

    private TransactionResponse response(TransactionType type, Long sourceId, Long targetId) {
        return new TransactionResponse(
                1L, type, BigDecimal.valueOf(250),
                sourceId, targetId, "note",
                Instant.parse("2026-01-01T10:00:00Z")
        );
    }

    @Test
    void POST_transactions_deposit_returns201() throws Exception {
        DepositRequest request = new DepositRequest(1L, BigDecimal.valueOf(250), "salary");
        when(transactionService.deposit(eq(1L), any())).thenReturn(response(TransactionType.DEPOSIT, null, 1L));

        mockMvc.perform(post("/transactions/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("DEPOSIT"))
                .andExpect(jsonPath("$.amount").value(250))
                .andExpect(jsonPath("$.targetAccountId").value(1));
    }

    @Test
    void POST_transactions_deposit_invalidAmount_returns400() throws Exception {
        DepositRequest invalid = new DepositRequest(1L, BigDecimal.ZERO, null);

        mockMvc.perform(post("/transactions/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void POST_transactions_deposit_missingAccount_returns404() throws Exception {
        DepositRequest request = new DepositRequest(99L, BigDecimal.valueOf(250), null);
        when(transactionService.deposit(eq(99L), any()))
                .thenThrow(new ResourceNotFoundException("Account", 99L));

        mockMvc.perform(post("/transactions/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void POST_transactions_deposit_inactiveAccount_returns400() throws Exception {
        DepositRequest request = new DepositRequest(1L, BigDecimal.valueOf(250), null);
        when(transactionService.deposit(eq(1L), any()))
                .thenThrow(new InvalidTransactionException("Account 1 is not active"));

        mockMvc.perform(post("/transactions/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Account 1 is not active"));
    }

    @Test
    void POST_transactions_withdraw_returns201() throws Exception {
        WithdrawalRequest request = new WithdrawalRequest(1L, BigDecimal.valueOf(250), "rent");
        when(transactionService.withdraw(eq(1L), any())).thenReturn(response(TransactionType.WITHDRAWAL, 1L, null));

        mockMvc.perform(post("/transactions/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.sourceAccountId").value(1));
    }

    @Test
    void POST_transactions_withdraw_insufficientFunds_returns409() throws Exception {
        WithdrawalRequest request = new WithdrawalRequest(1L, BigDecimal.valueOf(250), null);
        when(transactionService.withdraw(eq(1L), any()))
                .thenThrow(new InsufficientFundsException("Account 1 has insufficient funds"));

        mockMvc.perform(post("/transactions/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Account 1 has insufficient funds"));
    }

    @Test
    void POST_transactions_withdraw_invalidAmount_returns400() throws Exception {
        WithdrawalRequest invalid = new WithdrawalRequest(1L, BigDecimal.valueOf(-10), null);

        mockMvc.perform(post("/transactions/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void POST_transactions_transfer_returns201() throws Exception {
        TransferRequest request = new TransferRequest(1L, 2L, BigDecimal.valueOf(250), "gift");
        when(transactionService.transfer(any())).thenReturn(response(TransactionType.TRANSFER, 1L, 2L));

        mockMvc.perform(post("/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("TRANSFER"))
                .andExpect(jsonPath("$.sourceAccountId").value(1))
                .andExpect(jsonPath("$.targetAccountId").value(2));
    }

    @Test
    void POST_transactions_transfer_sameAccount_returns400() throws Exception {
        TransferRequest request = new TransferRequest(1L, 1L, BigDecimal.valueOf(250), null);
        when(transactionService.transfer(any()))
                .thenThrow(new InvalidTransactionException("Source and target accounts must differ"));

        mockMvc.perform(post("/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Source and target accounts must differ"));
    }

    @Test
    void POST_transactions_transfer_insufficientFunds_returns409() throws Exception {
        TransferRequest request = new TransferRequest(1L, 2L, BigDecimal.valueOf(250), null);
        when(transactionService.transfer(any()))
                .thenThrow(new InsufficientFundsException("Account 1 has insufficient funds"));

        mockMvc.perform(post("/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void POST_transactions_transfer_invalidBody_returns400() throws Exception {
        TransferRequest invalid = new TransferRequest(null, null, null, null);

        mockMvc.perform(post("/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void POST_transactions_transfer_missingAccount_returns404() throws Exception {
        TransferRequest request = new TransferRequest(1L, 99L, BigDecimal.valueOf(250), null);
        when(transactionService.transfer(any())).thenThrow(new ResourceNotFoundException("Account", 99L));

        mockMvc.perform(post("/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void GET_transactions_withAccountId_returns200() throws Exception {
        when(transactionService.list(1L)).thenReturn(List.of(
                response(TransactionType.DEPOSIT, null, 1L),
                response(TransactionType.TRANSFER, 1L, 2L)
        ));

        mockMvc.perform(get("/transactions").param("accountId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void GET_transactions_noFilter_returnsAll() throws Exception {
        when(transactionService.list(null)).thenReturn(List.of(
                response(TransactionType.WITHDRAWAL, 1L, null)
        ));

        mockMvc.perform(get("/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
