package ca.vinaitsolution.telesoin.domain.identite;

/**
 * L'effet d'une fusion de dossiers sur les comptes d'usager, tel que la file des doublons le montre au personnel
 * (US-647, ADR-0244).
 */
public enum EffetDeLaFusionSurLesComptes {

    /** Aucun des deux dossiers n'avait de compte d'usager actif. */
    AUCUN,

    /** Le compte du dossier versé suit le dossier conservé. */
    REDIRIGE,

    /** Les deux dossiers avaient un compte : celui du dossier versé est suspendu. */
    SUSPENDU,

    /** La fusion est annulée : les comptes ont retrouvé leur état d'avant. */
    RETABLI
}
