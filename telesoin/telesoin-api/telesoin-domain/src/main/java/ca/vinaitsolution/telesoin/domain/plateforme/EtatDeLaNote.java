package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Devis 15.3 (ADR-0038) — une note de version se rédige en brouillon, puis se publie; publiée, elle
 * est figée : ce qui a été annoncé avant la mise à jour reste tel qu'annoncé.
 */
public enum EtatDeLaNote {
    BROUILLON,
    PUBLIEE
}
