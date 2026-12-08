# Nezavisni pregled

Pregledaj finalni diff prema specifikaciji i AC, pa tek onda autorov rezime. Autorova samoprovera nije nezavisna evaluacija. Ovaj fajl je postupak za budućeg recenzenta; nezavisni poslovni review nije izvršen u harness fazi.

## Svaki inkrement

- [ ] Naveden zadatak/AC/BR i promenjeni javni ugovor; nema poslovnih zahteva izvedenih samo iz dnevnika.
- [ ] Promena zatvara stvaran use case bez simulacije, praznih placeholder-a ili nepotrebne nove infrastrukture.
- [ ] Controller ne pristupa persistenciji; DTO ne izlaže JPA model. Postojećih sedam ArchUnit pravila i novi annotated-controller guardrail prolaze; opravdan eventualni izuzetak.
- [ ] Pozitivni, granični i negativni testovi imaju nezavisno očekivanje, ne prepisuju izlaz implementacije. Nema oslabljenih/preskočenih starih testova.
- [ ] Testovi su stvarno izvršeni: komanda, exit code, counts, datum/okruženje i izveštaj. BLOCKED/SKIPPED nije PASS. Fast gate nije pun DB dokaz.
- [ ] V1–V4 i specifikacija nepromenjene; nove migracije prolaze od prazne baze, postojeći scenario se ne gubi. Nema destruktivnog Hibernate DDL-a.
- [ ] Greške ne otkrivaju SQL/stack trace/tajne; očekivani 400/404/409/503 i stabilni codes; 201 Location je upotrebljiv, 204 nema body.
- [ ] Dnevnik i AC razlikuju implementirano, verifikovano i preostalo; AI doprinos je konkretno naveden.

## Kritični pregled P1 — mreža

- [ ] PUT i publish zaključavaju isti RoadNetworkVersion pre status provere; sve child mutacije prate isti protokol.
- [ ] Duplikati, nepostojeće lokacije, krajevi van grafa, self-loop i numeričke granice se odbijaju pre DELETE-a.
- [ ] DELETE edges pre nodes, insert nodes pre edges; ne koriste se stare managed child instance posle bulk DELETE-a.
- [ ] Izazvana greška nakon prvog upisa/brisanja vraća ceo prethodni graf; provereno u novoj transakciji na MySQL.
- [ ] DEPOT se nalazi po kodu. Drugi postojeći depo se može naći u DRAFT-u, ali publish daje 409 DEPOT_MISMATCH. Prisustvo depoa u grafu je provereno.
- [ ] Objavljena verzija i snapshot svih čvorova ostaju nepromenljivi; GET prikazuje upisani graf. Nema izmišljenog zahteva da ceo graf mora biti povezan.
- [ ] Kontrolisana update/publish trka koristi nezavisne commit-e; rezultat je konzistentna objavljena verzija ili 409 kasnijeg PUT-a.

## Planiranje i izvršenje — primeniti kada nastanu

- [ ] Snapshot i persist imaju kratke transakcije u odvojenom beanu; proračun nije pod DB lockom; posle drugog locka OPEN+inputRevision se ponovo proveravaju.
- [ ] Day lock uvek pre child locka; reschedule oba dana rastuće; posle locka sveže stanje i očekivana verzija/izvorni dan, bez stale persistence-context/REPEATABLE_READ zamke.
- [ ] Confirm je sve-ili-ništa; dva predloga ne postaju aktivna; partial zahteva saglasnost, empty confirm odbijen. Stale i ABA regresije A01/A02 nisu preskočene.
- [ ] Nezavisni validator ponovo računa zbirove/validnost putanja iz sačuvanih podataka i odbija namerno pokvarene rezultate, bez oslanjanja na greedy raspoređivanje.
- [ ] Oracle §5.5 i mali Floyd–Warshall testovi potvrđuju metrike, smerove i rekonstruisane ivice; deterministički prioritet/tie-break, BigDecimal i serviceTime po stanici.
- [ ] Cancel/start, delivery i complete održavaju legalne statuse, verzije, revizije, idempotentnost i istorijske snapshot-e; CLOSED/DEFERRED i OPEN/READY prenos dokazani.
- [ ] Concurrency koristi stvarni MySQL, thread-ove, latch/barijeru i timeout; bez sleep-a ili spoljne testne rollback transakcije kao zamene za commit.

## Pre objave

- [ ] Sve relevantne AC stavke imaju dokaz; nedostajući v1 zahtevi jasno navedeni ako je isporučen manji inkrement. Nema oznake kompletnog MVP-a za CRUD osnovu.
- [ ] Fresh checkout i MySQL8.4 full gate; CI zaista izvršen. Zaštita grane, ako se koristi, postavljena odvojeno.
- [ ] Sadržaj i stvarna Git istorija pregledani za tajne; ZIP ne sadrži .env, .git, target, credentials ili privatne podatke.
- [ ] Pre javnog deploymenta role/401/403/HTTPS/CSRF odluka provereni; objava izvornog koda nije dokaz bezbednog runtime-a.
- [ ] README navodi sintetičku mrežu, heuristiku bez garancije optimuma, nedostatak kvarova/neuspešnih isporuka i samo stvarno izmerene performanse.

Rezultat recenzenta: **PRIHVAĆENO / IZMENE POTREBNE / BLOKIRANO**, lista nalaza sa fajlom i AC/BR, ozbiljnost i dokaz. Nerazrešen problem integriteta, konkurentnosti ili tajni blokira prihvatanje. U ovom isporučenom paketu poslovna prihvatljivost ostaje neproverena.

## Remediation — obavezno proveriti

- [ ] Loopback i unsafe override startup test; auth ostaje eksplicitno otvoren.
- [ ] Pogrešan test URL odbijen pre DataSource/Flyway i test nalog nema glavnu šemu.
- [ ] Dva full JVM run-a + izolovana klasa bez ručnog brisanja; persistentni datumi.
- [ ] Standardne MVC greške, pozitivni ID-jevi i frakcioni Long ulazi, bez upisa/leaka.
- [ ] C06 imenovane negativne/DB/istorijske scenarije stvarno izvršiti; broj testova nije dokaz.
- [ ] Konkretan MySQL SELECT FOR UPDATE wait i oba redosleda, bez spoljnog pre-lock maskiranja; unlocked mutant mora biti detektovan.
- [ ] V1–V7, mapping korekcije i ispravna poslovna logika očuvani; C08–C13/R02–R04 otvoreni.
