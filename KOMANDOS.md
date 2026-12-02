# RoomieSync komandos

Komandas vykdykite projekto pagrindiniame kataloge, PowerShell lange. Reikia
Java 21 ir Docker Desktop.

## Pilnos sistemos paleidimas per Docker

Ši komanda sukuria aplikacijos vaizdą, paleidžia PostgreSQL ir RoomieSync.

```powershell
docker compose up --build -d
```

Naršyklėje atidarykite <http://localhost:8080>. Peržiūrėti programos žurnalus:

```powershell
docker compose logs -f app
```

Sustabdyti aplikaciją ir DB, išsaugant duomenų tomą:

```powershell
docker compose down
```

Pagal nutylėjimą Docker versija klausosi tik laptopo `localhost`. Jei norite
pasiekti ją telefonu tame pačiame tinkle, PowerShell lange nustatykite
`HOST_BIND_ADDRESS` prieš paleisdami Compose:

```powershell
$env:HOST_BIND_ADDRESS = "0.0.0.0"
docker compose up --build -d
```

Tuomet telefone atidarykite `http://LAPTOP_IP:8080`, naudodami laptopo Wi-Fi
IPv4 adresą. Nenaudokite viešame ar nepatikimame tinkle ir neatverkite porto
viešam internetui.

Vietiniam vystymui galima nustatyti `DB_PASSWORD` prieš paleidimą; numatytasis
`roomiesync` slaptažodis skirtas tik lokaliam darbui ir netinka viešam diegimui.
`SESSION_COOKIE_SECURE=true` naudokite tik su HTTPS. Demonstracinius duomenis
Docker versijai įjunkite aiškiai nustatę `SPRING_PROFILES_ACTIVE=demo` ir
`DEMO_PASSWORD`; demo paskyra skirta tik vietiniam demonstravimui.

## Paleidimas per IDE su Docker DB

Jei aplikaciją norite paleisti IDE mygtuku, paleiskite tik DB konteinerį, kad
jis neužimtų IDE aplikacijos porto:

```powershell
docker compose up -d db
```

Tada IDE sukurkite arba atidarykite Spring Boot paleidimo konfigūraciją:

- **Main class:** `org.example.roomiesync.RoomieSyncApplication`
- **Active profiles:** `demo` (demonstraciniams duomenims) arba palikite tuščią
- **Environment variables:** `SERVER_ADDRESS=127.0.0.1`

Išsaugokite konfigūraciją ir spauskite IDE **Run**.

## Paleidimas per terminalą su Docker DB

Demo duomenims:

```powershell
docker compose up -d db
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

Be demo duomenų:

```powershell
docker compose up -d db
.\mvnw.cmd spring-boot:run
```

Sustabdykite programą terminale su `Ctrl+C`. PostgreSQL konteinerį sustabdykite
atskirame lange:

```powershell
docker compose stop
```

Vėl paleisti sustabdytą DB konteinerį:

```powershell
docker compose start
```

## Prisijungimas prie programos telefonu

Telefonas ir kompiuteris turi būti tame pačiame tinkle. Jei naudojate telefono
hotspot'ą, pirmiausia prie jo prijunkite kompiuterį.

1. IDE paleidimo konfigūracijos **Environment variables** laukelyje nustatykite
   `SERVER_ADDRESS=0.0.0.0`. Jei programa jau veikia, ją sustabdykite ir
   paleiskite iš naujo.
2. Laptopo PowerShell lange raskite IPv4 adresą:

   ```powershell
   Get-NetIPAddress -AddressFamily IPv4 |
     Where-Object { $_.InterfaceAlias -eq "Wi-Fi" -and $_.IPAddress -notlike "169.254.*" } |
     Select-Object -ExpandProperty IPAddress
   ```

3. Telefono naršyklėje atidarykite `http://LAPTOP_IP:8080`, pakeitę
   `LAPTOP_IP` rastu adresu, pvz. `http://10.229.23.114:8080`.
4. Jei Windows ugniasienė paklausia, leiskite Java prieigą privačiame tinkle.

Patikrinti, ar programa klauso visų tinklo sąsajų, galima komanda:

```powershell
Get-NetTCPConnection -State Listen -LocalPort 8080 |
  Select-Object LocalAddress, LocalPort
```

Turi būti rodoma `0.0.0.0`. Nenaudokite šio nustatymo nepatikimame tinkle ir
neatidarykite porto viešam internetui.

## Testavimas

Visi testai:

```powershell
.\mvnw.cmd test
```

Paleisti pilną patikrą, įskaitant JaCoCo 85 % algoritmų eilučių padengimo
reikalavimą:

```powershell
.\mvnw.cmd verify
```

Švarus pilnas paleidimas:

```powershell
.\mvnw.cmd clean verify
```

Paleisti vieną testų klasę:

```powershell
.\mvnw.cmd -Dtest=BalancedGraphRotationTest test
.\mvnw.cmd -Dtest=FinanceTest test
.\mvnw.cmd -Dtest=RoomieSyncApplicationTests test
```

Paleisti vieną testą pagal klasę ir metodo pavadinimą:

```powershell
.\mvnw.cmd "-Dtest=RoomieSyncApplicationTests#householdMembershipsIsolateDataAndRoles" test
.\mvnw.cmd "-Dtest=RoomieSyncApplicationTests#registrationLoginAndAnonymousAccessWorkOverHttp" test
```

Sukompiliuoti projektą nepaleidžiant testų:

```powershell
.\mvnw.cmd -DskipTests compile
```

JaCoCo ataskaita po `verify`:
`target\site\jacoco\index.html`. Testai naudoja atskirą laikiną PostgreSQL
duomenų bazę, todėl jiems Docker konteinerio paleisti nereikia.

## Chore preview API pavyzdys

API naudoja tą pačią prisijungimo sesiją kaip naršyklės sąsaja. Prisijungimo
sesija saugoma PostgreSQL (`SPRING_SESSION` lentelėje), o ne vieno aplikacijos
proceso atmintyje. Pavyzdys prisijungia, pasiima CSRF žetoną ir siunčia JSON
prašymą. Jis numato demo profilį ir prisijungimo duomenis iš `DEMO.md`; jei
demo profilis neįjungtas arba duomenys pakeisti, naudokite savo prisijungimą ir
grupės bei darbo ID, kuriuos matote programoje.

```powershell
$base = "http://localhost:8080"
$groupId = 1
$choreId = 1
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession

$loginPage = Invoke-WebRequest "$base/login" -WebSession $session
$csrf = [regex]::Match($loginPage.Content, 'name="_csrf" value="([^"]+)"').Groups[1].Value
$form = "_csrf=$([uri]::EscapeDataString($csrf))&username=$([uri]::EscapeDataString('demo@roomiesync.local'))&password=$([uri]::EscapeDataString('roomiesync-demo-password'))"
Invoke-WebRequest "$base/login" -Method Post -WebSession $session `
  -ContentType "application/x-www-form-urlencoded" -Body $form | Out-Null

$page = Invoke-WebRequest "$base/groups/$groupId/chores" -WebSession $session
$csrf = [regex]::Match($page.Content, 'name="_csrf" value="([^"]+)"').Groups[1].Value
$date = (Get-Date).AddDays(14).ToString("yyyy-MM-dd")
$body = @{ start = $date; end = $date; works = @(@{ choreId = $choreId; count = 1 }) } |
  ConvertTo-Json -Depth 4

Invoke-RestMethod "$base/api/groups/$groupId/chores/preview" -Method Post `
  -WebSession $session -Headers @{ "X-CSRF-TOKEN" = $csrf } `
  -ContentType "application/json" -Body $body
```

Gavus atsakymą, API grąžina plano peržiūrą, bet jos neišsaugo. Pakartotinė
užklausa nepriklauso nuo ankstesnės užklausos lokios proceso būsenos; sesija ir
pagrindiniai duomenys saugomi bendroje DB. Kitos paskyros grupės ID pateikus
atsakoma `403`, o netinkamam JSON arba skaičiams – `400`.

Grupės puslapyje administratorius nustato sunkaus darbo ribą; darbas laikomas
sunkiu, kai jo taškų daugiau už šią reikšmę. Numatytoji reikšmė `15` išsaugo
ankstesnį elgesį. Kiekvienas narys tame pačiame puslapyje gali įrašyti savo
slapyvardžius; jie taikomi tik to naudotojo peržiūrai ir kitiems grupės
nariams neatskleidžiami.
