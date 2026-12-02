# RoomieSync architektūros dokumentas

**Projektas:** RoomieSync – kambariokų buities darbų ir bendrų išlaidų valdymo
sistema. Ji padeda namų ūkiams sąžiningai paskirstyti darbus ir apskaičiuoti
tarpusavio atsiskaitymus.

## Projektavimas galutinėje sistemoje

**Naudotojo veiksmas:** prisijungęs namų ūkio narys per API paprašo darbų
paskirstymo peržiūros. Įvestyje pateikia datų intervalą ir darbų atlikimų
pasirinkimus. Sistema patikrina narystę, įtraukia konkretaus namų ūkio nustatytą
sunkaus darbo ribą bei darbų istoriją, pritaiko paskirstymo taisykles ir grąžina
JSON atsakymą. Peržiūra duomenų bazėje neišsaugoma.

### Sistemos schema

```mermaid
flowchart LR
    U["Naudotojas / HTTP klientas"] -->|"Prisijungimo sesija + JSON"| API["ChoreApiController"]
    API -->|"Laikotarpis ir darbai"| APP["ChoreService / PlanningService"]
    APP -->|"Narystės ir nustatymo patikra"| HD["MemberDirectory / HouseholdService"]
    APP -->|"Darbų istorija ir aprašai"| DB[("PostgreSQL")]
    HD -->|"Narystės, riba, nariai"| DB
    APP -->|"RotationData.Input"| POLICY["BalancedGraphRotation"]
    POLICY --> GRAPH["WorkAssignmentGraph"]
    GRAPH -->|"Tinkamų narių briaunos"| RULES["EligibilityRule sąrašas"]
    RULES --> GRAPH
    POLICY -->|"Paskirstymas"| API
    API -->|"JSON peržiūra"| U
```

| Komponentas | Atsakomybė šiame scenarijuje | Vieta galutiniame kode |
| --- | --- | --- |
| HTTP API | Patikrina JSON formą, paverčia darbų pasirinkimus į užklausos DTO ir suformuoja JSON rezultatą. | `chore/web/ChoreApiController.java`, `preview` |
| Darbų taikymo sluoksnis | Patikrina grupės prieigą, surenka narius, išvykimus, darbų istoriją ir konkrečios grupės ribą; iškviečia paskirstymo politiką. | `chore/application/service/PlanningService.java`, `preview` |
| Kliento prieigos ir nustatymų sluoksnis | Patikrina prisijungusios paskyros narystę ir grąžina tik tos grupės nustatymus bei narius. | `household/application/service/HouseholdService.java`, `lockGroup`, `heavyWorkThreshold` |
| Paskirstymo politika | Sukuria tinkamų priskyrimų grafą, taiko grįžimo prioritetą ir paskirsto darbus pagal krūvį. | `chore/domain/policy/BalancedGraphRotation.java`, `WorkAssignmentGraph.java` |
| Tinkamumo taisyklės | Pašalina išvykusius arba sunkiam darbui imunitetą turinčius kandidatus. | `AvailabilityRule.java`, `HeavyWorkImmunityRule.java`, `EligibilityRule.java` |
| Sesija ir saugykla | Laiko prisijungimo sesijas, paskyras, narystes, namų ūkio nustatymus, istoriją ir darbų duomenis PostgreSQL. | `config/SessionConfiguration.java`; modulių `infrastructure/persistence/`; `db/migration/` |

**Pasirinkimas ir jo pagrindimas:** `BalancedGraphRotation` priklauso nuo
`AssignmentGraphBuilder` sąsajos, o `WorkAssignmentGraph` tinkamumo logiką gauna
kaip `EligibilityRule` sąrašą (`config/DomainConfiguration.java`). Taip naują
kandidato atrankos taisyklę galima prijungti nekeičiant paskirstymo algoritmo.
Taikymo sluoksnis algoritmui perduoda paprastus `RotationData` įrašus, todėl
algoritmas nepriklauso nuo Spring, HTTP ar JPA. Namų ūkio riba perduodama per
`MemberDirectory`, o ne laikoma bendrame globaliame nustatyme; vieno kliento
pakeitimas todėl neturi paveikti kito kliento.

**Nedidelis pakeitimas ir testas:** jei atsirastų nauja tinkamumo sąlyga, ją
įgyvendinčiau kaip `EligibilityRule` ir prijungčiau per Spring bean. Teste
pasirinkus taisyklę, leidžiančią tik trečią narį, darbas turi būti priskirtas
trečiam nariui; jei jis išvykęs, darbas turi likti nepriskirtas. Tai tikrina
`BalancedGraphRotationTest.additionalEligibilityRuleComposesWithExistingRules`.

## Pagrindinis kokybės atributas – testuojamumas

Testuojamumas pasirinktas I etapo projekte, nes darbų rotacijos ir skolų
balansavimo taisyklės turi daug ribinių sąlygų. Grynos Java domeno politikos
atskirtos nuo Spring ir duomenų saugyklų, tad jas galima tikrinti be duomenų
bazės.

**Pakartojamas bandymas:** projekto šakniniame kataloge vykdyti:

```powershell
.\mvnw.cmd clean verify
```

Sėkmės kriterijai – visi testai sėkmingi ir bent 85 % eilučių padengimas
pagrindinių algoritmų politikose. Naujausio šio dokumento rengimo patikrinimo
metu praėjo 42 testai iš 42; JaCoCo rodė 130/130 (100 %) eilučių
`chore/domain/policy` ir 53/53 (100 %) eilučių `expense/domain/policy`
paketuose. Maven `verify` taip pat įvykdė `pom.xml` JaCoCo 85 % ribos patikrą.
Ataskaita sukuriama `target/site/jacoco/index.html`.

| Sėkmės kriterijus | Faktinis rezultatas | Išvada ir įrodymas |
| --- | --- | --- |
| 100 % testų praeina | 42/42 testai praėjo. | `.\mvnw.cmd clean verify`; testų ataskaitos `target/surefire-reports/`. |
| Pagrindinių algoritmų eilučių padengimas ≥85 % | Darbų politikos 100 %, skolų/išlaidų politikos 100 %. | `target/site/jacoco/index.html`; ribą tikrina `pom.xml` JaCoCo `verify` vykdymas. |

## SaaS veikimas ir paleidimas

**Prisijungimas ir klientų izoliacija:** paskyra prisijungia per
`SecurityConfiguration`; sesija saugoma PostgreSQL per
`SessionConfiguration`. Prieš grupės duomenų skaitymą ar keitimą
`HouseholdService.lockGroup` patikrina paskyros narystę, o administraciniams
veiksmams `requireAdmin` papildomai tikrina rolę. Svetimos grupės ID neleidžia
pasiekti grupės duomenų. Tai tikrina
`RoomieSyncApplicationTests.householdMembershipsIsolateDataAndRoles`: narys
gauna HTTP 403 svetimai grupei ir administratoriaus keitimui; nepriklausanti
paskyra negauna grupės puslapio.

**Rolės:** `ADMIN` gali keisti namų ūkio narius ir pavadinimą; `MEMBER` gali
naudotis kasdienėmis funkcijomis, bet administravimo POST užklausas serveris
atmeta HTTP 403 atsaku. Paskutinio administratoriaus rolės panaikinimas taip
pat neleidžiamas.
Serverio patikros ir rolės testai yra
`RoomieSyncApplicationTests.householdMembershipsIsolateDataAndRoles`.

**Kliento konfigūracija:** administratorius gali nustatyti sunkaus darbo taškų
ribą. `householdSettingsAndNicknamesAreScopedToHouseholdAndAccount` patikrina
dvi grupes: A ribą pakeitus iš 15 į 20, A grupėje 16 taškų darbas pakeičia
paskyrimą iš antro nario į grįžusį pirmą narį; B grupėje riba lieka 15 ir
paskyrimas lieka antram nariui. Tas pats testas įrodo, kad narių slapyvardžiai
matomi tik juos nustačiusiai paskyrai.

**API užklausa:** `POST /api/groups/{groupId}/chores/preview` priima datų
intervalą ir darbų skaičius JSON formatu. `ChoreApiController` naudoja esamą
`ChoreService` planavimo kelią; grupės prieigą, jos nustatymą ir duomenis gauna
iš PostgreSQL. JDBC sesijų lentelės įrašą patikrina
`chorePreviewApiUsesDatabaseSessionAndTenantAuthorization`. Kadangi sesija bei
darbų būklė nėra laikomos vieno proceso lokioje atmintyje, užklausa gali būti
aptarnauta kito proceso, prijungto prie tos pačios duomenų bazės.

**Vietinis paleidimas:** po Docker Desktop paruošimo projekto šakniniame
kataloge paleisti README komandą:

```powershell
docker compose up --build -d
```

`compose.yaml` perduoda aplikacijai `DB_PASSWORD`, `SPRING_PROFILES_ACTIVE`,
`SESSION_COOKIE_SECURE`, `DEMO_EMAIL`, `DEMO_PASSWORD`, `HOST_BIND_ADDRESS` ir
`APP_PORT` per aplinką; DB adresas ir naudotojas perduodami atitinkamai
`SPRING_DATASOURCE_URL` ir `SPRING_DATASOURCE_USERNAME`. Numatytasis profilis
yra `prod`, demo duomenys įjungiami tik pasirinkus `demo`. Paleidimo, sustabdymo
ir API pavyzdžiai išsamiau pateikti `KOMANDOS.md` ir `DEMO.md`.

## Architektūros pokyčiai nuo I etapo ir AI panaudojimas

**Pradinis projektas:** I etapo sprendimai ir reikalavimai aprašyti `README.md`
skyriuose „Pagrindiniai moduliai“, „Kokybės atributas“ ir „Pradinė sistemos
struktūra“.

| I etapo planas | Galutinis sprendimas | Pakeitimo priežastis ir pasekmė |
| --- | --- | --- |
| Gryni rotacijos ir skolų algoritmai, atskirti nuo Spring ir DB; testuojamumas kaip kokybės atributas. | `domain/policy` algoritmai dirba su domeno įrašais ir turi JUnit testus; JaCoCo tikrina bent 85 % eilučių padengimą. | Pradinis sprendimas pasiteisino: algoritmus galima tikrinti be DB; `clean verify` patvirtina 100 % padengimą šiame dokumente nurodytuose politikų paketuose. |
| Vienas namų ūkis ir MVC pagrįsta sąsaja; Spring Security ir Docker buvo numatyti vėlesniam etapui. | Paskyros, narystės, `ADMIN`/`MEMBER`, JDBC sesijos, privati grupės riba, JSON peržiūros API ir Docker Compose. | SaaS kriterijai reikalavo kelių klientų izoliavimo, rolėmis apriboto valdymo, API ir vienos komandos konteinerinio paleidimo. Duomenų izoliacija įgyvendinta prieš kiekvieną grupės operaciją. |
| Sunkaus darbo riba buvo README taisyklėje nustatyta 15 taškų. | Riba perkelta į namų ūkio nustatymą; numatytoji vertė išlieka 15. | Klientai gali turėti skirtingą taisyklę nekeičiant globalaus algoritmo; izoliaciją tikrina dviejų grupių integracinis testas. |

**AI panaudojimas:** kuriant ir tikrinant kodą bei dokumentaciją naudotas
GitHub Copilot. Pasiūlymai buvo pritaikomi prie esamų Spring sluoksnių, o ne
priimami automatiškai; pakeitimai tikrinti JUnit, integraciniais testais,
JaCoCo ir Docker Compose konfigūracijos/build patikromis. I etapo README taip
pat nurodo AI naudojimą pradiniam dokumento rengimui. AI nėra RoomieSync
funkcionalumo dalis.

## Papildomų balų įrodymas – antras kokybės atributas: plečiamumas

**Atributas ir sprendimas:** paskirstymo grafas priklauso nuo
`AssignmentGraphBuilder`, o kandidatų tinkamumas tikrinamas per
`EligibilityRule` sąsają. `WorkAssignmentGraph` gauna visų taisyklių sąrašą;
`BalancedGraphRotation` nereikia keisti, kai pridedama nauja tinkamumo sąlyga.
Tai leidžia pridėti, pavyzdžiui, būsimo kliento užduočiai tinkamumo taisyklę
atskirai nuo likusios rotacijos logikos.

**Sėkmės kriterijus:** naują tinkamumo taisyklę galima prijungti implementuojant
vieną sąsają; builderio ir paskirstymo strategijos kodas lieka nepakeistas.
Anksčiau tinkami kandidatai toliau atmetami pagal išvykimo taisyklę, o nauja
taisyklė susiaurina tik savo kandidatus.

**Pakartojamas bandymas:** vykdyti
`.\mvnw.cmd "-Dtest=BalancedGraphRotationTest#additionalEligibilityRuleComposesWithExistingRules" test`.
Testo įvestis: vienas penkių taškų darbas ir trys tinkami nariai. Be naujos
taisyklės parenkamas narys ID 1; prijungus taisyklę, leidžiančią tik narį ID 3,
parenkamas ID 3. Kai ID 3 išvykęs, darbas lieka nepriskirtas. Faktinis
patikrinimas praėjo. Likusių rotacijos scenarijų elgesį tikrina visas
`BalancedGraphRotationTest` ir `.\mvnw.cmd clean verify` rinkinys.

Šis įrodymas tikrina išplėtimo tašką ir jo taisyklių kompoziciją. Nauja
tinkamumo taisyklė čia yra testo scenarijus, o ne papildomas naudotojo
funkcionalumas ar įjungta gamybinė taisyklė.
