#!/bin/bash
# Creates the CKD Care server on Azure and prints its public HTTPS link.
# Needs: the Azure CLI, signed in (az login), and GROQ_API_KEY in the project's .env file.
# Run from Git Bash:  bash deploy/azure/deploy.sh
set -euo pipefail
cd "$(dirname "$0")"
RG=${RG:-ckd-care-rg}
VM=${VM:-ckd-care-vm}
LOC=${LOC:-indiasouthcentral}   # Azure for Students only allows a few regions; this is one of them
SIZE=${SIZE:-Standard_B2s}      # 2 vCPU, 4 GB RAM

GROQ=$(grep '^GROQ_API_KEY=' ../../.env | cut -d= -f2- | tr -d '\r')
DB_PW=$(openssl rand -base64 18 | tr -d '/+=')
DEMO_PW=${CKD_DEMO_PASSWORD:-Ckd-$(openssl rand -hex 5)}

az group create -n "$RG" -l "$LOC" -o none
# Reserve the public IP first, so the HTTPS host name (<ip>.sslip.io) is known before the VM boots.
az network public-ip create -g "$RG" -n "$VM-ip" --sku Standard -o none
IP=$(az network public-ip show -g "$RG" -n "$VM-ip" --query ipAddress -o tsv)
SITE="${IP}.sslip.io"

TMP=$(mktemp)
trap 'rm -f "$TMP"' EXIT
sed -e "s|__GROQ__|$GROQ|" -e "s|__DB_PW__|$DB_PW|" -e "s|__DEMO_PW__|$DEMO_PW|" \
    -e "s|__SITE__|$SITE|" cloud-init.tpl.yaml > "$TMP"

az vm create -g "$RG" -n "$VM" --image Ubuntu2404 --size "$SIZE" \
  --admin-username ckdadmin --generate-ssh-keys --public-ip-address "$VM-ip" \
  --custom-data "$TMP" -o none
az vm open-port -g "$RG" -n "$VM" --port 80 --priority 1010 -o none
az vm open-port -g "$RG" -n "$VM" --port 443 --priority 1020 -o none

echo "Demo account password: $DEMO_PW"
echo "Server created. The app is ready after about 10 minutes of setup: https://$SITE"
