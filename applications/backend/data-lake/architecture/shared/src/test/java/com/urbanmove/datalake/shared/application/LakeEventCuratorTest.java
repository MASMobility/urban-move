package com.urbanmove.datalake.shared.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.domain.model.CurationRun;
import com.urbanmove.datalake.shared.domain.model.CurationRunFolder;
import com.urbanmove.datalake.shared.domain.model.DayWindow;
import com.urbanmove.datalake.shared.domain.rules.RebuildThreshold;
import com.urbanmove.datalake.shared.ports.out.CuratedCatalog;
import com.urbanmove.datalake.shared.ports.out.CuratedDayWriter;
import com.urbanmove.shared.InMemoryObjectStore;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.domain.rules.RunRetention;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LakeEventCuratorTest {

  private static final LocalDate YESTERDAY = LocalDate.of(2026, 12, 12);
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

  private final InMemoryObjectStore lake = new InMemoryObjectStore();
  private final FakeCuratedDayWriter writer = new FakeCuratedDayWriter();
  private final InMemoryCuratedCatalog catalog = new InMemoryCuratedCatalog();
  private final List<List<LocalDate>> martRefreshes = new ArrayList<>();
  private final MovableClock clock = new MovableClock("2026-12-13T10:00:00Z");
  private final TrustedEventCounter trustedEvents =
      new TrustedEventCounter(lake, CuratedDataset.EVENTS);
  private final LakeEventCurator curator =
      new LakeEventCurator(
          new TrafficOrTimeRebuildPolicy(
              trustedEvents,
              catalog,
              new RebuildThreshold(500, Duration.ofMinutes(15)),
              clock),
          new DayRebuilder(trustedEvents, writer, catalog, clock),
          martRefreshes::add,
          new ReplacedRunCleaner(
              lake,
              lake,
              CuratedDataset.EVENTS,
              catalog,
              new RunRetention(Duration.ofHours(1)),
              clock),
          new RecordingActivityLog(),
          clock);

  @Test
  void aDayWithoutEventsCostsNothing() {
    assertEquals(List.of(), curator.refreshRecentDays());

    assertEquals(0, writer.written.size());
    assertEquals(List.of(), martRefreshes);
  }

  @Test
  void theFirstEventsOfTheDayAreCuratedAtOnceAndStartTheMarts() {
    trusted(TODAY, 3);

    assertEquals(List.of(TODAY), curator.refreshRecentDays());

    CurationRun shown = catalog.partitions.get(TODAY);
    assertEquals(Instant.parse("2026-12-13T10:00:00Z"), shown.startedAt());
    assertEquals(3, shown.sourceEvents());
    assertEquals(List.of(List.of(TODAY)), martRefreshes);
  }

  @Test
  void fewEventsWaitFifteenMinutesAndManyDoNot() {
    trusted(TODAY, 3);
    curator.refreshRecentDays();

    clock.forward(Duration.ofMinutes(5));
    trusted(TODAY, 10);
    assertEquals(List.of(), curator.refreshRecentDays());

    clock.forward(Duration.ofMinutes(5));
    trusted(TODAY, 490);
    assertEquals(List.of(TODAY), curator.refreshRecentDays());

    clock.forward(Duration.ofMinutes(15));
    trusted(TODAY, 1);
    assertEquals(List.of(TODAY), curator.refreshRecentDays());
  }

  @Test
  void eventsOfYesterdayThatArriveAfterMidnightAreIncluded() {
    trusted(YESTERDAY, 2);

    assertEquals(List.of(YESTERDAY), curator.refreshRecentDays());
  }

  @Test
  void eventsUpToSixDaysLateRebuildOnlyTheirDay() {
    trusted(TODAY, 1);
    curator.refreshRecentDays();
    trusted(TODAY.minusDays(6), 1);

    assertEquals(List.of(TODAY.minusDays(6)), curator.refreshRecentDays());
  }

  @Test
  void olderDaysAreOnlyRebuiltOnRequest() {
    trusted(TODAY.minusDays(7), 1);

    assertEquals(List.of(), curator.refreshRecentDays());
  }

  @Test
  void aFailedQueryKeepsShowingThePreviousRebuildAndTheOtherDayGoesOn() {
    trusted(YESTERDAY, 1);
    curator.refreshRecentDays();
    CurationRun before = catalog.partitions.get(YESTERDAY);
    clock.forward(Duration.ofHours(2));
    trusted(YESTERDAY, 1);
    trusted(TODAY, 1);
    writer.failFor = YESTERDAY;

    assertThrows(IllegalStateException.class, curator::refreshRecentDays);

    assertEquals(before, catalog.partitions.get(YESTERDAY));
    assertTrue(catalog.partitions.containsKey(TODAY));
    assertEquals(List.of(TODAY), martRefreshes.getLast());
  }

  @Test
  void aQueryHasOneHourToFinishReadingTheFilesThatWereReplaced() {
    trusted(TODAY, 1);
    curator.refreshRecentDays();
    clock.forward(Duration.ofHours(2));
    trusted(TODAY, 1);
    curator.refreshRecentDays();
    assertEquals(2, lake.list("curated/").size(), "the old files were in use until just now");

    clock.forward(Duration.ofMinutes(60));
    curator.refreshRecentDays();
    assertEquals(2, lake.list("curated/").size());

    clock.forward(Duration.ofMinutes(1));
    curator.refreshRecentDays();
    List<String> left = lake.list("curated/");
    assertEquals(1, left.size());
    String shownFolder =
        CurationRunFolder.of(CuratedDataset.EVENTS, TODAY, catalog.partitions.get(TODAY));
    assertTrue(left.getFirst().startsWith(shownFolder));
  }

  @Test
  void theMartsAreRefreshedEvenIfOldFilesCannotBeDeleted() {
    trusted(TODAY, 1);
    lake.failWhenDeleting = true;

    assertThrows(IllegalStateException.class, curator::refreshRecentDays);

    assertEquals(List.of(List.of(TODAY)), martRefreshes);
  }

  @Test
  void aWindowIsRebuiltEvenIfNothingChanged() {
    LocalDate first = LocalDate.of(2026, 12, 1);
    trusted(first, 5);

    List<LocalDate> rebuilt = curator.rebuild(new DayWindow(first, first.plusDays(1)));

    assertEquals(List.of(first, first.plusDays(1)), rebuilt);
    assertEquals(2, writer.written.size());
  }

  private void trusted(LocalDate day, int events) {
    String id = Integer.toHexString(lake.files.size() + 1);
    lake.write(
        "trusted/events/day=%s/event_type=RideFinished/%d-%s.json".formatted(day, events, id), "");
  }

  private final class FakeCuratedDayWriter implements CuratedDayWriter {

    final List<LocalDate> written = new ArrayList<>();
    LocalDate failFor;

    @Override
    public void write(LocalDate day, CurationRun run) {
      written.add(day);
      if (day.equals(failFor)) {
        throw new IllegalStateException("Athena query failed");
      }
      String folder = CurationRunFolder.of(CuratedDataset.EVENTS, day, run);
      lake.write(folder + "domain=rides/part-0", "parquet");
    }
  }

  private static final class InMemoryCuratedCatalog implements CuratedCatalog {
    final Map<LocalDate, CurationRun> partitions = new HashMap<>();

    @Override
    public Optional<CurationRun> find(LocalDate day) {
      return Optional.ofNullable(partitions.get(day));
    }

    @Override
    public void publish(LocalDate day, CurationRun run) {
      partitions.put(day, run);
    }
  }

  private static final class MovableClock extends Clock {
    private Instant now;

    MovableClock(String start) {
      now = Instant.parse(start);
    }

    void forward(Duration time) {
      now = now.plus(time);
    }

    @Override
    public Instant instant() {
      return now;
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      throw new UnsupportedOperationException();
    }
  }
}
