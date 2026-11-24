# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-435-archive-chiffree-pour-le-destinataire.md
Fonctionnalité: L'archive exportée, chiffrée pour la clé publique du destinataire (Devis 20.2, 22.1, 22.3, US-435)
  L'administration enregistre la clé publique OpenPGP du destinataire que l'organisme désigne; chaque archive
  exportée ensuite est chiffrée pour elle, et reste en clair s'il n'y en a pas. Une clé trop faible est refusée.

  Scénario: CE-01 — sans clé, l'archive part en clair
    Étant donné aucune clé du destinataire enregistrée
    Alors l'archive annoncée est en clair

  Scénario: CE-02 — avec une clé, l'archive est chiffrée pour elle
    Étant donné une clé du destinataire RSA de 4096 bits d'empreinte "0123456789ABCDEF0123456789ABCDEF01234567"
    Alors l'archive annoncée est chiffrée pour "0123456789ABCDEF0123456789ABCDEF01234567"

  Scénario: CE-03 — une clé RSA de 2048 bits est trop faible
    Quand on présente une clé du destinataire RSA de 2048 bits
    Alors la clé est refusée parce que "trop faible"

  Scénario: CE-04 — une clé à courbe elliptique de 256 bits suffit
    Quand on présente une clé du destinataire ECDH de 256 bits
    Alors la clé est acceptée

  Scénario: CE-05 — un algorithme non retenu est refusé, quelle que soit sa taille
    Quand on présente une clé du destinataire AUTRE de 4096 bits
    Alors la clé est refusée parce que "non retenu"

  Scénario: CE-06 — une clé remplacée entre l'annonce et l'écriture fait relancer l'export
    Étant donné une clé du destinataire RSA de 4096 bits d'empreinte "0123456789ABCDEF0123456789ABCDEF01234567"
    Et l'archive est annoncée
    Quand une clé RSA de 4096 bits d'empreinte "FEDCBA9876543210FEDCBA9876543210FEDCBA98" la remplace
    Alors l'écriture de l'archive annoncée est refusée parce que "relancez"
