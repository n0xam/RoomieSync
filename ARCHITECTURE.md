# Projekto struktūra

Įgyvendinta vietinė demo versija pagal README.md: domeno algoritmai, taikymo
servisai, JPA adapteriai, PostgreSQL migracija ir Thymeleaf ekranai.

```text
src/main/java/org/example/roomiesync/
├── RoomieSyncApplication.java
├── config/                          Spring priklausomybių susiejimas
├── household/                       Grupės, nariai, kvietimai
├── absence/                         Išvykimai
├── chore/                           Darbai ir rotacija
├── expense/                         Išlaidos ir skolų balansavimas
└── shared/domain/                   Bendra tekstinių reikšmių validacija
```

Kiekvieno funkcinio modulio struktūra:

```text
domain/model/                        Domeno objektai ir invariantai
domain/policy/                       Algoritmai (tik chore ir expense)
application/service/                 Naudojimo atvejai
application/port/                    Saugojimo ir išorinių paslaugų sąsajos
application/dto/                     Naudojimo atvejų duomenys
infrastructure/persistence/          JPA esybės, saugyklos ir adapteriai
web/                                MVC valdikliai ir formos
```

`src/main/resources/templates` turi modulių ekranų ir bendrų fragmentų vietas.
`static/css/` ir `static/js/` skirti sąsajos ištekliams.
`db/migration/` skirtas Flyway versijuotoms PostgreSQL migracijoms.
`DemoData` įkelia demonstracinius duomenis tik demo profilyje per taikymo servisus.
Tuščius būsimiems ištekliams skirtus katalogus Git išsaugo su `.gitkeep`.

## Priklausomybių taisyklės ir SOLID

- **S — viena atsakomybė:** `ChoreCatalogService` tvarko darbų aprašus,
  `PlanningService` planuoja, `CompletionService` valdo paskyrimus ir atlikimus,
  `ChoreQueries` skaito duomenis. Finansų modulyje atitinkamai atskirti
  `ExpenseEntryService`, `TransferService`, `SettlementService` ir `ExpenseQueries`.
  `ChoreService` ir `ExpenseService` yra deleguojantys fasadai. `BalanceCalculator`
  skaičiuoja balansus, o `EqualExpenseSplit` paskirsto išlaidos centus dalyviams.
- **O — plėtra:** `ChoreAssignmentPolicy`, `DebtSettlementPolicy` ir
  `ExpenseSplitPolicy` leidžia pakeisti algoritmą konfigūracijoje. Grafas gauna
  `EligibilityRule` sąrašą: išvykimus tikrina `AvailabilityRule`, imunitetą –
  `HeavyWorkImmunityRule`. Naują tinkamumo taisyklę galima pridėti kaip Spring
  bean nekeičiant grafo kūrimo ar paskirstymo algoritmo.
- **L — pakeičiamumas:** algoritmų sąsajose aprašytos rezultatų ir klaidų sutartys.
  `ExpenseSplitContract` ir `DebtSettlementContract` yra pakartotinai naudojami
  testai naujoms realizacijoms. Grafo pakeičiamumą tikrina paskirstymo testas su
  kitu `AssignmentGraphBuilder`. `HouseholdStore.find` skaito be išskirtinio
  užrakto, o `findForUpdate` aiškiai reikalauja transakcijos ir užrakina įrašą.
  Šį skirtumą bei užrakto atlaisvinimą tikrina PostgreSQL integracinis testas.
- **I — siauros sąsajos:** `MemberDirectory` suteikia kitų modulių naudojamas
  grupės ir narių patikras; `AbsenceDirectory` suteikia išvykimų skaitymą.
  Jų klientams nereikia grupių ar išvykimų redagavimo operacijų. Saugojimo portai
  ir algoritmų sąsajos lieka atskirti pagal paskirtį.
- **D — priklausomybių inversija:** taikymo servisai naudoja saugojimo portus ir
  kitų modulių skaitymo sąsajas. `BalancedGraphRotation` gauna
  `AssignmentGraphBuilder`, pats nekuria `WorkAssignmentGraph`. Bendri grafo
  duomenys laikomi `AssignmentGraph` domeno modelyje. Konkrečias algoritmų
  realizacijas sujungia `DomainConfiguration`; priklausomybės perduodamos
  konstruktoriumi.

Domenas nepriklauso nuo Spring, JPA, Thymeleaf ar taikymo sluoksnio.
Taikymo sluoksnis priklauso nuo domeno ir savo portų; jis neimportuoja
infrastruktūros ar valdiklių. JPA esybės neperduodamos į ekranus ar algoritmus.
Modulių taikymo servisai bendrauja per portus ir domeno duomenis,
ne per kito modulio JPA saugyklas ar konkrečius servisus.
Sąsajos kuriamos pagal realų poreikį, o ne automatiškai kiekvienai klasei.

## Įgyvendinimo gairės

1. Aprašyti grupes, narius, išvykimus, darbų paskyrimus ir patvirtintą atlikimą,
   išlaidas su dalimis bei atsiskaitymus. Pinigams naudoti centus arba BigDecimal.
2. Įgyvendinti grynus Java rotacijos ir skolų algoritmus. Rotacijoje laikytis
   README nurodytų keturių užbaigtų savaičių, imuniteto, grįžimo prioriteto ir
   lygybės taisyklių. Skolų plane išsaugoti kiekvieno nario grynąjį balansą.
3. Pridėti naudojimo atvejus, portus, JPA adapterius ir Flyway migracijas.
4. Prijungti Thymeleaf ekranus ir demo duomenis.

## Tikrinimas

Testų katalogai atitinka modulių domeno, taikymo, infrastruktūros ir web sluoksnius.
Domeno testai turi veikti be Spring konteksto ir duomenų bazės; jie tikrina README
scenarijus. Taikymo testuose portus galima pakeisti Mockito imitacijomis.
JPA ir HTTP testai tikrina integraciją su laikina tikra PostgreSQL.
JaCoCo reikalauja bent 85 % pagrindinių algoritmų eilučių padengimo.

Karkaso kompiliavimas: `./mvnw.cmd -DskipTests compile`.
Testai ir padengimo patikra: `./mvnw.cmd verify`. Testai savo duomenų bazę
paleidžia automatiškai, neprisijungia prie naudotojo DB.

## Operacijų vientisumas

Grupės įrašo pessimistic write užraktas serializuoja tos grupės naudojimo atvejus
transakcijos metu. Tai apsaugo persidengiančių išvykimų patikrą ir finansinio
plano patikrinimą nuo lygiagrečių pakeitimų. Unikalūs DB raktai papildomai saugo
vieną laikotarpio planą ir finansinių formų užklausų ID.

Transakcijas pradeda specializuotų servisų `@Transactional` metodai. Jų kvietimai
į `MemberDirectory.lockGroup`, narių patikras ir skaitymo servisus prisijungia
prie tos pačios transakcijos. Todėl užraktas lieka iki viso naudojimo atvejo
pabaigos. Fasadai tik deleguoja; atskyrimas nekeičia HTTP adresų, formų,
duomenų bazės schemos ar skaičiavimo taisyklių.

MVC perduoda ekranams nekintamus Java įrašus, niekada JPA esybes.
Algoritmų įvestys `RotationData.Input` ir balansų žemėlapis atskiria
skaičiavimą nuo saugojimo. Pinigų sumos laikomos centais, ne `double`.

Darbų strategija `BalancedGraphRotation` gauna viso laikotarpio darbus vienu
kvietimu. `WorkAssignmentGraph` formuoja tinkamų priskyrimų briaunas ir istorinio
krūvio svorius; strategija atskirai kaupia suplanuotą krūvį. Tai nekeičia
patvirtintų atlikimų apskaitos. Algoritmo eiga ir ribos aprašytos DEMO.md.
