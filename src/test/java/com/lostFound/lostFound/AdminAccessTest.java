package com.lostFound.lostFound;

import com.lostFound.lostFound.configuration.SecurityConfig;
import com.lostFound.lostFound.repository.*;
import com.lostFound.lostFound.service.*;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.*;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class AdminAccessTest {
    @Configuration
    @EnableWebMvc
    @Import(SecurityConfig.class)
    static class Config {
        @Bean CustomUserDetailsService accounts() { return mock(CustomUserDetailsService.class); }
        @Bean Routes routes() { return new Routes(); }
        @Bean ClaimService claims() {
            return new ClaimService(mock(ClaimRepo.class),mock(LostItemRepo.class),mock(FoundItemRepo.class));
        }
    }

    @RestController
    static class Routes {
        @GetMapping({"/admin","/my-reports","/api/admin/claims"})
        String page(CsrfToken csrf) { return csrf.getToken(); }
        @PostMapping({"/admin/claim/1/{action}","/api/admin/claims/1/{action}"})
        String action() { return "ok"; }
    }

    @Test void checkRolesAndTokens() throws Exception {
        try (var ctx = new AnnotationConfigWebApplicationContext()) {
            ctx.setServletContext(new MockServletContext());
            ctx.register(Config.class);
            ctx.refresh();
            MockMvc mvc=MockMvcBuilders.webAppContextSetup(ctx)
                .addFilters(ctx.getBean("springSecurityFilterChain",Filter.class)).build();
            var accounts=ctx.getBean(CustomUserDetailsService.class);
            String password=ctx.getBean(PasswordEncoder.class).encode("test-account");
            for (var role : new String[]{"USER","ADMIN"}) {
                boolean admin=role.equals("ADMIN");
                String username=admin?"reviewer":"student";
                when(accounts.loadUserByUsername(username)).thenReturn(
                    User.withUsername(username).password(password).roles(role).build());
                var login=mvc.perform(post("/api/login").param("username",username)
                    .param("password","test-account")).andReturn();
                assertEquals(admin?"/admin":"/my-reports",login.getResponse().getRedirectedUrl());
                var session=(MockHttpSession)login.getRequest().getSession();
                String token=mvc.perform(get("/my-reports").session(session)).andReturn().getResponse().getContentAsString();
                assertFalse(token.isBlank());
                for (var path : new String[]{"/admin","/api/admin/claims"}) {
                    assertEquals(admin?200:403,mvc.perform(get(path).session(session)).andReturn().getResponse().getStatus());
                    for (var action : new String[]{"approve","reject","handover"}) {
                        String url=(path.equals("/admin")?"/admin/claim":path)+"/1/"+action;
                        assertEquals(403,mvc.perform(post(url).session(session)).andReturn().getResponse().getStatus());
                        assertEquals(admin?200:403,mvc.perform(post(url).session(session)
                            .header("X-CSRF-TOKEN",token)).andReturn().getResponse().getStatus());
                    }
                }
            }
            assertThrows(org.springframework.security.core.AuthenticationException.class,
                () -> ctx.getBean(ClaimService.class).approve(1L));
        }
    }
}
