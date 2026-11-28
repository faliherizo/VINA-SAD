# ---------------------------------------------------------------------------
# Coffre de clés auto-hébergé (ADR-0161) — OpenBao, service « cles » du profil « auto-heberge ».
#
# Stockage intégré (Raft, un seul nœud) sur le volume « donnees-cles » : les clés maîtresses des établissements y sont
# chiffrées par la clé du coffre, elle-même protégée par la part de descellement (Shamir). L'API seule l'emploie, par
# le moteur « transit », sous une identité AppRole limitée (politique-telesoin-api.hcl).
#
# TLS 1.2 au plus bas, certificat « cles » de l'autorité d'essai (service certificats-d-essai), vérifié par l'API.
# ---------------------------------------------------------------------------

ui            = false
disable_mlock = true

api_addr     = "https://cles:8200"
cluster_addr = "https://cles:8201"

storage "raft" {
  path    = "/openbao/file/raft"
  node_id = "cles-1"
}

listener "tcp" {
  address         = "0.0.0.0:8200"
  cluster_address = "0.0.0.0:8201"
  tls_cert_file   = "/certificats/public.crt"
  tls_key_file    = "/certificats/private.key"
  tls_min_version = "tls12"
}
