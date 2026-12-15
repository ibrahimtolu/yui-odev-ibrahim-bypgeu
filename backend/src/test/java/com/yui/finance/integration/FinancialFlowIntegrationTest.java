package com.yui.finance.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yui.finance.TestcontainersConfiguration;
import com.yui.finance.account.domain.AccountStatus;
import com.yui.finance.account.dto.CreateAccountRequest;
import com.yui.finance.account.dto.UpdateAccountStatusRequest;
import com.yui.finance.auth.domain.Role;
import com.yui.finance.auth.domain.User;
import com.yui.finance.auth.dto.LoginRequest;
import com.yui.finance.auth.dto.RegisterRequest;
import com.yui.finance.auth.repository.UserRepository;
import com.yui.finance.customer.dto.CreateCustomerRequest;
import com.yui.finance.transaction.dto.DepositRequest;
import com.yui.finance.transaction.dto.TransferRequest;
import com.yui.finance.transaction.dto.WithdrawRequest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class FinancialFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void fullFinancialLifecycle_shouldEnforceAuthBalancesHistoryAndReports() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        String aliceToken = registerAndGetToken("Alice", "One", randomTckn(), "alice-" + suffix + "@yui.test");
        String bobToken = registerAndGetToken("Bob", "Two", randomTckn(), "bob-" + suffix + "@yui.test");

        JsonNode aliceAcc = createAccount(aliceToken, "Alice Vadesiz");
        long aliceAccId = aliceAcc.get("id").asLong();

        JsonNode bobAcc = createAccount(bobToken, "Bob Vadesiz");
        long bobAccId = bobAcc.get("id").asLong();
        String bobIban = bobAcc.get("iban").asText();

        // Bob cannot deposit into Alice's account (IDOR protection)
        mockMvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DepositRequest(aliceAccId, new BigDecimal("500.00"), "Unauthorized")
                        )))
                .andExpect(status().isForbidden());

        // Alice deposits 1000.00 with idempotency key (retrying must not double credit)
        String idemKey = "dep-" + UUID.randomUUID();
        String firstRef = postDeposit(aliceToken, aliceAccId, "1000.00", "Maas", idemKey);
        String secondRef = postDeposit(aliceToken, aliceAccId, "1000.00", "Maas", idemKey);
        assertThat(secondRef).isEqualTo(firstRef);

        // Alice withdraws 150.00 -> balance 850.00
        mockMvc.perform(post("/api/v1/transactions/withdraw")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest(aliceAccId, new BigDecimal("150.00"), "ATM")
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // Alice transfers 300.00 to Bob by IBAN -> Alice 550.00, Bob 300.00
        MvcResult transferRes = mockMvc.perform(post("/api/v1/transactions/transfer")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransferRequest(aliceAccId, null, bobIban, new BigDecimal("300.00"), "Kira")
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andReturn();
        String transferRef = objectMapper.readTree(transferRes.getResponse().getContentAsString()).get("referenceNo").asText();

        // Alice attempts overdraft transfer (900.00 > 550.00) -> 422 and FAILED transaction is audited
        mockMvc.perform(post("/api/v1/transactions/transfer")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransferRequest(aliceAccId, null, bobIban, new BigDecimal("900.00"), "Overdraft")
                        )))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_BALANCE"));

        // Passive account cannot receive transfers
        mockMvc.perform(patch("/api/v1/accounts/" + bobAccId + "/status")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateAccountStatusRequest(AccountStatus.PASSIVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PASSIVE"));

        mockMvc.perform(post("/api/v1/transactions/transfer")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransferRequest(aliceAccId, bobAccId, null, new BigDecimal("50.00"), "To passive")
                        )))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_PASSIVE"));

        // Verify filtered account history (only FAILED)
        mockMvc.perform(get("/api/v1/accounts/" + aliceAccId + "/history")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("status", "FAILED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        // Verify filtered account history (only TRANSFER & minAmount 200 & SUCCESS)
        mockMvc.perform(get("/api/v1/accounts/" + aliceAccId + "/history")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("type", "TRANSFER")
                        .param("status", "SUCCESS")
                        .param("minAmount", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].referenceNo").value(transferRef))
                .andExpect(jsonPath("$.content[0].direction").value("DEBIT"));

        // Verify transaction detail shows 2 ledger legs for transfer
        mockMvc.perform(get("/api/v1/transactions/" + transferRef)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries.length()").value(2));

        // Verify account report & periodic report
        mockMvc.perform(get("/api/v1/reports/accounts/" + aliceAccId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentBalance").value(550.0))
                .andExpect(jsonPath("$.totalInflow").value(1000.0))
                .andExpect(jsonPath("$.totalOutflow").value(450.0))
                .andExpect(jsonPath("$.successCount").value(3))
                .andExpect(jsonPath("$.failedCount").value(2));

        mockMvc.perform(get("/api/v1/reports/periodic")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("period", "DAILY")
                        .param("accountId", String.valueOf(aliceAccId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].inflow").value(1000.0))
                .andExpect(jsonPath("$[0].outflow").value(450.0));
    }

    @Test
    void register_shouldActivateAdminCreatedUnlinkedCustomerWhenTcknMatches() throws Exception {
        String adminEmail = "admin-test-" + UUID.randomUUID().toString().substring(0, 6) + "@yui.test";
        User admin = new User();
        admin.setEmail(adminEmail);
        admin.setPasswordHash(passwordEncoder.encode("Admin123!"));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        userRepository.save(admin);

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(adminEmail, "Admin123!"))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("accessToken").asText();

        String tckn = randomTckn();
        String customerEmail = "precreated-" + UUID.randomUUID().toString().substring(0, 6) + "@yui.test";
        MvcResult custRes = mockMvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateCustomerRequest("Zeynep", "Arslan", tckn, customerEmail, "+905554443322")
                        )))
                .andExpect(status().isCreated())
                .andReturn();
        long customerId = objectMapper.readTree(custRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult accRes = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAccountRequest(customerId, "Admin Acilisi", "TRY"))))
                .andExpect(status().isCreated())
                .andReturn();
        long accId = objectMapper.readTree(accRes.getResponse().getContentAsString()).get("id").asLong();
        postDeposit(adminToken, accId, "750.00", "Baslangic", "adm-" + UUID.randomUUID());

        // Mismatched TCKN must be rejected
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RegisterRequest("Zeynep", "Arslan", "99999999998", customerEmail, "+905554443322", "Pass123!")
                        )))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_VERIFICATION_FAILED"));

        // Matching email + TCKN activates existing profile and preserves pre-created account & balance
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RegisterRequest("Zeynep", "Arslan", tckn, customerEmail, "+905554443322", "Pass123!")
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(customerId))
                .andReturn();
        String customerToken = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("accessToken").asText();

        mockMvc.perform(get("/api/v1/accounts")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(accId))
                .andExpect(jsonPath("$.content[0].balance").value(750.0));
    }

    @Test
    void staleExpectedVersion_shouldReturnConflictAndAuditFailedTransaction() throws Exception {
        String token = registerAndGetToken("Stale", "User", randomTckn(), "stale-" + UUID.randomUUID() + "@yui.test");
        JsonNode account = createAccount(token, "Stale Test Hesabi");
        long accountId = account.get("id").asLong();
        long initialVersion = account.get("version").asLong();

        // First deposit using current version succeeds and increments version
        mockMvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DepositRequest(accountId, new BigDecimal("400.00"), "Ilk sekme", initialVersion)
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // Second tab sends stale initialVersion -> rejected with 409 and recorded as FAILED
        mockMvc.perform(post("/api/v1/transactions/withdraw")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest(accountId, new BigDecimal("100.00"), "Ikinci bayat sekme", initialVersion)
                        )))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("STALE_ACCOUNT_STATE"));

        mockMvc.perform(get("/api/v1/accounts/" + accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(400.0));

        mockMvc.perform(get("/api/v1/accounts/" + accountId + "/history")
                        .header("Authorization", "Bearer " + token)
                        .param("status", "FAILED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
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

    private JsonNode createAccount(String token, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAccountRequest(null, name, "TRY"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String postDeposit(String token, long accountId, String amount, String desc, String idemKey) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DepositRequest(accountId, new BigDecimal(amount), desc)
                        )))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("referenceNo").asText();
    }

    private String randomTckn() {
        long base = 10000000000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 89999999999L);
        return String.valueOf(base).substring(0, 11);
    }
}
