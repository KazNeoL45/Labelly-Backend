package com.labelly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.labelly.domain.Contact;
import com.labelly.repo.ContactRepository;
import com.labelly.web.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ContactServiceTest {

    @Mock
    private ContactRepository repository;

    @InjectMocks
    private ContactService service;

    @Test
    void savesNewNormalizedContact() {
        when(repository.findByNameKey("lamas maxim")).thenReturn(Optional.empty());
        when(repository.save(any(Contact.class))).thenAnswer(inv -> inv.getArgument(0));

        Contact saved = service.save("  Maxim   Lamas ", "+52 55 1842 0722");

        assertThat(saved.getName()).isEqualTo("Maxim Lamas");
        assertThat(saved.getNameKey()).isEqualTo("lamas maxim");
        assertThat(saved.getPhone()).isEqualTo("5518420722");
    }

    @Test
    void updatesExistingContactWithSameNameKey() {
        Contact existing = new Contact("lamas maxim", "Maxim Lamas", "5500000000");
        when(repository.findByNameKey("lamas maxim")).thenReturn(Optional.of(existing));
        when(repository.save(any(Contact.class))).thenAnswer(inv -> inv.getArgument(0));

        Contact updated = service.save("Lamas Maxim", "55 1842 0722");

        assertThat(updated).isSameAs(existing);
        assertThat(updated.getName()).isEqualTo("Lamas Maxim");
        assertThat(updated.getPhone()).isEqualTo("5518420722");
    }

    @Test
    void rejectsInvalidNameOrPhone() {
        assertThatThrownBy(() -> service.save("   ", "5518420722"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("name");

        assertThatThrownBy(() -> service.save("Maxim Lamas", "12345"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("10-digit");
    }
}
