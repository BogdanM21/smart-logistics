> Aktuelni dokazni status: ranijih50/50 prijavio je korisnik za mapping-fixed input; remediation90/fast38 nije Java/MySQL izvršena ovde. C01 lokalni izuzetak je autorizovan od korisnika, AC-SEC-01 puna autorizacija i ostali izvorni kriterijumi ostaju nepromenjeni. Vidi REMEDIATION_REPORT.md i docs/AC_TEST_MATRIX.json.

# Kriterijumi prihvatanja

Autoritet: `SMART_LOGISTICS_SYSTEM_DESIGN_v1.1.md`. Brojevi § upućuju na nju. `I` = kod postoji; `P` = planirano; `V` = stvarno izvršena provera sa sačuvanim dokazom. Samo statički pregled nije funkcionalni V. Korisnik prijavljuje ranijih 14/14 lokalno; poslovna sesija ima 50 definisanih test metoda, ali Java/MySQL testova ovde izvršeno 0. Ispod navedeno I znači kod napisan, nikada runtime PASS; detalji IMPLEMENTATION_REPORT.

## Trenutna osnova i prvi inkrement

| ID / stanje | Merljivo očekivanje | Potreban dokaz |
|---|---|---|
| AC-BASE-01 I, V nedostaje ovde | JDK 21 + wrapper kompajliraju; svih 50 definisanih test metoda, uključujući originalnih 14, prolaze, bez failures/errors/skipped | `quality-gate.sh full`, Surefire XML, fresh MySQL migracije V1–V7 |
| AC-BASE-02 I, delimično testirano u izvoru | POST lokacije/vozila/nacrta 201 + Location koji daje 200; GET nepostojećeg 404; duplikat 409; invalid DTO 400 | Postojeći ApiRegressionTest pokriva osnovne pozitivne, duplicate location i stale vehicle slučajeve; dopuniti ostatak |
| AC-BASE-03 I | PUT vozila sa trenutnom verzijom menja podatke i vraća novu verziju; stara/izostavljena verzija 409/400; stvarna paralelna izmena nema lost update | Stale scenario već u ApiRegressionTest; novi MVC i MySQL concurrency test |
| AC-NET-01 I, runtime neizvršen | PUT DRAFT grafa 200 upisuje tačno zadate čvorove/ivice; GET detalja vraća stvarni graf uz postojeća metadata polja | MySQL API test sa ponovnim čitanjem posle commit-a |
| AC-NET-02 I, runtime neizvršen | Dupli/nepostojeći location, kraj van zadatih čvorova, self-loop, dupli usmereni par → 400; >1000 čvorova, >5000 ivica, distanceM izvan 1..10.000.000 ili durationS izvan 1..86.400 → 400 | MVC + service negativni testovi; stari graf ostaje nepromenjen |
| AC-NET-03 I, runtime neizvršen | Neuspeh posle DELETE ili dela INSERT-a vraća sve čvorove/ivice i DRAFT status | MySQL rollback test bez spoljne test transakcije; nova transakcija za završnu proveru |
| AC-NET-04 I, runtime neizvršen | Publish validne mreže 200, status PUBLISHED, snapshot koda/naziva svih čvorova popunjen i očuvan | MySQL test dve mreže sa istim sistemskim DEPOT (A03-R1) |
| AC-NET-05 I, runtime neizvršen | Publish sa drugim postojećim depoom 409 DEPOT_MISMATCH; depo izostavljen iz grafa ili drugi nevalidan graf 400; verzija ostaje DRAFT | BR02/16; negativni MySQL test bez promena. Status 400 za nedostajući čvor depoa je razrada §7.1, nije novi zahtev |
| AC-NET-06 I, runtime neizvršen | PUT objavljene mreže 409; paralelni PUT/publish koriste isti parent lock, pa ili publish vidi ceo novi graf ili kasniji PUT biva odbijen | Kontrolisani MySQL concurrency test; nema mešavine grafa/snapshot-a |
| AC-NET-07 I, runtime neizvršen | DEPOT je UNIQUE, nema API-ja za brisanje/deaktivaciju/promenu njegovog identiteta; ID se ne pretpostavlja | A03-R2 + pregled API-ja; publish nalaz po kodu DEPOT |

Nepovezan usmeren graf nije sam po sebi invalidan; F05 mora moći da obrazloži nedostupnu pošiljku. Ponovni publish nije preciziran specifikacijom: odabrati 200 bez promena ili 409 i dokumentovati/testirati odluku; nikada ponovo menjati snapshot.

## Poslovne invarijante v1 — budući release gate

Za BR01–BR17 kod je sada **I / runtime neizvršen**. Testovi su napisani za osnovni tok, engine, ključne negativne slučajeve, rollback i sedam konkurentnih scenarija; to ne znači da svaki granični slučaj ima dokaz. Svaka stavka i dalje zahteva lokalni pozitivan/negativan prolaz; postojanje testa bez izvršenja nije V.

| ID / BR / funkcija | Merljivo očekivanje i test |
|---|---|
| AC-01 BR01 F02/F03 | Težina/kapacitet 1..40.000.000 g, smena >0 do 57.600 s, nenegativne tarife do 1.000.000; serviceTime 0..3600 s. Granice i susedne nevažeće vrednosti; bez tihog overflow-a. |
| AC-02 BR02 F01/F03 | Destinacija je čvor mreže dana i nije depo. DB odbija cross-version krajeve, duple ivice, self-loop i nepozitivne metrike; API odbija nevalidan ulaz bez promene baze. |
| AC-03 BR03 F02/F03/F05 | Dan nastaje samo sa PUBLISHED mrežom i jedinstvenim datumom. Plan uzima samo READY pošiljke i enabled ponude istog dana; master izmene ne menjaju postojeći dnevni snapshot. |
| AC-04 BR04 F05 | Izlaz sadrži svaki ulazni shipmentId tačno jednom, bez viška: jednu dodelu ili deterministički razlog nedodeljivanja. Prazan ulaz i bez vozila daju validan DRAFT, ne HTTP grešku. |
| AC-05 BR05 F05 | Najviše jedna ruta po vozilu/ponudi u planu; zbir dodeljenih masa ≤ snapshot kapacitet. Tačna granica prolazi, +1 g ne prolazi; nema deljenja pošiljke. |
| AC-06 BR06 F04/F05 | Svaka ruta D→stanice→D; najviše jedna stanica po destinaciji/ruti; sve rekonstruisane ivice iz iste mreže, u ispravnom smeru. Nedostupan povratak daje razlog. Prolazak kroz čvor nije isporuka. |
| AC-07 BR07 F05 | Vožnja + broj stanica × serviceTime ≤ limit. Više pošiljaka na istoj stanici ne dodaje servisno vreme. Test na granici i +1 s. |
| AC-08 BR08 F06 | Dva predloga mogu postojati; dva konkurentna confirm-a istog dana daju jedan uspeh i jedan 409. U novoj transakciji tačno jedan activePlanId i jedan aktivan/završen plan. |
| AC-09 BR09 F06 | Greška usred confirm-a ostavlja dan OPEN, activePlanId null, sve ulazne statuse/verzije i inputRevision nepromenjene; nema delimične potvrde. |
| AC-10 BR10 F06 | Svaka promena ulaza invalidira prethodni DRAFT; persist posle promene revizije i confirm zastarelog predloga daju 409 bez upisa. Edit vs confirm i reschedule vs confirm održavaju ovo pravilo. |
| AC-11 BR11 F06 | SEALED dan odbija izmene ulaza. Cancel CONFIRMED pre prve start komande vraća ASSIGNED/DEFERRED u READY, otkazuje rute/plan, otvara dan i povećava reviziju; posle start-a cancel 409. Start vs cancel ne daje mešovito stanje. |
| AC-12 BR12 F07 | Deliver samo naredne PENDING stanice aktivne IN_PROGRESS rute; sve njene pošiljke prelaze u DELIVERED atomarno. Complete zahteva sve isporuke i eksplicitan povratak u depo. Poslednja ruta zatvara plan/dan. |
| AC-13 BR13 F09 | Promena master naziva/tarifa ili reschedule ne menja istorijske reference, iznose, putanje, parametre ni PlanShipment snapshot. Disabled dnevna ponuda referencirana predlogom se ne briše fizički. |
| AC-14 BR14 F05/F06 | Partial confirm bez acceptPartial=true → 409; sa saglasnošću nedodeljene postaju DEFERRED. Nula dodela uvek 409 pri potvrdi, dan ostaje OPEN. |
| AC-15 BR15 F08 | Samo OPEN/READY ili CLOSED/DEFERRED → strogo kasniji OPEN dan sa validnom destinacijom i <100 READY. Isti ID i istorija, READY, nova @Version, obe inputRevision +1. SEALED izvor i ostale kombinacije → 409 bez promena. |
| AC-16 BR16 F01 | AC-NET-04/05/07; sve objavljene mreže imaju isti ID sistemskog DEPOT u toj bazi. |
| AC-17 BR17 F03/F08 | Edit/cancel/reschedule bez version →400; reschedule bez expectedSourceDayId →400; stale →409 SHIPMENT_STALE; pogrešan izvor →409 SHIPMENT_SOURCE_CHANGED. Dva prenosa iste verzije: tačno jedan uspeva, samo njegove revizije rastu. |

## Algoritam i nezavisni oracles (§5, §9)

| ID / stanje | Očekivanje / dokaz |
|---|---|
| AC-ALG-01 I, runtime neizvršen | Dijkstra minimizuje (metri, sekunde), stabilan tie-break po ID-jevima; indirektan put, isti čvor=0, izolovan čvor, usmerenost, stale queue, rekonstrukcija. Mali slučajni grafovi sa fiksnim seed-om upoređeni sa testnim Floyd–Warshall oracle-om. |
| AC-ALG-02 I, runtime neizvršen | Greedy redosled HIGH>NORMAL>LOW, težina opadajuće, ID rastuće. Kandidati: zaokruženi delta trošak, delta metri, delta sekunde, vehicleId, insertion index. Ponovljeni isti snapshot daje isti rezultat i ne menja ulaz. |
| AC-ALG-03 I, runtime neizvršen | §5.5 fixture: V1 1.000.000 g / 28.000 m / 4560 s / 1280.00 RSD; V2 500.000 g / 16.000 m / 2520 s / 1360.00 RSD; ukupno 3 dodele, 44.000 m, 2640.00 RSD. Zasebno 1.100.000 g → EXCEEDS_ALL_VEHICLE_CAPACITIES, izolovan X → NO_ROUND_TRIP_PATH. |
| AC-ALG-04 I, runtime neizvršen | Razlozi po prioritetu: NO_AVAILABLE_VEHICLE, EXCEEDS_ALL_VEHICLE_CAPACITIES, NO_ROUND_TRIP_PATH, EXCEEDS_ALL_COMPATIBLE_ROUTE_LIMITS, NO_FEASIBLE_INSERTION. Nijedan nije dokaz globalne nemogućnosti izvan politike v1. |
| AC-ALG-05 I, runtime neizvršen | Odvojen validator odbija namerno pokvaren rezultat: izostavljen/dupliran shipment, pogrešnu stanicu/mrežu, lažne zbirove/putanju, prekoračen kapacitet/trajanje. Ne poziva greedy radi dokazivanja sopstvenog rezultata. |

## HTTP, operativa i isporuka (§7–9)

| ID / stanje | Očekivanje / dokaz |
|---|---|
| AC-API-01 pretežno I, runtime neizvršen | Svi relevantni endpoint-i §7; 201+upotrebljiv Location, 204 bez body-ja; 400/404/409/503 po ugovoru; ProblemDetail sa stabilnim code i fieldErrors za validaciju, bez SQL/stack trace/tajni. |
| AC-API-02 delom I | Liste: default page=0,size=20, max=100, stabilan sort+ID; filteri shipment-a i istorija planova rade nad stvarnom bazom. Vraćanje paginiranog DTO umesto postojećeg List ugovora dokumentovati i testirati. |
| AC-OPS-01 delom I | Pod day lockom ≤100 READY, ≤30 enabled vozila, ≤100 destinacija; mreža ≤1000 čvorova/5000 ivica; parametri po AC-01/NET-02. Bez neograničenih payload-a. |
| AC-OPS-02 I, runtime neizvršen | Confirm istog već aktivnog plana, delivery iste stanice i completion iste završene rute vraćaju postojeće stanje bez dodatnih upisa/verzija. Lock timeout/deadlock rollback i 503, bez lažnog uspeha. |
| AC-SEC-01 P | Pre javnog deploymenta ADMIN održava šifarnike i sve komande, DISPATCHER dane/pošiljke/planove, VIEWER samo čita. Bez auth 401, pogrešna uloga 403, negativni testovi svih grupa. Credentials spolja, hash za korisničke lozinke, HTTPS za transport. |
| AC-REL-01 P | Čist checkout + JDK21 + MySQL8.4 + env → full verify, fresh migracije, stvarni generate→confirm→deliver→complete i partial→reschedule; README precizno navodi ostvareno, nedostatke i AI doprinos. Git istorija zasebno pregledana pre objave. |
| AC-PERF-01 P | Ponovljiv mali/maksimalni fixture sa navedenim okruženjem, vremenima i SQL brojem; p95<2 s je cilj za merenje, nije već dokazan kriterijum. Ako cilj nije dostignut, dokumentovati rezultat i odluku. |

A01–A03 review regresije iz §9.1 se ne izostavljaju: A01-R1→AC-14/15, A01-R2→AC-15, A01-R3→AC-10; A02-R1/R2/R3→AC-17, A02-R4→AC-11/12/15/17; A03-R1/R2→AC-16/NET-07. F01–F10 su pokrivene gornjim grupama; harness nije potvrda kompletnog v1.

Master liste lokacija/vozila zadržavaju prethodni List ugovor radi kompatibilnosti; paginacija je implementirana za pošiljke i planove. HTTP body limit, security, SQL/performance merenja i lokalni release dokazi nisu završeni. Kriterijumi iz tabela nisu ublaženi.
