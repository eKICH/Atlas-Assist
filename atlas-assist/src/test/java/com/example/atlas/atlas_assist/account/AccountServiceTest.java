package com.example.atlas.atlas_assist.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.atlas.atlas_assist.common.ResourceNotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class AccountServiceTest {

    @Mock
    AccountRepository repository;

    @InjectMocks
    AccountService service;

    @Test
    void returnsAccountFoundForTheCallersTenant() {
        when(repository.findByTenantIdAndAccountNumber("tenant-a", "ACC-1001"))
                .thenReturn(Optional.of(
                        new Account("tenant-a", "ACC-1001", "Alice Wanjiru", AccountStatus.ACTIVE)));

        AccountResponse response = service.getAccount("tenant-a", "ACC-1001");

        assertThat(response.accountNumber()).isEqualTo("ACC-1001");
        assertThat(response.holderName()).isEqualTo("Alice Wanjiru");
        verify(repository).findByTenantIdAndAccountNumber("tenant-a", "ACC-1001");
    }

    @Test
    void throwsNotFoundWhenTheTenantHasNoSuchAccount() {
        when(repository.findByTenantIdAndAccountNumber("tenant-a", "ACC-2001"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAccount("tenant-a", "ACC-2001"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

}
