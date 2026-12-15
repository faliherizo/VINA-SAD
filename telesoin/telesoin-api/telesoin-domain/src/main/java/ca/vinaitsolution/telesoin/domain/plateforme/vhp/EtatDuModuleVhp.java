package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

/** Ce que la plateforme VHP dit du module SAD pour un tenant (US-639, ADR-0270). */
public enum EtatDuModuleVhp {

    ACTIF,

    /** La plateforme a répondu : le module n'est pas activé pour ce tenant, ou elle ne connaît pas ce tenant. */
    INACTIF,

    /** La plateforme n'a pas répondu, ou sa réponse ne se lit pas : rien ne permet d'ouvrir l'accès. */
    INVERIFIABLE
}
