package io.github.brckjr.ppmp.domain.service.instrument;

import io.github.brckjr.ppmp.common.enums.UserRole;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryInstrumentRepository;
import org.junit.jupiter.api.Test;

import java.util.NoSuchElementException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InstrumentServiceTest {

  private static final Actor ADMIN = new Actor(UUID.randomUUID(), UserRole.ADMIN);
  private static final Actor ALICE = Actor.user(UUID.randomUUID());
  private static final Actor BOB = Actor.user(UUID.randomUUID());

  private final InMemoryInstrumentRepository repository = new InMemoryInstrumentRepository();
  private final InstrumentService service = new InstrumentService(repository);

  @Test
  void createsGlobalInstrumentWithNormalizedTickerAsAdmin() {
    Instrument created = service.createInstrument(ADMIN,
      Instrument.create("Apple Inc.", " aapl ", "usd", "us0378331005", "NASDAQ", "US", "US", "TECHNOLOGY", "STOCK"));

    assertThat(created.isGlobal()).isTrue();
    assertThat(created.getTicker()).contains("AAPL");
    assertThat(created.getCurrency()).isEqualTo("USD");
    assertThat(service.getInstrumentByTicker(ALICE.userId(), "aapl")).contains(created);
  }

  @Test
  void onlyAdminsCreateGlobalInstrumentsAndUsersOnlyCreateTheirOwn() {
    assertThatThrownBy(() -> service.createInstrument(ALICE, global("AAPL")))
      .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> service.createInstrument(ALICE, owned("AAPL", BOB)))
      .isInstanceOf(AccessDeniedException.class);

    Instrument own = service.createInstrument(ALICE, owned("MYFUND", ALICE));

    assertThat(own.getOwnerUserId()).contains(ALICE.userId());
    assertThat(repository.count()).isEqualTo(1);
  }

  @Test
  void privateInstrumentsAreInvisibleToOtherUsers() {
    Instrument global = service.createInstrument(ADMIN, global("AAPL"));
    Instrument alices = service.createInstrument(ALICE, owned("MYFUND", ALICE));

    assertThat(service.getAllInstruments(ALICE.userId(), null, null, 50, 0)).containsExactlyInAnyOrder(global, alices);
    assertThat(service.getAllInstruments(BOB.userId(), null, null, 50, 0)).containsExactly(global);
    assertThat(service.getInstrumentById(BOB.userId(), alices.getId())).isEmpty();
    assertThat(service.getInstrumentByTicker(BOB.userId(), "MYFUND")).isEmpty();
    assertThat(service.getInstrumentById(ALICE.userId(), alices.getId())).contains(alices);
  }

  @Test
  void tickerAndIsinAreUniquePerScopeAndPrivateOnesMayNotShadowGlobalOnes() {
    service.createInstrument(ADMIN, Instrument.create("Apple", "AAPL", "USD", "US0378331005", null, null, null, null, "STOCK"));

    assertThatThrownBy(() -> service.createInstrument(ADMIN, global("aapl"))).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.createInstrument(ADMIN, Instrument.create("Other", "OTHR", "USD", "US0378331005", null, null, null, null, "STOCK")))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.createInstrument(ALICE, owned("AAPL", ALICE))).isInstanceOf(IllegalArgumentException.class);

    service.createInstrument(ALICE, owned("FUND", ALICE));
    assertThatThrownBy(() -> service.createInstrument(ALICE, owned("FUND", ALICE))).isInstanceOf(IllegalArgumentException.class);
    // Another user may use the same ticker for their own private instrument
    assertThat(service.createInstrument(BOB, owned("FUND", BOB)).getOwnerUserId()).contains(BOB.userId());
  }

  @Test
  void onlyMaintainersUpdateInstruments() {
    Instrument global = service.createInstrument(ADMIN, global("AAPL"));
    Instrument alices = service.createInstrument(ALICE, owned("FUND", ALICE));

    assertThatThrownBy(() -> service.updateInstrument(ALICE, global.getId(), global("AAPL"))).isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> service.updateInstrument(BOB, alices.getId(), owned("FUND", BOB))).isInstanceOf(NoSuchElementException.class);
    assertThat(service.updateInstrument(ADMIN, global.getId(), global("AAPL"))).isNotNull();
  }

  @Test
  void rejectsMissingTickerOrTypeAndTooLongTickers() {
    assertThatThrownBy(() -> Instrument.create("X", " ", "USD", null, null, null, null, null, "STOCK"))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Instrument.create("X", "X", "USD", null, null, null, null, null, null))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Instrument.create("X", "X".repeat(21), "USD", null, null, null, null, null, "STOCK"))
      .isInstanceOf(IllegalArgumentException.class);
    assertThat(Instrument.create("X", "VWCE.DE-XETRA", "EUR", null, null, null, null, null, "ETF").getTicker()).contains("VWCE.DE-XETRA");
  }

  private static Instrument global(String ticker) {
    return Instrument.create(ticker, ticker, "USD", null, null, null, null, null, "STOCK");
  }

  private static Instrument owned(String ticker, Actor owner) {
    return Instrument.create(ticker, ticker, "USD", null, null, null, null, null, "ETF", owner.userId());
  }
}
