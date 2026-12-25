#!/bin/bash
# Pulls the latest main branch onto the server and rebuilds the containers.
# Run from Git Bash after a pull request is merged:  bash deploy/azure/update.sh
set -euo pipefail
RG=${RG:-ckd-care-rg}
VM=${VM:-ckd-care-vm}
az vm run-command invoke -g "$RG" -n "$VM" --command-id RunShellScript \
  --scripts "cd /opt/ckd-care && git pull --ff-only && docker compose up -d --build" \
  --query "value[0].message" -o tsv
