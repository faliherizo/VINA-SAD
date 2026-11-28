#!/bin/zsh
# Vérification complète de develop : Maven, outils de performance, Karma, adresses, e2e chrome+mobile, exigences.
OUTILS=${0:A:h}; TAG=$1; L=/Users/faliherizo/project/soins-virtuel/.claude/outils/journaux; mkdir -p $L
R=${RACINE:-/Users/faliherizo/project/soins-virtuel}/telesoin
cd $R/telesoin-api && mvn -o -q clean verify > $L/$TAG-mvn.log 2>&1; M=$?; echo MVN=$M; find . -name "hs_err*" -delete
[ $M -ne 0 ] && { grep -E "Tests run:.*(Failures: [1-9]|Errors: [1-9])|ERROR\]   |Process Exit Code|Coverage checks" $L/$TAG-mvn.log | head -20; exit 1; }
cd $R/performance && outils/verifier.sh > $L/$TAG-perf.log 2>&1; P=$?; echo PERF=$P; grep -E "^PERF:|FAIL|Error" $L/$TAG-perf.log | head -8
[ $P -ne 0 ] && exit 1
cd $R/telesoin-ui && npm run -s test:couverture > $L/$TAG-karma.log 2>&1; K=$?; echo KARMA=$K; grep -E "TOTAL|Lines|FAILED" $L/$TAG-karma.log | tail -4; git checkout -q -- coverage 2>/dev/null
[ $K -ne 0 ] && exit 1
RACINE=${RACINE:-/Users/faliherizo/project/soins-virtuel} $OUTILS/verifier-ui.sh $TAG
