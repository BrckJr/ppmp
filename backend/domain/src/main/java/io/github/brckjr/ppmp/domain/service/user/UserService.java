package io.github.brckjr.ppmp.domain.service.user;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.shared.User;
import io.github.brckjr.ppmp.domain.repository.UserRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

/** Preferences of the signed-in user. */
@ApplicationScoped
public class UserService {

  private final UserRepository repository;

  @Inject
  public UserService(UserRepository repository) {
    this.repository = repository;
  }

  /** The currency the user's wealth is reported in; the default for unknown users. */
  public Currency getBaseCurrency(UUID userId) {
    Objects.requireNonNull(userId, "User id cannot be null");
    return repository.findById(userId).map(User::getBaseCurrency).orElse(User.DEFAULT_BASE_CURRENCY);
  }

  public User changeBaseCurrency(UUID userId, Currency currency) {
    Objects.requireNonNull(userId, "User id cannot be null");
    User user = repository.findById(userId).filter(User::isActive)
      .orElseThrow(() -> new NoSuchElementException("User not found"));
    user.changeBaseCurrency(currency);
    return repository.update(userId, user);
  }
}
