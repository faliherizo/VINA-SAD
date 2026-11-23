# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-427-facture-dans-la-file-des-ecarts.md
Fonctionnalité: Le service facturé rejoint la file des écarts (Devis 7.4, US-427)
  Une ligne de facture de prestataire facture une occurrence si elle nomme le même usager, le même jour et le même
  service; une seule ligne discordante met l'occurrence en écart.

  Contexte:
    Étant donné une occurrence passée de 60 minutes auprès d'un usager
    Et une autorisation accordée
    Et un service réalisé en 60 minutes

  Scénario: CE-01 — une ligne concordante ne fait pas écart
    Étant donné une ligne de facture concordante pour cet usager, ce jour et ce service
    Quand le rapprochement est fait avec le facturé
    Alors la ligne facture l'occurrence
    Et les écarts sont vides

  Scénario: CE-02 — une ligne discordante fait écart
    Étant donné une ligne de facture concordante pour cet usager, ce jour et ce service
    Et une ligne de facture en écart "Service déjà facturé pour cet usager et ce jour"
    Quand le rapprochement est fait avec le facturé
    Alors les écarts sont "FACTURE_EN_ECART"

  Scénario: CE-03 — une ligne d'un autre jour ne facture pas l'occurrence
    Étant donné une ligne de facture du lendemain pour cet usager et ce service
    Quand le rapprochement est fait avec le facturé
    Alors la ligne ne facture pas l'occurrence

  Scénario: CE-04 — une ligne au NAM inconnu ne facture pas l'occurrence
    Étant donné une ligne de facture dont l'usager n'est pas reconnu
    Quand le rapprochement est fait avec le facturé
    Alors la ligne ne facture pas l'occurrence
