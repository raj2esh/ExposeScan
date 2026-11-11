#!/bin/bash
# Run gradle on himtenduh: ./gw.sh <gradle args>   (log in ~/RJ/ExposeScan/logs/last.log)
ssh himtenduh "source ~/RJ/ExposeScan/env.sh; mkdir -p \$ES/logs; cd \$ES && gradle --console=plain $* > logs/last.log 2>&1; echo exit=\$?; grep -E '^(e|w): |FAILED|BUILD|tests completed|error:|Test.*>.*(FAILED)|AssertionError|expected' logs/last.log | head -60"
