#!/bin/sh
# VHP sur OVH — vague 6 : deux bases et deux comptes dans l'instance PostgreSQL des bancs (premier démarrage seulement,
# docker-entrypoint-initdb.d). Mots de passe lus dans l'environnement par \getenv (bancs-base.env), jamais en argument.
set -eu
psql -v ON_ERROR_STOP=1 -U postgres <<'SQL'
\getenv mdp_vip MDP_VINA_INDEX_PATIENT
\getenv mdp_vpo MDP_VINA_POUSSEE
CREATE ROLE vina_index_patient LOGIN PASSWORD :'mdp_vip';
CREATE DATABASE vina_index_patient OWNER vina_index_patient;
CREATE ROLE vina_poussee LOGIN PASSWORD :'mdp_vpo';
CREATE DATABASE vina_poussee OWNER vina_poussee;
SQL
