# ---------------------------------------------------------------------------
# Politique de l'identité AppRole de l'API (ADR-0060, ADR-0161) : ce que le port ServiceDeCles exige, et rien de plus.
#
#   créer, lire et supprimer la clé d'un établissement       transit/keys/telesoin-*
#   la faire pivoter, permettre sa suppression              transit/keys/telesoin-*/rotate, …/config
#   envelopper et désenvelopper une clé de données           transit/encrypt/…, transit/decrypt/…
#
# Aucun export (transit/export), aucune sauvegarde de clé (transit/backup), aucun accès aux autres moteurs, à la
# configuration du coffre ni aux identités : ce qui n'est pas accordé est refusé.
# ---------------------------------------------------------------------------

path "transit/keys/telesoin-*" {
  capabilities = ["create", "read", "update", "delete"]
}

path "transit/encrypt/telesoin-*" {
  capabilities = ["update"]
}

path "transit/decrypt/telesoin-*" {
  capabilities = ["update"]
}
