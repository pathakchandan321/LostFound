package com.lostFound.lostFound.configuration;

import com.lostFound.lostFound.Entity.User;
import com.lostFound.lostFound.repository.UserRepo;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Optional;
import static org.mockito.Mockito.*;

class AdminBootstrapTest {
    @Test void skipInvalidAndExistingAccounts() throws Exception {
        var repo=mock(UserRepo.class);
        var encoder=mock(PasswordEncoder.class);
        var setup=new AdminBootstrapRunner();
        setup.bootstrapAdmin(repo,encoder,"review","new@example.com","short").run();
        verifyNoInteractions(repo);
        when(repo.findByUsername("review")).thenReturn(Optional.of(new User()));
        setup.bootstrapAdmin(repo,encoder,"review","new@example.com","test-only-example").run();
        when(repo.findByEmail("used@example.com")).thenReturn(Optional.of(new User()));
        setup.bootstrapAdmin(repo,encoder,"other","used@example.com","test-only-example").run();
        verify(repo,never()).save(any());
    }
    @Test void separateAdminAccount() throws Exception {
        var repo=mock(UserRepo.class);
        var encoder=mock(PasswordEncoder.class);
        when(encoder.encode("test-only-example")).thenReturn("encoded");
        new AdminBootstrapRunner().bootstrapAdmin(repo,encoder,"review","new@example.com","test-only-example").run();
        verify(repo).save(argThat(u -> "ADMIN".equals(u.getRole()) && "encoded".equals(u.getPassword())));
    }
}
