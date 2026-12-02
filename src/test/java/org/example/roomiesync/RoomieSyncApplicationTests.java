package org.example.roomiesync;

import static org.junit.jupiter.api.Assertions.*;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.example.roomiesync.absence.application.service.AbsenceService;
import org.example.roomiesync.account.application.service.AccountService;
import org.example.roomiesync.chore.application.dto.RepeatedWork;
import org.example.roomiesync.chore.application.dto.RequestedWork;
import org.example.roomiesync.chore.application.service.ChoreService;
import org.example.roomiesync.config.DemoData;
import org.example.roomiesync.expense.application.service.ExpenseService;
import org.example.roomiesync.household.application.port.HouseholdStore;
import org.example.roomiesync.household.application.port.HouseholdAccessStore;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.example.roomiesync.household.domain.model.HouseholdRole;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
class RoomieSyncApplicationTests {
  @Autowired HouseholdStore householdStore;
  @Autowired HouseholdAccessStore householdAccessStore;
  @Autowired PlatformTransactionManager transactions;
  @Autowired JdbcTemplate jdbc;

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
    long g = createHousehold("Istorijos veiksmai"),
        other = createHousehold("Kita istorijos grupė");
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
    long g = createHousehold("Grafų paskirstymo testas");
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
    long g = createHousehold("Laikotarpio planavimo testas");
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
    long g = createHousehold("Mokėjimo formų testas");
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
    long g = createHousehold("CRUD butas");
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
    long other = createHousehold("CRUD kita grupė");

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
    assertThrows(
        org.springframework.security.access.AccessDeniedException.class,
        () -> households.group(g));
    createHousehold("Pervadintas CRUD");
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
    registry.add("roomiesync.demo.email", () -> "demo@roomiesync.local");
    registry.add("roomiesync.demo.password", () -> "roomiesync-demo-password");
  }

  @LocalServerPort int port;
  @Autowired HouseholdService households;
  @Autowired AbsenceService absences;
  @Autowired ChoreService chores;
  @Autowired ExpenseService expenses;
  @Autowired DemoData demoData;
  @Autowired AccountService accountService;
  HttpClient http;

  @BeforeEach
  void authenticateDemoAccount() throws Exception {
    setPrincipal("demo@roomiesync.local");
    http = authenticatedClient("demo@roomiesync.local", "roomiesync-demo-password");
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private void setPrincipal(String email) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                email, "test", List.of(new SimpleGrantedAuthority("USER"))));
  }

  private HttpClient authenticatedClient(String email, String password) throws Exception {
    var client = newClient();
    var loginPage =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login")).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    String csrf = csrf(loginPage.body());
    String form =
        "_csrf="
            + encode(csrf)
            + "&username="
            + encode(email)
            + "&password="
            + encode(password);
    var response =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertEquals(302, response.statusCode(), response.body());
    return client;
  }

  private HttpClient newClient() {
    return HttpClient.newBuilder()
        .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();
  }

  private String csrf(String html) {
    Matcher matcher =
        Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(html);
    assertTrue(matcher.find(), "CSRF token not found");
    return matcher.group(1);
  }

  private String encode(String value) {
    return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private long createHousehold(String name) {
    var group = households.create(name);
    var owner = households.members(group.id()).getFirst();
    households.archive(group.id(), owner.id(), true);
    return group.id();
  }

  HttpResponse<String> get(String path) throws Exception {
    return get(http, path);
  }

  private HttpResponse<String> get(HttpClient client, String path) throws Exception {
    return client.send(
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> postJson(HttpClient client, String path, String body)
      throws Exception {
    String token = csrf(get(client, "/login").body());
    return client.send(
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .header("X-CSRF-TOKEN", token)
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void chorePreviewApiUsesDatabaseSessionAndTenantAuthorization() throws Exception {
    long group = households.create("API planavimo grupė").id();
    chores.add(group, "API valymas", 8);
    long choreId = chores.chores(group).getFirst().id();
    var date = LocalDate.now().plusDays(14);
    String payload =
        "{\"start\":\""
            + date
            + "\",\"end\":\""
            + date
            + "\",\"works\":[{\"choreId\":"
            + choreId
            + ",\"count\":1}]}";

    var preview =
        postJson(
            http,
            "/api/groups/" + group + "/chores/preview",
            payload);
    assertEquals(200, preview.statusCode(), preview.body());
    assertTrue(preview.body().contains("\"heavyWorkThreshold\":15"), preview.body());
    assertTrue(preview.body().contains("\"memberId\":"), preview.body());
    assertEquals(
        200,
        postJson(http, "/api/groups/" + group + "/chores/preview", payload).statusCode());
    assertEquals(
        400,
        postJson(
                http,
                "/api/groups/" + group + "/chores/preview",
                payload.replace("\"count\":1", "\"count\":0"))
            .statusCode());
    assertTrue(
        jdbc.queryForObject(
                "select count(*) from SPRING_SESSION where PRINCIPAL_NAME = ?",
                Integer.class,
                "demo@roomiesync.local")
            > 0);

    String email = "api-foreign-" + UUID.randomUUID() + "@example.test";
    accountService.register(email, "Kitas naudotojas", "api-foreign-secure-password");
    var foreignClient = authenticatedClient(email, "api-foreign-secure-password");
    var forbidden =
        postJson(foreignClient, "/api/groups/" + group + "/chores/preview", payload);
    assertEquals(403, forbidden.statusCode(), forbidden.body());
    assertTrue(forbidden.body().contains("\"message\""), forbidden.body());
  }

  @Test
  void householdSettingsAndNicknamesAreScopedToHouseholdAndAccount() throws Exception {
    long group = households.create("Privatūs nustatymai").id();
    var owner = households.members(group).getFirst();
    var invitedMember = households.add(group, "Kitas narys");
    long otherGroup = households.create("Kito kliento nustatymai").id();
    var otherOwner = households.members(otherGroup).getFirst();
    long otherMember = households.add(otherGroup, "Kitas klientas").id();
    var memberAccount =
        accountService.register(
            "nickname-" + UUID.randomUUID() + "@example.test",
            "Nario paskyra",
            "nickname-secure-password");
    householdAccessStore.addMembership(
        group, memberAccount.id(), invitedMember.id(), HouseholdRole.MEMBER);

    assertEquals(15, households.heavyWorkThreshold(group));
    assertEquals(15, households.heavyWorkThreshold(otherGroup));
    var start =
        LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    var previousWeek = start.minusWeeks(1);
    chores.add(group, "Praeitos savaitės sunkus darbas", 18);
    var historyChore =
        chores.chores(group).stream()
            .filter(chore -> chore.title().equals("Praeitos savaitės sunkus darbas"))
            .findFirst()
            .orElseThrow();
    chores.generate(
        group,
        previousWeek,
        previousWeek.plusDays(6),
        List.of(new RequestedWork(historyChore.id(), previousWeek.plusDays(1))));
    var historicalTask =
        chores.tasks(group).stream()
            .filter(task -> task.choreId() == historyChore.id())
            .findFirst()
            .orElseThrow();
    assertEquals(owner.id(), historicalTask.memberId());
    chores.complete(group, historicalTask.id(), previousWeek.plusDays(1));
    absences.add(group, owner.id(), start.minusDays(3), start.minusDays(1));
    chores.add(otherGroup, "Kito kliento praeitos savaitės sunkus darbas", 18);
    var otherHistoryChore = chores.chores(otherGroup).getFirst();
    chores.generate(
        otherGroup,
        previousWeek,
        previousWeek.plusDays(6),
        List.of(new RequestedWork(otherHistoryChore.id(), previousWeek.plusDays(1))));
    var otherHistoricalTask =
        chores.tasks(otherGroup).stream()
            .filter(task -> task.choreId() == otherHistoryChore.id())
            .findFirst()
            .orElseThrow();
    assertEquals(otherOwner.id(), otherHistoricalTask.memberId());
    chores.complete(otherGroup, otherHistoricalTask.id(), previousWeek.plusDays(1));
    absences.add(otherGroup, otherOwner.id(), start.minusDays(3), start.minusDays(1));
    chores.add(group, "Bandomasis sunkus darbas", 16);
    chores.add(otherGroup, "Kito kliento bandomasis sunkus darbas", 16);
    var testChore =
        chores.chores(group).stream()
            .filter(chore -> chore.title().equals("Bandomasis sunkus darbas"))
            .findFirst()
            .orElseThrow();
    var requested = List.of(new RequestedWork(testChore.id(), start));
    assertEquals(
        invitedMember.id(),
        chores.preview(group, start, start, requested).getFirst().memberId());
    households.setHeavyWorkThreshold(group, 20);
    assertEquals(owner.id(), chores.preview(group, start, start, requested).getFirst().memberId());
    assertEquals(15, households.heavyWorkThreshold(otherGroup));
    var otherWork = chores.chores(otherGroup).getLast();
    assertEquals(
        otherMember,
        chores
            .preview(
                otherGroup,
                start,
                start,
                List.of(new RequestedWork(otherWork.id(), start)))
            .getFirst()
            .memberId());
    households.setNickname(group, owner.id(), "Tik administratoriui");
    assertEquals(Map.of(owner.id(), "Tik administratoriui"), households.nicknames(group));

    setPrincipal(memberAccount.email());
    assertEquals(20, households.heavyWorkThreshold(group));
    assertThrows(
        org.springframework.security.access.AccessDeniedException.class,
        () -> households.setHeavyWorkThreshold(group, 25));
    households.setNickname(group, owner.id(), "Tik nariui");
    assertEquals(Map.of(owner.id(), "Tik nariui"), households.nicknames(group));
    var memberClient = authenticatedClient(memberAccount.email(), "nickname-secure-password");
    String memberPage = get(memberClient, "/groups/" + group).body();
    assertTrue(memberPage.contains("Tik nariui"), memberPage);
    assertFalse(memberPage.contains("Tik administratoriui"), memberPage);

    setPrincipal("demo@roomiesync.local");
    assertEquals(Map.of(owner.id(), "Tik administratoriui"), households.nicknames(group));
    String adminPage = get("/groups/" + group).body();
    assertTrue(adminPage.contains("Tik administratoriui"), adminPage);
    assertFalse(adminPage.contains("Tik nariui"), adminPage);
    assertTrue(adminPage.contains("Pakeisti vardą (matoma tik jums)"), adminPage);
  }

  HttpResponse<String> post(String path, String body) throws Exception {
    return post(http, path, body);
  }

  private HttpResponse<String> post(HttpClient client, String path, String body) throws Exception {
    String token = csrf(get(client, "/login").body());
    String securedBody = body.isBlank() ? "_csrf=" + encode(token) : body + "&_csrf=" + encode(token);
    return client.send(
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(securedBody))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void householdMembershipsIsolateDataAndRoles() throws Exception {
    long householdA = createHousehold("A namų ūkis");
    long invitedMember = households.add(householdA, "Pakviestas narys").id();
    long rejectedMember = households.add(householdA, "Atmestas narys").id();
    assertEquals(200, get("/groups/" + householdA).statusCode());
    assertEquals(
        302,
        post(
                "/groups/" + householdA + "/invitations",
                "member=" + invitedMember + "&email=member%40example.test")
            .statusCode());
    assertEquals(
        302,
        post(
                "/groups/" + householdA + "/invitations",
                "member=" + rejectedMember + "&email=member%40example.test")
            .statusCode());
    accountService.register("member@example.test", "Narys", "member-secure-password");
    accountService.register("wrong@example.test", "Kitas", "wrong-secure-password");

    var memberClient = authenticatedClient("member@example.test", "member-secure-password");
    String inbox = get(memberClient, "/").body();
    assertTrue(inbox.contains("A namų ūkis"), inbox);
    assertTrue(inbox.contains("RoomieSync demo pakvietė"), inbox);
    Matcher invitationIds =
        Pattern.compile(
                "(?s)action=\"/invitations/accept\" method=\"post\">.*?name=\"invitationId\" value=\"(\\d+)\"")
            .matcher(inbox);
    assertTrue(invitationIds.find(), inbox);
    long acceptId = Long.parseLong(invitationIds.group(1));
    assertTrue(invitationIds.find(), inbox);
    long rejectId = Long.parseLong(invitationIds.group(1));

    setPrincipal("wrong@example.test");
    assertThrows(
        IllegalArgumentException.class,
        () -> households.acceptInvitation(acceptId));
    String wrongInbox =
        get(authenticatedClient("wrong@example.test", "wrong-secure-password"), "/").body();
    assertEquals(200, get(authenticatedClient("wrong@example.test", "wrong-secure-password"), "/").statusCode());
    assertFalse(wrongInbox.contains("A namų ūkis"));
    var accepted =
        post(memberClient, "/invitations/accept", "invitationId=" + acceptId);
    assertEquals(
        302,
        accepted.statusCode(),
        accepted.headers().map() + " response=" + accepted.body());
    var rejected =
        post(memberClient, "/invitations/reject", "invitationId=" + rejectId);
    assertEquals(
        302,
        rejected.statusCode(),
        rejected.headers().map() + " response=" + rejected.body());
    assertTrue(get(memberClient, "/").body().contains("Laukiančių kvietimų nėra"));
    setPrincipal("member@example.test");
    assertEquals(List.of(householdA), households.groups().stream().map(g -> g.id()).toList());
    assertThrows(
        org.springframework.security.access.AccessDeniedException.class,
        () -> households.renameGroup(householdA, "Pakeisti negalima"));

    setPrincipal("demo@roomiesync.local");
    long householdB = createHousehold("B namų ūkis");
    long lastAdminMember = households.memberships(householdB).getFirst().memberId();
    assertThrows(
        IllegalArgumentException.class,
        () -> households.changeRole(householdB, lastAdminMember, HouseholdRole.MEMBER));
    assertThrows(
        IllegalArgumentException.class,
        () -> households.removeAccess(householdB, lastAdminMember));
    assertEquals(200, get(memberClient, "/groups/" + householdA).statusCode());
    assertEquals(403, get(memberClient, "/groups/" + householdB).statusCode());
    assertEquals(
        403,
        post(
                memberClient,
                "/groups/" + householdA + "/rename",
                "name=" + encode("Neleistinas pakeitimas"))
            .statusCode());
    assertEquals("A namų ūkis", households.group(householdA).name());

    accountService.register("outsider@example.test", "Svečias", "outsider-secure-password");
    var outsiderClient = authenticatedClient("outsider@example.test", "outsider-secure-password");
    assertEquals(403, get(outsiderClient, "/groups/" + householdA).statusCode());
    assertEquals(200, get(outsiderClient, "/").statusCode());
    assertTrue(get(outsiderClient, "/").body().contains("Grupių dar nėra"));

    setPrincipal("outsider@example.test");
    assertThrows(
        org.springframework.security.access.AccessDeniedException.class,
        () -> households.add(householdB, "Neleistinas narys"));
    setPrincipal("demo@roomiesync.local");
    households.changeRole(householdA, invitedMember, HouseholdRole.ADMIN);
    assertEquals(
        HouseholdRole.ADMIN,
        households.memberships(householdA).stream()
            .filter(m -> m.memberId() == invitedMember)
            .findFirst()
            .orElseThrow()
            .role());
    assertEquals(
        302,
        post("/groups/" + householdA + "/rename", "name=" + encode("A pervadintas"))
            .statusCode());
    assertEquals("A pervadintas", households.group(householdA).name());
    assertEquals(
        302,
        post(
                "/groups/" + householdA + "/members/" + invitedMember + "/access",
                "")
            .statusCode());
    assertEquals(403, get(memberClient, "/groups/" + householdA).statusCode());
    setPrincipal("member@example.test");
    assertTrue(households.groups().isEmpty());
    setPrincipal("demo@roomiesync.local");
  }

  @Test
  void registrationLoginAndAnonymousAccessWorkOverHttp() throws Exception {
    var anonymous = newClient();
    assertEquals(302, get(anonymous, "/").statusCode());

    var page = get(anonymous, "/register");
    assertEquals(200, page.statusCode());
    String form =
        "_csrf="
            + encode(csrf(page.body()))
            + "&displayName="
            + encode("Naujas naudotojas")
            + "&email="
            + encode("new-user@example.test")
            + "&password="
            + encode("new-user-secure-password");
    var registered =
        anonymous.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/register"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertEquals(302, registered.statusCode(), registered.body());

    var client = authenticatedClient("new-user@example.test", "new-user-secure-password");
    assertEquals(200, get(client, "/").statusCode());
    assertTrue(get(client, "/").body().contains("Grupių dar nėra"));
  }

  @Test
  void fullDemoAndRenderedPages() throws Exception {
    long g = createHousehold("Testų butas"),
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
    long g = createHousehold("Vienas"),
        other = createHousehold("Kitas"),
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
    assertEquals(403, get("/groups/999999999").statusCode());
    assertEquals(302, post("/groups/" + g + "/members", "name=Naujas").statusCode());
    assertEquals(2, households.members(g).size());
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
