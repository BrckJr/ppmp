package io.github.brckjr.ppmp.domain.service.user;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.shared.User;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.NoSuchElementException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserServiceTest {

  private final InMemoryUserRepository users = new InMemoryUserRepository();
  private final UserService service = new UserService(users);

  @Test
  @DisplayName("Should default the base currency to EUR and allow changing it")
  void changeBaseCurrency() {
    UUID id = users.persist(User.register("a@ppmp.local", "a", "hash")).getId();

    assertThat(service.getBaseCurrency(id)).isEqualTo(Currency.EUR);
    assertThat(service.changeBaseCurrency(id, Currency.CHF).getBaseCurrency()).isEqualTo(Currency.CHF);
    assertThat(service.getBaseCurrency(id)).isEqualTo(Currency.CHF);
    assertThatThrownBy(() -> service.changeBaseCurrency(id, null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  @DisplayName("Should reject preference changes for unknown or inactive users")
  void changeBaseCurrencyRequiresActiveUser() {
    UUID inactive = users.persist(User.create("b@ppmp.local", "b", null, null, "DISABLED")).getId();

    assertThatThrownBy(() -> service.changeBaseCurrency(UUID.randomUUID(), Currency.USD)).isInstanceOf(NoSuchElementException.class);
    assertThatThrownBy(() -> service.changeBaseCurrency(inactive, Currency.USD)).isInstanceOf(NoSuchElementException.class);
    assertThat(service.getBaseCurrency(UUID.randomUUID())).isEqualTo(Currency.EUR);
  }
}
