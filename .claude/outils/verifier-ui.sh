#!/bin/zsh
# Vérification de l'interface de develop : adresses, fichiers Compose, e2e chrome+mobile, exigences (Maven et Karma faits avant).
TAG=$1; L=/Users/faliherizo/project/soins-virtuel/.claude/outils/journaux; mkdir -p $L
cd ${RACINE:-/Users/faliherizo/project/soins-virtuel}/telesoin/telesoin-ui
npm run -s verifier-adresses 2>&1 | tail -1
../outils/verifier-compose.sh > $L/$TAG-compose.log 2>&1; echo COMPOSE=$?
if [ -f outils/verifier-libelles.mjs ]; then npm run -s verifier-libelles > $L/$TAG-libelles.log 2>&1; echo LIBELLES=$?; fi
for v in methodes jetons classes acces fenetres; do npm run -s verifier-$v > $L/$TAG-$v.log 2>&1; echo $v=$?; done
while lsof -iTCP:4310 -sTCP:LISTEN >/dev/null 2>&1; do sleep 20; done
npx playwright test --project=chrome --project=mobile --reporter=line > $L/$TAG-e2e.log 2>&1; echo E2E=$?; grep -E " passed| failed| flaky" $L/$TAG-e2e.log | tail -3; grep -E "^\s+[0-9]+\) \[" $L/$TAG-e2e.log | head -15
while lsof -iTCP:4310 -sTCP:LISTEN >/dev/null 2>&1; do sleep 20; done
npx playwright test --project=exigences --reporter=line > $L/$TAG-exig.log 2>&1; echo EXIG=$?; grep -E " passed| failed|skipped" $L/$TAG-exig.log | tail -3; grep -E "^\s+[0-9]+\) \[" $L/$TAG-exig.log | head -10
E2E_PORT=4320 npx playwright test --config=playwright.mobile.config.ts --reporter=line > $L/$TAG-mobile.log 2>&1; echo MOBILE=$?; grep -E " passed| failed|skipped" $L/$TAG-mobile.log | tail -3; grep -E "^\s+[0-9]+\) " $L/$TAG-mobile.log | head -10
rm -rf e2e/resultats e2e/resultats-mobile
