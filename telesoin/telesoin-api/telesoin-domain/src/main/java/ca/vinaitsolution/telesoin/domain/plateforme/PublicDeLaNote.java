package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Devis 15.3 (ADR-0038) — à qui un élément de la note s'adresse : le critère distingue les actions
 * attendues « des utilisateurs ou administrateurs ».
 */
public enum PublicDeLaNote {
    UTILISATEURS,
    ADMINISTRATEURS
}
