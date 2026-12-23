---
title: CKD Care
emoji: 🩺
colorFrom: blue
colorTo: indigo
sdk: docker
app_port: 7860
pinned: false
---

# CKD Care – public deployment

This folder deploys CKD Care for free as a single container on **Hugging Face Spaces**, with the
database on **Neon** (managed PostgreSQL with pgvector). Neither needs a credit card.

```
Browser ──HTTPS──▶ Hugging Face Space (one container)
                     nginx :7860 ── serves the React app
                       └─ /api ──▶ Spring Boot :8080 ──▶ Neon PostgreSQL + pgvector
                                         └─ assistant ──▶ Groq API (no patient data)
```

The Space holds only two files, this `README.md` (its header configures the Space) and the
`Dockerfile`. When the Space builds, the Dockerfile clones this repository from GitHub, builds the
frontend and backend, and packs them with nginx into one image.

## 1. Database on Neon

1. Sign up at <https://neon.tech> (free plan) and create a project, for example `ckd-care`.
2. Under **Connect**, turn **Connection pooling off** and copy the host, database, user and password.
3. The JDBC URL is `jdbc:postgresql://<host>/<database>?sslmode=require`.

Flyway creates the tables on the first start, and Spring AI enables the `vector` extension.

## 2. Space on Hugging Face

1. Sign up at <https://huggingface.co>, then **New → Space**: SDK **Docker**, template **Blank**,
   hardware **CPU basic (free)**, visibility **Public**.
2. In the Space, **Files → Add file → Upload files**: upload `Dockerfile` and `README.md` from this folder.
3. **Settings → Variables and secrets → New secret**, one for each:

| Secret | Value |
|---|---|
| `DB_URL` | the JDBC URL from Neon |
| `DB_USERNAME` | Neon user |
| `DB_PASSWORD` | Neon password |
| `GROQ_API_KEY` | your Groq key (optional; without it the assistant reports "not configured") |
| `CKD_DEMO_DATA` | `true` to load the synthetic demo accounts and patients |
| `CKD_DEMO_PASSWORD` | a private password for the demo accounts (do not use the default) |

4. **Factory rebuild** the Space. The first build takes about 10 minutes, and the first start downloads
   the embedding model and indexes the guideline (a few more minutes).
5. Open the app at its direct address, `https://<user>-<space>.hf.space`, not inside the Space page:
   the app refuses to be framed, and the session cookie needs a top-level page.

To deploy a newer version of `main`, use **Factory rebuild** again.

## Notes

* A free Space sleeps after 48 hours without visits and wakes on the next visit, which takes a
  minute or two. Open it before a demo.
* Data is kept in Neon, so it survives restarts and rebuilds.
* The demo accounts are public knowledge in the main README, so always set your own `CKD_DEMO_PASSWORD`.
