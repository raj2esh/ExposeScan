#!/bin/bash
# Local -> himtenduh. tools/engines (downloaded JAR) and build outputs are excluded so --delete cannot remove them.
rsync -a --delete --exclude build --exclude .gradle --exclude .gradle-home --exclude .android-user-home --exclude 'tools/engines' --exclude fixtures/apk --exclude fixtures/rea --exclude tools/signature-pipeline/out --exclude 'logs' --exclude keystore.properties "$(dirname "$0")/" himtenduh:~/RJ/ExposeScan/ && echo synced
