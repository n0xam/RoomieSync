package org.example.roomiesync;

import static org.junit.jupiter.api.Assertions.*;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.example.roomiesync.absence.application.service.AbsenceService;
import org.example.roomiesync.chore.application.dto.RepeatedWork;
import org.example.roomiesync.chore.application.dto.RequestedWork;
import org.example.roomiesync.chore.application.service.ChoreService;
import org.example.roomiesync.config.DemoData;
import org.example.roomiesync.expense.application.service.ExpenseService;
import org.example.roomiesync.household.application.port.HouseholdStore;
import org.example.roomiesync.household.application.service.HouseholdService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
class RoomieSyncApplicationTests {
  @Autowired HouseholdStore householdStore;
  @Autowired PlatformTransactionManager transactions;

  @Test
  void householdLookupAndExplicitLockHaveDifferentContracts() {
    long group = households.create("Saugyklos užrakto sutartis").id();
    var transaction = new TransactionTemplate(transactions);
    transaction.executeWithoutResult(
        status -> {
          assertEquals(group, householdStore.find(group).orElseThrow().id());
          assertNull(competingLockError(group));
          assertTrue(householdStore.find(Long.MAX_VALUE).isEmpty());
        });
    transaction.executeWithoutResult(
        status -> {
          assertEquals(group, householdStore.findForUpdate(group).orElseThrow().id());
          assertEquals("55P03", competingLockError(group));
          assertTrue(householdStore.findForUpdate(Long.MAX_VALUE).isEmpty());
        });
    assertNull(competingLockError(group));
  }

  private String competingLockError(long group) {
    try (var connection =
        java.sql.DriverManager.getConnection(
            postgres.getJdbcUrl("postgres", "postgres"), "postgres", "")) {
      connection.setAutoCommit(false);
      try (var query =
          connection.prepareStatement("SELECT id FROM households WHERE id = ? FOR UPDATE NOWAIT")) {
        query.setLong(1, group);
        try (var result = query.executeQuery()) {
          assertTrue(result.next());
        }
        return null;
      } catch (java.sql.SQLException failure) {
        return failure.getSQLState();
      } finally {
        connection.rollback();
      }
    } catch (java.sql.SQLException failure) {
      throw new AssertionError(failure);
    }
  }

  @Test
  void financialHistoryActionsRecalculateBalances() throws Exception {
    long g = households.create("Istorijos veiksmai").id(),
        other = households.create("Kita istorijos grupė").id();
    long a = households.add(g, "A").id(),
        b = households.add(g, "B").id(),
        outsider = households.add(other, "Kitas").id();
    var date = LocalDate.now(ZoneId.of("Europe/Vilnius"));
    expenses.add(g, a, "Pirkiniai", date, 1000, List.of(b), UUID.randomUUID().toString());
    long expense = expenses.expenses(g).getFirst().id();
    String expensePath = "/groups/" + g + "/expenses/" + expense;
    var editPage = get(expensePath + "/edit");
    assertEquals(200, editPage.statusCode(), editPage.body());
    assertEquals(
        400,
        post(
                expensePath + "/edit",
                "payer="
                    + outsider
                    + "&description=Klaida&date="
                    + date
                    + "&amount=20.00&participants="
                    + b)
            .statusCode());
    assertEquals(1000, expenses.expense(g, expense).cents());
    assertEquals(
        400,
        post(
                expensePath + "/edit",
                "payer="
                    + a
                    + "&description=Klaida&date="
                    + date
                    + "&amount=20.001&participants="
                    + b)
            .statusCode());
    assertEquals(
        302,
        post(
                expensePath + "/edit",
                "payer="
                    + a
                    + "&description=Pakeista&date="
                    + date
                    + "&amount=20.00&participants="
                    + b)
            .statusCode());
    assertEquals(2000, expenses.payments(g).getFirst().cents());
    expenses.pay(g, b, a, 2000, UUID.randomUUID().toString());
    long transfer = expenses.transfers(g).getFirst().id();
    String transferPath = "/groups/" + g + "/expenses/transfers/" + transfer;
    assertEquals(200, get(transferPath + "/edit").statusCode());
    assertEquals(
        400,
        post(transferPath + "/edit", "from=" + a + "&to=" + a + "&amount=5.00&date=" + date)
            .statusCode());
    assertEquals(
        302,
        post(transferPath + "/edit", "from=" + b + "&to=" + a + "&amount=5.00&date=" + date)
            .statusCode());
    assertEquals(1500, expenses.payments(g).getFirst().cents());
    var history = get("/groups/" + g + "/expenses");
    assertEquals(200, history.statusCode(), history.body());
    assertTrue(history.body().contains(expensePath + "/edit"));
    assertTrue(history.body().contains(transferPath + "/delete"));
    assertFalse(history.body().contains("Finansinių įrašų taisymas"));
    assertEquals(
        400,
        post("/groups/" + other + "/expenses/transfers/" + transfer + "/delete", "").statusCode());
    assertEquals(302, post(expensePath + "/delete", "").statusCode());
    assertTrue(expenses.expenses(g).isEmpty());
    assertEquals(1, expenses.transfers(g).size());
    assertEquals(500, expenses.payments(g).getFirst().cents());
    assertEquals(a, expenses.payments(g).getFirst().from());
    assertEquals(302, post(transferPath + "/delete", "").statusCode());
    assertTrue(expenses.payments(g).isEmpty());
  }

  @Test
  void balancesEntirePeriodAndPersistsEachAssignment() throws Exception {
    long g = households.create("Grafų paskirstymo testas").id();
    households.add(g, "A");
    households.add(g, "B");
    households.add(g, "C");
    chores.add(g, "Grindys", 15);
    chores.add(g, "Šiukšlės", 5);
    chores.add(g, "Dulkės", 10);
    chores.add(g, "Kriauklė", 5);
    var definitions = chores.chores(g);
    var start = LocalDate.of(2026, 11, 14);
    var end = start.plusDays(6);
    var works =
        List.of(
            new RequestedWork(definitions.get(0).id(), start),
            new RequestedWork(definitions.get(1).id(), start),
            new RequestedWork(definitions.get(2).id(), start),
            new RequestedWork(definitions.get(3).id(), start),
            new RequestedWork(definitions.get(0).id(), end));
    var preview = chores.preview(g, start, end, works);
    Map<Long, Integer> totals = new HashMap<>();
    preview.forEach(t -> totals.merge(t.memberId(), t.points(), Integer::sum));
    assertEquals(List.of(15, 15, 20), totals.values().stream().sorted().toList());
    assertTrue(chores.tasks(g).isEmpty());
    var form = new StringBuilder("start=" + start + "&end=" + end);
    for (int i = 0; i < definitions.size(); i++)
      form.append("&selected=").append(definitions.get(i).id())
          .append("&count_").append(definitions.get(i).id())
          .append("=").append(i == 0 ? 2 : 1);
    var page = post("/groups/" + g + "/chores/preview", form.toString());
    assertEquals(200, page.statusCode(), page.body());
    assertTrue(page.body().contains("Suplanuotas krūvis"));
    var savedPlan = chores.generate(g, start, end, works);
    assertEquals(start, savedPlan.week());
    assertEquals(end, savedPlan.endDate());
    assertEquals(
        preview.stream().map(org.example.roomiesync.chore.domain.model.Task::memberId).toList(),
        chores.tasks(g).stream().map(org.example.roomiesync.chore.domain.model.Task::memberId).toList());
    assertTrue(chores.tasks(g).stream().allMatch(t -> t.completedDate() == null));
  }

  @Test
  // Flyway creates this isolated schema at runtime in the temporary test database.
  // Its tables cannot be resolved against an IDE development datasource.
  @SuppressWarnings("SqlResolve")
  void existingWeekPlanGetsInclusiveEndDateDuringMigration() throws Exception {
    String url = postgres.getJdbcUrl("postgres", "postgres");
    org.flywaydb.core.Flyway.configure()
        .dataSource(url, "postgres", "")
        .schemas("legacy_period_test")
        .defaultSchema("legacy_period_test")
        .target("3")
        .load()
        .migrate();
    try (var connection = java.sql.DriverManager.getConnection(url, "postgres", "");
        var statement = connection.createStatement()) {
      statement.executeUpdate(
          "insert into legacy_period_test.households(id,name) values(1,'Senas planas')");
      statement.executeUpdate(
          "insert into legacy_period_test.week_plans(id,household_id,week)"
              + " values(1,1,'2026-11-09')");
    }
    org.flywaydb.core.Flyway.configure()
        .dataSource(url, "postgres", "")
        .schemas("legacy_period_test")
        .defaultSchema("legacy_period_test")
        .load()
        .migrate();
    try (var connection = java.sql.DriverManager.getConnection(url, "postgres", "");
        var statement = connection.createStatement();
        var rows =
            statement.executeQuery(
                "select week,end_date from legacy_period_test.week_plans where id=1")) {
      assertTrue(rows.next());
      assertEquals(LocalDate.of(2026, 11, 9), rows.getDate(1).toLocalDate());
      assertEquals(LocalDate.of(2026, 11, 15), rows.getDate(2).toLocalDate());
    }
  }

  @Test
  void customPeriodWithRepeatedChores() throws Exception {
    long g = households.create("Laikotarpio planavimo testas").id();
    households.add(g, "Narys");
    chores.add(g, "Plauti grindis", 15);
    long chore = chores.chores(g).getFirst().id();
    var start = LocalDate.of(2026, 11, 18);
    var end = start.plusDays(10);
    var choices = List.of(new RepeatedWork(chore, 3));
    var works = chores.expand(start, end, choices);
    var preview = chores.preview(g, start, end, works);
    assertEquals(3, preview.size());
    assertEquals(
        List.of(start, start.plusDays(5), end), preview.stream().map(t -> t.dueDate()).toList());
    assertTrue(chores.plans(g).isEmpty());
    String form =
        "start=" + start + "&end=" + end + "&selected=" + chore + "&count_" + chore + "=3";
    var response = post("/groups/" + g + "/chores/preview", form.toString());
    assertEquals(200, response.statusCode(), response.body());
    assertTrue(response.body().contains("count_" + chore));
    assertEquals(302, post("/groups/" + g + "/chores/generate", form).statusCode());
    assertEquals(302, post("/groups/" + g + "/chores/generate", form).statusCode());
    assertEquals(3, chores.tasks(g).size());
    assertEquals(end, chores.plans(g).getFirst().endDate());
    assertThrows(
        IllegalArgumentException.class,
        () -> chores.preview(g, start.plusDays(1), end.plusDays(1), works));
    assertEquals(
        400,
        post(
                "/groups/" + g + "/chores/preview",
                "start=" + end + "&end=" + start + "&selected=" + chore + "&count_" + chore + "=3")
            .statusCode());
    var page = get("/groups/" + g + "/chores");
    assertEquals(200, page.statusCode(), page.body());
    assertFalse(get("/groups/" + g + "/expenses").body().contains("Finansinių įrašų taisymas"));
    assertEquals(400, post("/groups/" + g + "/expenses/transfers/999/delete", "").statusCode());
  }

  @Test
  void submitRenderedPaymentForms() throws Exception {
    long g = households.create("Mokėjimo formų testas").id();
    long a = households.add(g, "A").id(),
        b = households.add(g, "B").id(),
        c = households.add(g, "C").id();
    var date = LocalDate.now(ZoneId.of("Europe/Vilnius"));
    expenses.add(g, a, "Maistas", date, 2500, List.of(a, c), UUID.randomUUID().toString());
    expenses.add(g, b, "Užkandžiai", date, 1000, List.of(b, c), UUID.randomUUID().toString());
    for (int i = 0; i < 2; i++) {
      String page = get("/groups/" + g + "/expenses").body();
      var form =
          java.util.regex.Pattern.compile(
                  "<form[^>]*action=\"/groups/" + g + "/expenses/pay\"[^>]*>(.*?)</form>",
                  java.util.regex.Pattern.DOTALL)
              .matcher(page);
      assertTrue(form.find(), page);
      var fields =
          java.util.regex.Pattern.compile(
                  "<input[^>]*name=\"([^\"]+)\"[^>]*value=\"([^\"]*)\"[^>]*>")
              .matcher(form.group(1));
      List<String> body = new ArrayList<>();
      while (fields.find())
        body.add(
            fields.group(1)
                + "="
                + java.net.URLEncoder.encode(
                    fields.group(2), java.nio.charset.StandardCharsets.UTF_8));
      var response = post("/groups/" + g + "/expenses/pay", String.join("&", body));
      assertEquals(
          302, response.statusCode(), "Form: " + form.group(1) + " Response: " + response.body());
      assertEquals(
          302, post("/groups/" + g + "/expenses/pay", String.join("&", body)).statusCode());
      assertEquals(
          i + 1,
          expenses.transfers(g).size(),
          "Pakartotinis pateikimas neturi dubliuoti pervedimo");
    }
    assertTrue(expenses.payments(g).isEmpty());
    assertEquals(2, expenses.transfers(g).size());
  }

  @Test
  void crudAndArchive() throws Exception {
    long g = households.create("CRUD butas").id();
    assertThrows(IllegalArgumentException.class, () -> households.create("  crud BUTAS "));
    households.renameGroup(g, "Pervadintas CRUD");
    long a = households.add(g, "Pirmas").id(), b = households.add(g, "Antras").id();
    households.archive(g, a, true);
    households.rename(g, a, "Archyvuotas");
    assertTrue(households.member(g, a).archived());
    var today = LocalDate.now(ZoneId.of("Europe/Vilnius"));
    var week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    chores.add(g, "Darbas", 5);
    long c = chores.chores(g).getFirst().id();
    chores.editChore(g, c, "Pakeistas darbas", 7);
    var plan = chores.generate(g, week, List.of(new RequestedWork(c, week)));
    var task = chores.tasks(g).getFirst();
    assertEquals(b, task.memberId());
    chores.editTask(g, task.id(), b, week, 9, today);
    assertEquals(9, chores.tasks(g).getFirst().points());
    chores.editTask(g, task.id(), b, week, 9, null);
    assertNull(chores.tasks(g).getFirst().completedDate());
    absences.add(g, b, today.plusDays(2), today.plusDays(3));
    long absence = absences.list(g).getFirst().id();
    absences.edit(g, absence, b, today.plusDays(3), today.plusDays(4));
    expenses.add(g, a, "Pirkimas", today, 1000, List.of(b), UUID.randomUUID().toString());
    long expense = expenses.expenses(g).getFirst().id();
    for (String path :
        List.of(
            "/groups/" + g,
            "/groups/" + g + "/chores",
            "/groups/" + g + "/expenses",
            "/groups/" + g + "/absences",
            "/groups/" + g + "/chores/" + c + "/edit",
            "/groups/" + g + "/chores/tasks/" + task.id() + "/edit",
            "/groups/" + g + "/absences/" + absence + "/edit")) {
      var response = get(path);
      assertEquals(200, response.statusCode(), response.body());
    }
    long other = households.create("CRUD kita grupė").id();

    assertThrows(IllegalArgumentException.class, () -> chores.deleteTask(other, task.id()));
    assertEquals(200, get("/groups/" + g + "/expenses/" + expense + "/edit").statusCode());
    assertEquals(
        400, post("/groups/" + other + "/expenses/" + expense + "/delete", "").statusCode());
    assertEquals(1, expenses.expenses(g).size());
    chores.deleteTask(g, task.id());
    chores.deletePlan(g, plan.id());
    chores.deleteChore(g, c);
    absences.delete(g, absence);
    households.archive(g, a, false);
    assertFalse(households.member(g, a).archived());
    expenses.add(g, a, "Trinamas", today, 100, List.of(b), UUID.randomUUID().toString());
    households.deleteGroup(g);
    assertThrows(IllegalArgumentException.class, () -> households.group(g));
    households.create("Pervadintas CRUD");
  }

  static final EmbeddedPostgres postgres = start();

  static EmbeddedPostgres start() {
    try {
      return EmbeddedPostgres.builder().setPort(0).start();
    } catch (Exception e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", () -> postgres.getJdbcUrl("postgres", "postgres"));
    registry.add("spring.datasource.username", () -> "postgres");
    registry.add("spring.datasource.password", () -> "");
  }

  @LocalServerPort int port;
  @Autowired HouseholdService households;
  @Autowired AbsenceService absences;
  @Autowired ChoreService chores;
  @Autowired ExpenseService expenses;
  @Autowired DemoData demoData;
  final HttpClient http = HttpClient.newHttpClient();

  HttpResponse<String> get(String path) throws Exception {
    return http.send(
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
        HttpResponse.BodyHandlers.ofString());
  }

  HttpResponse<String> post(String path, String body) throws Exception {
    return http.send(
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void fullDemoAndRenderedPages() throws Exception {
    long g = households.create("Testų butas").id(),
        a = households.add(g, "A").id(),
        b = households.add(g, "B").id(),
        c = households.add(g, "C").id();
    var today = LocalDate.now(ZoneId.of("Europe/Vilnius"));
    var week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    absences.add(g, a, week, week.plusDays(6));
    assertThrows(
        IllegalArgumentException.class,
        () -> absences.add(g, a, week.plusDays(1), week.plusDays(2)));
    chores.add(g, "Virtuvė", 5);
    long chore = chores.chores(g).getFirst().id();
    var preview =
        post(
            "/groups/" + g + "/chores/preview",
            "start="
                + week
                + "&end="
                + week.plusDays(6)
                + "&selected="
                + chore
                + "&count_"
                + chore
                + "=1");
    assertEquals(200, preview.statusCode(), preview.body());
    assertTrue(chores.plans(g).isEmpty());
    var plan = chores.generate(g, week, List.of(new RequestedWork(chore, week)));
    assertEquals(plan.id(), chores.generate(g, week, List.of()).id());
    var task = chores.tasks(g).getFirst();
    assertEquals(b, task.memberId());
    chores.complete(g, task.id(), today);
    chores.complete(g, task.id(), today);
    assertEquals(today, chores.tasks(g).getFirst().completedDate());
    assertEquals(1, chores.tasks(g).size());
    String key = UUID.randomUUID().toString();
    expenses.add(g, a, "Pirkiniai", today, 3000, List.of(a, b, c), key);
    expenses.add(g, a, "Pirkiniai", today, 3000, List.of(a, b, c), key);
    expenses.add(g, b, "Už A", today, 1000, List.of(a), UUID.randomUUID().toString());
    assertEquals(2, expenses.expenses(g).size());
    var payment = expenses.payments(g).getFirst();
    assertEquals(c, payment.from());
    assertEquals(a, payment.to());
    assertEquals(1000, payment.cents());
    for (String path :
        List.of(
            "/",
            "/groups/" + g,
            "/groups/" + g + "/absences",
            "/groups/" + g + "/chores",
            "/groups/" + g + "/expenses")) {
      var response = get(path);
      assertEquals(200, response.statusCode(), path + " " + response.body());
      assertTrue(response.body().contains("RoomieSync"));
      if (!path.equals("/")) {
        assertEquals(
            1,
            response.body().split("class=\"group-tabs\"", -1).length - 1,
            "Grupės navigacija turi būti rodoma tik vieną kartą");
        assertTrue(
            response.body().indexOf("<main") < response.body().indexOf("class=\"group-tabs\""),
            "Grupės navigacija turi būti pagrindinėje puslapio srityje");
      }
    }
    String transferKey = UUID.randomUUID().toString();
    expenses.pay(g, c, a, 1000, transferKey);
    expenses.pay(g, c, a, 1000, transferKey);
    assertTrue(expenses.payments(g).isEmpty());
    assertEquals(1, expenses.transfers(g).size());
    assertTrue(expenses.balances(g).values().stream().allMatch(v -> v == 0));
    assertThrows(
        IllegalArgumentException.class,
        () -> expenses.pay(g, c, a, 1000, UUID.randomUUID().toString()));
  }

  @Test
  void invalidFormsAndCrossGroupReferences() throws Exception {
    long g = households.create("Vienas").id(),
        other = households.create("Kitas").id(),
        outsider = households.add(other, "Svetimas").id();
    assertThrows(
        IllegalArgumentException.class,
        () -> absences.add(g, outsider, LocalDate.now(), LocalDate.now()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            expenses.add(
                g,
                outsider,
                "x",
                LocalDate.now(),
                100,
                List.of(outsider),
                UUID.randomUUID().toString()));
    assertEquals(400, post("/groups", "name=").statusCode());
    assertEquals(400, post("/groups/" + g + "/chores", "title=Test&points=0").statusCode());
    assertEquals(400, get("/groups/999999999").statusCode());
    assertEquals(302, post("/groups/" + g + "/members", "name=Naujas").statusCode());
    assertEquals(1, households.members(g).size());
  }

  @Test
  void demoIsIdempotentAndSurvivesApplicationRestart() {
    long demo =
        households.groups().stream()
            .filter(g -> g.name().equals("Demo · Saulėtekio butas"))
            .findFirst()
            .orElseThrow()
            .id();
    int count = households.groups().size();
    demoData.run();
    assertEquals(count, households.groups().size());
    assertEquals(2, expenses.expenses(demo).size());
    try (var restarted =
        new SpringApplicationBuilder(RoomieSyncApplication.class)
            .web(WebApplicationType.NONE)
            .profiles("demo")
            .run(
                "--spring.datasource.url=" + postgres.getJdbcUrl("postgres", "postgres"),
                "--spring.datasource.username=postgres",
                "--spring.datasource.password=")) {
      var reloaded = restarted.getBean(HouseholdService.class);
      assertEquals(count, reloaded.groups().size());
      assertEquals(3, reloaded.members(demo).size());
      assertEquals(1000, restarted.getBean(ExpenseService.class).payments(demo).getFirst().cents());
    }
  }
}
