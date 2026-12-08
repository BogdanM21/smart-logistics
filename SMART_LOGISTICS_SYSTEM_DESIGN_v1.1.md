# Smart Logistics — System Design & Implementation Roadmap

**Verzija:** 1.1 — revidirani projektni predlog nakon nezavisnog review-a  
**Datum:** 26.11.2026.  
**Status:** korekcije A01–A04 ugrađene; spremno za ponovni statički review. Nije implementacija niti dokaz da sistem radi.  
**Namena:** referentni dokument za vođenje razvoja i pripremu Java/Spring Boot junior intervjua.

---

## Evidencija revizije 1.1

Osnova: dostavljeni nezavisni arhitektonski review v1.0 (A01–A04). Izvorni v1.0 ostaje neizmenjen.

| Nalaz | Korekcija | Sekcije |
|---|---|---|
| A01 | Prenos READY iz OPEN dana i DEFERRED iz CLOSED dana; zabrana prenosa iz SEALED dana | 2, 6, 7, 9, 10 |
| A02 | Očekivana verzija za sve korisničke komande nad postojećom pošiljkom; očekivani izvorni dan za reschedule | 4, 6, 7, 9 |
| A03 | Jedinstveni, nepromenljivi identitet sistemskog depoa; provera pri objavi | 1, 2, 4, 6, 7, 9, 10 |
| A04 | Mreža i objava pre operativnog dana i pošiljaka | 10 |

Regresioni scenariji su definisani u §9.1, ali još nisu izvršeni. Arhitektura, algoritmi i referentni proračun ostaju isti.

## 0. Sažetak odluke

Smart Logistics je aplikacija za planiranje i osnovno praćenje dnevne distribucije iz jednog depoa. Dispečer raspolaže pošiljkama, vozilima i mrežom putnih veza. Sistem generiše predlog rasporeda pošiljaka i ruta, proverava ograničenja, obrazlaže neraspoređene pošiljke i omogućava atomarnu potvrdu plana, izvršenje i završetak isporuka.

To je ograničena varijanta capacitated vehicle routing problema (CVRP), sa heterogenim voznim parkom, fiksnim i kilometarskim troškovima, prioritetom pošiljaka i maksimalnim trajanjem rute. Nije kompletan transport management system (TMS), navigacioni sistem ili garantovano optimalan solver.

**Tri poslovna stuba:**

1. Planiranje: da li i kako isporučiti pošiljke raspoloživim vozilima?
2. Integritet: kako sprečiti nevažeći, zastareo ili dvostruko potvrđen plan?
3. Izvršenje: šta je planirano, šta je isporučeno i šta ostaje za naredni dan?

**Tehnički cilj:** samostalno razviti Spring Boot backend u kome su IoC/DI, MVC, JPA, transakcije, validacija, greške i testiranje opravdani konkretnim use case-ovima. Algoritamsko jezgro je obična Java i ne zavisi od Springa.

## 1. Obim proizvoda i pretpostavke

### 1.1. Korisnici i scenario

Dispečer unosi pošiljke za određeni dan, registruje raspoloživa vozila i njihove parametre za taj dan, bira objavljenu mrežu puteva, generiše plan, pregleda rezultat, potvrđuje ga i beleži izvršenje. Administrator održava šifarnike i mrežu; korisnik sa pravom čitanja može videti operativne podatke. U prvoj lokalnoj iteraciji korisnici nisu još implementirani; autorizacija postaje uslov za javnu isporuku.

Jedna kompanija, jedan depo, dnevni plan u lokalnom operativnom kalendaru (Europe/Belgrade kao konfigurabilna poslovna zona). Identitet tog jedinog depoa je stabilan za celu instalaciju (videti §4); svaka objavljena mreža mora koristiti isti depo. Vozila kreću iz depoa i vraćaju se u njega. Dnevni planovi predstavljaju odvojene operativne prozore; u v1 ne garantujemo fizičku raspoloživost vozila između različitih dana ako prethodna ruta kasni. Evidencija izvršenja je ručna i nije GPS potvrda. Pošiljke su već spremne u depou, bez preuzimanja na drugim lokacijama. Destinacija je čvor mreže. Pošiljka je nedeljiva, ali više pošiljaka može ići na istu destinaciju, čak i različitim vozilima.

### 1.2. Obavezni funkcionalni obim (v1)

| ID | Funkcionalnost | Poslovni razlog |
|---|---|---|
| F01 | Registracija lokacija, mreža puteva i objava verzije | Plan mora koristiti konzistentnu mrežu |
| F02 | Vozila i dnevna raspoloživost | Kapaciteti i tarife se razlikuju |
| F03 | Kreiranje, izmena, otkazivanje pošiljaka dok je dan otvoren | Ulaz u planiranje |
| F04 | Najkraći put između relevantnih lokacija | Pouzdana mrežna udaljenost i putanja |
| F05 | Generisanje predloga plana i pregled neraspoređenih pošiljaka | Operativna odluka, ne samo CRUD |
| F06 | Potvrda i otkazivanje neizvršenog plana | Sprečavanje duplih rezervacija i zastarelih predloga |
| F07 | Pokretanje rute, potvrda isporuke po stanici, završetak plana | Praćenje stvarnog poslovnog toka |
| F08 | Odlaganje i ponovno planiranje neisporučenih pošiljaka | Nijedna pošiljka ne sme nestati iz evidencije |
| F09 | Filteri, paginacija, zbirni pregled i istorija planova | Operativna preglednost |
| F10 | Autorizacija, testovi, konfiguracija, reproducibilan build | Bezbednost i održavanje |

### 1.3. Namerno van obima

Nema GPS-a uživo, realnog saobraćaja, automatskog geokodiranja, međunarodnih propisa, tahografa, više depoa, kompleksnih vremenskih prozora, hlađenog/opasnog tereta, preuzimanja i povrata robe, deljenja jedne pošiljke, naplate, fakturisanja, mikroservisa, Kafka/Redis infrastrukture ili AI predviđanja. Vozači se u v1 ne modeluju kao poseban entitet: dnevna raspoloživost vozila znači da je operativno spremno, uključujući obezbeđenog vozača. Zasebna evidencija vozača i smena je legitimna kasnija ekstenzija, ne lažna relacija radi JPA vežbe.

Početna mreža je sintetička. Nazivi stvarnih gradova mogu se koristiti kao oznake, ali udaljenosti nisu stvarne navigacione informacije. Za stvarnu primenu neophodni su verifikovani podaci, odgovarajuća ograničenja i dodatno operativno testiranje.

## 2. Poslovni model i pravila

### 2.1. Osnovni pojmovi

- **Location:** stabilan identitet lokacije, kod i naziv.
- **RoadNetworkVersion:** skup čvorova i usmerenih veza, nepromenljiv nakon objave. Sadrži tačno jedan depo; svaka objavljena verzija mora koristiti sistemski depo, čiji identitet nije izbor dispečera.
- **RoadEdge:** usmerena veza od čvora A ka B, dužina u metrima i procenjeno trajanje u sekundama. Povratni smer je zasebna veza.
- **Vehicle:** registarska oznaka, nominalni kapacitet, tarifa i aktivnost.
- **PlanningDay:** jedinstven poslovni datum, fiksirana verzija mreže, revizija ulaza, stanje.
- **VehicleAvailability:** vozilo raspoloživo tog dana, sa snapshotom kapaciteta, tarifa i maksimalnog trajanja rute.
- **Shipment:** jedna nedeljiva pošiljka, referenca, destinacija, masa, prioritet, datum planiranja i stanje.
- **TransportPlan:** verzionisan predlog ili potvrđen plan za jedan dan; čuva reviziju ulaza, verziju algoritma i parametre.
- **Route:** ruta jednog vozila u planu, od depoa do depoa.
- **RouteStop:** redosled stanica isporuke; prolazak kroz čvor na putanji nije automatski isporuka.
- **PlanShipment:** istorijski zapis ishoda pošiljke u planu, sa vezom ka stanici ili razlogom neraspoređivanja i snapshotom relevantnog ulaza.
- **RouteLeg:** izračunati segment između dve uzastopne stanice (uključujući depo), sa izabranom putanjom.

### 2.2. Invarijante (obavezne u svakoj potvrdi plana)

| ID | Pravilo |
|---|---|
| BR01 | Masa pošiljke i kapacitet vozila su strogo pozitivni; trajanje smene je pozitivno; tarife nisu negativne. |
| BR02 | Destinacija pripada mreži dana i nije depo; ivice imaju postojeće krajeve, različite čvorove, pozitivnu dužinu i trajanje. |
| BR03 | Plan koristi samo READY pošiljke i dnevno raspoloživa vozila sa istog poslovnog datuma. |
| BR04 | Svaka ulazna pošiljka dobija tačno jedan ishod: dodeljena jednoj ruti/stanici ili nedodeljena sa razlogom. |
| BR05 | Vozilo ima najviše jednu rutu po planu; zbir mase dodeljenih pošiljaka ne prelazi kapacitet. Nema novih utovara tokom rute. |
| BR06 | Ruta počinje i završava se u depou; svi segmenti su dostupni u istoj verziji mreže. Na jednoj ruti postoji najviše jedna stanica za jednu destinaciju. |
| BR07 | Zbir trajanja vožnje i vremena obrade stanica ne prelazi dnevni limit vozila. |
| BR08 | Najviše jedan potvrđen/izvršavan/završen plan po danu; ostali su samo predlozi ili istorija. |
| BR09 | Potvrda plana je atomarna; ili su svi relevantni statusi i plan upisani, ili nijedan. |
| BR10 | Ako se ulaz promeni nakon generisanja predloga, predlog se ne može potvrditi. |
| BR11 | Posle potvrde nema izmena planiranih pošiljaka, mreže ili dnevnih vozila. Otkazivanje je moguće samo pre početka bilo koje rute. |
| BR12 | Isporuka je moguća samo u aktivnoj ruti i za narednu neisporučenu stanicu. Završetak zahteva sve isporuke i eksplicitnu potvrdu povratka u depo. |
| BR13 | Istorijski planovi i njihovi izračunati rezultati ne menjaju se zbog kasnije izmene šifarnika ili tarifa. |
| BR14 | Plan sa nedodeljenim pošiljkama može se potvrditi samo uz eksplicitno prihvatanje delimičnog rezultata. Plan bez ijedne dodeljene pošiljke ne može se potvrditi. |
| BR15 | Prenos pošiljke na kasniji OPEN dan dozvoljen je iz OPEN dana za READY ili iz CLOSED dana za DEFERRED. Iz SEALED dana nije dozvoljen. Identitet i istorija se čuvaju; destinacija mora biti validna u ciljnoj mreži i ciljni dan mora imati mesta prema §8.1. |
| BR16 | Svaka objavljena mreža ima isti sistemski depotLocationId; taj identitet se ne može menjati kroz API. |
| BR17 | Izmena, cancel i reschedule postojeće pošiljke zahtevaju očekivanu verziju; reschedule dodatno zahteva očekivani izvorni dan. Neslaganje daje 409 bez poslovnog upisa. |

### 2.3. Statusi i dozvoljeni prelazi

```mermaid
stateDiagram-v2
    [*] --> READY
    READY --> ASSIGNED: potvrda plana
    READY --> DEFERRED: potvrda delimičnog plana
    READY --> CANCELLED: otkazivanje u otvorenom danu
    READY --> READY: prenos na kasniji OPEN dan
    ASSIGNED --> READY: otkazivanje plana pre početka
    DEFERRED --> READY: otkazivanje plana / prenos na novi dan
    ASSIGNED --> DELIVERED: potvrda stanice
```

- Dan: `OPEN → SEALED` pri potvrdi; `SEALED → OPEN` samo pri otkazivanju pre izvršenja; `SEALED → CLOSED` kad su sve rute završene. Zatvoren dan nema novi plan. Otvoren dan bez isporuka može ostati otvoren (posebno administrativno zatvaranje praznog dana nije u v1).
- Plan: `DRAFT → CONFIRMED → IN_PROGRESS → COMPLETED`; `DRAFT → CANCELLED` ako se odbaci; `CONFIRMED → CANCELLED` samo pre početka. `DRAFT` je efektivno zastareo kad mu se revizija ne poklapa; nije potreban poseban trajni status STALE. Drugi predlozi postaju nepodobni za potvrdu čim je dan zatvoren za planiranje.
- Ruta: `PLANNED → IN_PROGRESS → COMPLETED`. Otkazivanje potvrđenog plana pre početka prebacuje sve njegove PLANNED rute u `CANCELLED`. Rute predloga nisu izvršive, bez obzira na status PLANNED.
- Stanica: `PENDING → DELIVERED` atomarno sa statusima svih njenih pošiljaka. Potvrda povratka je komanda završetka rute, nije stanica isporuke.
- Prenos (reschedule) menja planningDay, zadržava identitet pošiljke i postavlja READY. Istorijski PlanShipment čuva stari ulaz i ishod. OPEN dan iz kojeg su prenete sve pošiljke ostaje OPEN; nije potrebno veštački potvrđivati prazan plan niti ga zatvoriti. Oba dana dobijaju novu inputRevision, čak i ako je status pošiljke ostao READY.

| Izvorni dan | Stanje pošiljke | Prenos |
|---|---|---|
| OPEN | READY | Dozvoljen |
| CLOSED | DEFERRED | Dozvoljen |
| SEALED | bilo koje | Zabranjen |
| Ostale kombinacije | — | Zabranjen |

Ciljni dan mora biti OPEN, sa strogo kasnijim poslovnim datumom; destinacija mora biti čvor njegove mreže i ne sme biti depo; limit broja READY pošiljaka se proverava pod lockom. Ako nema vozila ili nijedne izvodljive dodele, READY pošiljke mogu se preneti bez potvrde praznog plana. Otkazivanje pošiljke je i dalje dozvoljeno samo za READY u OPEN danu.

V1 ne podržava neuspelu pojedinačnu isporuku u aktivnoj ruti, kvar vozila ili vanredno preplaniranje. To je stvarno ograničenje, ne greška koju prikrivamo. Kasnije se uvodi FAILED_ATTEMPT/RETURNED i postupak oporavka; pre realne operativne upotrebe ovo je bitan zahtev.

## 3. Arhitektura i odgovornosti

```mermaid
flowchart TD
    Client[Postman / budući Angular] --> API[Spring MVC REST API]
    API --> Service[Aplikativni servisi / use case-ovi]
    Service --> Domain[Poslovna pravila i statusi]
    Service --> Engine[Čisto Java algoritamsko jezgro]
    Engine --> Graph[Dijkstra / shortest path matrix]
    Engine --> Allocation[Greedy insertion / opciono 2-opt]
    Service --> Repo[Spring Data JPA repositories]
    Repo --> DB[(MySQL)]
    Security[Spring Security filter chain] -. pre MVC .-> API
    Config[Spring Boot konfiguracija] -.-> Service
```

Jedna deploy jedinica, jedna baza i lokalne transakcije. Modularnost preko paketa po poslovnoj funkciji; ne uvodimo Maven multi-module build u v1. Spring MVC, ne WebFlux. Ne uvodimo poseban interfejs za svaku klasu: apstrakcija postoji gde ima stvarni razlog (algoritamska strategija i Spring Data repository).

Predložena struktura (razvija se postepeno, ne generiše se prazna unapred):

```text
com.smartlogistics
  SmartLogisticsApplication
  network/       controller, service, entity, repository, dto
  fleet/         controller, service, entity, repository, dto
  shipment/      controller, service, entity, repository, dto
  planning/      day, plan, route, stop, use cases, persistence, dto
    engine/      plain Java models, graph, shortestpath, allocation, cost
  common/        errors, shared validation/time helpers (samo po potrebi)
  config/        konfiguracione klase
  security/      autentikacija/autorizacija (kasnija faza)
```

- Controller: HTTP, DTO binding, Bean Validation i statusi; bez algoritama i direktnih upisa.
- Service/use case: transakcione granice, poslovne provere, učitavanje podataka, mapiranje i koordinacija. Ne drži promenljivo stanje pojedinačnog zahteva u singleton beanu.
- Entity/domain: stanje i dozvoljene promene; JPA model ne izlazi iz REST sloja. Nema duplog domain i persistence modela za svaku CRUD klasu. Engine ima poseban immutable model jer ne sme zavisiti od JPA proxy-ja ili lazy kolekcija.
- Repository: persistencija i namerni upiti. Bez poslovnog odlučivanja u controlleru ili SQL-u kada pripada servisu.
- Engine: deterministički proračun iz snapshot-a, bez Spring/JPA/HTTP anotacija i sporednih efekata. Može se registrovati kroz `@Bean` u konfiguraciji. Prirodno mesto za `PlanningStrategy` ako zaista postoji druga strategija ili odvojeni baseline.

## 4. Relacioni model

```mermaid
erDiagram
    LOCATION ||--o{ NETWORK_NODE : appears_in
    LOCATION ||--o{ ROAD_NETWORK_VERSION : depot
    ROAD_NETWORK_VERSION ||--o{ NETWORK_NODE : contains
    ROAD_NETWORK_VERSION ||--o{ ROAD_EDGE : contains
    ROAD_NETWORK_VERSION ||--o{ PLANNING_DAY : used_by
    PLANNING_DAY ||--o{ VEHICLE_AVAILABILITY : has
    VEHICLE ||--o{ VEHICLE_AVAILABILITY : offered
    PLANNING_DAY ||--o{ SHIPMENT : schedules
    LOCATION ||--o{ SHIPMENT : destination
    PLANNING_DAY ||--o{ TRANSPORT_PLAN : proposals
    TRANSPORT_PLAN ||--o{ ROUTE : contains
    VEHICLE_AVAILABILITY ||--o{ ROUTE : uses
    ROUTE ||--o{ ROUTE_STOP : visits
    ROUTE ||--o{ ROUTE_LEG : travels
    TRANSPORT_PLAN ||--o{ PLAN_SHIPMENT : records
    SHIPMENT ||--o{ PLAN_SHIPMENT : history
    ROUTE_STOP o|--o{ PLAN_SHIPMENT : assigned_at
```

Dijagram je logički, ne SQL DDL. Posebno: ROAD_EDGE ima dva FK ka NETWORK_NODE; ROUTE_STOP pokazuje na lokaciju u mreži dana; ROUTE_LEG ima uređenu listu ivica. Tabele i FK se uvode kada odgovarajući use case nastane.

| Tabela | Ključni atributi i ograničenja |
|---|---|
| location | id, code UNIQUE, name, active; kod stabilan |
| road_network_version | id, status DRAFT/PUBLISHED, depotLocationId (FK location), createdAt; objavljena verzija nepromenljiva; pri objavi depotLocationId mora biti sistemski depo |
| network_node | id, networkVersionId, locationId, UNIQUE(version, location); snapshot koda/naziva po objavi |
| road_edge | id, networkVersionId, fromNodeId, toNodeId, distanceM, durationS; UNIQUE(version, from, to) u v1; oba čvora iste verzije |
| vehicle | id, registration UNIQUE, capacityG, fixedCost, costPerKm, active, version |
| planning_day | id, serviceDate UNIQUE, networkVersionId, state, inputRevision, activePlanId nullable; FK ka planu iz istog dana |
| vehicle_availability | id, dayId, vehicleId, snapshot registration, capacityG, fixedCost, costPerKm, maxRouteDurationS, enabled; UNIQUE(day, vehicle) |
| shipment | id, reference UNIQUE, dayId, destinationLocationId, weightG, priority, status, version, createdAt |
| transport_plan | id, dayId, networkVersionId, inputRevision, algorithmVersion, serviceTimeS, status, createdAt, confirmedAt, confirmedBy; zbirni izračunati rezultati |
| route | id, planId, availabilityId, status, snapshot registracije i parametara vozila, totals; UNIQUE(plan, availability) |
| route_stop | id, routeId, locationId, sequence, deliveredAt; UNIQUE(route, sequence), UNIQUE(route, location) |
| route_leg | id, routeId, sequence, fromNodeId, toNodeId, distanceM, durationS; UNIQUE(route, sequence) |
| route_leg_edge | legId, edgeSequence, edgeId; PK(legId, edgeSequence); čuva punu putanju |
| plan_shipment | id, planId, shipmentId, stopId nullable, outcome, reason nullable, snapshot reference/dest/weight/priority; UNIQUE(plan, shipment) |
| app_user | id, username UNIQUE, passwordHash, role, enabled; tek u security fazi |

Dodatne odluke:

- `BIGINT` grami/metri/sekunde; strogo ograničiti maksimalne vrednosti na ulazu, koristiti checked arithmetic za zbir gde postoji rizik overflow-a. DTO može prihvatiti kg/km i konvertovati bez tihog zaokruživanja; u v1 je jednostavnije izložiti grame/metre/sekunde.
- Tarife i rezultat `BigDecimal` / MySQL `DECIMAL(19,2)` za fiksni trošak i konačne iznose, `DECIMAL(19,4)` za tarifu po km. Jedna valuta RSD, bez konverzije. API jasno navodi valutu i jedinice. `LocalDate` za poslovni dan, `Instant` za događaje (UTC), trajanja relativna u sekundama.
- Enumi kao STRING. `@ManyToOne` owning side gde je FK. Kolekcije samo kada postoji use case; podrazumevano ne fetchovati širok graf. `cascade` samo za vlasničke child redove, nikada REMOVE nad deljenim vozilom/lokacijom. Objava mreže proverava konzistentnost, prisustvo depoa i jednakost sa sistemskim depotLocationId (BR16).
- Sistemski depo: Flyway inicijalno upisuje jednu Location sa rezervisanim stabilnim kodom `DEPOT`. Njegov ID se dobija iz tog reda, ne iz promenljivog profila ili request-a. Kod je UNIQUE i nepromenljiv; ovaj red se ne može brisati, deaktivirati niti zameniti kroz API. Ne uvodimo novu tabelu ili entitet depoa. Svi profili koriste isti princip inicijalizacije (identitet je lokalni za bazu). DRAFT mreža sa drugim postojećim depotLocationId ne može biti objavljena, čak i ako je graf inače ispravan. Provera u servisu je obavezna; FK sam ne garantuje BR16.
- `Shipment.version` je JPA `@Version`: svaka uspešna stvarna promena pošiljke (uključujući dayId i status pri potvrdi/otkazivanju plana i isporuci) povećava verziju pri flush/commit-u. Ne menjati je ručno; bez bulk JPQL/SQL izmena koje zaobilaze version mehanizam. No-op bez promene ne mora povećati verziju. DTO koji vraća pošiljku posle promene mora sadržati novu verziju (flush pre mapiranja ako je potrebno).
- Određene složene invarijante (isti dan/planska pripadnost) proveravaju se u servisu i testovima; gde je jednostavno, koristiti composite FK ili CHECK. Ne tvrditi da jedan FK štiti celu poslovnu operaciju.
- Indeksi za `shipment(day_id,status,priority,id)`, `transport_plan(day_id,created_at,id)`, FK i jedinstvene kombinacije. Dodatni indeksi prema stvarnim upitima i EXPLAIN, ne naslepo.
- Nema hard delete istorijskih podataka. Deaktivacija master vozila utiče na buduće dnevne ponude; postojeća ponuda dana je eksplicitni snapshot i mora se izmeniti/ukloniti kroz dan ako je vozilo postalo nedostupno. Uklanjanje ponude koju referencira DRAFT plan nije fizičko brisanje: zadržati red sa `enabled=false` ili koristiti nepromenljive revizije; biramo `enabled=false`, uz povećanje inputRevision. Snapshot planova ostaje validan za istorijski prikaz.
- Flyway migracije od prve baze; Hibernate `ddl-auto=validate` za stvarne profile; bez destruktivnog auto DDL. Isključiti Open Session in View i namerno učitavati podatke za DTO u odgovarajućoj granici.

## 5. Algoritamski dizajn

### 5.1. Formalni problem i cilj

Ulaz: graf G=(V,E), depo d, skup READY pošiljaka (destinacija, težina, prioritet), dnevna vozila (kapacitet, fiksna i kilometarska tarifa, limit trajanja), vreme obrade stanice i verzija strategije. Izlaz: skup izvodljivih ruta i skup neraspoređenih pošiljaka sa razlozima.

Poslovna preferencija: prvo pokušavati isporuku prioritetnijih pošiljaka; za svaku pošiljku izabrati najjeftinije izvodljivo umetanje u trenutno stanje plana. Cilj je visok nivo isporuke i razuman trošak, ali greedy ne garantuje maksimalan broj isporuka, globalni minimum troška, niti matematički optimalan prioritetni raspored. Ne optimizujemo zauzetost kapaciteta kao posebnu funkciju jer bi to moglo povećati trošak.

`routeCost = fixedCost + distanceM / 1000 × costPerKm`, zaokruženo na 2 decimale HALF_UP na nivou kompletne rute. Prazna ruta ne postoji i ima cenu 0. Ukupni trošak je zbir cena ruta. `routeDuration = sum(leg.durationS) + broj_stanica × serviceTimeS`. Model servisnog vremena je fiksan po stanici, ne po pošiljci. Trošak je procena, ne obračun stvarno potrošenog goriva.

### 5.2. Dijkstra (mrežni nivo)

Za depo i svaku jedinstvenu destinaciju izračunati najkraće puteve do svih ostalih relevantnih čvorova. Usmerena adjacency lista, `PriorityQueue`, distance map i predecessor map. Minimizuje se dužina u metrima, a kod iste dužine trajanje; preostala izjednačenja razrešiti stabilnim redosledom ID-jeva. Svi metri i trajanja su pozitivni; nedostupan put eksplicitno nema rezultat (nije nula i nije beskonačnost koja se sabira).

Koristiti standardni Dijkstra sa leksikografskim ključem (distance, duration), preskakanjem zastarelih queue entries i stabilnim obilaskom suseda. Kod identičnih ključeva zadržati prvi deterministički pronađen put. Rekonstruisati ivice preko predecessor-a. Vraća i ukupne metre i trajanje iz ISTIH ivica. Ne mešati najkraći put sa najbržim putem. Ovim izborom moguće je odbiti rutu iako postoji duži, brži put; to je poznato ograničenje v1, a ne dokaz nemogućnosti u stvarnom svetu.

Za K relevantnih čvorova i adjacency listu, lazy priority queue Dijkstra približno O(K × (V+E) log(V+E)); za jednostavan graf to se često piše O(K × (V+E) log V). Matrica O(K²) za metrike; predecessor strukture O(KV) ako se zadrže za kasniju rekonstrukciju. Ne skladištiti sve putanje za sve parove unapred ako nije potrebno. Nema eksternog routing API-ja u osnovnom projektu.

### 5.3. Greedy insertion (planiranje flote)

1. Sortirati pošiljke po prioritetu HIGH > NORMAL > LOW, zatim težini opadajuće, zatim ID rastuće. Veće pošiljke ranije unutar prioriteta je heuristika, ne obećanje optimalnosti.
2. Za svaku pošiljku ispitati svako dnevno vozilo, uključujući vozila bez rute.
3. Ako je destinacija već stanica na ruti, pokušati dodavanje toj stanici bez novog putnog segmenta ili dodatnog vremena stanice; proveriti kapacitet. Inače ispitati sve pozicije umetanja između depoa i stanica (uključujući krajeve).
4. Svakog kandidata proveriti: kapacitet, dostupnost svih novih segmenata, maksimalno trajanje, nepostojanje duple stanice. Prazna ruta zahteva odlazak i povratak. Za svaku rutu koristi se unapred izračunata matrica.
5. Rangirati izvodljive kandidate po najmanjem povećanju zaokruženog ukupnog troška; zatim dodatnim metrima, dodatnom trajanju, ID vozila i poziciji umetanja. Izbor mora biti ponovljiv.
6. Primeni najbolji kandidat u radni plan ili evidentiraj razlog nedodeljivanja. Nastavi i nakon neuspeha jedne pošiljke.
7. Nezavisni validator proverava ceo rezultat pre perzistencije. Vraćaju se zbirni trošak, kilometraža, trajanje po ruti, iskorišćenost vozila i neraspoređene pošiljke.

Sa održavanim kumulativnim metrikama delta umetanja se računa u O(1) po poziciji; za N pošiljaka i M vozila najgori broj ispitivanja O(N(M+N)) jer ukupno ima najviše N postojećih stanica i M ruta. Jednostavnija početna implementacija može ponovo računati celu rutu i imati veću složenost; ne tvrditi optimizovanu složenost dok se stvarno ne implementira. Rekonstrukcija i perzistencija putanja dodatno koštaju.

Razlozi neraspoređivanja (deterministički prioritet): `NO_AVAILABLE_VEHICLE`, `EXCEEDS_ALL_VEHICLE_CAPACITIES`, `NO_ROUND_TRIP_PATH`, `EXCEEDS_ALL_COMPATIBLE_ROUTE_LIMITS` (nakon neuspeha svih umetanja, ni samostalna ruta preko izabrane shortest-path politike ne staje ni u jedno kompatibilno vozilo; nije dokaz da drugačiji redosled stanica ne bi pomogao), `NO_FEASIBLE_INSERTION`. Poslednji znači da ova heuristika nije pronašla umetanje u trenutno stanje, ne da rešenje matematički ne postoji. Za neispravan ulaz vratiti poslovnu grešku, ne razlog nedodeljivanja. Zadržati detalje kandidata samo ako su korisni za dijagnostiku, ne masivne logove.

### 5.4. Opciono poboljšanje (posle stabilnog greedy plana)

2-opt menja redosled stanica unutar jedne rute. Na usmerenoj mreži obrtanje podsekvence menja i unutrašnje usmerene segmente: ne koristiti delta formulu simetričnog TSP-a bez provere. Ponovo izračunati relevantne metrike i prihvatiti samo izvodljiv rezultat sa strogo manjim ukupnim troškom (ili jednakim troškom i kraćom udaljenošću). Ograničiti broj prolaza i koristiti deterministički redosled. Ne menja raspodelu između vozila i ne rešava globalni optimum. Uvesti samo ako testovi/benchmark pokažu korist. OR-Tools može kasnije biti nezavisni benchmark, ne zamena za sopstveno učenje.

### 5.5. Referentni scenario (ručno izračunat oracle)

Sintetički dvosmerni graf (svaka veza je par usmerenih ivica): D–A 10 km, A–B 4 km, D–B 20 km, D–C 8 km, B–C 6 km. Svaki km traje 120 s, obrada stanice 600 s. D je depo. Najkraći D→B je 14 km preko A ili C. Uz opisani Dijkstra, C se obrađuje pre A (8 km naspram 10 km), pa se B najpre otkriva preko C i jednaki kandidat preko A ga ne menja. Oracle proverava metriku i validnost rekonstruisane putanje, uz poseban test determinističkog tie-breaka.

| Vozilo | Kapacitet | Fiksni RSD | RSD/km | Limit |
|---|---:|---:|---:|---:|
| V1 | 1000 kg | 1000 | 10 | 8 h |
| V2 | 600 kg | 1200 | 10 | 8 h |

Pošiljke S1: A 600 kg HIGH; S2: B 400 kg NORMAL; S3: C 500 kg LOW. S1 ide u V1 (1200 RSD naspram 1400). S2 se dodaje V1 za 80 RSD dodatnog troška. S3 ne staje u V1, ide u V2. Za jednake umetanja u V1, ranija pozicija može dati D–B–A–D umesto D–A–B–D; obe su ispravne uz definisani tie-break.

Očekivanje: V1 1000 kg, 28 km, 76 min, 1280 RSD; V2 500 kg, 16 km, 42 min, 1360 RSD. Ukupno 3 dodeljene pošiljke u predlogu (još nisu fizički isporučene), 44 km, 2640 RSD; 0 nedodeljenih. Iskorišćenost 100% i približno 83,33%. Dodavanje pošiljke 1100 kg daje `EXCEEDS_ALL_VEHICLE_CAPACITIES`. Dodavanje izolovanog čvora X sa pošiljkom 100 kg daje `NO_ROUND_TRIP_PATH` ako postoje vozila. Ovo su očekivanja za buduće automatske testove, nisu izvršeni rezultati.

## 6. Use case-ovi, transakcije i konkurentnost

### 6.1. Generisanje predloga

```mermaid
sequenceDiagram
    participant C as Controller
    participant S as PlanningService
    participant T as PlanningDataService
    participant DB as MySQL
    participant E as Java engine
    C->>S: generate(dayId)
    S->>T: loadSnapshot(dayId)
    T->>DB: lock day, read inputs + revision
    DB-->>T: consistent snapshot
    T-->>S: immutable snapshot, transaction ends
    S->>E: generate + validate
    E-->>S: proposed routes and outcomes
    S->>T: persistDraft(snapshotRevision, result)
    T->>DB: lock day, compare revision and OPEN state
    T->>DB: persist whole draft atomically
    T-->>S: saved draft DTO
    S-->>C: 201 Created
```

- `PlanningService` je orkestrator bez dugotrajne transakcije. Posebni Spring bean `PlanningDataService` ima javne transakcione metode za snapshot i perzistenciju; time izbegavamo self-invocation problem i držanje DB locka tokom proračuna.
- Učitavanje: zaključati red dana (`PESSIMISTIC_WRITE`, SQL SELECT FOR UPDATE koncept), proveriti OPEN, učitati aktivne dnevne ponude i READY pošiljke, pretvoriti ih u immutable modele; transakcija se završava pre poziva engine-a. Zaključavanje je kratko i postoji zato što sve izmene ulaza moraju poštovati isti protokol.
- Čitanja ulaza moraju koristiti podatke nastale nakon sticanja locka; izbegavati prethodne non-locking upite koji bi uspostavili stariji InnoDB snapshot. Koristiti eksplicitno READ_COMMITTED za ove use case-ove ili demonstrirati korektnost izabrane izolacije integracionim testom. Objavljena mreža je nepromenljiva i može se učitati izvan zaključavanja uz fiksni versionId.
- Perzistencija: ponovo zaključati dan, proveriti OPEN i istu inputRevision; ako je promenjena, vratiti 409 bez upisa predloga. Ako nije, upisati plan, rute, stanice, legove i ishode u jednoj transakciji. Generisanje predloga ne rezerviše vozila niti menja status pošiljaka. Više DRAFT predloga istog dana je dozvoljeno.
- Učitati DTO unutar transakcije, ne oslanjati se na Open Session in View.

### 6.2. Potvrda plana — najvažnija transakciona operacija

1. Zaključati PlanningDay. Za planId prvo utvrditi dayId van kritične sekcije, zatim nakon zaključavanja ponovo pročitati i proveriti pripadnost/stanje. Nikada ne zaključavati prvo plan a zatim dan.
2. Proveriti OPEN, `activePlanId == null`, plan DRAFT i jednaku reviziju, mrežu i validnost ulaza. Proveriti saglasnost za delimičan plan.
3. Validator ponovo proverava konzistentnost perzistiranih rezultata sa aktuelnim snapshotom, kapacitet, putanje, trošak, trajanje, potpunost i jedinstvenost raspodele. Ne pokreće ponovo greedy optimizaciju. Proverava i da su svi dodeljeni legovi validne putanje u mreži; za garanciju najkraće putanje oslanja se na testirani engine i nepromenljiv sačuvani rezultat, ne na podatke koje je klijent mogao da menja.
4. Dodeljene pošiljke prebaciti READY→ASSIGNED, nedodeljene READY→DEFERRED. Postaviti plan CONFIRMED, dan SEALED, activePlanId i audit podatke; povećati inputRevision. Sve u jednoj `@Transactional` servisnoj operaciji. Planova revizija ostaje originalna i služi istoriji; proverava se samo pri potvrdi.
5. Commit. Izuzetak pre commit-a ostavlja dan OPEN i pošiljke READY. Koristiti unchecked poslovne izuzetke ili eksplicitno rollback pravilo; ne gutati izuzetke u transakcionoj metodi.

Dva paralelna confirm zahteva za različite predloge: jedan stiče lock i potvrđuje, drugi nakon čekanja vidi SEALED i dobija 409. Jedinstveni dan i jedan activePlanId, uz dosledno zaključavanje, predstavljaju zaštitu od duplog plana. Ne praviti UNIQUE(dayId,status) jer bi ograničio više legitimnih istorijskih planova/predloga.

Ponovljena potvrda istog već aktivnog plana vraća postojeći rezultat (200), bez novih promena; to nije dozvola za potvrdu drugog plana. Ne uvoditi generički idempotency-key sistem dok nije opravdan. Ponovljeni POST za generisanje može napraviti novi DRAFT i zato klijent ne treba slepo automatski da ponavlja zahtev.

### 6.3. Ostale write operacije i zaključavanje

| Operacija | Transakciona granica i efekat |
|---|---|
| Create shipment | lock day → proveri OPEN, destinaciju i limit → upis READY → revision++ |
| Edit / cancel shipment | utvrdi kandidat dayId → lock day → ponovo učitaj sveže stanje pošiljke → proveri pripadnost danu, očekivanu verziju, OPEN i READY → izmeni ili postavi CANCELLED → revision++ i @Version |
| Daily availability | lock day → proveri OPEN i očekivanu reviziju → promena → revision++ |
| Publish network | zaključavanje verzije mreže; proveri čvorove/ivice, prisustvo depoa i depotLocationId == sistemski depotLocationId; tek tada objavi atomarno; sve izmene nacrta zaključavaju isti red; objavljenu verziju nije moguće menjati |
| Create day | proveri objavljenu mrežu i jedinstven datum; unique constraint rešava trku pri kreiranju |
| Cancel confirmed plan | lock day → proveri da nijedna ruta nije počela → vrati ASSIGNED/DEFERRED u READY → otkaži rute i plan → ukloni activePlanId → OPEN → revision++ |
| Start route | lock day → proveri aktivni plan i PLANNED rutu → ruta IN_PROGRESS, plan IN_PROGRESS |
| Deliver stop | lock day → proveri aktivnu rutu i narednu stanicu → atomarno deliveredAt i sve ASSIGNED pošiljke u DELIVERED |
| Complete route | lock day → proveri da su sve stanice isporučene i povratak eksplicitno potvrđen → ruta COMPLETED; ako su sve završene, plan COMPLETED i dan CLOSED |
| Reschedule shipment | iz komande uzmi expectedSourceDayId i targetDayId → zaključaj oba dana po rastućem ID-ju → ponovo učitaj pošiljku → proveri očekivanu verziju i pripadnost izvornom danu → dozvoli samo OPEN/READY ili CLOSED/DEFERRED → cilj OPEN, kasniji datum, validna destinacija i slobodno mesto prema §8.1 → promeni dayId, READY, @Version i revision++ oba dana |

Sva pravila važe i za REST i za budući UI, nikad samo za browser. Zaključavanje reda dana je namerno grubo i jednostavno za mali sistem: serijalizuje kratke izmene jednog dana, ali dopušta nezavisne dane. Redosled lockova je globalan (dan/dani pa child redovi). Nema spoljnog poziva unutar ovih transakcija. Lock timeout/deadlock se ne predstavlja kao uspeh; rollback i 503 za privremenu nedostupnost, klijent može ponoviti bezbednu komandu. Nije obavezan automatski retry. Ponovni delivery iste stanice i completion iste završene rute vraćaju postojeće stanje bez dodatnog upisa; pogrešan redosled nove stanice daje 409.

Za edit/cancel ne zaključavati child pre dana: kandidat dayId se čita kao skalar (van kritične sekcije), posle zaključavanja proveriti da pošiljka i dalje pripada tom danu. Ako je premeštena, vratiti 409, ne nastaviti pod lockom pogrešnog dana i ne zaključavati dodatni dan proizvoljnim redom. Kod reschedule oba dana dolaze iz komande; ako je stvarni izvor drugačiji, vratiti 409 bez promene. Čitanje pošiljke posle locka mora biti sveže (ne koristiti ranije učitani managed objekat); koristiti READ_COMMITTED ili dokazanu ekvivalentnu izolaciju kao u §6.1. Sve provere prethode promeni stanja; neuspeh ne menja ni jednu dnevnu reviziju.

Optimistic `@Version` na shipment/vehicle sprečava izgubljenu izmenu stale klijenta ako zahtev sadrži očekivanu verziju i servis je uporedi sa trenutnom pre promene. Za shipment je ova provera obavezna pri edit/cancel/reschedule, čak i kada je status ponovo READY (ABA scenario). Interni prelazi u confirm/cancel plan i deliver koriste isti version mehanizam, ali ne zahtevaju klijentsku verziju svake pošiljke: štite ih postojeći day lock i provere plana/rute. Samo `@Version` na učitanom objektu ne otkriva da je klijent poslao stari DTO. Dnevna revizija štiti ceo skup ulaza, nije zamena za client version. Za ostale izmene otvorenog dana koristiti `expectedInputRevision` gde klijent uređuje postojeći snapshot; 409 pri konfliktu.

## 7. REST API ugovor (v1)

Base path `/api/v1`; JSON, camelCase, numerički ID. API je ugovor, ne direktno mapiranje tabela. U toku razvoja endpoint-i nastaju tek uz feature. Operacije koje menjaju više entiteta modelujemo kao komande nad poslovnim resursom, a ne kao slobodno menjanje statusa.

| Metoda i putanja | Namena / uspeh |
|---|---|
| POST /locations | kreiranje lokacije, 201 |
| GET /locations | lista, 200 |
| POST /networks | nacrt mreže, 201 |
| PUT /networks/{id}/graph | zamena kompletnog grafa DRAFT verzije, 200 |
| POST /networks/{id}/publish | objava validne mreže sa sistemskim depoom, 200; drugi depo 409 |
| GET /networks/{id} | detalji verzije, 200 |
| GET /networks/{id}/shortest-path?fromLocationId=…&toLocationId=… | Dijkstra dijagnostika/dispečerski pregled, 200; nedostupan put eksplicitno reachable=false |
| POST /vehicles | vozilo, 201 |
| GET /vehicles | lista, 200 |
| PUT /vehicles/{id} | izmena master podataka sa version, 200 |
| POST /planning-days | datum + objavljena mreža, 201 |
| GET /planning-days/{id} | stanje, revision, sažetak, 200 |
| PUT /planning-days/{id}/vehicles/{vehicleId} | set/enable dnevne ponude, 201 ako nova ili 200 za postojeću |
| DELETE /planning-days/{id}/vehicles/{vehicleId} | deaktivacija ponude u otvorenom danu, 204 |
| POST /shipments | nova pošiljka u otvorenom danu, 201 |
| GET /shipments?dayId=…&status=…&priority=…&page=…&size=… | filtrirana lista, 200 |
| GET /shipments/{id} | detalji, 200 |
| PUT /shipments/{id} | izmena READY u OPEN danu, obavezno version, bez direktne promene dana/statusa, 200 |
| POST /shipments/{id}/cancel | otkazivanje READY u OPEN danu, obavezno expectedVersion, 200 |
| POST /shipments/{id}/reschedule | OPEN/READY ili CLOSED/DEFERRED na kasniji OPEN dan; expectedVersion, expectedSourceDayId, targetDayId, 200 |
| POST /planning-days/{id}/plans | generisanje i čuvanje DRAFT, 201 |
| GET /planning-days/{id}/plans | paginirana istorija predloga/planova, 200 |
| GET /plans/{id} | rute, stanice, ishodi, metrike, stale indikator, 200 |
| POST /plans/{id}/confirm | potvrda uz acceptPartial, 200 |
| POST /plans/{id}/cancel | odbacivanje DRAFT ili otkazivanje CONFIRMED, 200 |
| POST /routes/{id}/start | pokretanje aktivne rute, 200 |
| POST /routes/{id}/stops/{stopId}/deliver | potvrda naredne stanice, 200 |
| POST /routes/{id}/complete | povratak u depo i završetak, 200 |

Svi create odgovori 201 imaju Location header ka resursu (zato u implementaciji dodati GET detalje za kreirane tipove, uključujući vozila i dnevnu ponudu). 204 nema body. Liste imaju stabilan sort sa ID tie-breakerom i limit size 100. Default page 0, size 20. Za MVP lista planova ne učitava svaku rutu i pošiljku; detalj plana učitava potreban graf kroz kontrolisane upite. Detalji su ograničeni maksimalnim obimom dana.

Primer zahteva za pošiljku:

```json
{
  "reference": "SHP-001",
  "dayId": 1,
  "destinationLocationId": 2,
  "weightG": 600000,
  "priority": "HIGH"
}
```

Primer cancel komande: `{"expectedVersion": 5}`.

Primer reschedule komande: `{"expectedVersion": 5, "expectedSourceDayId": 1, "targetDayId": 2}`.

Version je obavezan nenegativan ceo broj (nullable DTO wrapper + `@NotNull` i `@PositiveOrZero`); ID-jevi su obavezni pozitivni brojevi. Izostavljeno ili neispravno polje daje 400. Svi shipment DTO odgovori koji prikazuju trenutno stanje izlažu `version` i `dayId`. Zastarela verzija daje 409 `SHIPMENT_STALE`; pogrešan izvorni dan daje 409 `SHIPMENT_SOURCE_CHANGED`; nevažeći prelaz, neprihvatljiv ciljni dan ili dostignut limit daju 409; drugi sistemski depo pri objavi daje 409 `DEPOT_MISMATCH`. Ne ponavljati neuspelu zastarelu komandu automatski sa novom verzijom: korisnik treba da učita trenutno stanje i ponovo donese odluku.

Primer potvrde: `{"acceptPartial": false}`. Klijent ne šalje rute, izračunati trošak ili status; server je autoritet. Za edit postojećeg shipment/vehicle DTO obavezan je `version`; gde se menja skup dnevnih ponuda zahtevati očekivanu reviziju (za DELETE kao query parametar ili header, ne nejasan body). Za ceo ugovor nakon faze DTO definisati konkretne request/response primere i OpenAPI specifikaciju. Ovo je projektna skica ugovora, ne finalni machine-readable OpenAPI.

### 7.1. Validacija i greške

- DTO: `@NotBlank`, `@NotNull`, `@Positive`, `@Size`, `@Digits`, `@Valid` nad ugnježdenim stavkama. Bean Validation proverava oblik i opseg; servis proverava stanje, relacije, kapacitet i reviziju. DB constraints su poslednja linija integriteta.
- `@RestControllerAdvice`, specifični handleri; koristiti Spring `ProblemDetail` (RFC 9457 format) uz stabilni business code i fieldErrors. Ne izlagati stack trace, SQL ili tajne.

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Planning inputs changed. Generate a new plan.",
  "instance": "/api/v1/plans/42/confirm",
  "code": "PLAN_STALE"
}
```

| HTTP | Slučaj |
|---|---|
| 400 | pogrešan JSON, invalidan DTO, nelogična mreža/parametar |
| 401 | nema validne autentikacije (security faza) |
| 403 | nema pravo izvršenja komande |
| 404 | resurs ili resurs u zadatoj hijerarhiji ne postoji |
| 409 | duplicate reference, stale plan/version, sealed day, invalid status transition, neprihvaćen delimičan plan, pogrešan izvorni dan, drugi depo pri objavi, dostignut limit ciljnog dana |
| 500 | neočekivana server greška ili prekršena interna invarianta |
| 503 | prolazna nedostupnost zbog DB/lock problema ili zauzetog planiranja |

Normalna neizvodljivost pošiljke nije HTTP greška: generisanje vraća validan predlog sa ishodima, čak i kad je potpuno prazan. Potvrda praznog predloga je 409. Prazan dan je validan slučaj (predlog bez dodela); UI treba jasno da ga razlikuje od greške.

## 8. Tehnički stack i operativne odluke

| Komponenta | Odluka |
|---|---|
| Java | JDK 21 LTS, za poznat i široko korišćen jezik/API; bez eksperimentalnih feature-a |
| Spring Boot | stabilna podržana linija 4.x pri kreiranju projekta; konkretan patch zaključati u pom.xml, proveriti Spring Initializr i zvaničnu podršku tada; Boot 3.5 koncepti se pokrivaju na intervjuu, ne mešati zavisnosti dve generacije |
| Build | Maven Wrapper, jedan pom, Boot dependency management |
| Web | Spring MVC + embedded servlet server + JSON |
| Persistence | Spring Data JPA, Hibernate, MySQL 8.4 LTS, Flyway |
| Test | JUnit Jupiter, Mockito, MockMvc, Spring Boot test slices, Testcontainers MySQL za stvarne DB scenarije |
| Tools | IntelliJ ili postojeći IDE, Git, Postman/curl, Docker Compose za lokalni MySQL kada je dostupan |
| Frontend | van početnog backend rada; Angular tek po stabilnom API-ju |

Dodavati startere tek kada postoji potreba. Početni projekat: web starter i test podrška; zatim validation, Data JPA, driver, Flyway (uključujući MySQL modul ako je potreban za izabranu verziju); potom Security i Actuator. Koristiti Spring Initializr generisane zavisnosti i odgovarajuću dokumentaciju konkretne Boot linije, naročito jer se starteri i test paketi razlikuju između verzija.

`application.yml` za zajedničke vrednosti; `local`, `test`, `prod` profili. Datasource URL, credentials i security tajne preko environment promenljivih; bez tajni u Git-u. `@ConfigurationProperties` za serviceTime i maksimalne planerske granice. Poslovni parametri koji utiču na rezultat snimaju se u plan, ne čitaju naknadno kao da su istorijski isti. Profil ne sme promeniti poslovna pravila bez dokumentovanja.

### 8.1. Operativna ograničenja i pouzdanost

Početne granice (proizvoljno izabrane radi kontrolisanog lokalnog rada; proveriti benchmarkom): 1000 čvorova, 5000 usmerenih ivica, 100 READY pošiljaka po danu, 30 aktivnih vozila, najviše 100 destinacija, smena do 16 h, serviceTime 0–3600 s, masa/kapacitet do 40.000 kg, ivica do 10.000 km i do 24 h trajanja. Fiksni trošak i tarifa do 1.000.000 RSD u svojim jedinicama. U v1 broj ulaza ograničiti servisom pod day lockom, a veličinu HTTP tela i mreže zasebno. Ove vrednosti nisu saobraćajni standardi.

Sinhrono generisanje je dovoljno za inicijalni obim. Ograničiti broj istovremenih engine poziva na mali broj (npr. 2 u jednoj instanci; bounded permit, 503 kada nema mesta); dodati tek kada stvarno postoji zahtev za paralelnim radom/izlaganjem API-ja. Ne blokirati DB transakciju dok se čeka permit. Meriti trajanje optimizacije za male i maksimalne fixture-e; cilj lokalnog p95 ispod 2 s je hipoteza za benchmark, ne postignut rezultat. Ako ne prolazi, smanjiti limit ili optimizovati; async job tek uz opravdanje, ne unapred.

SLF4J logovi: planId, dayId, revision, broj dodeljenih/nedodeljenih, durationMs, ishod. INFO na poslovnoj komandi, WARN konflikt, ERROR neočekivana greška. Ne logovati lozinke ili kompletne korisničke payload-e. Actuator health za status servisa/baze, javno samo minimalni health ako je potreban; ostalo zaštićeno. Docker Compose, README i CI `mvnw verify`; lokalno pokretanje i migracije moraju biti ponovljivi.

### 8.2. Security (kada backend funkcioniše)

Jedna kompanija, bez tenant modela. Role `ADMIN`, `DISPATCHER`, `VIEWER`: ADMIN održava lokacije/mreže/vozila i korisnike, DISPATCHER upravlja danima/pošiljkama/planovima, VIEWER čita; ADMIN može i dispečerske operacije. Početno lokalno koristiti Spring Security HTTP Basic sa heširanim lozinkama i lokalnim test nalozima, bez javnog deploymenta; za stvarni transport kredencijala neophodan HTTPS. Učiti filter chain, Authentication, Authorization, PasswordEncoder i 401/403. Ako se doda Angular, zasebno odlučiti session+CSRF ili standardni token/OIDC pristup prema deploymentu. JWT nije sam po sebi poslovni zahtev; ne pisati ručnu izdaju tokena samo radi CV-ja. Za session/cookie ili browser-managed Basic proveriti CSRF; CORS ograničiti na stvarne origin-e, ne koristiti wildcard sa credentials. U Postman-only fazi CORS nije potreban.

Nema poverljivih realnih podataka. Pre javne isporuke uključiti security, negativne testove prava, validaciju ulaza, tajne i ograničenja. JPA parametrizovani upiti; sort parametre validirati prema dozvoljenim poljima. Ne tvrditi produkcionu spremnost samo zato što login radi.

## 9. Strategija testiranja i kriterijumi kvaliteta

Testovi nastaju uz feature, ne svi na kraju. Najpre obični Java/JUnit za engine; servisne testove odvojiti od stvarnih DB transakcija. Mock nije dokaz DB integriteta.

| Nivo | Obavezni slučajevi |
|---|---|
| Dijkstra unit | kraći indirektni put, usmerena ivica bez povratka, izolovan čvor, isti čvor (0), jednaki putevi, negativan/nevalidan ulaz, zastareli queue entry, rekonstrukcija |
| Greedy unit | oracle §5.5, tačan kapacitet, preteška pošiljka, ista destinacija, nedostupan povratak, limit vremena, različite tarife, izbor već aktivne rute, prioritet, tie-break i determinističnost, bez vozila/pošiljaka |
| Engine invariants | svaki shipment tačno jednom u ishodu; suma masa; validne putanje i totals; serviceTime po stanici; input nepromenjen; nasumični mali grafovi; Dijkstra vs Floyd–Warshall oracle na malim grafovima (test helper, nije produkcioni algoritam) |
| Plan validator | namerno pokvaren rezultat: duplikat, pogrešan stop, lažan zbir, prekoračen kapacitet, pogrešna verzija mreže, izostavljen shipment |
| Service unit | validan poslovni prelaz, nevažeći prelaz, pravilna exception logika, mock saradnika samo gde ima smisla |
| MVC slice | 201+Location, 204 bez body-ja, binding/validation, ProblemDetail, 404/409, paging, 401/403 nakon security |
| JPA/MySQL | migracije, mapiranje owning side, unique/FK/check, query i paging, lazy fetch i N+1 merenje, @Version konflikt |
| Integration | generate→confirm→deliver→complete; partial→defer→reschedule; zero-assignment→OPEN/READY reschedule; cancel→regenerate; stale draft; rollback nakon namerno izazvane greške usred potvrde |
| Concurrency | dva istovremena confirm zahteva za isti dan; edit vs confirm; start vs cancel; dvostruka delivery; dva reschedule zahteva za istu pošiljku; stale cancel/reschedule nakon premeštanja; reschedule vs confirm |
| Security | prava za svaku grupu endpoint-a, bez autentikacije, pogrešna uloga, credentials ne izlaze u response |
| Performance | ponovljivi fixture-i, broj SQL upita, vreme engine-a, ograničenje opsega i memorije; nema izmišljenih merenja |

Concurrency test mora imati nezavisne transakcije/thread-ove, stvarni MySQL, barijeru ili latch za kontrolisani preklop; bez oslanjanja na proizvoljan sleep. Posle oba commita čitati stanje u novoj transakciji. Rollback test proverava DB stanje, ne samo uhvaćen exception. JPA slice ne mora dokazati ceo runtime flow; `@SpringBootTest` koristiti ciljano. Ne koristiti H2 kao konačni dokaz InnoDB locking semantike.

Acceptance kriterijumi za backend: svi BR01–BR17 imaju reprezentativne pozitivne/negativne testove; flow radi iz čistog checkout-a; DB integritet i rollback dokazani; fixture daje očekivane metrike; nema duplog aktivnog plana; neautorizovani upisi odbijeni; korisnik može sam objasniti put od HTTP zahteva do SQL-a i rezultat algoritma.

### 9.1. Regresioni scenariji iz review-a v1.0

Ovo su specifikacije testova, ne rezultati izvršenja. Za odbijene komande proveriti stanje baze u novoj transakciji, uključujući status, dayId, version i inputRevision.

| ID | Priprema i radnja | Očekivani rezultat | Nivo / etapa |
|---|---|---|---|
| A01-R1 | OPEN dan sa READY pošiljkama, bez vozila; generiši plan bez dodela; pokušaj potvrdu; prenesi jednu pošiljku sa aktuelnom verzijom u kasniji OPEN dan | Potvrda 409; prenos 200, isti shipmentId, READY u cilju, verzija povećana, obe revizije +1; stari DRAFT ne može biti potvrđen; istorijski ishod ostaje | MySQL integration, 8/9; osnovni prenos u 4 |
| A01-R2 | OPEN/READY i CLOSED/DEFERRED pozitivni slučajevi; SEALED, pogrešan status, neotvoren ili raniji/isti cilj, destinacija van mreže, pun cilj | Dozvoljene samo dve kombinacije i validan cilj; ostalo 409 bez promena | Service + MySQL integration, 4/9 |
| A01-R3 | Istovremeni reschedule i confirm istog izvornog dana | Ako prenos prvi uspe, confirm je stale; ako confirm prvi uspe, prenos je odbijen; nema delimičnih promena | MySQL concurrency, 8 |
| A02-R1 | A vidi READY v5 na danu 1; B potvrdi partial, završi dan i prenese pošiljku na dan 2; A pošalje cancel sa v5 | 409 SHIPMENT_STALE; pošiljka i dalje READY na danu 2, bez dodatnih promena | MySQL integration, 9 |
| A02-R2 | Dva prenosa istog shipment-a sa istom očekivanom verzijom i izvornim danom; različiti validni ciljevi | Samo jedan uspeva; drugi 409; jedna konačna destinacija dana; revizije samo uspešnog prenosa povećane | MySQL concurrency, 4 |
| A02-R3 | Edit/cancel/reschedule bez očekivane verzije; reschedule bez izvornog dana; zatim komande sa aktuelnom verzijom ali pogrešnim izvornim danom | Nedostajuća polja 400; pogrešan izvor 409; bez mutacija | MVC + integration, 4 |
| A02-R4 | Potvrda plana, cancel potvrđenog plana, isporuka i prenos (uključujući READY→READY), u odvojenim validnim scenarijima | Svaka stvarna promena pošiljke povećava @Version; vraćeni DTO posle izmene izlaže novu verziju | MySQL integration, 4/8/9 |
| A03-R1 | Objavi dve validne mreže sa sistemskim DEPOT; pokušaj objave inače validne mreže sa drugim postojećim Location ID | Prve dve uspevaju, treća 409 DEPOT_MISMATCH i ostaje DRAFT | Service + MySQL integration, 3 |
| A03-R2 | Pokušaj kreiranja druge lokacije sa kodom DEPOT; proveri da sistemski depo nema podržanu operaciju izmene identiteta/deaktivacije/brisanja | Duplikat 409; identitet ostaje isti; svaki novi dan koristi samo objavljenu mrežu | MVC + MySQL integration, 2/3/4 |

## 10. Redosled implementacije i učenja

Redosled nije fiksni kalendar. U svakoj etapi: kratka dijagnostika, po potrebi objašnjenje, samostalni zadatak, review, novi samostalni zadatak/potpitanja. Poznato gradivo ne ponavljati kao tutorial. Učenik piše implementaciju; asistent određuje kriterijume, daje ciljane hintove, radi code review i ne isporučuje kompletan projekat unapred. Ne smatramo temu savladanom samo zato što kod radi uz pomoć.

| Etapa | Konkretan inkrement | Spring/Java tema | Izlaz / dokaz |
|---|---|---|---|
| 0 | Initializr, prvi mali GET za podatke o sistemu, Maven | Spring vs Boot, starters, auto-config, embedded server, @SpringBootApplication, scan | objasniti startup i pokrenuti/testirati endpoint |
| 1 | Lokacije, in-memory service/repository za kratku izolovanu vežbu | Bean, IoC, DI, constructor injection, stereotypes, MVC mapping | samostalno dodati endpoint i objasniti injection; memorijski store se uklanja po uvođenju DB, nije paralelni sistem |
| 2 | MySQL, Flyway, trajne lokacije (uključujući seed sistemskog depoa) i vozila | JPA/Hibernate/Spring Data, entity, repository, ID, constraints, config, profiles | samostalno kreirati i pročitati entitet; objasniti save i SQL |
| 3 | Verzije mreže, čvorovi, usmerene ivice, objava | ManyToOne, owning side, DTO, @Valid, advice, transakciona objava, query methods, graph model | atomic publish, isti sistemski depo i zabrana izmene objavljene mreže |
| 4 | Operativni dan, dnevna raspoloživost i pošiljke; OPEN/READY prenos | DTO, JSON, ResponseEntity, enum, paging, @Version i day lock, cross-day lock ordering | funkcionalan CRUD, validna objavljena mreža, cancel/reschedule sa verzijom i negativnim testovima; razlikovati HTTP/poslovnu/DB validaciju |
| 5 | Shortest-path endpoint i Dijkstra | obična Java, collections, PriorityQueue, complexity; @Bean registracija engine-a | napisati i testirati Dijkstra, objasniti tok Controller→Service→Engine |
| 6 | Greedy engine, costing i validator | Java algoritmi, SRP, immutable modeli, unit test; konfiguracija parametara | oracle scenario, neizvodljive pošiljke, dokaz svih engine invarijanti |
| 7 | Persistirani DRAFT plan, rute, stanice, ishodi i putanje | JPA relacije, cascade, DTO mapiranje, persistence context, flush/commit, lazy, N+1 | predlog sa istorijskim snapshotom; meriti i popraviti stvarni N+1 |
| 8 | Potvrda/otkazivanje, zaštita od stale plana | @Transactional, rollback, proxy/self-invocation, pessimistic/optimistic locking, ACID | rollback i konkurentni confirm test na MySQL |
| 9 | Izvršenje, isporuke i CLOSED/DEFERRED prenos | state transitions, servisne granice, cross-day lock ordering, query/pagination | ceo scenario, cancel i partial/reschedule; objasniti tradeoff |
| 10 | Security i operativna stabilizacija | filter chain, authn/authz, test slices, env, logs, Actuator, Maven verify, Docker awareness | reproducibilan start, prava i testovi, README |
| 11 | Nezavisni završni zadatak i interview walkthrough | primena bez recepta, debugging, odbrana odluka | npr. novo pravilo servisnog vremena po lokaciji ili max stopova, samostalno od DTO do testova |

Zavisnosti: etapa 3 zavisi od lokacija i sistemskog depoa iz etape 2; etapa 4 zahteva objavljenu mrežu iz etape 3, bez privremenog dozvoljavanja nevalidnih dana. OPEN/READY reschedule i zaštita verzije nastaju uz pošiljke u etapi 4; CLOSED/DEFERRED grana i testovi punog životnog ciklusa u etapi 9. Etape 0–4 grade funkcionalne osnove; 5–6 engine se može razvijati/testirati paralelno sa DB jer je izolovan; 7–9 zavise od oba; 10 je release gate, ali testiranje/config počinju ranije. In-memory faza je kratka didaktička odluka (maksimalno jedan mali use case), ne plan za skladištenje stvarnih podataka. Ako učenik već zna DI/MVC, ide se direktno na samostalnu mini-proveru i DB. Prve prijave za posao ne čekaju opcioni 2-opt, Angular ili sve ekstenzije.

**Prvi upotrebljivi MVP:** završetak etape 8 (generisanje, potvrda i otkazivanje plana), uz testove i lokalni rad. Etape 9–10 zatvaraju poslovni ciklus i release gate. Ovo je plan implementacije kroz više malih inkremenata, ne zahtev da se čitav sistem napravi u prvom koraku.

## 11. Veza sa curriculumom i intervjuima

Osnovne mape: `04_spring_boot_prosireno.md` (sekcije 1–13), `05_jpa_hibernate_prosireno.md` (1–11), `03_http_rest_prosireno.md`, `02_sql_i_baze_prosireno.md`, `09_algoritmi_strukture_prosireno.md`, `14_prakticni_intervju_zadaci_prosireno.md`, `16_developer_tooling.md`. Ovaj dizajn ne menja te mape niti proglašava prethodno znanje potvrđenim.

| Intervju oblast | Stvarni dokaz u projektu |
|---|---|
| Spring vs Boot, @SpringBootApplication | startup, starteri, auto-config, scan paketi, embedded server |
| IoC/DI, bean scope/lifecycle, @Component/@Service/@Repository/@Bean | service/repository zavisnosti, engine @Bean, stateless singleton, test sa alternativnom strategijom samo ako se uvodi |
| @Primary/@Qualifier | kratka izolovana vežba sa dve strategije samo ako nema prirodnog drugog kandidata; ne praviti produkcioni višak |
| MVC / DispatcherServlet / HTTP | request kroz filter, binding, validation, controller, service, repo, serializer/exception handler |
| DTO/validation/advice | shipment, day revision i confirm command; ProblemDetail, statusi |
| JPA | owning side relacija plan/route/stop, entity lifecycle, dirty checking, JPQL/derived queries, fetch/N+1, paging |
| Transaction/AOP | snapshot i confirm servisi, rollback, propagation REQUIRED, self-invocation, proxy; REQUIRES_NEW konceptualno ako nema potrebu |
| SQL | FK/UNIQUE, join upiti, indeks, EXPLAIN, InnoDB konkurentnost |
| Test | engine JUnit, Mockito service, MockMvc, JPA slice, real DB integration |
| Config, security, tooling | profili, properties, filter chain, role, Maven, logs, Actuator, Docker |
| Core Java/algoritmi | comparator, PriorityQueue, Map/Set, enum, immutable modeli, BigDecimal, exceptions, graf, complexity |

Caching, scheduling, @Async, eventing, WebFlux, custom AOP aspekti, drugi nivo cache-a i napredne propagacije: konceptualno ako intervju traži; ne obavezna implementacija. Planiranje nije veštački zakazano samo da se pokaže `@Scheduled`. Dijkstra matrica je po jednom izračunavanju i ne zahteva Spring Cache; cross-request cache tek uz merenje i politiku invalidacije. Na kraju svakog inkrementa učenik odgovara na 2–3 pitanja o tome šta, kako i zašto, zatim rešava mali nov problem bez navođenja potrebne anotacije. Na kraju projekta odbrana arhitekture i jednog stvarnog buga/testa.

## 12. Rizici, odluke i nezavisna verifikacija

| Rizik/odluka | Posledica i kontrola |
|---|---|
| Najkraći nije uvek najbrži put | route limit može odbiti inače izvodljivu rutu; otvoreno dokumentovati, kasnije multi-criteria routing |
| Greedy nije globalno optimalan | moguća lošija raspodela ili nedodeljene pošiljke; baseline, oracle za male slučajeve, opcioni 2-opt/solver poređenje |
| Grubo zaključavanje po danu | manji throughput upisa istog dana; prihvatljivo za lokalni sistem, meriti pre finije strategije |
| Model nema kvarove i neuspešne isporuke | izvršenje je demonstraciono, nije operativno kompletno; prioritetna ekstenzija pre stvarne upotrebe |
| Veliki JPA graf | N+1 i dupliranje redova; kontrolisani fetch i SQL test, ne blanket EAGER |
| Drift između master podataka i istorije | dnevni snapshot + snapshot u planu; nepromenljive mreže i stari rezultati |
| Previše feature-a za početnika | fazni vertikalni inkrementi; ne pisati sve entitete unapred; opcione teme odložiti |
| Nepoznato realno tržišno ponašanje | nema tvrdnje da postoji potražnja za ovim proizvodom; relevantnost je tehnička/obrazovna |
| Preterana sigurnost oko verzija | konkretan Boot patch i dependency tree proveriti pri inicijalizaciji; ne kopirati stari kod slepo |

**Review checklist za ponovnu nezavisnu analizu:**

- Da li su A01–A04 zatvoreni na nivou specifikacije i da li §9.1 pokriva njihove regresije, bez proširenja arhitekture?

- Da li je opseg CVRP precizno definisan i da li greedy odgovara cilju bez lažne garancije optimuma?
- Da li je referentni scenario matematički korektan, uključujući deterministički tie-break i usmerene veze?
- Da li svaki status ima legalan prelaz, a partial plan, cancel, reschedule i dva konkurentna confirm zahteva održavaju invarijante?
- Da li je protokol zaključavanja potpun za sve promene ulaza i može li zastareo snapshot biti potvrđen?
- Da li istorijski podaci za plan ostaju konzistentni nakon izmene dnevne ponude, reschedule-a ili master šifarnika?
- Da li su DB constraints, servisne provere, DTO i HTTP semantika pravilno raspoređeni?
- Da li su algoritamsko jezgro i Spring slojevi razdvojeni bez nepotrebnih apstrakcija?
- Da li postoje realni testovi rollback-a, race condition-a, JPA upita, security i neizvodljivosti?
- Da li je plan dovoljno mali za učenje Springa i da li se svaka napredna tehnologija uvodi samo sa razlogom?

**Otvorene odluke za kasnije, bez blokiranja početka:** tačan Boot patch; konačna imena DTO polja i OpenAPI schema; IDE i lokalni DB setup; da li 2-opt ima merljivu vrednost; UI i oblik produkcione autentikacije; poslovna pravila za neuspelu isporuku i vozače. Granice obima i tarife su projektantske pretpostavke, ne potvrđeni zahtevi realne kompanije.

## 13. Izvori i granica verifikacije

Dizajn je autorski predlog izveden iz korisnikovog zahteva i projektnih curriculum mapa. Sledeći zvanični izvori potvrđuju relevantne tehničke koncepte, ne validiraju ovaj konkretni dizajn ili budući kod:

- Google OR-Tools, Vehicle Routing: https://developers.google.com/optimization/routing
- Google OR-Tools, Capacitated Vehicle Routing Problem: https://developers.google.com/optimization/routing/cvrp
- Spring Boot system requirements: https://docs.spring.io/spring-boot/system-requirements.html
- Spring Data JPA transactionality: https://docs.spring.io/spring-data/jpa/reference/jpa/transactions.html
- Spring Framework rollback: https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html
- Spring Boot testing: https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html
- Spring Security servlet architecture: https://docs.spring.io/spring-security/reference/servlet/architecture.html
- Dodatne referentne tačke za implementaciju (proveriti prema izabranoj verziji): Spring IoC https://docs.spring.io/spring-framework/reference/core/beans/introduction.html ; Spring MVC validation https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html ; MySQL isolation https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html .

Nema implementiranog koda, izvršenih Spring/JPA testova niti benchmarka. Dostavljeni nezavisni review v1.0 je statička analiza sa četiri nalaza; v1.1 ugrađuje korekcije, ali ponovni nezavisni review ove verzije još nije izvršen. Ručno izračunati primer je očekivani rezultat za buduću proveru. Dokument je osnova za razvoj i kritiku, a ne formalna verifikacija ispravnosti ili produkcione spremnosti.
