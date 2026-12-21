# Compliance register

> **Not legal advice.** This register was drafted to organise the work. A qualified lawyer must review it, and the documents in `legal/`, before public launch. Items marked **Counsel** need a lawyer's answer.

Appchod launches worldwide. We design to the strictest common standard (GDPR-level privacy) so that most regimes are covered by the same controls.

## 1. Regimes that apply

| Regime | Applies because | What we must do | Where it's handled | Status |
|---|---|---|---|---|
| **EU GDPR / UK GDPR** | Users in the EU/UK | Lawful basis (contract for the service, consent for optional features); privacy notice; data subject rights (access, export, erasure, correction); records of processing; breach notice to the authority within **72 hours** and to users when high risk; data processing agreements with hosts; international transfer safeguards | [PRIVACY_POLICY.md](../../legal/PRIVACY_POLICY.md), [DATA_MAP.md](DATA_MAP.md), [INCIDENT_RESPONSE.md](INCIDENT_RESPONSE.md) | Drafted |
| **GDPR Art. 27 representative** | No EU establishment, users in the EU | Appoint an EU representative unless the processing is occasional and low risk | — | **Counsel** |
| **India DPDP Act 2023 and Rules 2025** (phased in) | Users in India | Notice and consent in clear language; purpose limitation; erasure on request; grievance contact; breach notice to the Data Protection Board and affected users; verifiable parental consent for under-18s, which we avoid by being 18+ | Privacy policy, age gate, incident plan | Drafted |
| **India IT Rules 2021** | Intermediary serving Indian users | Publish rules and a **grievance officer**; acknowledge complaints within 24 hours and resolve within 15 days; remove non-consensual intimate imagery within 24 hours of a complaint | [TERMS_OF_USE.md](../../legal/TERMS_OF_USE.md), [MODERATION_POLICY.md](MODERATION_POLICY.md) | Drafted; grievance officer to be named |
| **India CERT-In Directions 2022** | Service provider with Indian users | Report specified cyber incidents to CERT-In within **6 hours**; keep logs for 180 days within India **Counsel: whether and how this applies to a small foreign-hosted operator** | Incident plan, data map | **Counsel** |
| **EU Digital Services Act** | Intermediary service offered in the EU | Single points of contact; legal representative in the EU if not established there; clear terms; notice-and-action and statements of reasons for hosting services. Micro and small enterprises are exempt from transparency reports, but we publish one anyway | Terms, moderation policy | Drafted; **Counsel** on legal representative |
| **UK Online Safety Act 2023** | User-to-user service with UK users | Illegal-content risk assessment; children's access assessment; report and complaint routes; Ofcom codes. An 18+ service may need "highly effective" age assurance; self-declaration may not be enough | Threat model, moderation policy | **Counsel**, open question |
| **Australia Online Safety Act** | Users in Australia | Basic Online Safety Expectations; respond to eSafety notices | Moderation policy | Covered by general controls |
| **US: COPPA and state privacy laws** | Users in the US | We don't knowingly collect data from under-13s (18+ gate; delete if discovered). State laws like CCPA mostly have revenue or volume thresholds we don't meet; we offer their rights anyway | Privacy policy | Covered |
| **US export controls (EAR)** | Open-source app with encryption | Publicly available open-source code using standard cryptography is generally outside EAR controls | Uses Matrix's standard, audited cryptography | **Counsel** to confirm |
| **Open-source licences** | Dependencies | All dependencies GPL-3.0 compatible; notices shipped in the app | CI licence check (M4), `NOTICE` screen | Planned |
| **F-Droid inclusion policy** | Distribution | Fully FOSS, buildable from source, no proprietary libraries; anti-features declared (NonFreeNet for the GIF API, NSFW for spicy mode) | [SPEC.md](../SPEC.md) D9, D11 | Designed for |
| **GIF provider API terms** | GIF search | Attribution ("Powered by GIPHY" or Tenor's), use the provider's content-rating filter, no caching beyond what the terms allow | M3 | To check before M3 |
| **AI model licence** | On-device remix | Use a model under Apache-2.0 or a similar permissive licence; ship its licence notice | [AI_POLICY.md](AI_POLICY.md) | Designed for |

## 2. Roles to name before launch

| Role | Who | Published where |
|---|---|---|
| Operator (data controller) | **TBD**: individual or company | Privacy policy, terms |
| Grievance officer (India) | **TBD** | Terms, in-app |
| Privacy and data-request contact | **TBD** | Privacy policy, in-app |
| Security contact | GitHub private vulnerability reporting (now); an email later | [SECURITY.md](../../SECURITY.md) |
| EU representative and DSA legal representative | **Counsel** | Privacy policy, terms |

## 3. Review cycle

- Review this register **every 6 months** and before any feature that adds new data, media uploads, payments or minors.
- Record each review at the bottom of this file.

| Date | Reviewer | Changes |
|---|---|---|
| 2026-12-21 | Initial draft | Created |
