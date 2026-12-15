package com.yui.finance.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yui.finance.TestcontainersConfiguration;
import com.yui.finance.account.dto.CreateAccountRequest;
import com.yui.finance.auth.dto.RegisterRequest;
import com.yui.finance.transaction.dto.DepositRequest;
import com.yui.finance.transaction.dto.TransferRequest;
import com.yui.finance.transaction.dto.WithdrawRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class ConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void concurrentWithdrawals_shouldNeverOverdrawAccount() throws Exception {
        String token = registerAndGetToken("Race", "Tester", randomTckn(), "race-" + UUID.randomUUID() + "@yui.test");
        long accountId = createAccount(token, "Race Account");
        deposit(token, accountId, "1000.00");

        int threadCount = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger failureCount = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                    int statusCode = mockMvc.perform(post("/api/v1/transactions/withdraw")
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(
                                            new WithdrawRequest(accountId, new BigDecimal("200.00"), "Concurrent withdraw")
                                    )))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                    if (statusCode == 201) {
                        successCount.incrementAndGet();
                    } else if (statusCode == 422) {
                        failureCount.incrementAndGet();
                    }
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }));
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(successCount.get()).isEqualTo(5);
        assertThat(failureCount.get()).isEqualTo(5);
        assertThat(getBalance(token, accountId)).isEqualByComparingTo("0.0000");
    }

    @Test
    void bidirectionalConcurrentTransfers_shouldCompleteWithoutDeadlocksAndPreserveTotalBalance() throws Exception {
        String tokenA = registerAndGetToken("UserA", "Test", randomTckn(), "usera-" + UUID.randomUUID() + "@yui.test");
        String tokenB = registerAndGetToken("UserB", "Test", randomTckn(), "userb-" + UUID.randomUUID() + "@yui.test");
        long accountA = createAccount(tokenA, "Account A");
        long accountB = createAccount(tokenB, "Account B");

        deposit(tokenA, accountA, "5000.00");
        deposit(tokenB, accountB, "5000.00");

        int transfersPerDirection = 10;
        int totalThreads = transfersPerDirection * 2;
        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < transfersPerDirection; i++) {
            futures.add(submitTransfer(pool, ready, start, successCount, tokenA, accountA, accountB, "100.00"));
            futures.add(submitTransfer(pool, ready, start, successCount, tokenB, accountB, accountA, "100.00"));
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(successCount.get()).isEqualTo(totalThreads);
        BigDecimal finalA = getBalance(tokenA, accountA);
        BigDecimal finalB = getBalance(tokenB, accountB);
        assertThat(finalA.add(finalB)).isEqualByComparingTo("10000.0000");
        assertThat(finalA).isEqualByComparingTo("5000.0000");
        assertThat(finalB).isEqualByComparingTo("5000.0000");
    }

    private Future<?> submitTransfer(
            ExecutorService pool,
            CountDownLatch ready,
            CountDownLatch start,
            AtomicInteger successCount,
            String token,
            long sourceId,
            long targetId,
            String amount
    ) {
        return pool.submit(() -> {
            ready.countDown();
            try {
                start.await(5, TimeUnit.SECONDS);
                int statusCode = mockMvc.perform(post("/api/v1/transactions/transfer")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                        new TransferRequest(sourceId, targetId, null, new BigDecimal(amount), "Bidirectional")
                                )))
                        .andReturn()
                        .getResponse()
                        .getStatus();
                if (statusCode == 201) {
                    successCount.incrementAndGet();
                }
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
    }

    private String registerAndGetToken(String firstName, String lastName, String nationalId, String email) throws Exception {
        RegisterRequest req = new RegisterRequest(firstName, lastName, nationalId, email, "+905551234567", "Secret123!");
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private long createAccount(String token, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAccountRequest(null, name, "TRY"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void deposit(String token, long accountId, String amount) throws Exception {
        mockMvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DepositRequest(accountId, new BigDecimal(amount), "Initial")
                        )))
                .andExpect(status().isCreated());
    }

    private BigDecimal getBalance(String token, long accountId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/accounts/" + accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("balance").decimalValue();
    }

    private String randomTckn() {
        long base = 10000000000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 89999999999L);
        return String.valueOf(base).substring(0, 11);
    }
}
