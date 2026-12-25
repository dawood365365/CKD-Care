# CKD Care

CKD Care is a clinical decision-support web app for CKD-MBD management in hemodialysis patients.
Clinicians register patients and enter dated lab results, reusing results that are still valid.
The app assigns the calcification group and the PTH section, suggests treatment from the hospital
protocol and shows the most similar case among other patients. A junior doctor records a
prescription and an attending approves it. A guideline assistant answers questions from KDIGO 2024
and cites its sources.

> Training and decision support only. All demo data is synthetic. Do not enter real patient data.

## Stack

| Layer | Technology |
|---|---|
| Frontend | React 19, TypeScript, Vite, Tailwind CSS 4, shadcn-style components, TanStack Query, React Hook Form + Zod, Recharts |
| Backend | Java 21, Spring Boot 4.2, Spring Security (session cookie + CSRF), Spring Data JPA, Flyway |
| Database | PostgreSQL 16 + pgvector |
| Assistant | Spring AI 2.1: chat model on Groq (`qwen/qwen3.8-27b` by default), local ONNX embeddings (all-MiniLM-L6-v2), RAG in pgvector over the KDIGO 2024 PDF and the hospital CKD-MBD protocol notes |
| Deploy | Docker Compose: `db`, `backend`, and `frontend` (nginx serves the SPA and proxies `/api`) |

## Run everything with Docker

```bash
cp .env.example .env        # then edit passwords; add GROQ_API_KEY to enable the assistant
docker compose up --build
```

Open <http://localhost:8080>. When `CKD_DEMO_DATA=true`, the following demo accounts exist (password `Demo@12345`):

| Username | Role |
|---|---|
| `admin` | Administrator: access requests, archiving |
| `attending` | Attending doctor: approves prescriptions |
| `junior` | Junior doctor: visits and draft prescriptions |
| `new.junior` | A pending access request, to try out approval |

Without `GROQ_API_KEY` the assistant page reports that it is not configured. Everything else works.
On the first start with a key the backend downloads the small local embedding model (~90 MB, cached in a volume)
and indexes the guideline into pgvector, which takes a few minutes.

## Public deployment

Live: **<https://172.128.40.126.sslip.io>** (synthetic demo data; demo accounts as above, with the password
given in the submission).

It runs on an **Azure for Students** virtual machine (Ubuntu 24.04, Standard_B2s) with the same Docker Compose
file, plus a **Caddy** container that gets a free Let's Encrypt HTTPS certificate for the `sslip.io` host name.
See [deploy/azure/README.md](deploy/azure/README.md) for the steps.

## Develop locally

Prerequisites: JDK 21, Node 22+, Docker.

```bash
docker compose up -d db                        # PostgreSQL + pgvector on localhost:5433

cd backend
CKD_DEMO_DATA=true ./mvnw spring-boot:run      # API on http://localhost:8080

cd frontend
npm install
npm run dev                                    # http://localhost:5173 (proxies /api to :8080)
```

## Tests

```bash
cd backend && ./mvnw test        # clinical rules (48 unit tests)
cd backend && ./mvnw verify      # + API integration tests (Testcontainers, needs Docker)
cd frontend && npm test          # component and utility tests (Vitest)
cd frontend && npm run build     # type-check + production build
```

## Project layout

```
backend/   Spring Boot API
  clinical/      pure rule engine (no Spring): groups, PTH sections, bands, rule table, Protocol 2, similarity
  user/ security/  accounts, approval, roles, session + CSRF
  patient/ visit/  registration, dated results, reuse windows, review
  prescription/  drug catalog, draft → submitted → approved workflow
  assistant/     guideline ingestion (pgvector) + grounded Q&A with identifier guard
  admin/ overview/ demo/
  resources/db/migration  Flyway schema + drug catalog
frontend/  React SPA (pages/, components/ui, lib/api.ts)
docs/      RULES.md (clinical rules, sources, open questions), CONTRIBUTIONS.md
deploy/azure/  cloud-init template and scripts for the public HTTPS deployment on Azure
```

## Security and privacy

* Session cookie (HttpOnly, SameSite=Lax) with Spring Security's SPA CSRF protection. Sessions time out after 15 minutes idle.
* New accounts must be approved by an administrator. Administrators have no clinical access.
* Approved prescriptions, and the visits they belong to, cannot be changed.
* Records are archived (soft-deleted), never removed.
* The assistant never receives patient data. Questions that contain a registered MRN or patient name are refused before any call to Groq. Embeddings are computed locally; only the question and the matching guideline excerpts are sent to Groq.
* Secrets come only from `.env`, which git ignores.

See [docs/RULES.md](docs/RULES.md) for the clinical logic.

## Libraries and sources

| Used for | Library or source |
|---|---|
| Backend framework | [Spring Boot](https://spring.io/projects/spring-boot), [Spring Security](https://spring.io/projects/spring-security), [Spring Data JPA](https://spring.io/projects/spring-data-jpa) with [Hibernate](https://hibernate.org/), [Lombok](https://projectlombok.org/) |
| Database migrations | [Flyway](https://github.com/flyway/flyway) |
| Database | [PostgreSQL](https://www.postgresql.org/), [pgvector](https://github.com/pgvector/pgvector) |
| Assistant | [Spring AI](https://spring.io/projects/spring-ai), [Groq API](https://console.groq.com/docs), [all-MiniLM-L6-v2](https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2) via [ONNX Runtime](https://onnxruntime.ai/), Spring AI PDF document reader ([Apache PDFBox](https://pdfbox.apache.org/)) |
| Backend tests | [JUnit 5](https://junit.org/junit5/), [AssertJ](https://assertj.github.io/doc/), [Testcontainers](https://testcontainers.com/) |
| Frontend | [React](https://react.dev/), [TypeScript](https://www.typescriptlang.org/), [Vite](https://vite.dev/), [Tailwind CSS](https://tailwindcss.com/), components in the [shadcn/ui](https://ui.shadcn.com/) style (class-variance-authority, clsx, tailwind-merge), [lucide-react](https://lucide.dev/) icons, [Sonner](https://sonner.emilkowal.ski/) toasts, [Arimo](https://fontsource.org/fonts/arimo) font via Fontsource |
| Frontend data and forms | [TanStack Query](https://tanstack.com/query), [React Router](https://reactrouter.com/), [React Hook Form](https://react-hook-form.com/), [Zod](https://zod.dev/), [Recharts](https://recharts.org/) |
| Frontend tests and lint | [Vitest](https://vitest.dev/), [Testing Library](https://testing-library.com/), [jsdom](https://github.com/jsdom/jsdom), [Oxlint](https://oxc.rs/docs/guide/usage/linter) |
| Deployment | [Docker Compose](https://docs.docker.com/compose/), [nginx](https://nginx.org/), [Caddy](https://caddyserver.com/), [sslip.io](https://sslip.io/), [Azure for Students](https://azure.microsoft.com/free/students/) |
| Clinical content | KDIGO 2024 Clinical Practice Guideline for the Evaluation and Management of CKD; the hospital CKD-MBD protocol notes (see [docs/RULES.md](docs/RULES.md)) |
