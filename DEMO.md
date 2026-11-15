# RoomieSync – demo instrukcijos

## Pradinės versijos paleidimas

Reikia **Java 21** ir **Docker Compose** (arba jau veikiančios PostgreSQL).
Maven diegti atskirai nereikia – naudojamas projekto wrapper.

```powershell
docker compose up -d
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

Naršyklėje atidarykite **http://localhost:8080**. Demo profilis pirmą kartą
sukuria grupę „Demo · Saulėtekio butas“, tris narius, darbų aprašus, ankstesnį
atlikimą, išvykimą ir README išlaidų pavyzdį. Pakartotinis paleidimas tos grupės
nedubliuoja. Norint pradėti nuo savo grupių, paleisti be demo profilio:

```powershell
.\mvnw.cmd spring-boot:run
```

Pagal nutylėjimą naudojama vietinė DB `roomiesync`, naudotojas ir slaptažodis
`roomiesync`. Esamai PostgreSQL nustatykite `DB_URL`, `DB_USER`, `DB_PASSWORD`.
Compose slaptažodžiui taip pat naudoja `DB_PASSWORD`. Schema kuriama Flyway,
Hibernate tikrina jos atitiktį. Compose duomenys išlieka vardiniame tome.
Programa klausosi tik `127.0.0.1`: tai vietinis demo be autentifikavimo.

### Demonstravimas

1. Atidarykite demo grupę arba sukurkite savo grupę ir tris narius.
2. Peržiūrėkite išvykimus; demo narys C išvykęs kitą savaitę.
3. Skiltyje „Darbai“ pasirinkite laikotarpio pirmą ir paskutinę dieną,
   pažymėkite darbus ir kiek kartų kiekvieną reikia atlikti. Peržiūrėkite
   automatiškai paskirstytas datas, tada išsaugokite tvarkaraštį.
4. Darbo atlikimą patvirtinkite su faktine data. Ateities ir išvykimo datos
   nepriimamos; už tą patį darbą taškai užskaitomi vieną kartą.
5. „Išlaidos ir skolos“ demo duomenims rodo C → A 10 €. Pažymėjus pervedimą,
   visų narių balansai tampa nuliniai. Grįžus į puslapį pervedimas lieka istorijoje.
6. Perkraukite programą – grupės, tvarkaraščiai ir finansiniai įrašai išlieka.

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

### Pradinės versijos ribos ir patikslinimai

- Narius prideda vietinis naudotojas; prisijungimas ir kvietimai neįgyvendinti.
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
