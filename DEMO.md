# RoomieSync – demo instrukcijos

## Paleidimas Docker konteineriuose

Reikia **Docker Compose**. Komanda sukuria aplikacijos vaizdą ir paleidžia
RoomieSync kartu su PostgreSQL:

```powershell
docker compose up --build -d
```

Naršyklėje atidarykite **http://localhost:8080**. Pagal nutylėjimą aplikacija
paleidžiama be demo paskyros ir duomenų; užsiregistruokite per `/register`.
Demo režimą vietiniam demonstravimui galima įjungti aplinkos kintamaisiais:

```powershell
$env:SPRING_PROFILES_ACTIVE = "demo"
$env:DEMO_EMAIL = "demo@roomiesync.local"
$env:DEMO_PASSWORD = "roomiesync-demo-password"
docker compose up --build -d
```

Demo profilis sukuria grupę „Demo · Saulėtekio butas“, narius, darbų aprašus,
ankstesnį atlikimą, išvykimą ir README išlaidų pavyzdį. Pakartotinis paleidimas
tos grupės nedubliuoja. Demo profilis skirtas tik vietiniam demonstravimui;
nenaudokite viešame diegime. Pakeitę aplinkos kintamuosius perkurkite
konteinerį su `docker compose up --build -d`.

Pagal nutylėjimą naudojama vietinė DB `roomiesync`, naudotojas ir slaptažodis
`roomiesync`. Esamai PostgreSQL nustatykite `DB_URL`, `DB_USER`, `DB_PASSWORD`.
Compose slaptažodžiui taip pat naudoja `DB_PASSWORD`. Schema kuriama Flyway,
Hibernate tikrina jos atitiktį. Compose duomenys išlieka vardiniame tome.
Prisijungimai saugomi PostgreSQL sesijose,
o slaptažodžiai – BCrypt maišomis. Be demo profilio pirmiausia užsiregistruokite
per `/register`, prisijunkite ir sukurkite namų ūkį. Jo kūrėjas tampa
administratoriumi, o paskyra susiejama su pirmuoju nariu.
Diegiant už HTTPS nustatykite `SESSION_COOKIE_SECURE=true`; vietiniam HTTP demo
palikite numatytą `false`.

Compose aplikacija pagal nutylėjimą pasiekiama tik kompiuteryje per localhost;
telefono prieigai ir IDE paleidimo variantui žr. [KOMANDOS.md](KOMANDOS.md).

### Demonstravimas

1. Prisijunkite demo paskyra arba susikurkite paskyrą. Apsilankykite grupėje
   „Demo · Saulėtekio butas“ arba sukurkite namų ūkį; kūrėjas automatiškai tampa
   jo administratoriumi ir pirmuoju nariu.
2. Peržiūrėkite išvykimus; demo narys C išvykęs kitą savaitę.
3. Skiltyje „Darbai“ pasirinkite laikotarpio pirmą ir paskutinę dieną,
   pažymėkite darbus ir kiek kartų kiekvieną reikia atlikti. Peržiūrėkite
   automatiškai paskirstytas datas, tada išsaugokite tvarkaraštį.
4. Darbo atlikimą patvirtinkite su faktine data. Ateities ir išvykimo datos
   nepriimamos; už tą patį darbą taškai užskaitomi vieną kartą.
5. „Išlaidos ir skolos“ demo duomenims rodo C → A 10 €. Pažymėjus pervedimą,
   visų narių balansai tampa nuliniai. Grįžus į puslapį pervedimas lieka istorijoje.
6. Perkraukite programą – grupės, tvarkaraščiai ir finansiniai įrašai išlieka.
7. Administratoriaus teisėmis grupės puslapyje sukurkite kvietimą nurodytu el.
   paštu. Gavėjas užsiregistruoja tuo adresu ir prisijungia; jo pagrindiniame
   puslapyje, po grupių sąrašu, rodomi kvietėjo vardas ir grupės pavadinimas.
   Gavėjas gali priimti kvietimą arba jį atšaukti. Abiem atvejais kvietimas
   pašalinamas; kvietimų istorija nesaugoma.
8. Narys gali dirbti su savo namų ūkio kasdieniais duomenimis, bet negali keisti
   grupės, narių ar rolių nustatymų. Administratorius valdo narius, kvietimus,
   roles ir visus grupės nustatymus.

### Testai

```powershell
.\mvnw.cmd verify
```

JUnit domeno testai tikrina README taisykles be Spring ar DB. Integracijos
testai automatiškai paleidžia laikiną tikrą PostgreSQL per embedded-postgres,
pritaiko migracijas ir tikrina HTTP puslapius. Testų DB atskira nuo demo DB;
Docker testams nereikia. Pirmam paleidimui reikia interneto priklausomybėms.
JaCoCo ataskaita: `target/site/jacoco/index.html`. `verify` reikalauja bent
85 % pagrindinių algoritmų eilučių padengimo.

### SaaS izoliacija ir esamų duomenų perkėlimas

- Kiekviena užklausa į grupės duomenis tikrina prisijungusios paskyros narystę;
  nežinomos ir svetimos grupės abiem atvejais atmetamos. Grupės duomenų
  valdikliai ir taikymo servisai tikrina prieigą, o riboti pakeitimai tikrina
  `ADMIN` rolę. Slaptažodžių formos saugomos nuo CSRF, o sesijų būsena yra DB,
  ne konkretaus programos proceso atmintyje.
- Flyway migracija išsaugojo ankstesnes grupes, tačiau sąmoningai nepriskiria jų
  naujoms paskyroms: automatinis priskyrimas galėtų atskleisti kliento duomenis.
  Esamoje DB po migracijos administratorius turi aiškiai susieti patikimą paskyrą
  su atitinkamu namų ūkiu ir vienu jo nariu, pvz.:

  ```sql
  INSERT INTO memberships(household_id, account_id, member_id, role)
  SELECT h.id, a.id, m.id, 'ADMIN'
  FROM households h
  JOIN accounts a ON a.email = lower('savininkas@example.com')
  JOIN members m ON m.household_id = h.id
  WHERE h.id = 42 AND m.id = 105;
  ```

  Pakeiskite el. paštą, `h.id` ir `m.id` patikrintomis reikšmėmis. Viena paskyra
  gali turėti narystes keliuose namų ūkiuose, o nario ID turi priklausyti tai
  pačiai grupei.
- `ADMIN` gali valdyti narius, grupę, kvietimus ir roles; `MEMBER` gali naudoti
  kasdienes darbų, išvykimų ir finansų funkcijas, bet ne administravimo veiksmus.
  Administratorius gali atšaukti nario paskyros prieigą; narys archyvuojamas,
  jo istorija išlieka, o namų ūkis turi išlaikyti bent vieną administratorių.
- Kvietimai galioja 7 dienas ir susiejami su konkrečiu el. paštu, namų ūkiu,
  kvietėju bei vienu nariu. Priėmus kvietimą sukuriama narystė, o pats kvietimo
  įrašas ištrinamas; atšaukus jis taip pat ištrinamas. El. pašto siuntimo
  integracija kol kas nėra įgyvendinta.

### Likusios funkcionalumo ribos

- Išlaidos EUR dalijamos lygiomis dalimis pasirinktiems dalyviams; centų likutis
  paskirstomas pagal didėjantį nario ID. Prie kiekvienos išlaidos ir atlikto
  pervedimo istorijoje pateikiami „Redaguoti“ ir „Ištrinti“ veiksmai.
  Pakeitus įrašą balansai perskaičiuojami. Išlaidos trynimas nepašalina atliktų
  pervedimų; bankiniai mokėjimai neatšaukiami. Atskiros taisymo skilties nėra.
- Registruojamas visas siūlomas pervedimas. Pasikeitus planui senas pasiūlymas
  atmetamas. Bankinis mokėjimas programoje nevykdomas.
- Skolų algoritmas poruoja didžiausią skolininką ir kreditorių, išsaugo balansus,
  bet negarantuoja absoliučiai minimalaus pervedimų skaičiaus visais atvejais.
- Pasirenkamas 1–366 dienų laikotarpis. Vienos grupės planai negali persidengti.
  Kiekvienam darbui nurodomas atlikimų skaičius (ne daugiau nei laikotarpio dienų).
  Vienas atlikimas numatomas pirmą dieną; keli paskirstomi tolygiai tarp pirmos
  ir paskutinės dienos, apvalinant tarpines datas žemyn iki sveikos dienos.
  Viename plane leidžiama iki 1000 atlikimų.
- Keturių užbaigtų savaičių taškai ir sunkaus darbo imunitetas vertinami pagal
  kiekvienos planuojamos dienos kalendorinę savaitę. Būsimi atlikimai nelaikomi
  patvirtintais ir taškų nesuteikia. Automatinio perplanavimo nėra.
- Planuojama diena yra paskirta darbo diena. Faktinė atlikimo data nurodoma
  tik patvirtinant atlikimą; ji negali būti ateityje, prieš plano pradžią ar
  nario išvykimo metu. Vėlesnė data leidžiama, kad būtų galima pažymėti vėlavimą.
- Grįžimo prioritetas galioja nuo dienos po išvykimo pabaigos iki tos kalendorinės
  savaitės sekmadienio. Imunitetas jo nepanaikina, kol nepaskiriamas tinkamas darbas.
- Skirstant vertinama istorinių taškų ir visam pasirinktam laikotarpiui jau
  suplanuoto krūvio suma. Planuojamas krūvis neanuliuojamas ties savaitės riba.
  Planuojami darbai neprideda uždirbtų istorinių taškų. Lygybę sprendžianti paskyrimo data
  yra paskirto darbo kalendorinė data. Niekada negavę darbo nariai turi pirmenybę
  prieš kitus tiek pat taškų turinčius narius.
- Bootstrap įkeliamas iš CDN; vietinis CSS leidžia naudotis ekranais ir be jo.

Architektūra ir SOLID taisyklės: [docs/ARCHITECTURE.md](ARCHITECTURE.md).

### CRUD ir istorijos taisymas

- Grupę galima pervadinti ir ištrinti su visais jos duomenimis. Ekrane rodomas ID.
  Pavadinimai unikalūs neatsižvelgiant į raidžių dydį ir tarpus kraštuose.
  Migracija esamiems pasikartojantiems pavadinimams prideda grupės ID.
- Nario pašalinimas yra archyvavimas. Istorija ir skolos lieka, nauji automatiniai
  paskyrimai jam nebekuriami. Narį galima atkurti.
- Išvykimai redaguojami ir trinami; intervalų persidengimas neleidžiamas.
- Darbo aprašo keitimas nekeičia senų paskyrimų taškų. Paskyrimus galima taisyti
  atskirai, pakeisti atsakingą narį, datą, taškus ar atlikimo datą. Tuščia atlikimo
  data atšaukia atlikimą. Istoriniai taškai apskaičiuojami iš likusių atlikimų.
- Darbo aprašo trynimas pašalina jo paskyrimus ir atlikimus. Plano trynimas
  pašalina to laikotarpio paskyrimus. Prieš trynimą pateikiamas patvirtinimas.
- Po istorijos taisymo išsaugoti tvarkaraščiai automatiškai neperskirstomi.

### Grafu paremtas darbų paskirstymas

Algoritmas sudaro dvipusį grafą: vienoje pusėje yra konkretūs darbų atlikimai,
kitoje – aktyvūs nariai. Briauna yra tik tada, kai narys darbo dieną pasiekiamas
ir neturi tam darbui taikomo imuniteto. Briaunai priskiriami nario keturių
užbaigtų savaičių taškai pagal to darbo kalendorinę savaitę.

Pirmiausia chronologiškai panaudojami vienkartiniai grįžimo prioritetai tinkamiems
darbams. Likę darbai skirstomi nuo didžiausios taškų vertės, renkantis tinkamą
narį su mažiausia istorinių taškų ir jau suplanuoto krūvio suma. Lygybės atveju
naudojama paskutinio paskyrimo data ir nario ID. Vienodas įvesties turinys duoda
vienodą rezultatą nepriklausomai nuo sąrašų eilės.

Tai nedalomų darbų balansavimo heuristika dvipusiame grafe, ne garantuotas
globaliai optimalus sprendimas. Nelygybė gali likti dėl skirtingo istorinio
krūvio, išvykimų, imuniteto, grįžimo prioriteto ar nedalomų darbų dydžio.
Be šių skirtumų 15, 5, 10, 5 ir 15 taškų darbų pavyzdys trims nariams
paskirstomas 15, 15 ir 20 taškų. Peržiūroje rodoma kiekvieno nario suplanuota suma.

Šis pakeitimas papildo pradinio README istorinių taškų taisyklę planuojamu krūviu;
README grafus tiesiogiai mini finansų moduliui. Uždirbti taškai ir toliau
registruojami tik patvirtinus atlikimą. Esami planai automatiškai nekeičiami.
