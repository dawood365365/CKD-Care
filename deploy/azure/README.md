# Public deployment (Azure for Students)

The live system runs on one Azure virtual machine:

- **Server:** Ubuntu 24.04, size Standard_B2s (2 vCPU, 4 GB RAM), region India South Central.
- **App:** the same `docker-compose.yml` as local development (PostgreSQL + pgvector, Spring Boot, nginx).
- **HTTPS:** a [Caddy](https://caddyserver.com/) container in front of nginx gets a free Let's Encrypt
  certificate for `<public-ip>.sslip.io`. [sslip.io](https://sslip.io) is a free DNS service that maps that
  name to the IP address, so no domain purchase is needed.
- **Settings:** the server's `.env` sets `SESSION_COOKIE_SECURE=true` (cookies only over HTTPS) and
  `CKD_DEMO_DATA=true` (synthetic demo patients and accounts).

```
Browser ──HTTPS──> Caddy :443 ──> nginx (frontend) :80 ──/api/──> Spring Boot :8080 ──> PostgreSQL
                                        └── React build (SPA)              └──> Groq API (assistant)
```

## Create the server

1. Install the [Azure CLI](https://learn.microsoft.com/cli/azure/install-azure-cli) and run `az login`.
2. Put `GROQ_API_KEY=...` in the project's `.env` file (it is gitignored).
3. From Git Bash in the project folder:

   ```bash
   bash deploy/azure/deploy.sh
   ```

   The script reserves a public IP, fills `cloud-init.tpl.yaml` with generated passwords and the key, and
   creates the VM. On first boot the VM installs Docker, clones this repository and runs
   `docker compose up -d --build`. The link `https://<ip>.sslip.io` works after about 10 minutes.

## Update after a merge

```bash
bash deploy/azure/update.sh
```

## Cost

Standard_B2s costs about USD 30 a month, paid from the Azure for Students credit. Stop the VM when it is not
needed (`az vm deallocate -g ckd-care-rg -n ckd-care-vm`), or delete everything after grading
(`az group delete -n ckd-care-rg`).
