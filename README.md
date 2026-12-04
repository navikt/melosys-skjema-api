# Melosys Skjema - Komplett systemdokumentasjon

## Innholdsfortegnelse
1. [Oversikt](#1-oversikt)
2. [Systemarkitektur](#2-systemarkitektur)
3. [Komponenter](#3-komponenter)
4. [Brukerflyter](#4-brukerflyter)
5. [Dataflyt og prosesser](#5-dataflyt-og-prosesser)
6. [Integrasjoner](#6-integrasjoner)
7. [Sikkerhet og autorisering](#7-sikkerhet-og-autorisering)
8. [API Spesifikasjon](#8-api-spesifikasjon)
9. [Åpne punkter og avklaringer](#9-åpne-punkter-og-avklaringer)
10. [Vedlegg](#10-vedlegg)
11. [Epic, stories og oppgaver](oppgaver.md)

---

## 1. Oversikt

### 1.1 Bakgrunn
Team MELOSYS skal erstatte eksisterende Altinn-skjema for "Utsendt arbeidstaker" med en moderne løsning på Nav.no. Altinn går over til versjon 3, og det er strategisk bedre å bygge løsningen på Nav.no i tråd med NAVs kanalstrategi.

### 1.2 Formål
Systemet håndterer søknader om lovvalgsavklaring for utsendte arbeidstakere innen EU/EØS (artikkel 12 i forordningen).

I første omgang skal det håndtere søknader for arbeidstakere som sendes ut av norske arbeidsgivere til EU/EØS-land. Systemet skal støtte både arbeidsgivere og arbeidstakere i prosessen, inkludert fullmakter for rådgiverfirmaer. 

Resten av dokumentasjonen vil ta utgangspunkt i A1-skjema, men vil være utvidbart til andre skjemaer i fremtiden.

### 1.3 Hovedfunksjoner
- ✅ **Digital innsending** for arbeidsgivere og arbeidstakere (uavhengig av hverandre)
- ✅ **Fullmakthåndtering** via Nav.no fullmaktsløsning (person-til-person)
- ✅ **Rådgiverfirma-støtte** som kan opptre på vegne av arbeidsgivere via Altinn-delegering
- ✅ **Automatisk journalføring** når arbeidstaker sender inn sin del
- ✅ **Status-sporing** for alle parter på oversiktssiden
- ✅ **PDF-generering** av innsendte søknader

### 1.4 Målgrupper

| Brukergruppe | Beskrivelse | Hovedbehov |
|--------------|-------------|------------|
| **Arbeidstakere** | Personer som sendes ut for arbeid i EU/EØS | Fylle ut søknad, gi fullmakt, følge status |
| **Arbeidsgivere** | Norske bedrifter som sender ut arbeidstakere | Søke digitalt, håndtere flere arbeidstakere |
| **Rådgiverfirmaer** | Firmaer som bistår med søknadsprosessen | Håndtere mange klienter effektivt |
| **Saksbehandlere** | NAV-ansatte som behandler søknader | Motta strukturerte søknader automatisk |

### 1.5 Volum og skalering
- **Initialt volum**: 10+ søknader per dag
- **Fremtidig vekst**: Planlagt utvidelse til flere skjematyper
- **Skalerbarhet**: Designet for å håndtere betydelig vekst

---

## 2. Systemarkitektur

### 2.1 Overordnet arkitektur

```mermaid
graph TB
    subgraph "Frontend-lag"
        Web[melosys-skjema-web<br/>React 18 + Aksel Designsystem]
        style Web fill:#e1f5fe
    end

    subgraph "Backend-lag"
        API[melosys-skjema-api<br/>Spring Boot + Kotlin]
        DB[(PostgreSQL<br/>Database)]
        style API fill:#fff3e0
        style DB fill:#f3e5f5
    end

    subgraph "Integrasjonslag"
        Kafka[Kafka<br/>Hendelsesstrøm]
        style Kafka fill:#ffebee
    end

    subgraph "Eksterne tjenester"
        IDPorten[ID-porten<br/>Autentisering]
        Altinn[Altinn<br/>Representasjoner]
        NavFullmakt[Nav.no Fullmakt<br/>Fullmakter]
        PDL[PDL<br/>Persondata]
        Areg[A-reg<br/>Arbeidsforhold]
        Enhetsreg[Enhetsregisteret<br/>Organisasjoner]
        style IDPorten fill:#e8f5e9
        style Altinn fill:#e8f5e9
        style NavFullmakt fill:#e8f5e9
        style PDL fill:#e8f5e9
        style Areg fill:#e8f5e9
        style Enhetsreg fill:#e8f5e9
    end

    subgraph "NAV-systemer"
        MelosysAPI[melosys-api<br/>Saksbehandling]
        NavMelding[Nav-melding<br/>Varsler]
        Journal[Journalføring<br/>Arkivering]
        style MelosysAPI fill:#fce4ec
        style NavMelding fill:#fce4ec
        style Journal fill:#fce4ec
    end

    Web -->|REST API| API
    API --> DB
    API -->|Hent data| PDL
    API -->|Hent data| Areg
    API -->|Hent data| Enhetsreg
    API -->|Sjekk representasjoner| Altinn
    API -->|Sjekk fullmakter| NavFullmakt
    API -->|Publiser hendelser| Kafka
    API -->|Send varsler| NavMelding

    Kafka -->|Konsumer| MelosysAPI
    MelosysAPI -->|Hent søknad| API
    MelosysAPI -->|Arkiver| Journal

    Web -.->|Autentisering| IDPorten
```

### 2.2 Tech-stack

| Lag | Teknologi    | Versjon  | Formål                |
|-----|--------------|----------|-----------------------|
| **Frontend** | React        | 19.x     | UI-rammeverk          |
| **Frontend** | TypeScript   | 5.9.x    | Typesikkerhet         |
| **Frontend** | Node.js      | 22.x LTS | JavaScript runtime    |
| **Frontend** | Express.js   | 5.x      | Proxy-server          |
| **Frontend** | NAV Aksel    | Siste    | Designsystem          |
| **Frontend** | Vitest       | 1.0.x    | Enhetstesting         |
| **Frontend** | Playwright   | 1.35.x   | End-to-end testing    |
| **Frontend** | Unleash      | -        | Feature toggling      |
| **Backend** | Spring Boot  | 3.5.x    | Applikasjonsrammeverk |
| **Backend** | Kotlin       | 2.2.x    | Programmeringsspråk   |
| **Backend** | JPA/Hibernate | 6.x      | ORM for database      |
| **Backend** | Flyway       | 11.x     | Database migrering    |
| **Backend** | Unleash      | -        | Feature toggling      |
| **Database** | PostgreSQL   | 17.x     | Datalagring           |
| **Meldingskø** | Kafka        | 3.9.x    | Hendelsesstrøm        |
| **Plattform** | NAIS         | -        | Kubernetes-plattform  |

### 2.3 Deployment

Systemet deployes automatisk via GitHub Actions til NAIS-plattformen:

- **Dev-miljø**: Automatisk deploy ved push til `main`-branch eller `dev/**`-brancher
- **Prod-miljø**: Automatisk deploy kun ved push til `main`-branch

For å teste endringer i dev uten å deploye til prod, opprett en branch med prefix `dev/` (f.eks. `dev/min-feature`) og push til GitHub.

Begge miljøer kjører på NAIS med følgende oppsett:
- Docker-images bygges og pushes til Google Artifact Registry (GAR)
- Deployment til NAIS cluster via `nais/deploy` action
- Automatisk database-migrering med Flyway
- Unleash for feature toggles
- Automatisk Slack-varsling ved deploy

---

## 3. Komponenter

### 3.1 melosys-skjema-web (Frontend)

#### 3.1.1 Hovedansvar
- Brukergrensesnitt for alle brukergrupper
- Autentisering via ID-porten
- Utfylling av skjema
- Oversiktsside
- Skjemavalidering på klient-siden
- Representasjonsvalg
- PDF-visning og nedlasting (kanskje)

#### 3.1.2 Sidestruktur - A1-flyt

```mermaid
graph TD
    Landing[Landingsside] --> Auth{Autentisert?}
    Auth -->|Nei| Login[ID-porten innlogging]
    Auth -->|Ja| RoleSelect[Rollevalg]
    
    RoleSelect --> PersonDash[Person-oversikt]
    RoleSelect --> OrgDash[Organisasjon-oversikt]
    
    PersonDash --> MyApps[Mine skjemaer]
    PersonDash --> Fullmakt[Fullmaktbeslutninger]
    
    OrgDash --> NewApp[Ny søknad]
    OrgDash --> AppList[Søknadsliste]
    
    NewApp --> EmployerForm[Arbeidsgiver-skjema]
    
    EmployerForm --> PowerChoice{Ønsker å fylle<br/>arbeidstaker-del?}
    PowerChoice -->|Ja| RequestPower[Be om fullmakt]
    PowerChoice -->|Nei| NotifyEmployee[Varsle arbeidstaker]
    
    RequestPower --> WaitPower{Venter på svar}
    WaitPower -->|Godkjent| EmployeeForm[Arbeidstaker-skjema]
    WaitPower -->|Avslått| NotifyEmployee
    
    EmployeeForm --> Review[Gjennomgang og send inn]
    
    PersonDash -.->|Arbeidstaker-del| EmployeeForm
```

**Viktige prinsipper:**
- Arbeidstaker og arbeidsgiver kan sende sine deler uavhengig av hverandre
- Arbeidsgiver må oppgi arbeidstaker som del av søknaden
- Arbeidsgiver får aktivt valg om de ØNSKER å fylle inn på vegne av arbeidstaker
- Fullmakt gjelder kun for én spesifikk søknad
- Journalføring starter når arbeidstaker sender inn sin del

### 3.2 melosys-skjema-api (Backend)

#### 3.2.1 Hovedansvar
- REST API for frontend
- Validering og forretningslogikk
- Integrasjon med eksterne systemer
- Kafka hendelsespublisering
- Datapersistering

#### 3.2.2 Tjenestekomponenter

| Komponent | Ansvar |
|-----------|--------|
| **SoknadService** | CRUD-operasjoner for søknader |
| **ValidationService** | Forretningsregelvalidering |
| **IntegrationService** | Eksterne systemintegrasjoner |
| **FullmaktService** | Fullmakthåndtering |
| **NotificationService** | Brukervarsler |
| **PDFService** | PDF-generering |

### 3.3 Database

#### 3.3.1 Hovedtabeller

> **✅ Besluttet:** Fullmakt per skjemainstans

| Tabell | Beskrivelse | Nøkkelfelt |
|--------|-------------|------------|
| **skjema** | Skjemaer | id, status, type, fnr, orgnr |
| **fullmakt** | Fullmakter | id, skjema_id, status, gyldig_fra, gyldig_til |
| **vedlegg** | Vedlegg | id, skjema_id, filnavn, storage_url |

*Fullmakt gjelder kun for én spesifikk søknad og er ikke overførbar til andre søknader.*

---

## 4. Brukerflyter

### 4.1 Hovedflyt - Arbeidsgiver med fullmakt

> **Viktige prinsipper:**
> - Arbeidstaker og arbeidsgiver kan sende sin del uavhengig av hverandre (men arbeidsgiver må først oppgi arbeidstaker som en del av søknaden)
> - Arbeidsgiver skal få spørsmål om de ØNSKER å fylle inn på vegne av bruker:
>   - Hvis de velger å fylle inn, må de som nevnt i grafen, spørre om fullmakt
>   - Hvis de velger å ikke fylle inn på vegne av arbeidstaker, sendes det varsel til arbeidstaker om å fylle inn sin del (uten fullmakt-logikken)

### 4.2 Alternativ flyt - Arbeidstaker fyller selv

> **Viktig:** Se fullmakt.md for detaljerte fullmaktscenarioer

```mermaid
sequenceDiagram
    participant AT as Arbeidstaker
    participant AG as Arbeidsgiver
    participant System as System
    
    AG->>System: Starter søknad
    AG->>System: Fyller arbeidsgiver-del
    AG->>System: Velger "Ikke fyll for arbeidstaker"
    System->>AT: Sender varsel om å fylle sin del
    
    Note over AT,AG: Uavhengig utfylling
    
    AT->>System: Logger inn
    AT->>System: Fyller sin del
    AT->>System: Sender inn sin del
    
    AG->>System: Kan sende sin del når som helst
    
    System->>System: Når begge deler er mottatt
    System->>AG: Varsler om komplett søknad
    System->>AT: Kvittering på komplett søknad
```

**Alternativ med fullmakt:**

> **Merk:** Vi bruker Nav.no sin eksisterende fullmaktsløsning. Arbeidsgiver velger å fylle for arbeidstaker, og systemet veileder arbeidstaker til nav.no/fullmakt for å gi fullmakt til en person (ofte en person med Altinn-delegering fra arbeidsgiver).

```mermaid
sequenceDiagram
    participant AT as Arbeidstaker
    participant FM as Fullmektig (person)
    participant AG as Arbeidsgiver
    participant System as System
    participant NavFullmakt as Nav.no Fullmakt

    AG->>System: Starter søknad
    AG->>System: Fyller arbeidsgiver-del
    AG->>System: Velger "Ønsker å fylle for arbeidstaker"
    System->>AT: Veiledning til nav.no/fullmakt

    alt Arbeidstaker gir fullmakt
        AT->>NavFullmakt: Oppretter fullmakt til person
        FM->>System: Logger inn
        System->>NavFullmakt: Sjekker fullmakt
        NavFullmakt-->>System: Fullmakt bekreftet
        FM->>System: Fyller arbeidstaker-del
        FM->>System: Sender inn
        System->>AT: Varsler om innsending
    else Arbeidstaker fyller selv
        AT->>System: Fyller sin del
        AT->>System: Sender inn
    end

    System->>AG: Varsler om komplett søknad
```

### 4.3 Rådgiverfirma - flyt

Når en bruker velger en bedrift de har tilgang til, opererer de som om de er den bedriften og kan dermed gå gjennom samme flyten som beskrevet over.

---

## 5. Dataflyt og prosesser

### 5.1 Søknadsprosess - Komplett flyt

```mermaid
sequenceDiagram
    participant B as Bruker
    participant W as Web
    participant A as API
    participant DB as Database
    participant E as Eksterne systemer
    participant K as Kafka
    participant M as Melosys-API
    
    B->>W: Start søknad
    W->>A: POST /skjema
    A->>DB: Opprett utkast
    A-->>W: Skjema-ID
    
    loop Fyll skjema
        B->>W: Legg inn data
        W->>A: GET preutfyllingsdata
        A->>E: Hent fra PDL/Areg
        E-->>A: Data
        A-->>W: Preutfylte felt
        W->>A: PUT /skjema/{id}
        A->>DB: Oppdater utkast
    end
    
    B->>W: Send inn skjema
    W->>A: POST /skjema/{id}/submit
    A->>A: Valider komplett
    A->>DB: Oppdater status
    A->>K: Publiser hendelse
    K->>M: Konsumer hendelse
    M->>A: GET /skjema/{id}
    A-->>M: Skjemadata
    M->>M: Opprett sak
    M->>M: Arkiver
```

### 5.2 Fullmaktprosess

```mermaid
stateDiagram-v2
    [*] --> SkjemaStartet: Arbeidsgiver starter
    
    SkjemaStartet --> ValgtÅFylle: Velger å fylle for arbeidstaker
    SkjemaStartet --> ValgtIkkeÅFylle: Velger ikke å fylle
    
    ValgtÅFylle --> FullmaktForespurt: Be om fullmakt
    FullmaktForespurt --> VarselSendt: System sender varsel
    
    VarselSendt --> Venter: Venter på svar
    
    Venter --> Godkjent: Arbeidstaker godkjenner
    Venter --> Avslått: Arbeidstaker avslår
    Venter --> Timeout: Ingen respons (X dager)
    
    Godkjent --> ArbeidsgiverFyller: Arbeidsgiver fyller arbeidstaker-del
    Avslått --> ArbeidstakerVarslet: Arbeidstaker varsles om å fylle selv
    ValgtIkkeÅFylle --> ArbeidstakerVarslet
    
    Timeout --> Purring: Send påminnelse
    Purring --> Venter: Ny venteperiode
    
    ArbeidsgiverFyller --> Komplett: Skjema komplett
    ArbeidstakerVarslet --> ArbeidstakerFyller: Arbeidstaker fyller egen del
    ArbeidstakerFyller --> Komplett
    
    Komplett --> [*]: Innsendt
```

### 5.3 Skjemastatus

**Skjemastatuser:**
- `UTKAST` - Skjema opprettet, ikke ferdig utfylt
- `SENDT` - Skjema sendt inn av bruker
- `MOTTATT` - Skjema mottatt og journalført i NAV

**Fullmaktstatuser:**
- `VENTER` - Venter på svar fra arbeidstaker (timeout: 30 dager foreslått)
- `GODKJENT` - Arbeidstaker har godkjent fullmakt
- `AVSLÅTT` - Arbeidstaker har avslått fullmakt

**Journalføring:**
- Starter når arbeidstaker sender inn sin del (juridisk krav)
- Skjer uavhengig av om arbeidsgiver har sendt sin del

### 5.4 Matching av søknadsdeler

Når arbeidstaker og arbeidsgiver fyller inn uavhengig av hverandre, må systemet matche delene:

```mermaid
flowchart LR
    subgraph "Arbeidstaker-del"
        AT_FNR[Personnummer: 12345678901]
        AT_ORG[Oppgitt org: 999888777]
    end
    
    subgraph "Arbeidsgiver-del"
        AG_FNR[Oppgitt ansatt: 12345678901]
        AG_ORG[Organisasjonsnr: 999888777]
    end
    
    AT_FNR -.->|Match| AG_FNR
    AT_ORG -.->|Match| AG_ORG
    
    AT_FNR --> KOMPLETT[Komplett søknad]
    AG_FNR --> KOMPLETT
```

**Matchingskriterier:**
- Personnummer (arbeidstaker) må matche oppgitt ansatt (arbeidsgiver)
- Organisasjonsnummer må matche på begge sider
- Begge deler må være sendt inn for komplett søknad
- Matching skjer automatisk når begge deler er mottatt

**Viktig om journalføring:**
- Journalføring starter når arbeidstaker sender inn sin del (uavhengig av arbeidsgiver-status)
- Søknaden gjelder alltid arbeidstakeren juridisk sett
- Oversiktssiden viser alltid status for begge deler

---

## 6. Integrasjoner

### 6.1 Eksterne systemer

```mermaid
graph TB
    API[melosys-skjema-api]
    
    subgraph "Autentisering"
        IDP[ID-porten<br/>Brukerautentisering]
        MP[Maskinporten<br/>Systemautentisering]
    end
    
    subgraph "Datakilder"
        PDL[PDL<br/>Persondata]
        AREG[A-reg<br/>Arbeidsforhold]
        ER[Enhetsregisteret<br/>Organisasjoner]
        ALT[Altinn<br/>Fullmakter]
    end
    
    subgraph "NAV-systemer"
        MSG[Nav-melding<br/>Varsler]
        MEL[Melosys-API<br/>Saksbehandling]
    end
    
    API -->|OAuth2| IDP
    API -->|Client Credentials| MP
    API -->|GraphQL| PDL
    API -->|REST| AREG
    API -->|REST| ER
    API -->|REST + Maskinporten| ALT
    API -->|REST| MSG
    API <-->|REST + Kafka| MEL
```

### 6.2 Integrasjonsdetaljer

| System | Type | Autentisering | Formål |
|--------|------|---------------|--------|
| **ID-porten** | OAuth2 | Public client | Brukerautentisering (Nivå 4) |
| **Maskinporten** | OAuth2 | Client credentials | System-til-system autentisering |
| **Altinn** | REST | Maskinporten token | Hente representasjoner (Altinn-delegering) |
| **repr-api** | REST | TokenX OBO | Hente/verifisere fullmakter fra Nav.no fullmaktsløsning (person-til-person) |
| **PDL** | GraphQL | Systembruker | Persondata (navn, adresse) |
| **A-reg** | REST | Systembruker | Arbeidsforholdsinformasjon |
| **Enhetsregisteret** | REST | Åpen API | Organisasjonsdata |
| **Nav-melding** | REST | Systembruker | Sende varsler |
| **Melosys-API** | REST + Kafka | Intern | Saksbehandling |

### 6.3 Integrasjonsflyt - eksempel - preutfylling

```mermaid
sequenceDiagram
    participant Frontend
    participant API
    participant PDL
    participant Areg
    participant Enhetsreg
    
    Frontend->>API: Be om preutfyllingsdata
    API->>API: Ekstraher FNR og Orgnr
    
    par Hent persondata
        API->>PDL: Spørring person(fnr)
        PDL-->>API: Navn, adresse
    and Hent arbeidsforhold
        API->>Areg: Spørring arbeidsforhold(fnr)
        Areg-->>API: Arbeidsdetaljer
    and Hent organisasjon
        API->>Enhetsreg: Spørring org(orgnr)
        Enhetsreg-->>API: Organisasjonsdetaljer
    end
    
    API->>API: Slå sammen data
    API-->>Frontend: Preutfylte skjemadata
```

---

## 7. Sikkerhet og autorisering

### 7.1 Autorisasjonsmodell

> **Se fullmakt.md for komplett dokumentasjon av fullmaktmodellen**

```mermaid
graph TD
    Bruker[Bruker]
    
    Bruker --> SjekkRolle{Sjekk rolle}
    
    SjekkRolle -->|Person| PersonTilgang[Persontilgang]
    SjekkRolle -->|Organisasjon| OrgTilgang[Organisasjonstilgang]
    
    PersonTilgang --> EgneSoknader[Egne søknader]
    PersonTilgang --> GiFullmakt[Gi fullmakt]
    
    OrgTilgang --> SjekkDelegering{Sjekk delegering}
    SjekkDelegering -->|Gyldig| OrgSoknader[Organisasjonssøknader]
    SjekkDelegering -->|Ugyldig| IngenTilgang[Ingen tilgang]
    
    OrgSoknader --> OpprettSoknad[Opprett søknader]
    OrgSoknader --> SeSoknader[Se søknader]
    OrgSoknader --> BeOmFullmakt[Be om fullmakt]
```

---

## 8. API Spesifikasjon

### 8.1 REST Endepunktoversikt

| Metode | Endepunkt | Beskrivelse | Auth påkrevd |
|--------|-----------|-------------|--------------|
| **Autentisering** | | | |
| GET | /auth/representasjoner | Hent brukers organisasjoner | Ja |
| **Skjemaer** | | | |
| GET | /skjema | List skjemaer | Ja |
| POST | /skjema | Opprett nytt skjema | Ja |
| GET | /skjema/{id} | Hent spesifikt skjema | Ja |
| PUT | /skjema/{id} | Oppdater skjema | Ja |
| DELETE | /skjema/{id} | Slett utkast | Ja |
| POST | /skjema/{id}/submit | Send inn skjema | Ja |
| GET | /skjema/{id}/pdf | Generer PDF | Ja |
| **Fullmakt** | | | |
| GET | /fullmakt | Hent fullmakter for innlogget bruker | Ja |
| GET | /fullmakt/sjekk/{fnr} | Sjekk om bruker har fullmakt fra person | Ja |
| **Preutfyllingsdata** | | | |
| POST | /preutfyll/person | Hent persondata | Ja |
| GET | /preutfyll/org/{orgnr} | Hent organisasjonsdata | Ja |

### 8.2 Kafka-hendelser

| Hendelse | Topic | Beskrivelse | Konsumenter |
|----------|-------|-------------|-------------|
| SKJEMA_INNSENDT | melosys.soknad.innsendt | Nytt skjema innsendt med type og metadata | melosys-api |

---

## 9. Åpne punkter og avklaringer

### 9.1 Funksjonelle avklaringer

| ID | Kategori | Beskrivelse | Status | Eier |
|----|----------|-------------|--------|------|
| F01 | 🔑 Fullmakt | Fullmaktstype-navn i Nav.no sitt system | 🟡 Under avklaring | Produkteier |
| F02 | 🔔 Varsling | Skal arbeidstaker varsles ved innsending av fullmektig? | 🟡 Foreslått: Ja | Produkteier |
| F03 | ⏱️ Timeout | Veiledning fullmakt - hvor lang frist? | 🟡 Foreslått: 30 dager | Produkteier |
| F04 | 📧 Kvittering | Er Nav.no standard kvittering juridisk tilstrekkelig? | 🟡 Under avklaring | Juridisk |
| F05 | 🗑️ GDPR | Sletteregler for persondata | 🔴 Ikke startet | Juridisk |
| F06 | 👁️ Tilgang | Historiske søknader - tilgangsregler ved trukket fullmakt | 🟡 Foreslått | Produkteier |

### 9.2 Tekniske avklaringer

| ID | Kategori | Beskrivelse | Status | Eier |
|----|----------|-------------|--------|------|
| T01 | 📄 PDF | Hvilken tjeneste for PDF-generering? | 🔴 Ikke startet | Arkitektur |
| T02 | 📊 Monitoring | Grafana dashboards oppsett | 🔴 Ikke startet | DevOps |

---

## 10. Vedlegg

### 10.1 Ordliste

| Term | Forklaring |
|------|------------|
| **A1** | Portable Document A1 - bekreftelse på trygdetilhørighet for arbeid i EU/EØS |
| **Arbeidstaker** | Person som sendes ut for arbeid i annet EU/EØS-land |
| **Arbeidsgiver** | Norsk virksomhet som sender ut arbeidstaker |
| **EØS** | Det europeiske økonomiske samarbeidsområde |
| **Fullmakt** | Tillatelse til å handle på vegne av noen andre |
| **Fullmektig** | Person eller organisasjon som har mottatt fullmakt |
| **Melosys** | NAVs fagsystem for medlemskap og lovvalg |
| **NAIS** | NAVs application infrastructure service (Kubernetes-plattform) |
| **Rådgiverfirma** | Konsulentfirma som bistår bedrifter med søknadsprosesser |
| **TokenX** | Token exchange service for zero trust-arkitektur |
| **Utsending** | Midlertidig arbeid i annet EØS-land med norsk trygdedekning |

### 10.2 Referanser

#### Interne dokumenter
- [Elektronisk søknadsdialog på Altinn - Confluence](https://confluence.adeo.no/spaces/TEESSI/pages/340512270/)
- [Overordnet arkitekturskisse](https://confluence.adeo.no/spaces/TEESSI/pages/514152970/)
- [Mottak søknad fra Altinn](https://confluence.adeo.no/spaces/TEESSI/pages/377698427/)

#### Eksterne ressurser
- [NAV Design System (Aksel)](https://aksel.nav.no)
- [NAIS Dokumentasjon](https://doc.nais.io)
- [ID-porten](https://docs.digdir.no/docs/idporten/)
- [Altinn Platform](https://docs.altinn.studio/)

#### Lover og forskrifter
- [eForvaltningsforskriften](https://lovdata.no/dokument/SF/forskrift/2004-06-25-988)
- [Forordning 883/2004](https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32004R0883)
- [GDPR](https://gdpr.eu)

### 10.3 Kontaktinformasjon

| Rolle | Team/Person | Kontaktkanal | Ansvar |
|-------|-------------|--------------|--------|
| Produkteier | Kristin | Slack: #team-melosys | Funksjonelle krav og prioritering |
| Tech Lead | Øystein | Slack: #team-melosys | Teknisk arkitektur og beslutninger |
| UX Designer | Øyvind | Slack: #team-melosys | Brukeropplevelse og design |
| Altinn-kontakt | Dana | Slack | Altinn-integrasjon og support |
| DevOps | NAIS team | Slack: #nais | Infrastruktur og plattform |

### 10.4 Miljøer og URLer

| Miljø | Type | URL | Formål |
|-------|------|-----|--------|
| **Utvikling** | | | |
| Frontend Dev | Dev | https://melosys-skjema.dev.nav.no | Utvikling |
| API Dev | Dev | https://melosys-skjema-api.dev.nav.no | Backend-utvikling |
| **Test** | | | |
| Frontend Test | Test | https://melosys-skjema.ekstern.dev.nav.no | Ekstern testing |
| API Test | Test | https://melosys-skjema-api.dev.nav.no | API-testing |
| **Produksjon** | | | |
| Frontend Prod | Prod | https://nav.no/skjema/melosys | Produksjon |
| API Prod | Prod | https://melosys-skjema-api.intern.nav.no | Produksjon API |

---

## Epic, stories og oppgaver

For detaljert oversikt over utviklingsoppgaver, brukerhistorier og epics, se [oppgaver.md](oppgaver.md). Dette dokumentet inneholder:
- Overordnede epics for prosjektet
- Brukerhistorier (user stories) med akseptansekriterier
- Tekniske oppgaver og implementasjonsdetaljer
- Prioritering og estimater

## Fullmaktmodell

For detaljert dokumentasjon av fullmaktmodellen, se [fullmakt.md](fullmakt.md). Dette dokumentet inneholder:
- Alle fullmaktscenarioer med diagrammer
- Tilgangskontroll-matrise
- Tekniske beslutninger og avklaringer
- Kommunikasjonstips for teamet

---

## Utviklerdokumentasjon

### Statsansattflyten

`erStatligArbeidsgiver` betyr at arbeidsgiverens juridiske enhet har enhetstype
`STAT` og sektorkode `6100` i EREG.
Spørsmålsflyten for statsansatte bestemmes av denne klassifiseringen, skjemadelen
og om et ordinært, maritimt eller frilanserarbeidsforhold i AAREG dekker hele utsendingsperioden.
`erStatsansatt` i metadata angir at arbeidstakers del er komplett alene.

#### Midlertidig utrullingstoggle — MELOSYS-7694

Unleash-togglen `melosys.skjema.statsansatt-flyt` styrer spørsmål, steg, validering
og svaropprydding i statsansattflyten. Aktiver den i dev og la den være av i
prod frem til flyten er godkjent. Lokal/test-profil har alle toggles på.
Skjemadefinisjon v5 brukes uavhengig av togglen; togglevalget lagres ikke i metadata.

Når togglen er av, beholdes vanlig spørsmålsflyt og validering, og lagrede svar
fjernes ikke automatisk ved endret AAREG-status. AAREG-oppslag ved lagring og
forhåndsutfylling av perioden kjøres for alle skjemadeler uavhengig av togglen.
Forhåndssjekken `/aareg-sjekk` og AAREG-varslene er også uavhengige av togglen.
`harArbeidsforholdIAareg` oppdateres ved periodelagring, og `erStatsansatt`
avgjør fortsatt om arbeidstakers del hos statlig arbeidsgiver er komplett alene.

Toggleendringer gjelder også påbegynte skjemaer. Frontend cacher togglevalget i
inntil fem minutter; last siden på nytt etter endring under testing. Avslutt
testskjemaer før togglen endres, siden spørsmål og valideringskrav kan endres.

**Avvikling:** Søk etter `MIDLERTIDIG MELOSYS-7694`, `STATSANSATT_FLYT` og
`statsansattFlytAktivert` i både melosys-skjema-api og melosys-skjema-web.
Fjern enum-verdien, boolean-parameteren og gammel-flyt-grenen i
`UtsendtArbeidstakerFlyt.fra`, samt togglebetingelsen rundt svaroppryddingen
i `oppdaterAaregStatus`. Behold statsansattflyten, alle de
utvidede AAREG-oppslagene og ryddingen av svar utenfor flyten. Fjern testene
for toggle av og behold dekningen for toggle på. Følg avviklingsbeskrivelsen
i frontendens README, og slett deretter togglen i Unleash og denne seksjonen.
Ingen database- eller metadataopprydding er nødvendig.

### Skjemadefinisjoner

Skjemadefinisjoner lagres som flerspråklige JSON-filer i `src/main/resources/skjema-definisjoner/`.

#### Filstruktur
```
resources/skjema-definisjoner/
└── A1/
    └── v1/
        └── definisjon.json   # Alle språk i én fil
```

#### JSON-format
Alle tekster er flerspråklige med språkkode som nøkkel:

```json
{
  "type": "A1",
  "versjon": "1",
  "seksjoner": {
    "utenlandsoppdraget": {
      "tittel": {
        "nb": "Utenlandsoppdraget",
        "en": "Foreign assignment"
      },
      "felter": {
        "land": {
          "type": "COUNTRY_SELECT",
          "label": {
            "nb": "Hvilket land?",
            "en": "Which country?"
          },
          "pakrevd": true
        },
        "bekreft": {
          "type": "BOOLEAN",
          "label": { "nb": "Bekreft", "en": "Confirm" },
          "jaLabel": { "nb": "Ja", "en": "Yes" },
          "neiLabel": { "nb": "Nei", "en": "No" },
          "pakrevd": true
        }
      }
    }
  }
}
```

#### API
```
GET /api/skjema/definisjon/{type}?språk=nb
GET /api/skjema/definisjon/{type}?språk=en
```

Returnerer enkeltspråklig DTO basert på `språk`-parameter. Fallback til `nb` hvis språk ikke finnes.

#### Relevante klasser
- `FlersprakligSkjemaDefinisjonDto` - Leser flerspråklig JSON
- `SkjemaDefinisjonDto` - Enkeltspråklig respons-DTO
- `SkjemaDefinisjonService` - Transformerer og cacher

#### Legge til nytt språk
1. Legg til oversettelser i `definisjon.json` for alle tekster
2. Ferdig - API støtter automatisk nye språk

#### Legge til ny versjon
1. Opprett ny mappe: `resources/skjema-definisjoner/A1/v2/`
2. Kopier og oppdater `definisjon.json`
3. Oppdater `application.yml`:
   ```yaml
   skjemadefinisjon:
     aktive-versjoner:
       A1: "2"
   ```

### repr-api integrasjon

Applikasjonen integrerer med NAVs [repr-api](https://github.com/navikt/representasjon) for å hente fullmakter fra Nav.no fullmaktsløsning.

### Kjøre APIet lokalt mot ekte q1 og q2 miljø

For å kjøre APIet lokalt med tilkobling til ekte Q1 eller Q2 miljøer:

#### Forutsetninger
- `kubectl` konfigurert mot riktig cluster
- `gcloud` CLI installert og logget inn med `gcloud auth login --update-adc`
- Databasetilkobling via `nais postgres proxy melosys-skjema-api`

#### Engangsoppsett
```bash
chmod +x scripts/*.sh
```

#### Kjøring
```bash
# For Q1-miljø
./gradlew bootRun --args='--spring.profiles.active=local-q1'

# For Q2-miljø  
./gradlew bootRun --args='--spring.profiles.active=local-q2'
```

Ved oppstart vil applikasjonen automatisk:
- Hente TokenX secrets fra Kubernetes via `scripts/get-tokenx-private-jwk.sh`
- Hente din gcloud account via `scripts/get-gcloud-account.sh` for database-tilkobling
- Koble til lokal PostgreSQL database med din gcloud bruker som username

### Kjøre APIet mot lokalt miljø

#### Forutsetninger

- Kjører containerne docker-compose, nyeste master, i [melosys-docker-compose](https://github.com/navikt/melosys-docker-compose)
- Har kjørt opp docker-compose i dette prosjektet.

#### Kjøring
```bash
# Start applikasjonen med lokal profil
./gradlew bootRun --args='--spring.profiles.active=local'
```

#### Generere test-tokens
For å teste endpoints som krever autentisering:

##### Mot q2/dev-gcp

Kall denne lenken i browser og kopier tokenet https://tokenx-token-generator.intern.dev.nav.no/api/obo?aud=dev-gcp:teammelosys:melosys-skjema-api

##### Mot lokalt miljø

```bash
# Generer token med standard PID (12345678910)
./scripts/get-local-access-token.sh

# Generer token med custom PID
./scripts/get-local-access-token.sh 09876543210
```

Scriptet vil:
- Generere en JWT token fra MockOAuth2Server
- Inkludere claims som `pid`, `azp` og `expiry`
- Kopiere token til clipboard
- Token er gyldig i 1 time

---

*Dette er et levende dokument som oppdateres kontinuerlig gjennom prosjektets levetid.*