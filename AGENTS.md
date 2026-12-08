# Smart Logistics — radna pravila

## Početak i autoritet izvora

1. Pročitaj ovaj fajl, `REMEDIATION_REPORT.md`, `OPEN_TASKS.md` i sledeći nezavršen zadatak u `IMPLEMENTATION_PLAN.md`. Otvaraj samo relevantne sekcije specifikacije i kod za taj zadatak; ne ponavljaj ceo audit.
2. `SMART_LOGISTICS_SYSTEM_DESIGN_v1.1.md` definiše zahteve. Izvorni kod određuje šta postoji. `SMART_LOGISTICS_PROGRESS.md` je istorija rada, ne dokaz implementacije ili prolaza testova.
3. Za zadatak navedi AC/BR identifikatore iz `ACCEPTANCE_CRITERIA.md`, napiši očekivanja pre implementacije i isporuči jedan vertikalni inkrement sa testovima. Ne generiši sve buduće entitete unapred.
4. P1–P8 su napisani u poslovnoj sesiji: mreža, dani/ponude, pošiljke, engine, DRAFT/confirm/cancel i izvršenje. Stvarni runtime prolaz još nije potvrđen. Najnovije stanje je u IMPLEMENTATION_REPORT.md; HARNESS_REPORT.md opisuje prethodnu pripremnu fazu.
5. Korisnik će izvršiti Java/MySQL testove lokalno. Ako su poznate blokade hosta iste, ne ponavljaj infrastrukturnu istragu, instalacije i neuspešne Maven pokušaje. Nastavi ciljane izmene i dostupne statičke provere, označi runtime kao NEIZVRŠENO.

## Arhitektonske granice i razlog

| Pravilo | Razlog / izvršiva zaštita |
|---|---|
| Jedan Maven/Spring MVC backend, paketi po funkciji pa sloju | Postojeća arhitektura je dovoljna; bez mikroservisa, multi-module builda ili novog frameworka |
| Controller → Service/DTO; bez repository-ja i JPA entiteta u API-ju | Poslovne/transakcione provere ne smeju biti zaobiđene; `ArchitectureTest`, `ControllerBoundaryTest` |
| Service koordinira pravila, transakcije, repository i DTO mapiranje | Više upisa jednog use case-a mora imati jednu stvarnu transakcionu granicu |
| Entity/repository ne zavise od HTTP/servisnog sloja; bez ciklusa funkcionalnih paketa | Izolovane izmene; postojećih sedam ArchUnit pravila |
| `planning.engine` je obična Java, immutable ulaz/izlaz | Determinizam i nezavisni testovi; `EngineArchitectureTest` dozvoljava samo Java i sopstvene engine tipove |
| Ne uvoditi interfejs za svaku klasu, blanket EAGER ili dupli domen/JPA model | Nema konkretnog razloga za dodatne apstrakcije; engine snapshot je opravdan izuzetak |

`planning` drži dane, pošiljke i plan/izvršenje jer dele day-lock i životni ciklus; zasebni servisi/DTO/repository ostaju odvojeni. Time se izbegava ciklus shipment↔planning. Routing endpoint je u planning.controller, bez network→planning zavisnosti. `common` je donji paket; stari feature-specifični exception handleri su u odgovarajućim feature controller paketima, sa istim kodovima/HTTP statusima.

`NetworkStatus` enum u DTO-u je dozvoljen. Zabrana repository → REST DTO je postojeći projektni izbor; nova projekcija zahteva kratko obrazloženje i ciljanu promenu pravila. `common.SystemController` ostaje na mestu; novo pravilo bira kontrolere po anotaciji i pokriva ga. `ArchitectureTest` je u default paketu, što samo po sebi ne sprečava Surefire otkrivanje. Ne premeštaj ga radi kozmetike.

## Integritet i transakcije

- Flyway je vlasnik šeme. V1–V7 su već primenjene migracije: samo nove V8+ kada su potrebne; bez `ddl-auto=update/create`, isključen OSIV. `scripts/check_harness.py` proverava nepromenljivost početnih migracija i specifikacije.
- Sve izmene DRAFT grafa i publish: javni transakcioni servis, prvo `findByIdForUpdate`, zatim provera statusa. Validiraj pre brisanja; ivice pre čvorova, novi čvorovi pre ivica. Bulk DELETE ne sme ostaviti korišćene stare managed child objekte.
- Depo se nalazi po rezervisanom kodu `DEPOT`, ne hardkodovanim ID=1. Drugi postojeći depo u DRAFT-u je dozvoljen; publish takve mreže daje 409 `DEPOT_MISMATCH`. Objavljena mreža i snapshot se ne menjaju.
- Buduće komande nad danom prvo zaključavaju dan; reschedule oba dana po rastućem ID-ju. Posle locka ponovo učitaj sveže stanje; READ_COMMITTED ili integracioni dokaz ekvivalentne izolacije. Shipment izmene zahtevaju client version, reschedule i expectedSourceDayId. Svaka stvarna promena ulaza povećava inputRevision.
- Engine računaj izvan DB transakcije, između kratkih snapshot/persist transakcija u zasebnom beanu; izbegni self-invocation. Confirm ponovo proverava reviziju i rezultat, pa atomarno upisuje sve statuse. Ne gutaj izuzetke niti ručno menjaj `@Version`.
- Jedinice su g/m/s; novac BigDecimal, RSD, HALF_UP po celoj ruti; proveri granice i overflow. Greedy ne garantuje optimum. Ne dodaj zahtev za povezanošću cele mreže: nedostupne destinacije su validan planski ishod.

## Povratna sprega i obavezne provere

```bash
python3 scripts/check_harness.py
bash scripts/quality-gate.sh fast
bash scripts/quality-gate.sh full
```

- `fast`: arhitektura i DB-nezavisni unit testovi (nove čiste unit testove dodaj u ovaj izbor). `full`: svi testovi, paket i Maven verify nad isključivo `smart_logistics_test`. Fast prolaz nikada nije full prolaz.
- Pre lokalne provere koristi JDK 21, Maven Wrapper i namensku test bazu; URL i credentials su environment promenljive. Ne menjaj verzije zavisnosti samo zato što preuzimanje ne radi. Detalji i alternativni CI u README-u.
- Pokreni relevantan test tokom izmene, a full gate jednom na kraju inkrementa. Ponavljaj samo ako nova promena ili neuspeh to opravdava. Vrati exit code, broj izvršenih testova, failures/errors/skipped i konkretna ograničenja. Blocked nije pass; broj pronađenih test metoda nije broj izvršenih testova.
- Ne briši, ne preskači i ne ublažavaj test radi zelenog rezultata. Ne koristi H2/mok kao dokaz MySQL locka/rollback-a. Concurrency: nezavisne transakcije/thread-ovi, latch/barijera, ograničen timeout i završno čitanje u novoj transakciji; bez sleep sinhronizacije.
- Ne koristi testnu `@Transactional` omotač-transakciju kao dokaz stvarnog commit-a ili rollback-a komandnog servisa. Za rollback namerno izazovi grešku posle prvog poslovnog upisa i proveri kompletnu bazu.
- Izvršivi gate proverava statiku i bira postojeće/dodate unit, engine, arhitektonske i MySQL testove. Trenutno je definisano 90 test metoda (fast38/full90); imenovani C01–C07/R01 dokazi iz docs/AC_TEST_MATRIX.json obavezni su u XML rezultatima. Korisnik je prijavio raniji lokalni 50/50 za input; novi suite zahteva novi prolaz. CI fajl nije dokaz da je CI izvršen; zaštitu grane podešava vlasnik GitHub repozitorijuma.

## Završetak inkrementa i kontekst

Koristi `REVIEW_CHECKLIST.md` za odvojeni kritički pregled prema specifikaciji i AC, uključujući negativne slučajeve; isti autor ne sme ovaj pregled nazvati nezavisnim review-om. Pravi nezavisni review ostaje zaseban prolaz drugog recenzenta; bez automatskog pokretanja dodatnih agenata.

Ažuriraj status samo AC stavki koje je promena pokrila i dodaj kratak zapis u dnevnik: datum/vreme Europe/Belgrade, promenjeni fajlovi, komande i rezultat, nerešeno, sledeći zadatak. Razdvoji `IMPLEMENTIRANO`, `VERIFIKOVANO`, `PLANIRANO`, `BLOKIRANO`. Navedi konkretan AI doprinos, ljudski review i granice korisnikovog samostalnog razumevanja. Ne prepisuj stare zapise niti tvrdi samostalnost bez dokaza.

Ne loguj ili komituj lozinke, tokene, .env, privatne ključeve ili kompletne korisničke payload-e. Koristi sintetičke podatke. Bez simuliranih endpoint-a, izmišljenih merenja ili oznake kompletnog MVP-a pre svih odgovarajućih kriterijuma. Bez javnog izvršavanja nezaštićenog API-ja; GitHub objava izvornog koda i javni deployment su različite radnje.

## Obavezne remediation zaštite

- Lokalni HTTP režim je jedini podržan dok nema auth-a: loopback bind + early startup provera, bez izlaganja tunelom/proxy-jem. Ne uklanjaj zaštitu radi start-a.
- Test-only EnvironmentPostProcessor mora odbiti pogrešan datasource/Flyway/Hikari URL i nenamenski nalog pre bean/Flyway start-a. @BeforeEach provera nije dovoljna. Test user nema glavnu šemu.
- Test datumi dolaze iz persistentnog TestDates allocator-a, ne novog JVM counter-a. Bez brisanja test/business podataka ili spoljnog rollback omotača za concurrency.
- C07 dokaz traži opažen konkretan SELECT FOR UPDATE wait; signal pre poziva ili sleep nije dokaz. Metadata grant nedostaje → FAIL, nikada fallback.
- Frakcioni JSON integralni ulazi moraju dati400 bez upisa; potvrdi kroz auto-konfigurisan MVC mapper.
- Izvrši check_remediation.py i test_remediation_checks.py; full gate traži i imenovane scenarije. Ponovljivost se dokazuje repeat_verify.py, ne prebrojavanjem metoda.
- V1–V7 i mapping-fixed entiteti/engine su zaštićeni docs/REMEDIATION_BASELINE.json; buduća legitimna poslovna izmena zahteva obrazložen, pregledan baseline update, ne tiho prepisivanje migracije/testa.
