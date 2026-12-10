package com.brewpos.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brewpos.domain.Enums.Role;
import com.brewpos.domain.StaffUser;
import com.brewpos.repo.StaffUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Who may call what, plus login rules. Uses real staff rows because every request re-checks the account. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:sectest;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class SecurityRulesIT {
    @Autowired MockMvc mvc;
    @Autowired StaffUserRepository staff;
    @Autowired PasswordEncoder encoder;

    @BeforeEach
    void users() {
        ensure("owner1", Role.OWNER, true, "owner-pass-1");
        ensure("cashier1", Role.CASHIER, true, "cashier-pass-1");
        ensure("barista1", Role.BARISTA, true, "barista-pass-1");
        ensure("gone1", Role.CASHIER, false, "gone-pass-1");
        ensure("locky", Role.CASHIER, true, "locky-pass-1");
        if (staff.findByUsername("newbie1").isEmpty()) {
            staff.save(new StaffUser("newbie1", "newbie1", encoder.encode("newbie-pass-1"), Role.CASHIER, true));
        }
    }

    private void ensure(String username, Role role, boolean active, String password) {
        StaffUser u = staff.findByUsername(username)
                .orElseGet(() -> staff.save(new StaffUser(username, username, encoder.encode(password), role, false)));
        u.setActive(active);
        staff.save(u);
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/menu")).andExpect(status().isUnauthorized());
    }

    @Test @WithMockUser(username = "cashier1", roles = "CASHIER")
    void cashierCanReadMenu() throws Exception {
        mvc.perform(get("/api/menu")).andExpect(status().isOk());
    }

    @Test @WithMockUser(username = "cashier1", roles = "CASHIER")
    void cashierCannotVoidOrSeeReports() throws Exception {
        mvc.perform(post("/api/orders/1/void").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/summary")).andExpect(status().isForbidden());
        mvc.perform(get("/api/staff")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(username = "barista1", roles = "BARISTA")
    void baristaCanSeeQueueButNotTakeOrders() throws Exception {
        mvc.perform(get("/api/orders/queue")).andExpect(status().isOk());
        mvc.perform(post("/api/orders").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
           .andExpect(status().isForbidden());
        mvc.perform(get("/api/customers")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(username = "owner1", roles = "OWNER")
    void ownerCanSeeReportsAndStaff() throws Exception {
        mvc.perform(get("/api/reports/summary")).andExpect(status().isOk());
        mvc.perform(get("/api/staff")).andExpect(status().isOk());
    }

    @Test @WithMockUser(username = "owner1", roles = "OWNER")
    void stateChangingCallWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/orders/1/void")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(username = "gone1", roles = "CASHIER")
    void deactivatedStaffLoseAccessImmediately() throws Exception {
        mvc.perform(get("/api/menu")).andExpect(status().isUnauthorized());
    }

    @Test @WithMockUser(username = "newbie1", roles = "CASHIER")
    void passwordChangeIsEnforcedOnTheServer() throws Exception {
        mvc.perform(get("/api/menu")).andExpect(status().isForbidden())
           .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isOk());
        mvc.perform(get("/api/auth/config")).andExpect(status().isOk());
    }

    @Test @WithMockUser(username = "cashier1", roles = "CASHIER")
    void cashierCanRunShiftsAndStockButNotSeeShiftHistoryOrChangeSettings() throws Exception {
        mvc.perform(get("/api/shifts/current")).andExpect(status().is2xxSuccessful());
        mvc.perform(get("/api/shifts")).andExpect(status().isForbidden());
        mvc.perform(patch("/api/menu/1/stock").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":null,\"lowStockThreshold\":0}")).andExpect(status().isOk());
        mvc.perform(put("/api/settings").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"shopName\":\"x\",\"vatRate\":0}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/settings")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(username = "barista1", roles = "BARISTA")
    void baristaCannotTouchShiftsOrStock() throws Exception {
        mvc.perform(get("/api/shifts/current")).andExpect(status().isForbidden());
        mvc.perform(patch("/api/menu/1/stock").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":5,\"lowStockThreshold\":1}")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(username = "owner1", roles = "OWNER")
    void ownerCanReadAndChangeSettingsAndSeeShiftHistory() throws Exception {
        mvc.perform(get("/api/shifts")).andExpect(status().isOk());
        mvc.perform(put("/api/settings").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"shopName\":\"Corner Cafe\",\"address\":\"1 Main St\",\"vatRate\":20,\"receiptFooter\":\"Bye\"}"))
           .andExpect(status().isOk()).andExpect(jsonPath("$.shopName").value("Corner Cafe"));
        mvc.perform(put("/api/settings").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"shopName\":\"x\",\"vatRate\":150}")).andExpect(status().isBadRequest());
    }

    @Test
    void loginReturnsRoleAndWrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").param("username", "cashier1").param("password", "cashier-pass-1"))
           .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CASHIER"));
        mvc.perform(post("/api/auth/login").param("username", "cashier1").param("password", "nope"))
           .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Wrong username or password"));
    }

    @Test
    void accountLocksAfterFiveWrongPasswords() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").param("username", "locky").param("password", "wrong"))
               .andExpect(status().isUnauthorized());
        }
        // even the right password is refused while locked
        mvc.perform(post("/api/auth/login").param("username", "locky").param("password", "locky-pass-1"))
           .andExpect(status().isUnauthorized());
    }
}
