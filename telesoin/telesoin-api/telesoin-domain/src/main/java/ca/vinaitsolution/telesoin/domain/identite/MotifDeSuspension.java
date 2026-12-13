package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Pourquoi un compte est suspendu, et non simplement désactivé (US-647, ADR-0244) : une suspension a une cause qui
 * peut cesser, et sa levée rend le compte tel qu'il était. La désactivation par l'administration, elle, n'a pas de
 * motif typé et ne se lève pas d'elle-même.
 */
public enum MotifDeSuspension {

    /**
     * Les deux dossiers d'une fusion avaient chacun un compte d'usager : celui du dossier versé est suspendu, celui du
     * dossier conservé demeure. L'annulation de la fusion lève la suspension.
     */
    FUSION_DE_DOSSIERS
}
