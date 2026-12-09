package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.domain.model.shared.User;
import io.github.brckjr.ppmp.domain.repository.UserRepository;

import java.util.Optional;

public class InMemoryUserRepository extends InMemoryRepository<User> implements UserRepository {

  @Override
  public Optional<User> findByUsername(String username) {
    return store.values().stream().filter(u -> u.getUsername().equals(username)).findFirst();
  }

  @Override
  public Optional<User> findByEmail(String email) {
    return store.values().stream().filter(u -> u.getEmail().equals(email)).findFirst();
  }
}
